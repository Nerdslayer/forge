package forge.adventure.champion;

import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Battle progress and purchases belong to the character. Equipping never spends shards. */
public final class ChampionProgress {
    public static final int TRACK_LIMIT = 5;
    private final Set<String> unlocked = new HashSet<>();
    private final Set<String> mastered = new HashSet<>();
    private final Set<String> unseen = new HashSet<>();
    private final Map<String, Integer> counts = new HashMap<>();
    private final List<SoulforgePart> tracked = new ArrayList<>(TRACK_LIMIT);
    private SoulforgeRecap lastBattle = SoulforgeRecap.EMPTY;

    public boolean master(AdventurePlayer player, InvocationPart part) {
        return purchase(player, part, true);
    }

    public boolean canEquip(InvocationBuild build) {
        if (!unlocked(build.core()) || (build.mastered() && !mastered(build.core()))) return false;
        for (var entry : build.modifiers().entrySet()) {
            if (!unlocked(entry.getKey()) || (entry.getValue() && !mastered(entry.getKey()))) return false;
        }
        return build.hasEffect();
    }

    public boolean unlocked(SoulforgePart part) {
        return part != null && (unlocked.contains(part.key()) || starter(part));
    }

    private static boolean starter(SoulforgePart part) {
        return part.parents().isEmpty() && part.target() == 0 && part.price() == 0;
    }

    public boolean mastered(SoulforgePart part) {
        return mastered.contains(part.key());
    }

    /** Battle notices are brief. Keep new free unlocks easy to find until the player inspects them. */
    public boolean isNew(SoulforgePart part) {
        return unseen.contains(part.key());
    }

    private static boolean spellKey(String key) {
        return key.startsWith("core:") || key.startsWith("modifier:");
    }

    public int newCount(boolean spells) {
        int total = 0;
        for (String key : unseen) if (spellKey(key) == spells) total++;
        return total;
    }

    public void markSeen(SoulforgePart part) {
        unseen.remove(part.key());
    }

    public void markAllSeen(boolean spells) {
        unseen.removeIf(key -> spellKey(key) == spells);
    }

    public boolean available(SoulforgePart part) {
        // A revised prerequisite may gate new discoveries, never an existing owner's mastery.
        if (unlocked(part)) return true;
        for (String parent : part.parents()) {
            if (!unlocked(part.parent(parent))) {
                return false;
            }
        }
        return true;
    }

    /** Discovery is one step ahead. A multi-parent node can be inspected from any owned parent. */
    public boolean visible(SoulforgePart part) {
        if (part.parents().isEmpty() || unlocked(part) || count(part) > 0 || isTracked(part)) {
            return true;
        }
        for (String parent : part.parents()) {
            if (unlocked(part.parent(parent))) {
                return true;
            }
        }
        return false;
    }

    public int count(SoulforgePart part) {
        return counts.getOrDefault(part.key(), 0);
    }

    public int goal(SoulforgePart part) {
        return unlocked(part) ? part.masteryTarget() : part.target();
    }

    public WinGoal objective(SoulforgePart part) {
        return unlocked(part) ? part.masteryGoal() : part.unlockGoal();
    }

    public String objectiveText(SoulforgePart part) {
        WinGoal rank = objective(part);
        return rank == null ? "Unlock all prerequisites" : rank.description();
    }

    public int price(SoulforgePart part) {
        return unlocked(part) ? part.masteryPrice() : part.price();
    }

    public boolean ready(SoulforgePart part) {
        return !mastered(part) && available(part) && count(part) >= goal(part);
    }

    public SoulforgePart tracked() {
        return tracked.isEmpty() ? null : tracked.get(0);
    }

    public List<SoulforgePart> trackedGoals() {
        return List.copyOf(tracked);
    }

    public boolean isTracked(SoulforgePart part) {
        return tracked.contains(part);
    }

    /** Both workshops share these slots. Never silently replace an existing goal. */
    public void track(SoulforgePart part) {
        if (part != null && tracked.size() < TRACK_LIMIT && visible(part) && !mastered(part) && !isTracked(part)) {
            tracked.add(part);
        }
    }

    public void untrack(SoulforgePart part) {
        tracked.remove(part);
    }

    public String trackedProgress() {
        return trackedProgress(tracked());
    }

    public String trackedProgress(SoulforgePart tracked) {
        if (tracked == null) return "";
        if (!available(tracked)) {
            int have = 0;
            for (String key : tracked.parents()) if (unlocked(tracked.parent(key))) have++;
            return have + " / " + tracked.parents().size() + " prerequisites";
        }
        if (ready(tracked)) return unlocked(tracked) ? "Mastery ready" : "Unlock ready";
        return count(tracked) + " / " + goal(tracked);
    }

    public boolean canEquip(ChampionBuild build) {
        for (ChampionBuild.Pick pick : build.picks().values()) {
            if (!unlocked(pick.part()) || (pick.mastered() && !mastered(pick.part()))) {
                return false;
            }
        }
        return true;
    }

    /** Settle a game as a batch. Newly opened branches cannot consume events from before the unlock. */
    public List<String> record(Map<Feat, Integer> results, boolean won) {
        return recordMatch(List.of(new ChampionBattle.Result(won, results)));
    }

    public SoulforgeRecap lastBattle() {
        return lastBattle;
    }

    public List<String> recordMatch(List<ChampionBattle.Result> games) {
        if (games.isEmpty()) return List.of();
        // Free unlocks reset their counters. A second win can start mastery in the very same match.
        var previous = new HashMap<>(counts);
        var owned = new HashSet<>(unlocked);
        Map<SoulforgePart, String> trackedBefore = new HashMap<>();
        for (var part : tracked) trackedBefore.put(part, trackedProgress(part));
        List<String> notices = new ArrayList<>();
        int wins = 0;
        for (var game : games) {
            if (!game.won()) continue;
            wins++;
            recordWin(game.feats(), notices);
        }
        // Keep unlocks and ready notices first. Report a tracked goal's final value only once per match.
        for (var part : tracked) {
            if (!ready(part) && !trackedBefore.get(part).equals(trackedProgress(part))) {
                notices.add(part.label() + "  " + trackedProgress(part));
            }
        }
        List<SoulforgeRecap.Advance> advances = new ArrayList<>();
        for (var part : SoulforgePart.all()) {
            int before = previous.getOrDefault(part.key(), 0);
            if (unlocked.contains(part.key()) && !owned.contains(part.key())) {
                advances.add(new SoulforgeRecap.Advance(part, false, before, part.target()));
                before = 0;
            }
            if (count(part) > before) {
                advances.add(new SoulforgeRecap.Advance(part, unlocked(part), before, count(part)));
            }
        }
        lastBattle = new SoulforgeRecap(games.size(), wins, advances);
        return notices;
    }

    private void recordWin(Map<Feat, Integer> results, List<String> notices) {
        for (SoulforgePart part : SoulforgePart.all()) {
            WinGoal rank = objective(part);
            if (rank == null || mastered(part) || !rank.met(results) || !available(part) || ready(part)) continue;
            counts.put(part.key(), count(part) + 1);
            if (ready(part) && (unlocked(part) || part.price() > 0)) {
                notices.add(part.label() + (unlocked(part) ? " mastery ready" : " ready"));
            }
        }
        unlockFree(notices);
    }

    private void unlockFree(List<String> notices) {
        boolean changed;
        do {
            changed = false;
            for (SoulforgePart part : SoulforgePart.all()) {
                if (!unlocked(part) && part.price() == 0 && ready(part)) {
                    unlock(part);
                    unseen.add(part.key());
                    notices.add(part.label() + " unlocked");
                    changed = true;
                }
            }
        } while (changed);
    }

    private void unlock(SoulforgePart part) {
        unlocked.add(part.key());
        counts.remove(part.key());
        untrack(part);
    }

    public boolean purchase(AdventurePlayer player, SoulforgePart part, boolean mastery) {
        if (mastery != unlocked(part) || !ready(part) || player.getShards() < price(part)) {
            return false;
        }
        int cost = price(part);
        if (mastery) {
            mastered.add(part.key());
            counts.remove(part.key());
            markSeen(part);
            untrack(part);
        } else {
            unlock(part);
            unlockFree(new ArrayList<>());
        }
        player.takeShards(cost);
        return true;
    }

    // Legacy counts measured events, including losses. Start win counters fresh while retaining ownership.
    private static String progressKey(SoulforgePart part) {
        return "wins:" + part.key();
    }

    private static String masteryKey(SoulforgePart part) {
        if (part instanceof ChampionPart) return "mastered:" + part.key();
        return (part instanceof InvocationCore ? "coreMastery:" : "modifierMastery:") + part.name();
    }

    SaveFileData save() {
        SaveFileData data = new SaveFileData();
        for (int i = 0; i < tracked.size(); i++) {
            data.store(trackingKey(i), tracked.get(i).key());
        }
        lastBattle.save(data);
        for (SoulforgePart part : SoulforgePart.all()) {
            String key = part.key();
            if (count(part) > 0) data.store(progressKey(part), count(part));
            if (unlocked.contains(key)) data.store("unlocked:" + key, true);
            if (isNew(part)) data.store("new:" + key, true);
            if (mastered(part)) data.store(masteryKey(part), true);
        }
        return data;
    }

    // Keep the original single pin readable in both directions.
    private static String trackingKey(int index) {
        return index == 0 ? "tracked" : "tracked:" + index;
    }

    void load(SaveFileData data) {
        counts.clear();
        unlocked.clear();
        mastered.clear();
        unseen.clear();
        tracked.clear();
        lastBattle = SoulforgeRecap.load(data);
        if (data == null) return;
        for (SoulforgePart part : SoulforgePart.all()) {
            String id = part.key();
            if (data.readBool("unlocked:" + id)) {
                unlocked.add(id);
                if (data.readBool("new:" + id)) unseen.add(id);
            }
            if (unlocked(part) && data.readBool(masteryKey(part))) mastered.add(id);
            int amount = data.readInt(progressKey(part));
            WinGoal rank = objective(part);
            if (amount > 0 && rank != null && !mastered(part)) {
                counts.put(id, Math.min(rank.wins(), amount));
            }
        }
        for (int i = 0; i < TRACK_LIMIT; i++) {
            String key = data.readString(trackingKey(i));
            if (key == null) continue;
            for (var part : SoulforgePart.all()) {
                if (part.key().equals(key) && !mastered(part) && !isTracked(part)) tracked.add(part);
            }
        }
        unlockFree(new ArrayList<>());
    }
}
