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
        int unread, ready, pending;
        private void add(boolean isNew, boolean isReady) {
            if (isNew) unread++;
            if (isReady) ready++;
            if (isNew || isReady) pending++;
        }
    }

    final Counts champion = new Counts(), invocation = new Counts();
    private final Map<String, Counts> slots = new HashMap<>();

    SoulforgeStatus(ChampionProgress progress) {
        for (var part : SoulforgePart.all()) {
            boolean fresh = progress.isNew(part), ready = progress.ready(part);
            String slot = part instanceof ChampionPart p ? p.slot().name()
                    : part instanceof InvocationModifier mod ? mod.slot.name() : "Core";
            slots.computeIfAbsent(slot, key -> new Counts()).add(fresh, ready);
            (part instanceof ChampionPart ? champion : invocation).add(fresh, ready);
        }
    }

    Counts slot(String id) {
        return slots.get(id);
    }
}
