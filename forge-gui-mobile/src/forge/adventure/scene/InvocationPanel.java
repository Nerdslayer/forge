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

/** The five starter Cores, clockwise from white. The same bounds drive touch and rendering. */
final class InvocationPanel {
    record Node(InvocationCore core, float x, float y) {}

    final List<Node> nodes = new ArrayList<>();
    final InvocationBuild equipped, view;
    final SoulforgePreview preview;
    final InvocationPart selected;
    final boolean compatible;
    private final ChampionProgress progress;
    private final float cx, cy, diameter;
    private final String effect;
    private final String tally;

    InvocationPanel(InvocationBuild equipped, InvocationBuild view, ChampionProgress progress,
                    InvocationModifier modifier, float x, float y, float w, float h) {
        selected = modifier == null ? view.core() : modifier;
        compatible = modifier == null || modifier.supports(view.core());
        this.equipped = equipped;
        this.view = view;
        this.progress = progress;
        var card = view.card();
        preview = new SoulforgePreview(card, !view.equals(equipped));
        effect = card.coreDescription();
        cx = x + w / 2;
        cy = y + h / 2;
        diameter = Math.min(100, h * .19f);
        float ry = Math.min(260, (h - diameter - 60) / 1.81f);
        float rx = Math.min(ry * 1.55f, w * .34f);
        for (InvocationCore core : InvocationCore.values()) {
            double angle = core.ordinal() * Math.PI * 2 / 5;
            nodes.add(new Node(core, cx + (float) Math.sin(angle) * rx, cy - (float) Math.cos(angle) * ry));
        }
        long mastered = InvocationPart.ALL.stream().filter(progress::mastered).count();
        tally = mastered + " / " + InvocationPart.ALL.size() + " mastered";
    }

    void wheel(SoulforgeSkin g, float x, float y, float w, float h, boolean stars, boolean crowns, String hover) {
        if (stars) g.sprite("sky", x, y, w, h, WHITE, 1);
        for (Node node : nodes) {
            double a = (node.core.ordinal() - .5) * Math.PI * 2 / 5;
            double b = a + Math.PI * 2 / 5;
            float ax = cx + (float) Math.sin(a) * w, ay = cy - (float) Math.cos(a) * h;
            g.wedge(cx, cy, ax, ay, cx + (float) Math.sin(b) * w, cy - (float) Math.cos(b) * h, tint(node.core.color));
            g.line(cx, cy, ax, ay, 1, FAINT, .25f);
        }
        for (Node node : nodes) {
            boolean selected = node.core == view.core();
            g.line(cx, cy, node.x, node.y, selected ? 3 : 1.5f, tint(node.core.color), selected ? .9f : .36f);
        }

        int accent = tint(view.core().color);
        float dial = diameter * 1.45f;
        g.icon("halo", cx, cy, dial * 1.75f, accent, .55f);
        g.icon("disc", cx, cy, dial, INK, 1);
        g.icon("dial", cx, cy, dial, accent, .85f);
        g.heading(Integer.toString(view.magnitude()), cx - 50, cy - 37, 100, 51, 32, accent, Align.center);
        g.text("Magnitude", cx - dial * .35f, cy + 9, dial * .7f, 22, 13, CREAM, Align.center);

        for (Node node : nodes) {
            InvocationCore core = node.core;
            int color = tint(core.color);
            boolean selected = core == view.core(), over = core.name().equals(hover);
            float d = selected ? diameter : diameter * .84f;
            float nx = node.x, ny = node.y;
            g.icon("halo", nx, ny, d * 2.1f, color, selected || over ? 1 : .38f);
            g.icon("disc", nx, ny, d, INK, 1);
            g.icon("node", nx, ny, d, color, selected ? .8f : .42f);
            g.icon("ring", nx, ny, d, over ? WHITE : color, 1);
            if (selected) g.icon("ring", nx, ny, d + 9, color, .7f);
            g.icon(core.icon, nx, ny, d * .57f, color, 1);
            if (core == equipped.core()) badge(g, "check", nx - d * .38f, ny - d * .36f, MINT);
            if (progress.ready(core)) badge(g, "ready", nx + d * .38f, ny - d * .36f, ICE);
            else if (crowns && progress.mastered(core)) badge(g, "master", nx + d * .38f, ny - d * .36f, GOLD);
            float labelY = ny + d / 2 + 7;
            g.box(nx - 59, labelY, 118, 30, INK, selected || over ? color : BORDER);
            g.heading(core.name(), nx - 57, labelY, 114, 30, 17, color, Align.center);
        }
    }

    private static void badge(SoulforgeSkin g, String icon, float x, float y, int color) {
        g.icon("disc", x, y, 30, INK, 1);
        g.icon(icon, x, y, 23, color, 1);
    }

    void details(SoulforgeSkin g, float x, float y, float w, float h, float tools, float detail) {
        InvocationCore core = view.core();
        int color = tint(core.color);
        g.fill(x, y, w, tools, PANEL);
        g.fill(x, y + tools - 1, w, 1, BORDER);
        g.icon("spark", x + 34, y + tools / 2, 30, GOLD, 1);
        g.heading("Parts", x + 58, y, 94, tools, 22, GOLD, Align.left);
        g.text(tally, x + 152, y, 140, tools, 13, FAINT, Align.left);
        String current = "Equipped  ·  " + label(equipped);
        float width = Math.min(w - 345, g.measure(current, 13, false) + 4);
        g.icon("check", x + w - width - 31, y + tools / 2, 20, MINT, 1);
        g.text(current, x + w - width - 16, y, width, tools, 13, MINT, Align.left);

        float bottom = y + h - detail;
        g.fill(x, bottom, w, detail, PANEL);
        g.fill(x, bottom, w, 2, color, .7f);
        g.heading(selected.name(), x + 21, bottom + 10, 162, 42, 25, color, Align.left);
        float ruleY = bottom + 58;
        if (selected instanceof InvocationModifier modifier) {
            g.text(modifier.slot.name(), x + 184, bottom + 11, w - 389, 42, 16, CREAM, Align.left);
            g.text(modifier.description(view.usesMastery(modifier)), x + 22, bottom + 49, w - 44, 29, 16, GOLD, Align.left);
            ruleY += 26;
        } else {
            g.text((view.instant() ? "Instant   " : "Sorcery   ") + view.cost(view.instant()),
                    x + 176, bottom + 11, w - 381, 42, 16, CREAM, Align.left);
        }
        String rule = compatible ? effect : "Choose Growth or Dampen to use Split.";
        g.paragraph(rule, x + 22, ruleY, w - 44, 48, 18, CREAM, true);
        g.fill(x + 21, y + h - 77, w - 42, 1, BORDER);
        float sy = y + h - 65;
        if (progress.mastered(selected)) {
            g.icon("master", x + 36, sy + 22, 25, GOLD, 1);
            g.text("Mastered  ·  Both ranks available in every deck", x + 60, sy, w - 284, 44, 15, GOLD, Align.left);
        } else {
            int have = progress.count(selected), goal = selected.goal();
            g.text(selected.objective().description, x + 22, sy, w - 314, 25, 15, PAPER, Align.left);
            g.text(have + " / " + goal, x + w - 289, sy, 70, 25, 14, color, Align.right);
            g.fill(x + 22, sy + 31, w - 241, 6, INK);
            g.fill(x + 22, sy + 31, (w - 241) * have / goal, 6, color);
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
        return build.core().name() + (build.mastered() ? " · Mastered" : "") + (build.instant() ? " · Instant" : " · Sorcery");
    }
}
