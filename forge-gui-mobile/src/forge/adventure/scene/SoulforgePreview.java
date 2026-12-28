package forge.adventure.scene;

import com.badlogic.gdx.utils.Align;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionCard;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.scene.SoulforgeSkin.*;

/** Derive the displayed card from the exact rules object passed to the game. */
final class SoulforgePreview {
    private final String body, name, cost, type, stats, rules;
    private final boolean preview;
    private final int accent;

    SoulforgePreview(ChampionBuild build, boolean preview) {
        ChampionPart part = build.get(Slot.Body).part();
        this.preview = preview;
        name = build.name();
        body = part.name();
        accent = tint(part.color());
        var face = build.card().getMainFace();
        cost = face.getManaCost().toString().replace("{", "").replace("}", "");
        type = face.getType().toString();
        stats = face.getPower() + "/" + face.getToughness();
        rules = face.getOracleText().replace("\\n", "\n");
    }

    void draw(SoulforgeSkin g, float x, float y, float w, float h, boolean allowRename) {
        float inner = w - 22;
        float artH = inner * .6375f;
        float titleH = w * .116f;
        float artY = y + titleH + 9;
        float typeY = artY + artH - 4;
        float rulesY = typeY + titleH - 2;
        float base = y + h - 11;
        int count = cost.length() - (cost.length() > 1 && Character.isDigit(cost.charAt(1)) ? 1 : 0);
        float space = inner - (allowRename ? 27 : 11);
        // Leave a readable title even on an Avatar with extra colored costs from several slots.
        float titleWidth = g.measure(name, w * .055f, true);
        float manaWidth = Math.min(space * .62f, Math.max(space * .45f, space - titleWidth * .77f));
        float pip = Math.min(w * .076f, manaWidth / Math.max(count, 1) - 2);
        float nameWidth = space - count * (pip + 2);

        g.box(x, y, w, h, 0x191824, preview ? MINT : 0x967346);
        g.box(x + 5, y + 5, w - 10, h - 10, 0x8d643f, GOLD);
        g.fill(x + 7, y + 7, w - 14, h - 14, accent, .62f);
        g.fill(x + 10, y + 10, w - 20, h - 20, DARK);
        g.portrait(body, x + 11, artY, inner, artH);
        g.sprite("parchment", x + 11, rulesY, inner, base - rulesY, WHITE, 1);
        for (float row : new float[]{y + 10, typeY}) {
            g.box(x + 8, row, w - 16, titleH, CREAM, DARK);
            g.sprite("gradient", x + 10, row + 1, w - 20, titleH - 2, 0xe2c087, .56f);
        }
        g.heading(name, x + 15, y + 10, nameWidth, titleH, w * .055f, DARK, Align.left);
        if (allowRename) {
            float dx = Math.min(titleWidth, nameWidth);
            g.icon("pen", x + 25 + dx, y + 10 + titleH / 2, w * .047f, DARK, .7f);
        }
        g.mana(cost, x + w - 14, y + 10 + titleH / 2, pip);
        g.heading(type, x + 16, typeY, inner - 27, titleH, w * .046f, DARK, Align.left);
        g.icon("anvil", x + w - 24, typeY + titleH / 2, w * .065f, 0x896439, 1);
        if (!rules.isEmpty()) {
            float textHeight = base - rulesY - titleH * .75f - 15;
            g.paragraph(rules, x + 20, rulesY + 9, inner - 17, textHeight, w * .049f, DARK, true);
        }
        g.box(x + w * .739f, base - titleH * .75f, w * .24f, titleH, 0xf4dfb9, DARK);
        g.heading(stats, x + w * .739f, base - titleH * .75f, w * .24f, titleH, w * .057f, DARK, Align.center);
        if (preview && allowRename) {
            g.box(x + 17, artY + 9, w * .32f, w * .084f, INK, MINT);
            g.text("COMPARE", x + 17, artY + 9, w * .32f, w * .084f, w * .035f, MINT, Align.center);
        }
    }

    private static String signed(int value) {
        return value >= 0 ? "+" + value : Integer.toString(value);
    }

    static String effect(ChampionPart part, boolean mastery) {
        var form = part.form(mastery);
        List<String> pieces = new ArrayList<>();
        if (part.slot() == Slot.Body) {
            pieces.add((form.generic() == 0 && !form.mana().isEmpty() ? "" : String.valueOf(form.generic())) + form.mana());
            pieces.add(form.power() + "/" + form.toughness() + " " + part.types());
        } else {
            if (form.generic() != 0 || !form.mana().isEmpty()) {
                pieces.add("Cost" + (form.generic() != 0 ? " " + signed(form.generic()) : "")
                        + (form.mana().isEmpty() ? "" : " +" + form.mana()));
            }
            if (form.power() != 0 || form.toughness() != 0)
                pieces.add(signed(form.power()) + "/" + signed(form.toughness()));
            if (!part.types().isEmpty()) pieces.add("Adds " + part.types());
        }
        if (!form.abilities().isEmpty()) pieces.add(ChampionCard.abilityText(form.abilities()).replace("\n", "  "));
        return String.join("  ·  ", pieces);
    }

    static void detail(SoulforgeSkin g, ChampionPart part, ChampionProgress progress, boolean mastery,
                       float x, float y, float w, float h) {
        boolean owned = progress.unlocked(part), complete = progress.mastered(part);
        g.fill(x, y, w, h, PANEL);
        g.sprite("gradient", x, y, w, h - 10, LIT, .64f);
        g.fill(x, y, w, 1, BORDER);
        g.icon("diamond", x + w / 2, y, 16, GOLD, 1);
        float titleSpace = w - (progress.visible(part) && !complete ? 352 : 220);
        g.heading(part.name(), x + 20, y + 13, titleSpace, 38, 26, tint(part.color()), Align.left);
        g.paragraph(effect(part, mastery), x + 21, y + 62, w - 42, h - 140, 15, CREAM, false);

        int count = progress.count(part), goal = progress.goal(part);
        float row = y + h - 64, left = x + 21, available = w - 230;
        if (!progress.available(part)) {
            List<String> missing = new ArrayList<>();
            for (String key : part.parents()) {
                if (!progress.unlocked(ChampionPart.named(key))) missing.add(key);
            }
            g.text("Requires " + String.join(", ", missing), left, row, available, 22, 13, GOLD, Align.left);
            String hint = goal > 0 ? "Next goal  ·  " + part.feat().description + "  ·  " + goal
                    : "Unlocks automatically when all requirements are met";
            if (part.name().equals("Changeling")) hint = "Then cast 10 Shapeshifter creatures";
            if (part.name().equals("Avatar")) hint = "Unlock an Elemental body of each color";
            g.text(hint, left, row + 24, available, 21, 12, FAINT, Align.left);
        } else if (complete) {
            g.icon("master", left + 12, row + 23, 24, GOLD, 1);
            g.text("Mastered for all decks", left + 32, row + 5, available - 32, 36, 14, GOLD, Align.left);
        } else {
            String task = (owned ? "Mastery" : "Unlock") + "  ·  " + progress.objective(part).description;
            if (progress.ready(part)) {
                task = owned ? "Mastery ready" : "Unlock ready";
                task += "  ·  " + progress.price(part) + " shards";
                if (owned && !mastery) task += "  ·  Toggle Mastered to preview";
            }
            g.text(task, left, row + 2, available - 77, 23, 13, progress.ready(part) ? ICE : PAPER, Align.left);
            g.text(count + " / " + goal, left + available - 78, row + 2, 78, 23, 13, CREAM, Align.right);
            g.fill(left, row + 34, available, 6, INK);
            g.fill(left, row + 34, available * count / Math.max(goal, 1), 6, progress.ready(part) ? ICE : GOLD);
        }
    }
}
