package forge.adventure.stage;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import forge.Forge;
import forge.adventure.pointofintrest.PointOfInterest;
import forge.adventure.util.AdventureContentPacks;
import forge.adventure.util.Config;
import forge.adventure.util.Current;
import forge.adventure.world.World;
import forge.adventure.world.WorldSave;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the points of interest over an image of the world map, or over the part of the map the image shows
 */
public class MapMarkers extends Actor {
    private static final float CLEARED_BRIGHTNESS = 0.4f;

    private record Marker(PointOfInterest poi, TextureRegion region, Vector2 position, boolean dim) { }

    private final Image map;
    private final boolean greyCleared;
    private Texture greyMarkers;
    private final List<Marker> markers = new ArrayList<>();

    public MapMarkers(Image map, boolean greyCleared) {
        this.map = map;
        this.greyCleared = greyCleared;
        setTouchable(Touchable.disabled);
    }

    public void refresh() {
        markers.clear();
        World world = Current.world();
        if (greyCleared) {
            if (greyMarkers != null)
                greyMarkers.dispose();
            greyMarkers = createGreyMarkers();
        }
        for (PointOfInterest poi : world.getAllPointOfInterest()) {
            if (!AdventureContentPacks.get().available(poi.getData()))
                continue;
            boolean cleared = greyCleared && WorldSave.getCurrentSave().isPointOfInterestCleared(poi.getID());
            // Custom markers use their own texture, outside the generic marker atlas.
            if (poi.getData().minimapIconSize > 0) {
                String icon = poi.getData().minimapIcon;
                TextureRegion custom = icon == null || icon.isEmpty() ? poi.getSprite()
                        : new TextureRegion(Forge.getAssets().getTexture(Config.instance().getFile(icon)));
                markers.add(new Marker(poi, custom, world.getMiniMapPosition(poi), cleared));
                continue;
            }
            TextureRegion region = world.getMapMarker(poi);
            if (region == null)
                continue;
            if (cleared)
                region = new TextureRegion(greyMarkers, region.getRegionX(), region.getRegionY(), region.getRegionWidth(), region.getRegionHeight());
            markers.add(new Marker(poi, region, world.getMiniMapPosition(poi), false));
        }
    }

    private static Texture createGreyMarkers() {
        Pixmap pixmap = World.getMapMarkerPixmap();
        pixmap.setBlending(Pixmap.Blending.None);
        Color color = new Color();
        for (int y = 0; y < pixmap.getHeight(); y++) {
            for (int x = 0; x < pixmap.getWidth(); x++) {
                Color.rgba8888ToColor(color, pixmap.getPixel(x, y));
                float grey = (0.299f * color.r + 0.587f * color.g + 0.114f * color.b) * CLEARED_BRIGHTNESS;
                pixmap.drawPixel(x, y, Color.rgba8888(grey, grey, grey, color.a));
            }
        }
        Texture texture = new Texture(pixmap);
        pixmap.dispose();
        return texture;
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        // A parent with a culling area skips an actor whose bounds are outside it
        setBounds(map.getX(), map.getY(), map.getWidth() * map.getScaleX(), map.getHeight() * map.getScaleY());
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (!(map.getDrawable() instanceof TextureRegionDrawable drawable))
            return;
        TextureRegion view = drawable.getRegion();
        float scaleX = getWidth() / view.getRegionWidth(), scaleY = getHeight() / view.getRegionHeight();
        batch.flush();
        if (!clipBegin())
            return;
        for (Marker marker : markers) {
            int size = marker.poi.getData().minimapIconSize;
            float width = size > 0 ? size : marker.region.getRegionWidth();
            float height = size > 0 ? size : marker.region.getRegionHeight();
            float left = marker.position.x - width / 2 - view.getRegionX();
            float top = marker.position.y - height / 2 - view.getRegionY();
            if (left + width < 0 || top + height < 0 || left > view.getRegionWidth() || top > view.getRegionHeight() || !marker.poi.getActive())
                continue;
            float brightness = marker.dim ? CLEARED_BRIGHTNESS : 1f;
            batch.setColor(brightness, brightness, brightness, parentAlpha);
            batch.draw(marker.region, getX() + left * scaleX, getTop() - (top + height) * scaleY, width * scaleX, height * scaleY);
        }
        batch.setColor(Color.WHITE);
        batch.flush();
        clipEnd();
    }
}
