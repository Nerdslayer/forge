package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.util.SaveFileData;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.item.PaperCard;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** An Adventure character's single virtual collection entry, materialized separately for each deck. */
public final class Soulforge {
    private static final List<DeckSection> SECTIONS = List.of(DeckSection.Main, DeckSection.Sideboard);
    private final ChampionProgress progress = new ChampionProgress();
    private final Map<Deck, ChampionBuild> builds = new IdentityHashMap<>();
    private boolean favorite;

    public ChampionProgress progress() {
        return progress;
    }

    public ChampionBuild build(Deck deck) {
        ChampionBuild current = builds.get(deck);
        return current == null ? ChampionBuild.starter() : current;
    }

    public void forget(Deck deck) {
        builds.remove(deck);
    }

    public boolean isFavorite() {
        return favorite;
    }

    /** A favorite belongs to the single collection entry, even when the name or build changes. */
    public boolean setFavorite(boolean value) {
        boolean changed = favorite != value;
        favorite = value;
        return changed;
    }

    public Map<String, ChampionCard> localCards(Deck deck) {
        for (DeckSection section : SECTIONS) {
            ChampionCard card = find(deck.get(section));
            if (card != null) return Map.of(card.getName(), card);
        }
        return Map.of();
    }

    public void copy(Deck source, Deck target) {
        if (builds.containsKey(source)) {
            builds.put(target, builds.get(source));
        }
    }

    public static DeckSection placement(Deck deck) {
        for (DeckSection section : SECTIONS) {
            if (find(deck.get(section)) != null) return section;
        }
        return null;
    }

    private static ChampionCard find(CardPool pool) {
        if (pool != null) {
            for (Map.Entry<PaperCard, Integer> entry : pool) {
                if (entry.getKey() instanceof ChampionCard champion) return champion;
            }
        }
        return null;
    }

    /** Preserve inclusion and section. Editing a build never inserts a card into a deck. */
    public boolean equip(Deck deck, ChampionBuild build) {
        if (!progress.canEquip(build)) {
            return false;
        }
        String previous = build(deck).name();
        if (!previous.equals(build.name()) && deck.isKeyCard(previous)) {
            deck.removeKeyCard(previous);
            deck.addKeyCard(build.name());
        }
        DeckSection current = placement(deck);
        if (current != null) {
            ChampionCard replacement = build.card();
            removeChampion(deck);
            deck.get(current).add(replacement);
        }
        builds.put(deck, build);
        return true;
    }

    private static void removeChampion(Deck deck) {
        for (DeckSection section : SECTIONS) {
            CardPool pool = deck.get(section);
            if (pool != null) pool.removeAll(pool.getFilteredPool(card -> card instanceof ChampionCard));
        }
    }

    /** Mirror encounters can play a copy of the Champion, but must never offer it as loot. */
    public static Deck rewardDeck(Deck opponent) {
        if (placement(opponent) == null) return opponent;
        Deck rewardDeck = new Deck(opponent);
        removeChampion(rewardDeck);
        return rewardDeck;
    }

    // The ordinary deck format resolves card names through CardDb. Only save real printings there.
    public static String[] printedCards(CardPool pool) {
        if (find(pool) != null) {
            return pool.getFilteredPool(card -> !(card instanceof ChampionCard)).toCardList("\n").split("\n");
        }
        return pool.toCardList("\n").split("\n");
    }

    public void save(SaveFileData player, List<Deck> decks) {
        SaveFileData data = progress.save();
        if (favorite) data.store("favorite", true);
        for (int i = 0; i < decks.size(); i++) {
            Deck deck = decks.get(i);
            DeckSection section = placement(deck);
            if (!builds.containsKey(deck) && section == null) {
                continue;
            }
            ChampionBuild build = build(deck);
            SaveFileData slot = new SaveFileData();
            slot.store("name", build.name());
            if (section != null) {
                slot.store("section", section.name());
            }
            build.picks().forEach((key, pick) -> {
                slot.store(key.name(), pick.part().key());
                slot.store("mastered:" + key.name(), pick.mastered());
            });
            data.store("deck:" + i, slot);
        }
        if (!data.isEmpty()) {
            player.store("soulforge", data);
        }
    }

    public void load(SaveFileData player, List<Deck> decks) {
        SaveFileData data = player == null ? null : player.readSubData("soulforge");
        builds.clear();
        progress.load(data);
        favorite = data != null && data.readBool("favorite");
        if (data == null) {
            return;
        }
        for (int i = 0; i < decks.size(); i++) {
            SaveFileData slot = data.readSubData("deck:" + i);
            if (slot == null) {
                continue;
            }
            Deck deck = decks.get(i);
            // The snapshot owns the virtual card's placement, even when reusing a deck.
            removeChampion(deck);
            ChampionBuild build = ChampionBuild.starter();
            String name = slot.readString("name");
            if (ChampionBuild.validName(name)) {
                build = build.renamed(name);
            }
            for (Slot key : Slot.values()) {
                ChampionPart part = ChampionPart.saved(slot.readString(key.name()));
                if (part != null && part.slot() == key && progress.unlocked(part)) {
                    build = build.with(part, slot.readBool("mastered:" + key.name()) && progress.mastered(part));
                }
            }
            builds.put(deck, build);
            for (DeckSection section : SECTIONS) {
                if (section.name().equals(slot.readString("section"))) {
                    deck.getOrCreate(section).add(build.card());
                }
            }
        }
    }
}
