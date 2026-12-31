package forge.adventure.champion;

import java.util.ArrayList;
import java.util.List;

/** The two workshops share a discovery web and progress ledger, but never share save keys. */
public sealed interface SoulforgePart permits ChampionPart, InvocationPart {
    String name();
    String key();
    char color();
    String icon();

    /** Expected Adventure progression tier. */
    String stage();
    WinGoal unlockGoal();
    WinGoal masteryGoal();

    default int target() { return unlockGoal() == null ? 0 : unlockGoal().wins(); }
    default int price() { return unlockGoal() == null ? 0 : unlockGoal().shards(); }
    default int masteryTarget() { return masteryGoal().wins(); }
    default int masteryPrice() { return masteryGoal().shards(); }

    default Feat feat() { return (unlockGoal() == null ? masteryGoal() : unlockGoal()).first().feat(); }
    default Feat masteryFeat() { return masteryGoal().first().feat(); }

    default String label() { return name(); }
    default List<String> parents() { return List.of(); }
    default ChampionPart.Position position() { return null; }
    default boolean central() { return color() == 'C' || color() == 'M'; }

    default SoulforgePart parent(String name) {
        return this instanceof ChampionPart ? ChampionPart.named(name) : InvocationCore.valueOf(name);
    }

    static List<SoulforgePart> all() {
        return Catalog.ALL;
    }

    final class Catalog {
        private static final List<SoulforgePart> ALL = load();

        private static List<SoulforgePart> load() {
            List<SoulforgePart> parts = new ArrayList<>(ChampionPart.all());
            parts.addAll(List.of(InvocationCore.values()));
            parts.addAll(List.of(InvocationModifier.values()));
            return List.copyOf(parts);
        }

        private Catalog() {}
    }
}
