package forge.adventure.scene;

import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.InvocationBuild;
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
    enum Filter { SLOT, ALL, OWNED, NEW, READY, NEAR }
    record Row(SoulforgePart part, String effect, String status, int priority) {}

    private final List<Row> rows = new ArrayList<>();
    private final ChampionProgress progress;
    private final Slot slot;
    private final boolean debug;
    final InvocationPart match;
    private final InvocationModifier.Slot web;
    private final InvocationBuild current;
    Filter filter;

    /** A null Champion slot searches the separate Invocation web. */
    SoulforgeIndex(ChampionProgress progress, Slot slot, boolean debug, Filter filter) {
        this(progress, slot, debug, filter, null, null);
    }

    /** Search a single modifier web for a Core, or find Cores for the selected modifier. */
    SoulforgeIndex(ChampionProgress progress, Slot slot, boolean debug, Filter filter,
                   InvocationPart match, InvocationModifier.Slot web) {
        this(progress, slot, debug, filter, match, web, null);
    }

    SoulforgeIndex(ChampionProgress progress, Slot slot, boolean debug, Filter filter,
                   InvocationPart match, InvocationModifier.Slot web, InvocationBuild current) {
        this.current = current;
        this.progress = progress;
        this.slot = slot;
        this.match = match;
        this.web = web;
        this.debug = debug;
        this.filter = filter;
    }

    String groupLabel() {
        if (slot != null) return slot.name();
        if (match == null) return "Two colors";
        var source = match instanceof InvocationModifier mod ? mod.slot : web;
        if (source == InvocationModifier.Slot.Flourish) return "In color";
        return web == null ? "Fits " + source : current == null ? "Fits Core" : "Fits spell";
    }

    /** Keep the selected rank when switching from in-color suggestions to other legal Cores. */
    InvocationModifier previewPart() {
        if (!(match instanceof InvocationModifier mod)) return null;
        return switch (filter) {
            case SLOT -> mod;
            case ALL, OWNED -> mod.slot == InvocationModifier.Slot.Flourish ? mod : null;
            case READY, NEW, NEAR -> null;
        };
    }

    String title() {
        return web == null ? "Cores" : web.title();
    }

    private Iterable<? extends SoulforgePart> catalog() {
        if (slot != null) return ChampionPart.all();
        if (filter == Filter.NEW || filter == Filter.READY || filter == Filter.NEAR) {
            List<InvocationPart> all = new ArrayList<>(List.of(InvocationCore.values()));
            all.addAll(List.of(InvocationModifier.values()));
            return all;
        }
        return web == null ? List.of(InvocationCore.values()) : InvocationModifier.parts(web);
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
            int remaining = progress.goal(part) - progress.count(part);
            if (filter == Filter.NEAR && (mastered || !progress.available(part) || progress.count(part) == 0
                    || remaining < 1 || remaining > 5)) continue;
            if (filter == Filter.SLOT && !sameGroup(part) || filter == Filter.READY && !ready
                    || filter == Filter.OWNED && !owned || filter == Filter.NEW && !progress.isNew(part)) continue;
            boolean rank = mastered || (ready && owned);
            String effect = effect(part, rank);
            if (current != null && part instanceof InvocationModifier mod && current.fits(mod)) {
                effect = current.with(mod, rank).magnitudeCalculation() + "  ·  " + effect;
            }
            String status = ready ? owned ? "Mastery ready" : "Unlock ready"
                    : mastered ? "Mastered" : progress.isNew(part) ? "New" : owned ? "Unlocked"
                    : progress.available(part) ? progress.count(part) + " / " + progress.goal(part) : "Locked";
            if (!text.isEmpty()) {
                String searchable = part.label() + " " + group(part) + " " + effect + " " + status + " "
                        + effect(part, !rank) + " " + progress.objectiveText(part) + " " + part.stage();
                if (progress.isTracked(part)) searchable += " tracked";
                // Preserve shorthand such as -1R and 1GW when the display shows separate signs or sorted pips.
                if (part instanceof ChampionPart champion) {
                    searchable += " " + shorthand(champion.base()) + " " + shorthand(champion.mastered());
                } else {
                    searchable += " " + (part.unlockGoal() == null ? "" : part.unlockGoal().description()) + " " + part.masteryGoal().description();
                    if (part instanceof InvocationModifier mod) {
                        // Common keyword searches also find the object or action in the reminder text.
                        searchable += switch (mod) {
                            case Evidence -> " create clue artifact token";
                            case EchoingLife -> " copy creature token";
                            case Propagation -> " counters";
                            case Sift -> " graveyard library";
                            case Spoils, Provisions -> " artifact";
                            default -> "";
                        };
                    } else if (part instanceof InvocationCore core) {
                        for (var mod : InvocationModifier.values()) {
                            if (mod.slot != InvocationModifier.Slot.Flourish && (debug || progress.visible(mod))
                                    && mod.supports(core)) searchable += " " + mod.label();
                        }
                    }
                }
                if (searchable.contains("{T}")) searchable += " tap";
                if (!matches(part, plain(searchable), words)) continue;
            }
            int priority = part.label().equalsIgnoreCase(text) ? -2 : !text.isEmpty() &&
                    part.label().toLowerCase(Locale.ROOT).startsWith(text) ? -1 :
                    ready ? 0 : owned ? 1 : progress.available(part) ? 2 : 3;
            if (filter == Filter.NEAR) {
                priority = remaining;
                status = (owned ? "Mastery" : "Unlock") + "  " + progress.count(part) + " / " + progress.goal(part);
                effect = remaining + (remaining == 1 ? " more win" : " more wins") + " where you "
                        + progress.objective(part).conditions();
            }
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
        if (match instanceof InvocationCore core) return part instanceof InvocationModifier mod
                && (current == null ? mod.highlightedFor(core) : current.highlights(mod));
        if (match instanceof InvocationModifier mod) return part instanceof InvocationCore core && mod.highlightedFor(core);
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
