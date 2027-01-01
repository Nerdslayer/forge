package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.util.SaveFileData;
import forge.card.CardDb;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckFormat;
import forge.deck.DeckSection;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** One Champion and one Invocation per deck, independent of the character's printed cards. */
public final class Soulforge {
    private static final List<DeckSection> SECTIONS = List.of(DeckSection.Commander, DeckSection.Main, DeckSection.Sideboard);
    private final ChampionProgress progress = new ChampionProgress();
    private final Map<Deck, ChampionBuild> builds = new IdentityHashMap<>();
    private final Map<Deck, InvocationBuild> invocations = new IdentityHashMap<>();
    private boolean favorite;
    private boolean invocationFavorite;

    public ChampionProgress progress() {
        return progress;
    }

    public ChampionBuild build(Deck deck) {
        ChampionBuild current = builds.get(deck);
        return current == null ? ChampionBuild.starter() : current;
    }

    public InvocationBuild invocation(Deck deck) {
        InvocationBuild spell = invocations.get(deck);
        if (spell != null) return spell;
        InvocationBuild starter = InvocationBuild.starter();
        // A pre-Invocation save may already have a Champion with the default spell name.
        return build(deck).name().equalsIgnoreCase(starter.name()) ? starter.renamed("First Invocation") : starter;
    }

    public void forget(Deck deck) {
        invocations.remove(deck);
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

    public boolean isInvocationFavorite() {
        return invocationFavorite;
    }

    public boolean setInvocationFavorite(boolean value) {
        boolean changed = invocationFavorite != value;
        invocationFavorite = value;
        return changed;
    }

    public Map<String, SoulforgeCard> localCards(Deck deck) {
        Map<String, SoulforgeCard> cards = new HashMap<>();
        for (DeckSection section : SECTIONS) {
            CardPool pool = deck.get(section);
            if (pool == null) continue;
            for (Map.Entry<PaperCard, Integer> entry : pool) {
                if (entry.getKey() instanceof SoulforgeCard card) cards.put(card.getName(), card);
            }
        }
        return cards;
    }

    public void copy(Deck source, Deck target) {
        if (builds.containsKey(source)) builds.put(target, builds.get(source));
        if (invocations.containsKey(source)) invocations.put(target, invocations.get(source));
    }

    public static DeckSection placement(Deck deck) {
        return placement(deck, ChampionCard.class);
    }

    public static DeckSection placement(Deck deck, Class<? extends SoulforgeCard> type) {
        for (DeckSection section : SECTIONS) {
            if (contains(deck.get(section), type)) return section;
        }
        return null;
    }

    private static boolean contains(CardPool pool, Class<? extends SoulforgeCard> type) {
        if (pool != null) {
            for (Map.Entry<PaperCard, Integer> entry : pool) {
                if (type.isInstance(entry.getKey())) return true;
            }
        }
        return false;
    }

    public boolean equip(Deck deck, ChampionBuild build) {
        if (!progress.canEquip(build) || invocation(deck).name().equalsIgnoreCase(build.name())) return false;
        replace(deck, build(deck).name(), build.card());
        builds.put(deck, build);
        return true;
    }

    public boolean equipInvocation(Deck deck, InvocationBuild build) {
        if (!progress.canEquip(build)) return false;
        if (build(deck).name().equalsIgnoreCase(build.name())) return false;
        replace(deck, invocation(deck).name(), build.card());
        invocations.put(deck, build);
        return true;
    }

    /** The workshop asks before a legal commander loses eligibility. Leave unrestricted decks alone. */
    public static boolean displacesCommander(Deck deck, ChampionCard replacement) {
        if (placement(deck) != DeckSection.Commander) return false;
        boolean enforce = FModel.getPreferences().getPrefBoolean(FPref.ENFORCE_DECK_LEGALITY);
        return !DeckFormat.Commander.isAllowedCommander(replacement.getRules(), enforce)
                && deck.getCommanders().stream().anyMatch(card -> card instanceof ChampionCard
                        && DeckFormat.Commander.isLegalCommander(card.getRules()));
    }

    /** Editing a build never inserts a card into a deck that didn't already include it. */
    private static void replace(Deck deck, String previous, SoulforgeCard replacement) {
        if (!previous.equals(replacement.getName()) && deck.isKeyCard(previous)) {
            deck.removeKeyCard(previous);
            deck.addKeyCard(replacement.getName());
        }
        DeckSection current = placement(deck, replacement.getClass());
        if (current != null) {
            if (replacement instanceof ChampionCard champion && displacesCommander(deck, champion)) {
                current = DeckSection.Main;
            }
            remove(deck, replacement.getClass());
            deck.get(current).add(replacement);
        }
    }

    private static void remove(Deck deck, Class<? extends SoulforgeCard> type) {
        for (DeckSection section : SECTIONS) {
            CardPool pool = deck.get(section);
            if (pool != null) pool.removeAll(pool.getFilteredPool(type::isInstance));
        }
    }

    /** Mirror encounters can play virtual cards but must never offer them as loot. */
    public static Deck rewardDeck(Deck opponent) {
        if (placement(opponent, SoulforgeCard.class) == null) return opponent;
        Deck rewardDeck = new Deck(opponent);
        remove(rewardDeck, SoulforgeCard.class);
        return rewardDeck;
    }

    // The ordinary deck format resolves card names through CardDb. Only save real printings there.
    public static String[] printedCards(CardPool pool) {
        if (contains(pool, SoulforgeCard.class)) {
            return pool.getFilteredPool(card -> !(card instanceof SoulforgeCard)).toCardList("\n").split("\n");
        }
        return pool.toCardList("\n").split("\n");
    }

    /** Old saves wrote a virtual commander as a printing with no edition. Match only this deck's exact build. */
    public CardPool readCommanders(Deck deck, String[] entries) {
        if (!builds.containsKey(deck)) return CardPool.fromCardList(List.of(entries));
        var champion = build(deck).card();
        String legacy = "1 " + CardDb.CardRequest.compose(champion);
        List<String> printed = new ArrayList<>(List.of(entries));
        boolean recover = printed.removeIf(legacy::equals) && placement(deck) == null;
        var commanders = CardPool.fromCardList(printed);
        if (recover) commanders.add(champion);
        return commanders;
    }

    public void save(SaveFileData player, List<Deck> decks) {
        SaveFileData data = progress.save();
        if (favorite) data.store("favorite", true);
        if (invocationFavorite) data.store("invocationFavorite", true);
        for (int i = 0; i < decks.size(); i++) {
            Deck deck = decks.get(i);
            DeckSection spellSection = placement(deck, InvocationCard.class);
            if (invocations.containsKey(deck) || spellSection != null) {
                InvocationBuild spell = invocation(deck);
                SaveFileData entry = new SaveFileData();
                entry.store("core", spell.core().name());
                if (spell.customName() != null) entry.store("name", spell.customName());
                entry.store("instant", spell.instant());
                entry.store("mastered", spell.mastered());
                spell.modifiers().forEach((part, mastery) -> {
                    entry.store(part.slot.name(), part.name());
                    entry.store("mastered:" + part.slot, mastery);
                });
                if (spellSection != null) entry.store("section", spellSection.name());
                data.store("invocation:" + i, entry);
            }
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
        invocations.clear();
        invocationFavorite = data != null && data.readBool("invocationFavorite");
        progress.load(data);
        favorite = data != null && data.readBool("favorite");
        for (int i = 0; i < decks.size(); i++) {
            Deck deck = decks.get(i);
            // A snapshot owns both placements, even if one is absent or a deck is reused.
            if (deck == null) continue;
            remove(deck, SoulforgeCard.class);
            if (data == null) continue;
            SaveFileData slot = data.readSubData("deck:" + i);
            if (slot != null) loadChampion(deck, slot);
            SaveFileData spell = data.readSubData("invocation:" + i);
            if (spell != null) loadInvocation(deck, spell);
        }
    }

    private void loadChampion(Deck deck, SaveFileData slot) {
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
        restore(deck, slot, build.card());
    }

    private void loadInvocation(Deck deck, SaveFileData slot) {
        InvocationCore core = InvocationCore.saved(slot.readString("core"));
        if (core == null || !progress.unlocked(core)) return;
        String name = slot.readString("name");
        InvocationBuild build = new InvocationBuild(core, slot.readBool("instant"),
                slot.readBool("mastered") && progress.mastered(core), ChampionBuild.validName(name) ? name : null);
        // Restore mana providers before a Catalyst that could rely on their colored symbols.
        for (var type : List.of(InvocationModifier.Slot.Shape, InvocationModifier.Slot.Flourish, InvocationModifier.Slot.Catalyst)) {
            String key = slot.readString(type.name());
            for (var part : InvocationModifier.parts(type)) {
                if (part.name().equals(key) && progress.unlocked(part) && build.fits(part)) {
                    build = build.with(part, slot.readBool("mastered:" + type) && progress.mastered(part));
                    break;
                }
            }
        }
        // An unavailable mastery or Flourish can turn a legal old spell into an empty preview.
        for (var type : List.of(InvocationModifier.Slot.Catalyst, InvocationModifier.Slot.Shape)) {
            if (build.hasEffect()) break;
            var part = build.part(type);
            if (part != null && part.adjustment(build.usesMastery(part)) < 0) build = build.without(part);
        }
        if (build.name().equalsIgnoreCase(build(deck).name())) build = build.renamed(invocation(deck).name());
        invocations.put(deck, build);
        restore(deck, slot, build.card());
    }

    private static void restore(Deck deck, SaveFileData slot, SoulforgeCard card) {
        for (DeckSection section : SECTIONS) {
            if (section.name().equals(slot.readString("section"))) deck.getOrCreate(section).add(card);
        }
    }
}
