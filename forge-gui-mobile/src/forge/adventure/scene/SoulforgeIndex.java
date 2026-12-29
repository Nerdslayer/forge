package forge.adventure.scene;

import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.InvocationPart;
import forge.adventure.champion.SoulforgePart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** A searchable view of the current discovery frontier. Hidden nodes never enter the results. */
final class SoulforgeIndex {
    static final int PAGE_SIZE = 7;
    enum Filter { SLOT, ALL, OWNED, NEW, READY }
    record Row(SoulforgePart part, String effect, String status, int priority) {}

    private final List<Row> rows = new ArrayList<>();
    private final ChampionProgress progress;
    private final Slot slot;
    private final boolean debug;
    final InvocationPart match;
    final boolean shapes;
    Filter filter;

    /** A null Champion slot searches the separate Invocation web. */
    SoulforgeIndex(ChampionProgress progress, Slot slot, boolean debug, Filter filter) {
        this(progress, slot, debug, filter, null);
    }

    /** Match a current Core against Shapes or a chosen Shape against Cores, even during previews. */
    SoulforgeIndex(ChampionProgress progress, Slot slot, boolean debug, Filter filter, InvocationPart match) {
        this.progress = progress;
        this.slot = slot;
        this.match = match;
        shapes = match instanceof InvocationCore;
        this.debug = debug;
        this.filter = filter;
    }

    private Iterable<? extends SoulforgePart> catalog() {
        if (slot != null) return ChampionPart.all();
        if (filter == Filter.NEW || filter == Filter.READY) {
            List<InvocationPart> all = new ArrayList<>(List.of(InvocationCore.values()));
            all.addAll(List.of(InvocationModifier.values()));
            return all;
        }
        return shapes ? InvocationModifier.SHAPES : List.of(InvocationCore.values());
    }

    void search(String query) {
        rows.clear();
        String text = plain(query.trim());
        String[] words = text.split("\\s+");
        for (SoulforgePart part : catalog()) {
            if (!debug && !progress.visible(part)) continue;
            boolean ready = progress.ready(part);
            boolean owned = progress.unlocked(part);
            boolean mastered = progress.mastered(part);
            if (filter == Filter.SLOT && !sameGroup(part) || filter == Filter.READY && !ready
                    || filter == Filter.OWNED && !owned || filter == Filter.NEW && !progress.isNew(part)) continue;
            String effect = effect(part, mastered || (ready && owned));
            String status = ready ? owned ? "Mastery ready" : "Unlock ready"
                    : mastered ? "Mastered" : progress.isNew(part) ? "New" : owned ? "Unlocked"
                    : progress.available(part) ? progress.count(part) + " / " + progress.goal(part) : "Locked";
            if (!text.isEmpty()) {
                String searchable = part.label() + " " + group(part) + " " + effect + " " + status + " "
                        + effect(part, !mastered && !(ready && owned)) + " " + progress.objective(part).description;
                // Preserve shorthand such as -1R and 1GW when the display shows separate signs or sorted pips.
                if (part instanceof ChampionPart champion) {
                    searchable += " " + shorthand(champion.base()) + " " + shorthand(champion.mastered());
                } else {
                    searchable += " " + part.feat().description + " " + part.masteryFeat().description;
                    if (progress.tracked() == part) searchable += " tracked";
                    if (part instanceof InvocationCore core) {
                        for (var shape : InvocationModifier.SHAPES) {
                            if ((debug || progress.visible(shape)) && shape.supports(core)) searchable += " " + shape.label();
                        }
                    }
                }
                if (searchable.contains("{T}")) searchable += " tap";
                if (!matches(part, plain(searchable), words)) continue;
            }
            int priority = part.label().equalsIgnoreCase(text) ? -2 : !text.isEmpty() &&
                    part.label().toLowerCase(Locale.ROOT).startsWith(text) ? -1 :
                    ready ? 0 : owned ? 1 : progress.available(part) ? 2 : 3;
            rows.add(new Row(part, effect, status, priority));
        }
        rows.sort(Comparator.comparingInt(Row::priority).thenComparing(row -> row.part.label()));
    }

    static String effect(SoulforgePart part, boolean mastered) {
        if (part instanceof InvocationModifier mod) return mod.description(mastered);
        return part instanceof InvocationCore spell ? spell.summary(mastered)
                : SoulforgePreview.effect((ChampionPart) part, mastered);
    }

    static String group(SoulforgePart part) {
        if (part instanceof InvocationModifier mod) return mod.slot.name();
        return part instanceof ChampionPart champion ? champion.slot().name()
                : ((InvocationCore) part).otherColor() != 0 ? "Two colors" : "Core";
    }

    private boolean sameGroup(SoulforgePart part) {
        if (part instanceof ChampionPart champion) return champion.slot() == slot;
        if (match instanceof InvocationCore core) return part instanceof InvocationModifier mod && mod.supports(core);
        if (match instanceof InvocationModifier mod) return part instanceof InvocationCore core && mod.supports(core);
        return part instanceof InvocationCore core && core.otherColor() != 0;
    }

    private static String shorthand(ChampionPart.Form form) {
        return (form.generic() == 0 ? "" : Integer.toString(form.generic())) + form.mana();
    }

    // Render costs as symbols while accepting ordinary searches such as 1U or {1}{U}.
    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replace("{", "").replace("}", "").replace('−', '-');
    }

    /** Treat colors as whole filters. For example "red" must not match every "mastered" part. */
    private static boolean matches(SoulforgePart part, String text, String[] words) {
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
            } else if (part.color() != color && (part instanceof ChampionPart champion
                    ? champion.base().mana().indexOf(color) < 0 : !(part instanceof InvocationCore core) || core.otherColor() != color)) {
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
