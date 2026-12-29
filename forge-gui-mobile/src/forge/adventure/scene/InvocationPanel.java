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

/** The preview, formula, and workshop costs all come from the same proposed build. */
final class InvocationPanel {
    final InvocationBuild equipped, view;
    final SoulforgePreview preview;
    final InvocationPart selected;
    final boolean compatible;
    final int ready, owned;
    private final ChampionProgress progress;
    private final String effect;
    private final String requirement;

    InvocationPanel(InvocationBuild equipped, InvocationBuild view, ChampionProgress progress, InvocationModifier modifier) {
        selected = modifier == null ? view.core() : modifier;
        compatible = modifier == null || modifier.supports(view.core());
        this.equipped = equipped;
        this.view = view;
        this.progress = progress;
        var card = view.card();
        preview = new SoulforgePreview(card, !view.equals(equipped));
        effect = card.coreDescription();
        int pending = 0, unlocked = 0;
        for (InvocationCore core : InvocationCore.values()) {
            if (progress.ready(core)) pending++;
            if (progress.unlocked(core)) unlocked++;
        }
        ready = pending;
        owned = unlocked;
        List<String> missing = new ArrayList<>();
        for (String key : selected.parents()) {
            var parent = selected.parent(key);
            if (!progress.unlocked(parent)) missing.add(parent.label());
        }
        requirement = missing.isEmpty() ? "" : "Requires " + String.join(" and ", missing);
    }

    void details(SoulforgeSkin g, float x, float y, float w, float h) {
        var core = view.core();
        int color = core.otherColor() == 0 ? tint(core.color) : GOLD;
        g.fill(x, y, w, h, PANEL);
        g.sprite("gradient", x, y, w, h - 10, LIT, .64f);
        g.fill(x, y, w, 2, color, .7f);
        // Speed and cost are always on the buttons. On a narrow screen leave them there
        // so the goal, full Core name and Magnitude remain readable beside the controls.
        float right = x + w - (progress.visible(selected) && !progress.mastered(selected) ? 333 : 197);
        float infoX = Math.min(x + 252, right - 75);
        g.heading(selected.label(), x + 20, y + 9, infoX - x - 32, 40, 23, color, Align.left);
        g.text("M = " + view.magnitude(), infoX, y + 9, 75, 40, 17, GOLD, Align.left);
        String info = (view.instant() ? "Instant " : "Sorcery ") + view.cost(view.instant());
        if (right - infoX >= 214) g.text(info, infoX + 78, y + 9, right - infoX - 78, 40, 15, CREAM, Align.left);

        float ruleY = y + 51;
        if (selected instanceof InvocationModifier modifier) {
            g.text(modifier.description(view.usesMastery(modifier)), x + 22, ruleY, w - 44, 25, 16, GOLD, Align.left);
            ruleY += 27;
        }
        String rule = compatible ? effect : "Split needs a compatible creature effect. Try Growth, Dampen or Spark.";
        float bottom = y + h - 76;
        g.paragraph(rule, x + 22, ruleY, w - 44, bottom - ruleY - 7, 17, CREAM, true);
        g.fill(x + 21, bottom, w - 42, 1, BORDER);
        float sy = bottom + 10;
        if (progress.mastered(selected)) {
            g.icon("master", x + 36, sy + 22, 25, GOLD, 1);
            g.text("Mastered  ·  Both ranks available in every deck", x + 60, sy, w - 284, 44, 15, GOLD, Align.left);
        } else if (!progress.available(selected)) {
            g.text(requirement, x + 22, sy, w - 246, 23, 15, GOLD, Align.left);
            g.paragraph(progress.goal(selected) + "  ·  " + progress.objective(selected).description,
                    x + 22, sy + 24, w - 246, 33, 14, PAPER, false);
        } else {
            int have = progress.count(selected), goal = progress.goal(selected);
            String stage = progress.unlocked(selected) ? "Mastery" : "Unlock";
            String task = stage + "  ·  " + progress.objective(selected).description;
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

    void drawPart(SoulforgeSkin g, InvocationModifier part, float x, float y, float w, float h) {
        boolean active = view.has(part);
        int color = !part.supports(view.core()) ? DIM : active ? MINT : PAPER;
        float cy = y + h / 2;
        g.icon(part.icon, x + 21, cy, 25, color, 1);
        g.text(part.slot.name(), x + 42, y, 76, h, 14, selected == part ? GOLD : FAINT, Align.left);
        boolean crown = view.usesMastery(part);
        boolean ready = progress.ready(part);
        float right = x + w - 12;
        if (ready || crown) {
            g.icon(ready ? "ready" : "master", right - 9, cy, 18, ready ? ICE : GOLD, 1);
            right -= 23;
        }
        g.heading(part.name(), x + 119, y, right - x - 119, h, 16, color, Align.right);
        if (active) g.fill(x + 2, y + 3, 3, h - 6, MINT);
    }

    static String label(InvocationBuild build) {
        return build.core().label() + (build.mastered() ? " · Mastered" : "") + (build.instant() ? " · Instant" : " · Sorcery");
    }
}
