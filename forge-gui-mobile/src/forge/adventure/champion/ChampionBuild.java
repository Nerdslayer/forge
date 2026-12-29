package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Slot;

import java.util.EnumMap;
import java.util.Map;

/** Immutable so previews, copied decks and the equipped build can never mutate each other. */
public record ChampionBuild(String name, Map<Slot, Pick> picks) {
    public record Pick(ChampionPart part, boolean mastered) {
        public ChampionPart.Form form() {
            return part.form(mastered);
        }
    }

    public ChampionBuild {
        if (!validName(name) || !picks.containsKey(Slot.Body)) {
            throw new IllegalArgumentException("A Champion needs a name and a body");
        }
        picks.forEach((slot, pick) -> {
            if (pick.part().slot() != slot) {
                throw new IllegalArgumentException("Wrong slot for " + pick.part().name());
            }
        });
        picks = Map.copyOf(picks);
    }

    public static boolean validName(String name) {
        // Names become one line of a Forge card script and also appear in markup-enabled labels.
        return name != null && name.length() <= 28 && name.matches("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} ',.\\-’]*");
    }

    public static ChampionBuild starter() {
        return new ChampionBuild("Kael Dawnwing", Map.of(Slot.Body, new Pick(ChampionPart.named("Human"), false)));
    }

    public ChampionBuild renamed(String newName) {
        return new ChampionBuild(newName.trim(), picks);
    }

    public ChampionBuild with(ChampionPart part, boolean mastered) {
        Map<Slot, Pick> next = new EnumMap<>(Slot.class);
        next.putAll(picks);
        next.put(part.slot(), new Pick(part, mastered));
        return new ChampionBuild(name, next);
    }

    public ChampionBuild without(Slot slot) {
        Map<Slot, Pick> next = new EnumMap<>(Slot.class);
        next.putAll(picks);
        next.remove(slot);
        return new ChampionBuild(name, next);
    }

    public Pick get(Slot slot) {
        return picks.get(slot);
    }

    public int addOnCount() {
        return picks.size() - 1; // Every build has exactly one Body.
    }

    /** The second and fourth add-ons each add one generic mana to the printed cost. */
    public int slotCost() {
        return addOnCount() / 2;
    }

    public ChampionCard card() {
        return new ChampionCard(this);
    }
}
