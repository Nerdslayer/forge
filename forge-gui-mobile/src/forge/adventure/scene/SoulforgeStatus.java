package forge.adventure.scene;

import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.SoulforgePart;

import java.util.HashMap;
import java.util.Map;

/** One snapshot per rebuild. A new part may already be ready for mastery. */
final class SoulforgeStatus {
    static final class Counts {
        int unread, ready, pending, total, unlocked, mastered;
        private void add(boolean owned, boolean rank, boolean isNew, boolean isReady) {
            total++;
            if (owned) unlocked++;
            if (rank) mastered++;
            if (isNew) unread++;
            if (isReady) ready++;
            if (isNew || isReady) pending++;
        }

        int percent(int count) {
            if (total == 0) return 0;
            return count == total ? 100 : Math.min(99, Math.round(100f * count / total));
        }
    }

    final Counts champion = new Counts(), invocation = new Counts();
    private final Map<String, Counts> slots = new HashMap<>();
    private final Map<String, Map<Character, Counts>> colors = new HashMap<>();

    SoulforgeStatus(ChampionProgress progress) {
        for (var part : SoulforgePart.all()) {
            boolean fresh = progress.isNew(part), ready = progress.ready(part);
            boolean owned = progress.unlocked(part), mastered = progress.mastered(part);
            String slot = part instanceof ChampionPart p ? p.slot().name()
                    : part instanceof InvocationModifier mod ? mod.slot.name() : "Core";
            slots.computeIfAbsent(slot, key -> new Counts()).add(owned, mastered, fresh, ready);
            boolean creature = part instanceof ChampionPart;
            (creature ? champion : invocation).add(owned, mastered, fresh, ready);
            // Count each node exactly once, in its web sector (even on a border).
            addColor(slot, part.color()).add(owned, mastered, fresh, ready);
            addColor(creature ? "Champion" : "Invocation", part.color()).add(owned, mastered, fresh, ready);
        }
    }

    private Counts addColor(String group, char color) {
        return colors.computeIfAbsent(group, key -> new HashMap<>()).computeIfAbsent(color, key -> new Counts());
    }

    Counts color(String group, char color) {
        return colors.get(group).get(color);
    }

    Counts slot(String id) {
        return slots.get(id);
    }
}
