package forge.adventure.scene;

import com.badlogic.gdx.utils.Align;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.InvocationPart;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.scene.SoulforgeSkin.*;

/** The card previews the proposed build. The detail panel describes one part in isolation. */
final class InvocationPanel {
    final InvocationBuild equipped, view;
    final SoulforgePreview preview;
    final InvocationPart selected;
    final boolean compatible, showModifier, chooseModifier, hasMatches, mastery;
    final InvocationModifier.Slot web;
    final int fitCount;
    final int owned;
    private final ChampionProgress progress;
    final String effect, coreStats, spellMagnitude;
    private final String incompatibility, requirement;

    /** Preview exactly one slot against the deck, even when jumping between search results. */
    static InvocationBuild preview(InvocationBuild equipped, InvocationPart part, boolean rank) {
        if (part instanceof InvocationCore core) return equipped.withCore(core, rank);
        var modifier = (InvocationModifier) part;
        return equipped.fits(modifier) ? equipped.with(modifier, rank) : equipped;
    }

    static List<String> displaced(InvocationBuild equipped, InvocationBuild change, InvocationModifier.Slot edited) {
        List<String> removed = new ArrayList<>();
        for (var slot : InvocationModifier.Slot.values()) {
            var old = equipped.part(slot);
            if (slot != edited && old != null && !change.has(old)) removed.add(old.label());
        }
        return removed;
    }

    InvocationPanel(InvocationBuild equipped, InvocationBuild view, ChampionProgress progress, InvocationModifier modifier,
                    InvocationModifier.Slot web, boolean debug, boolean alternateRank) {
        this.web = web;
        showModifier = web != null && modifier != null && modifier.slot == web;
        selected = modifier == null ? view.core() : modifier;
        compatible = modifier == null || view.fits(modifier);
        mastery = compatible ? view.usesMastery(selected) : alternateRank;
        chooseModifier = web != null && modifier == null && progress.unlocked(view.core());
        this.equipped = equipped;
        this.view = view;
        this.progress = progress;
        preview = new SoulforgePreview(view.card(), !view.equals(equipped));
        spellMagnitude = view.magnitudeCalculation();
        coreStats = modifier == null ? view.core().costAndMagnitude(mastery) : "";
        effect = modifier == null ? view.core().description(mastery) : modifier.description(mastery);
        List<String> matches = new ArrayList<>();
        int unlocked = 0, fits = 0;
        for (InvocationCore core : InvocationCore.values()) {
            if (web == null && progress.unlocked(core)) unlocked++;
            if (showModifier && (debug || progress.visible(core)) && modifier.supports(core)) matches.add(core.label());
        }
        for (InvocationModifier part : InvocationModifier.values()) {
            if (part.slot == web) {
                if (progress.unlocked(part)) unlocked++;
                if ((debug || progress.visible(part)) && view.highlights(part)) fits++;
            }
        }
        owned = unlocked;
        fitCount = fits;
        hasMatches = !matches.isEmpty();
        if (compatible) incompatibility = "";
        else if (modifier == InvocationModifier.Afterglow && view.has(InvocationModifier.BattleLine)) {
            incompatibility = "Remove the combat restriction first. There are no attacking or blocking creatures during upkeep.";
        } else if (modifier == InvocationModifier.Refrain
                && (view.core() == InvocationCore.Kindle || view.core() == InvocationCore.Brood)) {
            incompatibility = "This Core can pay for its own buyback. Use flashback or rebound for a second cast.";
        } else if (modifier == InvocationModifier.Stormcall && view.core() == InvocationCore.BorrowedTime) {
            incompatibility = "Storm would multiply extra turns. Choose a different Core.";
        } else if (modifier.removesColor()) {
            incompatibility = "Use a Core, Shape or Flourish that adds {" + modifier.color() + "} to this spell.";
        } else if (matches.isEmpty()) {
            incompatibility = "No discovered Core can use this part yet. You can still work toward its goal.";
        } else incompatibility = "Doesn't fit " + view.core().label() + ". Try " + String.join(", ", matches.subList(0, Math.min(4, matches.size()))) + ".";
        List<String> missing = new ArrayList<>();
        for (String key : selected.parents()) {
            var parent = selected.parent(key);
            if (!progress.unlocked(parent)) missing.add(parent.label());
        }
        requirement = missing.isEmpty() ? "" : "Requires " + String.join(" and ", missing);
    }

    void details(SoulforgeSkin g, float x, float y, float w, float h) {
        var core = view.core();
        int color = showModifier ? tint(selected.color()) : core.otherColor() == 0 ? tint(core.color) : GOLD;
        g.fill(x, y, w, h, PANEL);
        g.sprite("gradient", x, y, w, h - 10, LIT, .64f);
        g.fill(x, y, w, 2, color, .7f);
        if (chooseModifier) {
            g.heading("Choose a " + web, x + 22, y + 9, w - 230, 40, 23, GOLD, Align.left);
            String hint = switch (web) {
                case Flourish -> "A Flourish adds one effect after the Core, even with multiple targets. Green rings mark parts that add no new mana color.";
                case Shape -> "Green rings mark Shapes that fit " + core.label() + ". Select a part to preview it or find a different Core.";
                case Catalyst -> "Choose power, payment or a second cast. Green rings show matches. Prisms need a matching mana symbol from another slot.";
            };
            g.paragraph(hint,
                    x + 22, y + 56, w - 44, h - 136, 16, CREAM, false);
            g.fill(x + 21, y + h - 76, w - 42, 1, BORDER);
            g.text(core.label() + "  ·  " + core.stage(), x + 22, y + h - 66,
                    w - 246, 46, 15, MINT, Align.left);
            return;
        }
        // Wrap the Core's costs and Magnitude below its name on narrow screens.
        float right = x + w - (progress.visible(selected) && !progress.mastered(selected) ? 333 : 197);
        float available = right - x - 22;
        String heading = selected.label() + "  ·  " + selected.stage();
        float nameW = g.measure(heading, 22, true) + 18;
        if (showModifier) {
            g.heading(heading, x + 22, y + 9, available, 40, 22, color, Align.left);
        } else if (nameW + g.measure(coreStats, 16, false) > available) {
            g.heading(heading, x + 22, y + 4, available, 24, 19, color, Align.left);
            g.text(coreStats, x + 22, y + 28, available, 21, 15, GOLD, Align.left);
        } else {
            g.heading(heading, x + 22, y + 9, nameW, 40, 22, color, Align.left);
            g.text(coreStats, x + 22 + nameW, y + 9, available - nameW, 40, 16, GOLD, Align.left);
        }

        float bottom = y + h - 76;
        float ruleY = y + 55;
        float ruleEnd = bottom - 8;
        if (!compatible) {
            float warningH = Math.min(32, g.paragraphHeight(incompatibility, w - 44, 14));
            g.paragraph(incompatibility, x + 22, ruleEnd - warningH, w - 44, warningH, 14, GOLD, false);
            ruleEnd -= warningH + 7;
        }
        g.paragraph(effect, x + 22, ruleY, w - (showModifier ? 199 : 44), ruleEnd - ruleY, 17, CREAM, true);
        g.fill(x + 21, bottom, w - 42, 1, BORDER);
        float sy = bottom + 10;
        if (progress.mastered(selected)) {
            g.icon("master", x + 36, sy + 22, 25, GOLD, 1);
            g.text("Mastered  ·  Both ranks available in every deck", x + 60, sy, w - 284, 44, 15, GOLD, Align.left);
        } else if (!progress.available(selected)) {
            g.text(requirement, x + 22, sy, w - 246, 23, 15, GOLD, Align.left);
            g.paragraph(progress.objectiveText(selected),
                    x + 22, sy + 24, w - 246, 33, 14, PAPER, false);
        } else {
            int have = progress.count(selected), goal = progress.goal(selected);
            String stage = progress.unlocked(selected) ? "Mastery" : "Unlock";
            String task = stage + "  ·  " + progress.objectiveText(selected);
            if (g.measure(task, 13, false) > w - 314) {
                g.paragraph(task, x + 22, sy - 5, w - 314, 35, 13, PAPER, false);
            } else {
                g.text(task, x + 22, sy, w - 314, 28, 15, PAPER, Align.left);
            }
            g.text(have + " / " + goal, x + w - 289, sy, 70, 28, 14, color, Align.right);
            g.fill(x + 22, sy + 35, w - 241, 6, INK);
            g.fill(x + 22, sy + 35, (w - 241) * have / goal, 6, color);
        }
    }

    static String label(InvocationBuild build) {
        return build.core().label() + " · " + build.core().stage() + (build.mastered() ? " · Mastered" : "")
                + (build.instant() ? " · Instant · " : " · Sorcery · ") + build.magnitudeCalculation();
    }
}
