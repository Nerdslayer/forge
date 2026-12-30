package forge.adventure.scene;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import forge.Forge;
import forge.adventure.champion.SoulforgeCard;
import forge.adventure.util.Config;
import forge.localinstance.properties.ForgeConstants;

import java.util.HashMap;
import java.util.Map;

/** Shared Soulforge paint primitives. All coordinates use the upper left of the scene. */
final class SoulforgeSkin implements Disposable {
    static final int INK = 0x080f1d, PANEL = 0x141e31, LIT = 0x26354b, BORDER = 0x46536c,
            GOLD = 0xffd783, CREAM = 0xfff3d8, PAPER = 0xeee5ce, FAINT = 0xaab9cf, DIM = 0x74869d,
            MINT = 0x65e7c0, ICE = 0x84dcff, WHITE = 0xffffff, DARK = 0x2a1c18;
    static final int[] TINTS = {0xffde94, 0x72d4ff, 0xd1a6ff, 0xff8d6b, 0x82e9a2};

    static int tint(char color) {
        int index = "WUBRG".indexOf(color);
        return index < 0 ? WHITE : TINTS[index];
    }

    private final Map<String, TextureRegion> icons = new HashMap<>();
    private static final int SYMBOL_BASE = 0xe000;
    private static final String SYMBOLS = "TXWUBRGC0123456789";
    private final TextureRegion[] symbols = new TextureRegion[SYMBOLS.length()];
    private final TextureAtlas art = Config.instance().getAtlas(SoulforgeCard.ART_ATLAS);
    private final GlyphLayout layout = new GlyphLayout();
    private final Color ink = new Color();
    private final float[] vertices = new float[20];
    private final TextureRegion pixel;
    final BitmapFont body = font("fonts/Roboto-Bold.ttf", 32);
    final BitmapFont title = font("adventure/common/skin/font1.ttf", 42);
    private final BitmapFont input = font("fonts/Roboto-Bold.ttf", 23);
    private Batch batch;
    private float height;
    private float original;

    SoulforgeSkin() {
        for (TextureAtlas.AtlasRegion sprite : Config.instance().getAtlas("ui/soulforge.atlas").getRegions()) {
            icons.put(sprite.name, sprite);
        }
        // Keep thin lines opaque when minifying the other sprites on a large web.
        TextureRegion dot = icons.get("dot");
        pixel = new TextureRegion(dot, dot.getRegionWidth() / 2, dot.getRegionHeight() / 2, 1, 1);
        // Reserve glyph advances in both fonts so a tap cost or Ward symbol wraps with its sentence.
        for (int i = 0; i < symbols.length; i++) {
            var image = Forge.getAssets().manaImages().get(SYMBOLS.substring(i, i + 1));
            if (image == null || image.getTextureRegion() == null) continue;
            symbols[i] = image.getTextureRegion();
            reserveSymbol(title, i);
            reserveSymbol(body, i);
        }
    }

    private static void reserveSymbol(BitmapFont font, int index) {
        var glyph = new BitmapFont.Glyph();
        glyph.id = SYMBOL_BASE + index;
        glyph.xadvance = glyph.width = Math.round(font.getCapHeight() * 1.4f);
        font.getData().setGlyph(glyph.id, glyph);
    }

    private String withSymbols(String value) {
        if (value.indexOf('{') < 0) return value;
        StringBuilder result = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '{' && i + 2 < value.length() && value.charAt(i + 2) == '}') {
                int index = SYMBOLS.indexOf(value.charAt(i + 1));
                if (index >= 0 && symbols[index] != null) {
                    result.append((char) (SYMBOL_BASE + index));
                    i += 2;
                    continue;
                }
            }
            result.append(c);
        }
        return result.toString();
    }

    /** Keep the field's glyph metrics independent from the rescaled drawing fonts. */
    TextField input(String value) {
        TextureRegionDrawable dot = new TextureRegionDrawable(pixel);
        var cursor = dot.tint(color(new Color(), GOLD, 1));
        cursor.setMinWidth(2);
        var background = dot.tint(color(new Color(), INK, 1));
        background.setLeftWidth(12);
        background.setRightWidth(12);
        var style = new TextField.TextFieldStyle(input, color(new Color(), CREAM, 1), cursor,
                dot.tint(color(new Color(), 0x356285, 1)), background);
        style.messageFont = input;
        style.messageFontColor = color(new Color(), DIM, 1);
        TextField field = new TextField(value, style);
        field.setFocusTraversal(false);
        return field;
    }

    private static BitmapFont font(String file, int size) {
        FreeTypeFontGenerator generator = new FreeTypeFontGenerator(new FileHandle(ForgeConstants.RES_DIR + file));
        try {
            var config = new FreeTypeFontGenerator.FreeTypeFontParameter();
            config.size = size;
            config.minFilter = config.magFilter = Texture.TextureFilter.Linear;
            config.characters = FreeTypeFontGenerator.DEFAULT_CHARS + "\u2014\u2013\u2019\u00b7\u2026\u2212";
            BitmapFont font = generator.generateFont(config);
            font.setUseIntegerPositions(false);
            return font;
        } finally {
            generator.dispose();
        }
    }

    void begin(Batch target, float h) {
        batch = target;
        height = h;
        original = batch.getPackedColor();
    }

    void end() {
        batch.setPackedColor(original);
    }

    static Color color(Color out, int rgb, float opacity) {
        return out.set((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, opacity);
    }

    void fill(float x, float y, float w, float h, int rgb) {
        fill(x, y, w, h, rgb, 1);
    }

    void fill(float x, float y, float w, float h, int rgb, float opacity) {
        batch.setColor(color(ink, rgb, opacity));
        batch.draw(pixel, x, height - y - h, w, h);
    }

    void box(float x, float y, float w, float h, int background, int edge) {
        fill(x + 2, y, w - 4, h, edge);
        fill(x, y + 2, w, h - 4, edge);
        fill(x + 2, y + 1, w - 4, h - 2, background);
        fill(x + 1, y + 2, w - 2, h - 4, background);
    }

    void sprite(String key, float x, float y, float w, float h, int rgb, float opacity) {
        batch.setColor(color(ink, rgb, opacity));
        batch.draw(icons.getOrDefault(key, icons.get("star")), x, height - y - h, w, h);
    }

    void icon(String key, float x, float y, float size, int rgb, float opacity) {
        // A filled padlock keeps its silhouette when the atlas outline is less than a pixel wide.
        if (size < 16 && "locked".equals(key)) {
            icon("disc", x, y - .18f * size, .60f * size, rgb, opacity);
            icon("disc", x, y - .18f * size, .32f * size, INK, opacity);
            fill(x - .38f * size, y - .06f * size, .76f * size, .55f * size, rgb, opacity);
            return;
        }
        sprite(key, x - size / 2, y - size / 2, size, size, rgb, opacity);
    }

    void portrait(String bodyName, float x, float y, float w, float h) {
        TextureRegion image = art.findRegion(bodyName);
        if (image != null) {
            batch.setColor(Color.WHITE);
            batch.draw(image, x, height - y - h, w, h);
        }
    }

    void line(float x, float y, float x2, float y2, float thickness, int rgb, float opacity) {
        float dx = x2 - x, dy = y2 - y;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        batch.setColor(color(ink, rgb, opacity));
        batch.draw(pixel, x, height - y - thickness / 2, 0, thickness / 2, length, thickness,
                1, 1, -MathUtils.atan2Deg(dy, dx));
    }

    void arrow(float x, float y, float dx, float dy, float size, int rgb, float opacity) {
        batch.setColor(color(ink, rgb, opacity));
        batch.draw(icons.get("arrow"), x - size / 2, height - y - size / 2, size / 2, size / 2, size, size,
                1, 1, -MathUtils.atan2Deg(dy, dx));
    }

    /** A clipped wedge extends past every corner of the viewport. It has no fixed outer boundary. */
    void wedge(float x, float y, float x1, float y1, float x2, float y2, int rgb) {
        vertex(0, x, y, color(ink, rgb, .19f).toFloatBits());
        float end = color(ink, rgb, .035f).toFloatBits();
        vertex(5, x1, y1, end);
        vertex(10, x2, y2, end);
        vertex(15, x2, y2, end);
        batch.draw(pixel.getTexture(), vertices, 0, 20);
    }

    private void vertex(int i, float x, float y, float tint) {
        vertices[i] = x;
        vertices[i + 1] = height - y;
        vertices[i + 2] = tint;
        vertices[i + 3] = (pixel.getU() + pixel.getU2()) / 2;
        vertices[i + 4] = (pixel.getV() + pixel.getV2()) / 2;
    }

    private static void scale(BitmapFont font, float size) {
        font.getData().setScale(size * font.getScaleY() / font.getCapHeight());
    }

    float measure(String text, float size, boolean heading) {
        BitmapFont font = heading ? title : body;
        scale(font, size);
        layout.setText(font, withSymbols(text));
        return layout.width;
    }

    void text(String value, float x, float y, float w, float h, float size, int rgb, int align) {
        label(body, value, x, y, w, h, size, rgb, align);
    }

    void heading(String value, float x, float y, float w, float h, float size, int rgb, int align) {
        label(title, value, x, y, w, h, size, rgb, align);
    }

    private void label(BitmapFont font, String value, float x, float y, float w, float h, float size, int rgb, int align) {
        if (w <= 0 || value.isEmpty()) return;
        String formatted = withSymbols(value);
        scale(font, size);
        layout.setText(font, formatted);
        if (layout.width > w) {
            size *= Math.max(.72f, w / layout.width);
            scale(font, size);
        }
        layout.setText(font, formatted, 0, formatted.length(), color(ink, rgb, 1), w, align, false, "...");
        drawLayout(font, x, y + (h - size) / 2, size, formatted != value);
    }

    void paragraph(String value, float x, float y, float w, float h, float size, int rgb, boolean serif) {
        BitmapFont font = serif ? title : body;
        String formatted = withSymbols(value);
        for (int attempt = 0; ; attempt++) {
            scale(font, size);
            layout.setText(font, formatted, color(ink, rgb, 1), w, Align.left, true);
            if (layout.height <= h || attempt == 12) break;
            // The compact portrait card can have four triggered abilities and several keywords.
            size *= Math.min(.96f, Math.sqrt(h / layout.height));
        }
        drawLayout(font, x, y, size, formatted != value);
    }

    // Draw pips over their reserved advances after wrapping or ellipsizing the actual glyph run.
    private void drawLayout(BitmapFont font, float x, float y, float size, boolean hasSymbols) {
        batch.setColor(Color.WHITE);
        font.draw(batch, layout, x, height - y);
        if (!hasSymbols) return;
        float diameter = size * 1.31f;
        for (GlyphLayout.GlyphRun run : layout.runs) {
            float left = x + run.x;
            for (int i = 0; i < run.glyphs.size; i++) {
                left += run.xAdvances.get(i);
                int symbol = run.glyphs.get(i).id - SYMBOL_BASE;
                if (symbol >= 0 && symbol < symbols.length) {
                    float centerY = y - run.y + size / 2;
                    // Some Forge skins use transparent glyphs meant for light card frames.
                    icon("disc", left + diameter / 2, centerY, diameter, PAPER, 1);
                    batch.setColor(Color.WHITE);
                    batch.draw(symbols[symbol], left, height - centerY - diameter / 2, diameter, diameter);
                }
            }
        }
    }

    float paragraphHeight(String value, float w, float size) {
        scale(body, size);
        layout.setText(body, withSymbols(value), Color.WHITE, w, Align.left, true);
        return layout.height;
    }

    /** Mana is already in WUBRG order on the compiled card. A multi-digit generic amount is one pip. */
    void mana(String[] value, float right, float cy, float size) {
        for (int i = value.length - 1; i >= 0; i--) {
            char c = value[i].charAt(0);
            boolean neutral = c == 'X' || Character.isDigit(c);
            int rgb = neutral ? 0xcfc6b8 : c == 'W' ? 0xfff5cd : tint(c);
            float cx = right - size / 2;
            icon("disc", cx, cy + 1, size + 1, INK, .95f);
            icon("disc", cx, cy, size, rgb, 1);
            if (neutral) {
                text(value[i], cx - size / 2, cy - size / 2, size, size, size * .55f, DARK, Align.center);
            } else {
                icon("pm" + c, cx, cy, size * .84f, DARK, 1);
            }
            right -= size + 2;
        }
    }

    @Override
    public void dispose() {
        title.dispose();
        body.dispose();
        input.dispose();
    }
}
