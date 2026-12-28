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
    private final Set<String> unlocked = new HashSet<>();
    private final Set<String> mastered = new HashSet<>();
    private final Set<String> unseen = new HashSet<>();
    private final Map<String, Integer> counts = new HashMap<>();
    private ChampionPart tracked;

    public boolean unlocked(ChampionPart part) {
        return part != null && (unlocked.contains(part.key()) || starter(part));
    }

    private static boolean starter(ChampionPart part) {
        return part.parents().isEmpty() && part.target() == 0 && part.price() == 0;
    }

    public boolean mastered(ChampionPart part) {
        return mastered.contains(part.key());
    }

    /** Battle notices are brief. Keep new free unlocks easy to find until the player inspects them. */
    public boolean isNew(ChampionPart part) {
        return unseen.contains(part.key());
    }

    public int newCount() {
        return unseen.size();
    }

    public void markSeen(ChampionPart part) {
        unseen.remove(part.key());
    }

    public void markAllSeen() {
        unseen.clear();
    }

    public boolean available(ChampionPart part) {
        // A revised prerequisite may gate new discoveries, never an existing owner's mastery.
        if (unlocked(part)) return true;
        for (String parent : part.parents()) {
            if (!unlocked(ChampionPart.named(parent))) {
                return false;
            }
        }
        return true;
    }

    /** Discovery is one step ahead. A multi-parent node can be inspected from any owned parent. */
    public boolean visible(ChampionPart part) {
        if (part.parents().isEmpty() || unlocked(part) || count(part) > 0 || part == tracked) {
            return true;
        }
        for (String parent : part.parents()) {
            if (unlocked(ChampionPart.named(parent))) {
                return true;
            }
        }
        return false;
    }

    public int count(ChampionPart part) {
        return counts.getOrDefault(part.key(), 0);
    }

    public int goal(ChampionPart part) {
        return unlocked(part) ? part.masteryTarget() : part.target();
    }

    public Feat objective(ChampionPart part) {
        return unlocked(part) ? part.masteryFeat() : part.feat();
    }

    public int price(ChampionPart part) {
        return unlocked(part) ? part.masteryPrice() : part.price();
    }

    public boolean ready(ChampionPart part) {
        return !mastered(part) && available(part) && count(part) >= goal(part);
    }

    public ChampionPart tracked() {
        return tracked;
    }

    /** A player can follow one discovered goal while switching decks to earn it. */
    public void track(ChampionPart part) {
        if (part == null || (visible(part) && !mastered(part))) {
            tracked = part;
        }
    }

    public String trackedProgress() {
        if (tracked == null) return "";
        if (!available(tracked)) {
            int have = 0;
            for (String key : tracked.parents()) if (unlocked(ChampionPart.named(key))) have++;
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
    public List<String> record(Map<Feat, Integer> results) {
        List<String> notices = new ArrayList<>();
        String before = trackedProgress();
        for (ChampionPart part : ChampionPart.all()) {
            int earned = results.getOrDefault(objective(part), 0);
            if (earned <= 0 || !available(part) || mastered(part) || ready(part)) {
                continue;
            }
            counts.put(part.key(), count(part) + Math.min(goal(part) - count(part), earned));
            if (ready(part) && (unlocked(part) || part.price() > 0)) {
                notices.add(part.name() + (unlocked(part) ? " mastery ready" : " ready"));
            }
        }
        unlockFree(notices);
        if (tracked != null && !ready(tracked) && !before.equals(trackedProgress())) {
            notices.add(0, tracked.name() + "  " + trackedProgress());
        }
        return notices;
    }

    private void unlockFree(List<String> notices) {
        boolean changed;
        do {
            changed = false;
            for (ChampionPart part : ChampionPart.all()) {
                if (!unlocked(part) && part.price() == 0 && ready(part)) {
                    unlock(part);
                    unseen.add(part.key());
                    notices.add(part.name() + " unlocked");
                    changed = true;
                }
            }
        } while (changed);
    }

    private void unlock(ChampionPart part) {
        unlocked.add(part.key());
        counts.remove(part.key());
        if (tracked == part) tracked = null;
    }

    public boolean purchase(AdventurePlayer player, ChampionPart part, boolean mastery) {
        if (mastery != unlocked(part) || !ready(part) || player.getShards() < price(part)) {
            return false;
        }
        int cost = price(part);
        if (mastery) {
            mastered.add(part.key());
            markSeen(part);
            if (tracked == part) tracked = null;
        } else {
            unlock(part);
            unlockFree(new ArrayList<>());
        }
        player.takeShards(cost);
        return true;
    }

    SaveFileData save() {
        SaveFileData data = new SaveFileData();
        if (tracked != null) data.store("tracked", tracked.key());
        counts.forEach((key, amount) -> data.store("count:" + key, amount));
        for (String key : unlocked) {
            data.store("unlocked:" + key, true);
        }
        for (String key : unseen) {
            data.store("new:" + key, true);
        }
        for (String key : mastered) {
            data.store("mastered:" + key, true);
        }
        return data;
    }

    void load(SaveFileData data) {
        counts.clear();
        unlocked.clear();
        mastered.clear();
        unseen.clear();
        tracked = null;
        if (data == null) {
            return;
        }
        for (ChampionPart part : ChampionPart.all()) {
            String id = part.key();
            if (data.readBool("unlocked:" + id)) {
                unlocked.add(id);
                if (data.readBool("new:" + id)) unseen.add(id);
            }
            if (unlocked(part) && data.readBool("mastered:" + id)) {
                mastered.add(id);
            }
            int amount = data.readInt("count:" + id);
            if (amount > 0) {
                counts.put(id, Math.min(goal(part), amount));
            }
        }
        unlockFree(new ArrayList<>());
        ChampionPart saved = ChampionPart.saved(data.readString("tracked"));
        if (saved != null && !mastered(saved)) tracked = saved;
    }
}
