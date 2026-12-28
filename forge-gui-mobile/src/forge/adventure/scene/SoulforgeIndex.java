package forge.adventure.scene;

import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** A searchable view of the current discovery frontier. Hidden nodes never enter the results. */
final class SoulforgeIndex {
    static final int PAGE_SIZE = 7;
    enum Filter { SLOT, ALL, OWNED, NEW, READY }
    record Row(ChampionPart part, String effect, String status, int priority) {}

    private final List<Row> rows = new ArrayList<>();
    private final ChampionProgress progress;
    private final Slot slot;
    private final boolean debug;
    Filter filter;

    SoulforgeIndex(ChampionProgress progress, Slot slot, boolean debug, Filter filter) {
        this.progress = progress;
        this.slot = slot;
        this.debug = debug;
        this.filter = filter;
    }

    void search(String query) {
        rows.clear();
        String text = plain(query.trim());
        String[] words = text.split("\\s+");
        for (ChampionPart part : ChampionPart.all()) {
            if (!debug && !progress.visible(part)) continue;
            boolean ready = progress.ready(part);
            boolean owned = progress.unlocked(part);
            boolean mastered = progress.mastered(part);
            if (filter == Filter.SLOT && part.slot() != slot || filter == Filter.READY && !ready
                    || filter == Filter.OWNED && !owned || filter == Filter.NEW && !progress.isNew(part)) continue;
            String effect = SoulforgePreview.effect(part, mastered || (ready && owned));
            String status = ready ? owned ? "Mastery ready" : "Unlock ready"
                    : mastered ? "Mastered" : progress.isNew(part) ? "New" : owned ? "Unlocked"
                    : progress.available(part) ? progress.count(part) + " / " + progress.goal(part) : "Locked";
            if (!text.isEmpty()) {
                String searchable = part.name() + " " + part.slot() + " " + effect + " " + status + " "
                        + SoulforgePreview.effect(part, !mastered && !(ready && owned)) + " " + progress.objective(part).description;
                // Preserve shorthand such as -1R and 1GW when the display shows separate signs or sorted pips.
                searchable += " " + shorthand(part.base()) + " " + shorthand(part.mastered());
                if (searchable.contains("{T}")) searchable += " tap";
                if (!matches(part, plain(searchable), words)) continue;
            }
            int priority = part.name().equalsIgnoreCase(text) ? -2 : !text.isEmpty() &&
                    part.name().toLowerCase(Locale.ROOT).startsWith(text) ? -1 :
                    ready ? 0 : owned ? 1 : progress.available(part) ? 2 : 3;
            rows.add(new Row(part, effect, status, priority));
        }
        rows.sort(Comparator.comparingInt(Row::priority).thenComparing(row -> row.part.name()));
    }

    private static String shorthand(ChampionPart.Form form) {
        return (form.generic() == 0 ? "" : Integer.toString(form.generic())) + form.mana();
    }

    // Render costs as symbols while accepting ordinary searches such as 1U or {1}{U}.
    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replace("{", "").replace("}", "").replace('−', '-');
    }

    /** Treat colors as whole filters. For example "red" must not match every "mastered" part. */
    private static boolean matches(ChampionPart part, String text, String[] words) {
        for (String word : words) {
            char color = switch (word) {
                case "white" -> 'W';
                case "blue" -> 'U';
                case "black" -> 'B';
                case "red" -> 'R';
                case "green" -> 'G';
                case "colorless", "colourless" -> 'C';
                case "five-color", "wubrg" -> 'M';
                default -> 0;
            };
            if (color == 0) {
                if (!text.contains(word)) return false;
            } else if (part.color() != color && part.base().mana().indexOf(color) < 0) {
                return false;
            }
        }
        return true;
    }

    int size() {
        return rows.size();
    }

    int lastPage() {
        return Math.max(0, (size() - 1) / PAGE_SIZE);
    }

    List<Row> page(int index) {
        return rows.subList(index * PAGE_SIZE, Math.min(size(), (index + 1) * PAGE_SIZE));
    }
}
