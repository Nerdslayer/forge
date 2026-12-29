package forge.adventure.scene;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import forge.CachedCardImage;
import forge.Forge;
import forge.adventure.champion.SoulforgeCard;
import forge.adventure.util.Config;
import forge.adventure.util.Controls;
import forge.adventure.util.Paths;
import forge.adventure.util.ScreenAspectCorrection;
import forge.assets.FImageComplex;
import forge.assets.FRotatedImage;
import forge.assets.ImageCache;
import forge.card.CardImageRenderer;
import forge.card.CardRenderer;
import forge.card.ColorSet;
import forge.item.PaperCard;

/** Gallery controls use Adventure's pixel font, mana atlas and scene coordinates. */
final class DeckGalleryStyle {
    static final Color INK = Color.valueOf("1c271f");
    static final Color PAPER = Color.valueOf("fff0cf");
    static final Color GOLD = Color.valueOf("ffd077");
    static final Color MUTED = Color.valueOf("d2c6a8");
    static final Color WARNING = Color.valueOf("ffab7a");
    static final Color BRASS = Color.valueOf("92774c");
    static final Color GREEN = Color.valueOf("19372f");
    static final Color PANEL = Color.valueOf("223129");
    static final Color ACTIVE = Color.valueOf("126148");
    static final Color DARK = Color.valueOf("111b18");
    private static final Color HOVER = Color.valueOf("405746");
    private static final Color SELECTED = Color.valueOf("483922");
    private static final Color FOCUS = Color.valueOf("b0ecff");

    private DeckGalleryStyle() {}

    /** Positions are measured from the upper left, like the Adventure UI resource files. */
    static <T extends Actor> T place(Group parent, T actor, float x, float y, float width, float height) {
        actor.setBounds(x, parent.getHeight() - y - height, width, height);
        parent.addActor(actor);
        return actor;
    }

    static Table panel(Group parent, float x, float y, float width, float height, Color fill, Color border) {
        Table table = place(parent, new Table(), x, y, width, height);
        table.setBackground(new Frame(fill, border));
        return table;
    }

    static Label text(Group parent, String value, float x, float y, float w, float h, Color color, int align) {
        Label label = place(parent, Controls.newLabel(value), x, y, w, h);
        label.setTouchable(Touchable.disabled);
        label.setAlignment(align);
        label.setColor(color);
        label.setEllipsis(true);
        return label;
    }

    static void mana(Group parent, ColorSet colors, float x, float y, float size) {
        var atlas = Config.instance().getAtlas(Paths.PIXELMANA_ATLAS);
        String symbols = (colors.hasWhite() ? "W" : "") + (colors.hasBlue() ? "U" : "")
                + (colors.hasBlack() ? "B" : "") + (colors.hasRed() ? "R" : "") + (colors.hasGreen() ? "G" : "");
        if (symbols.isEmpty())
            symbols = "C";
        for (int i = 0; i < symbols.length(); i++) {
            var region = atlas.findRegion("pm" + symbols.charAt(i));
            if (region != null)
                place(parent, new Image(region), x + i * (size + 1), y, size, size).setTouchable(Touchable.disabled);
        }
    }

    static Button.ButtonStyle style(boolean primary, boolean selected) {
        Button.ButtonStyle style = new Button.ButtonStyle();
        Color fill = primary ? GOLD : selected ? SELECTED : PANEL;
        style.up = new Frame(fill, selected ? GOLD : BRASS);
        style.over = new Frame(primary ? PAPER : selected ? SELECTED : HOVER, GOLD);
        style.down = new Frame(primary ? BRASS : GREEN, PAPER);
        style.focused = new Frame(fill, FOCUS);
        style.disabled = new Frame(INK, PANEL);
        return style;
    }

    /** A one-pixel keyline. No per-widget texture ownership. */
    private static final class Frame extends BaseDrawable {
        private final Color fill;
        private final Color edge;

        Frame(Color fill, Color edge) {
            this.fill = fill;
            this.edge = edge;
        }

        @Override
        public void draw(Batch batch, float x, float y, float width, float height) {
            float oldColor = batch.getPackedColor();
            float alpha = batch.getColor().a;
            Texture white = Forge.getAssets().getWhiteTexture();
            if (edge != null) {
                batch.setColor(edge.r, edge.g, edge.b, alpha);
                batch.draw(white, x, y, width, height);
                x++;
                y++;
                width -= 2;
                height -= 2;
            }
            batch.setColor(fill.r, fill.g, fill.b, alpha * fill.a);
            batch.draw(white, x, y, width, height);
            if (edge != null && height > 14) {
                batch.setColor(1, .9f, .65f, alpha * .16f);
                batch.draw(white, x, y + height - 1, width, 1);
                batch.setColor(0, 0, 0, alpha * .22f);
                batch.draw(white, x, y, width, 1);
            }
            batch.setPackedColor(oldColor);
        }
    }

    // Adventure's bitmap font doesn't contain a check mark.
    static final class CheckMark extends Actor {
        @Override
        public void draw(Batch batch, float parentAlpha) {
            float old = batch.getPackedColor();
            Texture pixel = Forge.getAssets().getWhiteTexture();
            batch.setColor(GOLD);
            batch.draw(pixel, getX(), getY(), 13, 13);
            batch.setColor(INK);
            for (int i = 0; i < 8; i++)
                batch.draw(pixel, getX() + 2 + i, getY() + 3 + Math.abs(i - 2), 2, 2);
            batch.setPackedColor(old);
        }
    }

    /** Resolve through Forge's cache while visible. It may evict a texture between visits. */
    static final class Cover extends Actor {
        private final PaperCard card;
        private final boolean full;
        private final CachedCardImage image;
        private final TextureRegion crop = new TextureRegion();

        Cover(PaperCard card, boolean full) {
            this.card = card;
            this.full = full;
            // Request missing art once, not on every draw while the download is pending.
            image = card == null ? null : new CachedCardImage(card) {
                @Override
                public void onImageFetched() {
                    ImageCache.getInstance().clear();
                }
            };
            setTouchable(Touchable.disabled);
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            if (image == null)
                return;
            Texture face = image.getImage();
            if (!(card instanceof SoulforgeCard) && (face == null || face == ImageCache.getInstance().getDefaultImage()))
                return;
            float old = batch.getPackedColor();
            batch.setColor(1, 1, 1, parentAlpha);
            var viewport = getStage().getViewport();
            float correction = ScreenAspectCorrection.widthCorrection(viewport.getWorldWidth(), viewport.getWorldHeight(),
                    viewport.getScreenWidth(), viewport.getScreenHeight());
            if (full && !(card instanceof SoulforgeCard)) {
                float scale = Math.min(getWidth() / (face.getWidth() * correction), getHeight() / face.getHeight());
                float w = scale * face.getWidth() * correction, h = scale * face.getHeight();
                batch.setColor(DARK);
                batch.draw(Forge.getAssets().getWhiteTexture(), getX(), getY(), getWidth(), getHeight());
                batch.setColor(1, 1, 1, parentAlpha);
                batch.draw(face, getX() + (getWidth() - w) / 2, getY() + (getHeight() - h) / 2, w, h);
            } else {
                FImageComplex art = CardRenderer.getCardArt(card);
                if (art != null && art != CardImageRenderer.forgeArt)
                    drawCrop(batch, art, correction);
            }
            batch.setPackedColor(old);
        }

        private void drawCrop(Batch batch, FImageComplex art, float correction) {
            float width = getWidth() / correction;
            float scale = Math.max(width / art.getWidth(), getHeight() / art.getHeight());
            int w = Math.round(width / scale), h = Math.round(getHeight() / scale);
            boolean rotate = art instanceof FRotatedImage;
            int x = Math.round((art.getWidth() - w) / 2);
            int y = Math.round((art.getHeight() - h) * .2f);
            crop.setTexture(art.getTexture());
            crop.setRegion(art.getRegionX() + (rotate ? y : x),
                    art.getRegionY() + (rotate ? x : y), rotate ? h : w, rotate ? w : h);
            if (rotate)
                batch.draw(crop, getX(), getY(), 0, 0, getWidth(), getHeight(), 1, 1, 0, true);
            else
                batch.draw(crop, getX(), getY(), getWidth(), getHeight());
        }
    }
}
