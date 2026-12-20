package forge.adventure.util;

import com.badlogic.gdx.utils.Json;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import forge.StaticData;
import forge.adventure.data.EnemyData;
import forge.adventure.data.RewardData;
import forge.card.CardDb;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.deck.io.DeckSerializer;
import forge.item.PaperCard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Per-profile changes to freshly loaded Adventure resources. Profile keys never select files to open. */
final class AdventureProfilePatches {
    private final Path root;
    private final JsonObject decks;
    private final JsonObject rewards;

    AdventureProfilePatches(Path root, Path file) {
        this.root = root.toAbsolutePath().normalize();
        JsonObject data = new JsonObject();
        if (file != null && Files.isRegularFile(file)) {
            try {
                var parsed = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (parsed.get("schemaVersion").getAsInt() != 1
                        || !parsed.get("decks").isJsonObject() || !parsed.get("rewards").isJsonObject()) {
                    throw new IOException("Expected schemaVersion 1 with decks and rewards");
                }
                data = parsed;
            } catch (IOException | RuntimeException error) {
                warn(file, error);
            }
        }
        decks = data.getAsJsonObject("decks");
        rewards = data.getAsJsonObject("rewards");
    }

    private static void warn(Object where, Exception error) {
        System.err.println("Adventure profile patch skipped for " + where + ": " + error.getMessage());
    }

    // Match the actual file, after choosing both the optional replacement and the plane override.
    private JsonElement lookup(JsonObject entries, Path file) {
        if (entries == null) return null;
        Path absolute = file.toAbsolutePath().normalize();
        return absolute.startsWith(root) ? entries.get(root.relativize(absolute).toString().replace('\\', '/')) : null;
    }

    Deck loadDeck(Path file) {
        Deck deck = DeckSerializer.fromFile(file.toFile());
        var changes = lookup(decks, file);
        if (deck == null || changes == null) return deck;
        if (!changes.isJsonArray()) {
            warn(file, new IllegalArgumentException("Expected an array of swaps"));
            return deck;
        }
        for (var change : changes.getAsJsonArray()) {
            try {
                swap(deck, change.getAsJsonObject());
            } catch (RuntimeException error) {
                warn(file + " " + change, error);
            }
        }
        return deck;
    }

    private static PaperCard printing(String request) {
        var parsed = CardDb.CardRequest.fromString(request);
        var card = StaticData.instance().getCommonCards().getCard(request);
        if (card == null || !card.getName().equals(parsed.cardName)
                || !card.getEdition().equalsIgnoreCase(parsed.edition) || card.getRules().isUnsupported()) {
            throw new IllegalArgumentException("Missing exact printing " + request);
        }
        return card;
    }

    private static void swap(Deck deck, JsonObject change) {
        var section = DeckSection.valueOf(change.has("section") ? change.get("section").getAsString() : "Main");
        var add = printing(change.get("add").getAsString());
        var cuts = change.getAsJsonArray("replace");
        if ((section != DeckSection.Main && section != DeckSection.Sideboard)
                || (cuts.isEmpty() && section != DeckSection.Sideboard)) {
            throw new IllegalArgumentException("Main needs one cut per copy. Only sideboards allow additions.");
        }
        CardPool pool = deck.getOrCreate(section);
        int present = pool.countAll(c -> c.getName().equals(add.getName()) && c.getEdition().equals(add.getEdition()));
        if (present == Math.max(1, cuts.size())) return; // Also works with a previously edited installation.
        if (present != 0) throw new IllegalArgumentException("Unexpected existing quantity " + present);

        // Reserve the complete cost before changing anything. Prefer the old printing, allow a reprint.
        Map<PaperCard, Integer> remove = new HashMap<>();
        for (var cut : cuts) {
            var wanted = CardDb.CardRequest.fromString(cut.getAsString());
            PaperCard match = null;
            for (var entry : pool) {
                PaperCard card = entry.getKey();
                if (!card.getName().equalsIgnoreCase(wanted.cardName) || entry.getValue() <= remove.getOrDefault(card, 0)) continue;
                if (match == null) match = card;
                if (card.getEdition().equalsIgnoreCase(wanted.edition)) {
                    match = card;
                    if (card.getArtIndex() == wanted.artIndex || card.getCollectorNumber().equals(wanted.collectorNumber)) break;
                }
            }
            if (match == null || match.getName().equals(add.getName())) {
                throw new IllegalArgumentException("Unavailable replacement " + cut);
            }
            remove.merge(match, 1, Integer::sum);
        }
        remove.forEach(pool::remove);
        pool.add(add, Math.max(1, cuts.size()));
    }

    // Called once per newly deserialized enemy list, before publishing it in the content cache.
    void applyRewards(Path file, Iterable<EnemyData> enemies, Function<String, Deck> loader) {
        var targets = lookup(rewards, file);
        if (targets == null) return;
        if (!targets.isJsonObject()) {
            warn(file, new IllegalArgumentException("Expected rewards keyed by enemy ID"));
            return;
        }
        var json = new Json();
        json.setTypeName(null);
        Map<String, Deck> loaded = new HashMap<>();
        for (var enemy : enemies) {
            var changes = targets.getAsJsonObject().get(enemy.name);
            if (changes == null) continue;
            if (!changes.isJsonArray()) {
                warn(enemy.name, new IllegalArgumentException("Expected an array of rewards"));
                continue;
            }
            List<RewardData> result = new ArrayList<>();
            if (enemy.rewards != null) result.addAll(Arrays.asList(enemy.rewards));
            for (var change : changes.getAsJsonArray()) {
                try {
                    RewardData extra = json.fromJson(RewardData.class, change.toString());
                    boolean named = "card".equals(extra.type) && extra.cardName != null;
                    if ((!named && !"deckCard".equals(extra.type)) || extra.count <= 0
                            || !(extra.probability > 0 && extra.probability <= 1)) {
                        throw new IllegalArgumentException("Expected a named card or deckCard with count and probability");
                    }
                    String signature = named ? extra.cardName : json.toJson(extra);
                    if (result.stream().anyMatch(r -> signature.equals(named ? r.cardName : json.toJson(r)))) continue;
                    if (named) {
                        PaperCard card = printing(extra.cardName);
                        if (enemy.deck == null || Arrays.stream(enemy.deck).filter(p -> p.endsWith(".dck"))
                                .map(p -> loaded.computeIfAbsent(p, loader))
                                .noneMatch(d -> d != null && contains(d, card))) {
                            throw new IllegalArgumentException("No matching card in an active enemy deck");
                        }
                    }
                    result.add(extra);
                } catch (RuntimeException error) {
                    warn(enemy.name + " " + change, error);
                }
            }
            if (!result.isEmpty()) enemy.rewards = result.toArray(new RewardData[0]);
        }
    }

    private static boolean contains(Deck deck, PaperCard card) {
        for (var section : deck) {
            if (section.getValue().countAll(c -> c.getName().equals(card.getName())
                    && c.getEdition().equals(card.getEdition())) > 0) return true;
        }
        return false;
    }
}
