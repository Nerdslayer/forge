package forge.adventure.champion;

import forge.adventure.util.SaveFileData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** The last Adventure match, including all games. Keep the earned rank even after a purchase. */
public record SoulforgeRecap(int games, int wins, List<Advance> advances) {
    public static final SoulforgeRecap EMPTY = new SoulforgeRecap(0, 0, List.of());

    public record Advance(SoulforgePart part, boolean mastery, int before, int after) {
        public int target() {
            return mastery ? part.masteryTarget() : part.target();
        }

        public boolean completed() {
            return after == target();
        }

        public String condition() {
            WinGoal goal = mastery ? part.masteryGoal() : part.unlockGoal();
            return goal == null ? "Unlocked all prerequisites" : goal.conditions();
        }

        private String key() {
            return (mastery ? "mastery:" : "unlock:") + part.key();
        }
    }

    public SoulforgeRecap {
        advances = advances.stream().sorted(Comparator.comparing(Advance::completed).reversed()
                .thenComparingInt(a -> a.target() - a.after())
                .thenComparing(a -> a.part().label())).collect(Collectors.toUnmodifiableList());
    }

    public String summary() {
        int n = advances.size();
        return n + (n == 1 ? " goal advanced" : " goals advanced");
    }

    void save(SaveFileData progress) {
        if (games == 0) return;
        SaveFileData data = new SaveFileData();
        data.store("games", games);
        data.store("wins", wins);
        for (Advance entry : advances) {
            data.store(entry.key(), entry.after);
            data.store("before:" + entry.key(), entry.before);
        }
        progress.store("recap", data);
    }

    static SoulforgeRecap load(SaveFileData progress) {
        SaveFileData data = progress == null ? null : progress.readSubData("recap");
        if (data == null) return EMPTY;
        List<Advance> entries = new ArrayList<>();
        for (SoulforgePart part : SoulforgePart.all()) {
            read(data, entries, part, false);
            read(data, entries, part, true);
        }
        return new SoulforgeRecap(data.readInt("games"), data.readInt("wins"), entries);
    }

    private static void read(SaveFileData data, List<Advance> entries, SoulforgePart part, boolean mastery) {
        String key = (mastery ? "mastery:" : "unlock:") + part.key();
        if (data.containsKey(key)) {
            entries.add(new Advance(part, mastery, data.readInt("before:" + key), data.readInt(key)));
        }
    }
}
