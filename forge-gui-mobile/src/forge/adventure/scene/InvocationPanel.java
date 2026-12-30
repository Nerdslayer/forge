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
    final boolean compatible, showModifier, chooseModifier, hasMatches;
    final InvocationModifier.Slot web;
    final int fitCount;
    final int ready, owned;
    private final ChampionProgress progress;
    private final String effect, modifierDetail;
    private final String requirement;

    InvocationPanel(InvocationBuild equipped, InvocationBuild view, ChampionProgress progress, InvocationModifier modifier,
                    InvocationModifier.Slot web, boolean debug) {
        this.web = web;
        showModifier = web != null && modifier != null && modifier.slot == web;
        selected = modifier == null ? view.core() : modifier;
        compatible = modifier == null || view.fits(modifier);
        chooseModifier = web != null && modifier == null && progress.unlocked(view.core());
        this.equipped = equipped;
        this.view = view;
        this.progress = progress;
        var card = view.card();
        preview = new SoulforgePreview(card, !view.equals(equipped));
        List<String> matches = new ArrayList<>();
        int pending = 0, unlocked = 0, fits = 0;
        for (InvocationCore core : InvocationCore.values()) {
            if (progress.ready(core)) pending++;
            if (web == null && progress.unlocked(core)) unlocked++;
            if (showModifier && (debug || progress.visible(core)) && modifier.supports(core)) matches.add(core.label());
        }
        for (InvocationModifier part : InvocationModifier.values()) {
            if (progress.ready(part)) pending++;
            if (part.slot == web) {
                if (progress.unlocked(part)) unlocked++;
                if ((debug || progress.visible(part)) && view.highlights(part)) fits++;
            }
        }
        ready = pending;
        owned = unlocked;
        fitCount = fits;
        hasMatches = !matches.isEmpty();
        boolean catalyst = showModifier && compatible && web == InvocationModifier.Slot.Catalyst && view.has(modifier);
        // Show a payment or keyword only once. In the focused web we can quote the exact recast cost.
        if (catalyst && modifier == InvocationModifier.MnemonicEcho) {
            modifierDetail = card.catalystRules() + ". Recast once from your graveyard.";
        } else if (catalyst && modifier == InvocationModifier.ChainReaction) {
            modifierDetail = card.catalystRules() + ". Pay this much per copy as you cast.";
        } else modifierDetail = null;
        if (compatible) effect = catalyst ? card.effectDescription() : card.coreDescription();
        else if (modifier == InvocationModifier.Afterglow && view.has(InvocationModifier.BattleLine)) {
            effect = "Remove the combat restriction first. There are no attacking or blocking creatures during upkeep.";
        } else if (modifier == InvocationModifier.Refrain
                && (view.core() == InvocationCore.Kindle || view.core() == InvocationCore.Brood)) {
            effect = "This Core can pay for its own buyback. Use flashback or rebound for a second cast.";
        } else if (modifier == InvocationModifier.Stormcall && view.core() == InvocationCore.BorrowedTime) {
            effect = "Storm would multiply extra turns. Choose a different Core.";
        } else if (modifier.removesColor()) {
            effect = "Use a Core, Shape or Flourish that adds {" + modifier.color() + "} to this spell.";
        } else if (matches.isEmpty()) {
            effect = "No discovered Core can use this part yet. You can still work toward its goal.";
        } else effect = "Doesn't fit " + view.core().label() + ". Try " + String.join(", ", matches.subList(0, Math.min(4, matches.size()))) + ".";
        List<String> missing = new ArrayList<>();
        for (String key : selected.parents()) {
            var parent = selected.parent(key);
            if (!progress.unlocked(parent)) missing.add(parent.label());
        }
        requirement = missing.isEmpty() ? "" : "Requires " + String.join(" and ", missing);
    }

    void details(SoulforgeSkin g, float x, float y, float w, float h, boolean mastery) {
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
            g.text(core.label() + "  ·  " + core.stage() + "  ·  " + view.magnitudeCalculation(), x + 22, y + h - 66,
                    w - 246, 46, 15, MINT, Align.left);
            return;
        }
        // Keep every term visible, even beside both Track and Mastered in portrait mode.
        float right = x + w - (progress.visible(selected) && !progress.mastered(selected) ? 333 : 197);
        float available = right - x - 22;
        String heading = selected.label() + "  ·  " + selected.stage();
        String formula = compatible ? view.magnitudeCalculation() : "";
        float nameW = g.measure(heading, 22, true) + 18;
        float formulaW = g.measure(formula, 16, false) + 16;
        if (nameW + formulaW > available) {
            g.heading(heading, x + 22, y + 4, available, 24, 19, color, Align.left);
            g.text(formula, x + 22, y + 28, available, 21, 15, GOLD, Align.left);
        } else {
            g.heading(heading, x + 22, y + 9, nameW, 40, 22, color, Align.left);
            g.text(formula, x + 22 + nameW, y + 9, formulaW, 40, 16, GOLD, Align.left);
            if (compatible && available - nameW - formulaW >= 145) {
                String info = (view.instant() ? "Instant " : "Sorcery ") + view.cost(view.instant());
                g.text(info, x + 22 + nameW + formulaW, y + 9, available - nameW - formulaW, 40, 15, CREAM, Align.left);
            }
        }

        float ruleY = y + 51;
        if (selected instanceof InvocationModifier modifier) {
            String text = modifierDetail == null ? modifier.description(mastery) : modifierDetail;
            g.paragraph(text, x + 22, ruleY, w - (showModifier ? 199 : 44),
                    showModifier ? 38 : 25, 15, GOLD, false);
            ruleY += showModifier ? 45 : 27;
        }
        String rule = effect;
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

    void drawPart(SoulforgeSkin g, InvocationModifier.Slot slot, float x, float y, float w, float h) {
        var part = slot == null ? view.core() : view.part(slot);
        boolean active = part != null;
        String name = part == null ? "Choose" : part.label();
        String icon = part == null ? "web" : part.icon();
        int color = !active ? PAPER : progress.unlocked(part) ? MINT : GOLD;
        float cy = y + h / 2;
        g.icon(icon, x + 21, cy, Math.min(h - 3, 25), color, 1);
        int slotColor = (chooseModifier ? slot == web : selected == part) ? GOLD : FAINT;
        String label = slot == null ? "Core" : slot.name();
        boolean crown = active && view.usesMastery(part);
        boolean ready = part != null && progress.ready(part);
        float right = x + w - 12;
        if (ready || crown) {
            g.icon(ready ? "ready" : "master", right - 9, cy, 18, ready ? ICE : GOLD, 1);
            right -= 23;
        }
        if (active) {
            // Stack the slot and stage above the full name so long names never run into the slot label.
            float textW = right - x - 42;
            g.text(label + "  ·  " + part.stage(), x + 42, y, textW, h * .46f, Math.min(11, h * .29f), slotColor, Align.left);
            g.heading(name, x + 42, y + h * .43f, textW, h * .53f, Math.min(15, h * .37f), color, Align.left);
            g.fill(x + 2, y + 3, 3, h - 6, color);
        } else {
            g.text(label, x + 42, y, 80, h, 14, slotColor, Align.left);
            g.heading(name, x + 127, y, right - x - 127, h, 15, color, Align.right);
        }
    }

    static String label(InvocationBuild build) {
        return build.core().label() + " · " + build.core().stage() + (build.mastered() ? " · Mastered" : "")
                + (build.instant() ? " · Instant · " : " · Sorcery · ") + build.magnitudeCalculation();
    }
}
