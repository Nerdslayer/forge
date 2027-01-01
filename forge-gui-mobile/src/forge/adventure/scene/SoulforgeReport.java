package forge.adventure.scene;

import com.badlogic.gdx.utils.Align;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.SoulforgePart;
import forge.adventure.champion.SoulforgeRecap;
import forge.adventure.scene.SoulforgeStatus.Counts;

import java.util.List;

import static forge.adventure.scene.SoulforgeSkin.*;

/** Read-only rows for the workshop's character-wide progress dialog. */
final class SoulforgeReport {
    private static final List<String> CHAMPION = List.of("Champion", "Body", "Head", "Arms", "Legs", "Essence");
    private static final List<String> INVOCATION = List.of("Invocation", "Core", "Shape", "Catalyst", "Flourish");
    private static final List<String> COLORS = List.of("White", "Blue", "Black", "Red", "Green", "Colorless", "Five-color");

    static List<String> groups(boolean spell) {
        return spell ? INVOCATION : CHAMPION;
    }

    static SoulforgeIndex.Row goal(ChampionProgress progress, SoulforgePart part) {
        String rank = progress.unlocked(part) ? "Mastery" : "Unlock";
        String state = progress.trackedProgress(part);
        if (progress.available(part) && !progress.ready(part)) state = rank + "  " + state;
        String text = progress.ready(part) ? "Ready to purchase for " + progress.price(part) + " shards."
                : progress.available(part) ? progress.objectiveText(part) : "Unlock the remaining prerequisites to start earning wins.";
        return new SoulforgeIndex.Row(part, text, state, 0);
    }

    static SoulforgeIndex.Row advance(SoulforgeRecap.Advance entry) {
        String rank = entry.mastery() ? "Mastery" : "Unlock";
        String state = entry.completed() ? !entry.mastery() && entry.part().price() == 0 ? "Unlocked" : rank + " ready" : rank;
        if (entry.target() > 0) state += "   " + entry.after() + " / " + entry.target() + "   (+" + (entry.after() - entry.before()) + ")";
        String condition = entry.condition();
        return new SoulforgeIndex.Row(entry.part(), Character.toUpperCase(condition.charAt(0)) + condition.substring(1), state, 0);
    }

    static void drawRow(SoulforgeSkin g, SoulforgeIndex.Row row, float x, float y, float w, float h, boolean tracked) {
        SoulforgePart part = row.part();
        int color = tint(part.color());
        g.icon(part.icon(), x + 30, y + h / 2, 37, color, 1);
        if (tracked) g.icon("star", x + 17, y + 15, 17, GOLD, 1);
        float left = x + 58;
        String slot = part instanceof InvocationCore ? "Core" : SoulforgeIndex.group(part);
        g.heading(part.label() + "  ·  " + part.stage(), left, y + 5, w - 282, 26, 16, color, Align.left);
        g.text(row.status(), x + w - 220, y + 4, 205, 28, 14, MINT, Align.right);
        g.paragraph(slot + "  ·  " + row.effect(), left, y + 33, w - 73, h - 39, 14, PAPER, false);
    }

    static void completion(SoulforgeSkin g, SoulforgeStatus status, boolean spell, String slot, float x, float y, float w) {
        List<String> groups = groups(spell);
        String group = slot == null ? groups.get(0) : slot;
        headings(g, "Slot", x, y + 156, w);
        int row = 0;
        for (String name : groups) {
            boolean total = row == 0;
            Counts data = total ? spell ? status.invocation : status.champion : status.slot(name);
            float ry = y + 190 + 36 * row++;
            boolean chosen = name.equals(group);
            if (chosen) g.box(x, ry, w, 35, LIT, GOLD);
            else g.fill(x, ry + 34, w, 1, BORDER, .5f);
            g.icon("right", x + 13, ry + 17, 14, chosen ? GOLD : FAINT, 1);
            g.text(total ? "All slots" : name, x + 29, ry, w * .30f - 35, 35, 15, chosen ? GOLD : CREAM, Align.left);
            numbers(g, data, x, ry, w);
        }
        float top = y + 195 + row * 36;
        headings(g, group + " by color", x, top, w);
        int i = 0;
        for (String name : COLORS) {
            char color = "WUBRGCM".charAt(i++);
            Counts data = status.color(group, color);
            if (data == null) continue;
            top += 31;
            g.icon("disc", x + 13, top + 16, 13, color == 'M' ? GOLD : tint(color), 1);
            g.text(name, x + 29, top, w * .30f - 34, 32, 14, color == 'M' ? GOLD : tint(color), Align.left);
            numbers(g, data, x, top, w);
        }
        g.text("Choose a slot to see its colors. Each part counts in its web sector.", x, y + 669, w, 32, 13, FAINT, Align.center);
    }

    private static void headings(SoulforgeSkin g, String title, float x, float y, float w) {
        g.text(title, x + 5, y, w * .30f - 10, 32, 14, FAINT, Align.left);
        g.text("Unlocked", x + w * .30f, y, w * .35f, 32, 14, MINT, Align.center);
        g.text("Mastered", x + w * .65f, y, w * .35f, 32, 14, GOLD, Align.center);
    }

    private static void numbers(SoulforgeSkin g, Counts data, float x, float y, float w) {
        bar(g, data, data.unlocked, x + w * .30f + 9, y, w * .35f - 18, MINT);
        bar(g, data, data.mastered, x + w * .65f + 9, y, w * .35f - 18, GOLD);
    }

    private static void bar(SoulforgeSkin g, Counts data, int count, float x, float y, float w, int color) {
        g.text(count + " / " + data.total, x, y + 1, w - 48, 24, 13, PAPER, Align.left);
        int percent = data.percent(count);
        g.text(count > 0 && percent == 0 ? "<1%" : percent + "%", x + w - 48, y + 1, 48, 24, 14, color, Align.right);
        g.fill(x, y + 26, w, 3, BORDER);
        if (count > 0) g.fill(x, y + 26, w * count / data.total, 3, color);
    }

    private SoulforgeReport() {}
}
