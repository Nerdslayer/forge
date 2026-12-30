package forge.adventure.scene;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Align;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.ChampionWeb;
import forge.adventure.champion.ChampionWeb.Node;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.InvocationPart;
import forge.adventure.champion.SoulforgePart;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static forge.adventure.scene.SoulforgeSkin.*;

/** The map owns only display state. Discovery and equip checks always come from ChampionProgress. */
final class SoulforgeMap {
    private static final int[] STARTER_OFFSETS = {0, -4, 4, -8, 8};

    private static final class Camera {
        float scale, dx, dy, fit;
        SoulforgePart located;
    }

    static final class Spot {
        final SoulforgePart part;
        final boolean known;
        float x, y, radius, labelX, labelY, labelWidth;
        Spot(SoulforgePart part, boolean known) {
            this.part = part;
            this.known = known;
        }
    }

    private final Map<Slot, ChampionWeb> webs = new EnumMap<>(Slot.class);
    private final Map<Slot, Camera> views = new EnumMap<>(Slot.class);
    private final Map<String, Spot> spots = new LinkedHashMap<>();
    private ChampionProgress progress;
    private SoulforgePart equipped;
    private boolean equippedRank;
    private ChampionWeb cores;
    private Camera coreCamera;
    private final Map<InvocationModifier.Slot, Camera> modifierCameras = new EnumMap<>(InvocationModifier.Slot.class);
    private final Map<InvocationModifier.Slot, ChampionWeb> modifierWebs = new EnumMap<>(InvocationModifier.Slot.class);
    private InvocationBuild matchingSpell;
    private ChampionWeb web;
    private Camera camera;
    private boolean reveal;
    private SoulforgePart selected;
    boolean stars = true, crowns = true;
    private float spread;
    float x, y, width, height;

    void reset() {
        views.clear();
        modifierCameras.clear();
        coreCamera = null;
    }

    void update(float left, float top, float w, float h, Slot slot, ChampionPart focus, ChampionProgress unlocks,
                ChampionBuild.Pick picked, boolean debug) {
        matchingSpell = null;
        web = focus == null ? webs.computeIfAbsent(slot, ChampionWeb::overview) : ChampionWeb.focus(focus);
        camera = views.computeIfAbsent(slot, key -> new Camera());
        equipped = picked == null ? null : picked.part();
        equippedRank = picked != null && picked.mastered();
        layout(left, top, w, h, focus, unlocks, debug);
    }

    void updateCores(float left, float top, float w, float h, InvocationCore focus,
                     ChampionProgress unlocks, InvocationBuild build, boolean debug) {
        matchingSpell = null;
        if (cores == null) cores = ChampionWeb.cores();
        if (coreCamera == null) coreCamera = new Camera();
        web = focus == null ? cores : ChampionWeb.focus(focus);
        camera = coreCamera;
        equipped = build.core();
        equippedRank = build.mastered();
        layout(left, top, w, h, focus, unlocks, debug);
    }

    void updateModifiers(float left, float top, float w, float h, InvocationModifier.Slot slot, InvocationModifier focus,
                         ChampionProgress unlocks, InvocationBuild build, InvocationBuild current, boolean debug) {
        web = focus == null ? modifierWebs.computeIfAbsent(slot, ChampionWeb::modifiers) : ChampionWeb.focus(focus);
        matchingSpell = current;
        camera = modifierCameras.computeIfAbsent(slot, key -> new Camera());
        equipped = build.part(slot);
        equippedRank = equipped instanceof InvocationModifier mod && build.usesMastery(mod);
        layout(left, top, w, h, focus, unlocks, debug);
    }

    private boolean fits(SoulforgePart part) {
        return matchingSpell == null || !(part instanceof InvocationModifier mod) || matchingSpell.fits(mod);
    }

    private void layout(float left, float top, float w, float h, SoulforgePart focus,
                        ChampionProgress unlocks, boolean debug) {
        x = left;
        y = top;
        width = w;
        height = h;
        // A short modifier branch can use the width of a landscape panel without crowding its hub.
        spread = focus != null ? 1 : matchingSpell != null ? MathUtils.clamp(w / h * 1.12f, 1, 2.8f)
                : MathUtils.clamp(w / h, 1, 1.45f);
        progress = unlocks;
        reveal = debug;
        selected = focus;
        spots.clear();
        for (Node node : web.nodes()) {
            boolean known = reveal || progress.visible(node.part());
            if (known || selected != null) {
                spots.put(node.part().name(), new Spot(node.part(), known));
            }
        }
        if (selected == null && (camera.scale == 0 || (camera.scale == camera.fit && camera.dx == 0 && camera.dy == 0))) fit();
        else position();
    }

    void fit() {
        if (selected != null) return;
        float extentX = 0, extentY = 0;
        for (Node node : web.nodes()) {
            SoulforgePart part = node.part();
            // Include the next playable step, but don't zoom out for a distant multi-color hint.
            if (reveal || progress.unlocked(part) || progress.available(part)) {
                extentX = Math.max(extentX, Math.abs(node.x()) * spread + 64);
                extentY = Math.max(extentY, Math.abs(node.y()) + 72);
            }
        }
        camera.scale = camera.fit = Math.min((width - 16) / (2 * extentX), (height - 16) / (2 * extentY));
        camera.dx = camera.dy = 0;
        camera.located = null;
        position();
    }

    /** From a search or a focused branch, find the same part at a readable zoom in the full web. */
    void locate(SoulforgePart part) {
        Spot found = spot(part);
        if (selected != null || found == null || !found.known) return;
        // The tightly spaced colorless hub needs more room for the located Core's caption.
        camera.scale = Math.max(part instanceof InvocationCore && part.central() ? 1.6f : 1.03f, camera.fit);
        camera.located = part;
        position();
        pan(x + width / 2 - found.x, y + height / 2 - found.y);
    }

    int zoomPercent() {
        return Math.round(camera.scale * 100 / camera.fit);
    }

    void zoom(float factor, float anchorX, float anchorY) {
        if (selected != null) return;
        float next = MathUtils.clamp(camera.scale * factor, camera.fit * .5f, Math.max(2.2f, camera.fit * 3));
        float ratio = next / camera.scale;
        camera.dx += (anchorX - originX()) * (1 - ratio);
        camera.dy += (anchorY - originY()) * (1 - ratio);
        camera.scale = next;
        position();
    }

    void pan(float dx, float dy) {
        if (selected == null) {
            camera.dx += dx;
            camera.dy += dy;
            position();
        }
    }

    private float originX() {
        return x + width / 2 + (selected == null ? camera.dx : 0);
    }

    private float originY() {
        return y + height / 2 + (selected == null ? camera.dy : -20);
    }

    boolean contains(float px, float py) {
        return px >= x && px < x + width && py >= y && py < y + height;
    }

    private void position() {
        int central = 0;
        for (Spot spot : spots.values()) if (spot.part.central()) central++;
        for (Spot spot : spots.values()) {
            Node node = web.node(spot.part);
            if (selected == null) {
                boolean solo = central == 1 && spot.part.central();
                spot.x = originX() + (solo ? 0 : node.x() * camera.scale * (spot.part.central() ? 1 : spread));
                spot.y = originY() + (solo ? 0 : node.y() * camera.scale);
                float radius = spot.part.central() ? 29 : spot.part.parents().isEmpty() ? 37 : camera.scale < .65f ? 36 : 31;
                if (matchingSpell != null) radius = spot.part.central() ? 34 : 39;
                spot.radius = MathUtils.clamp(radius * camera.scale, 8, 53);
            } else {
                spot.x = originX() + node.x() * (width / 2 - 75);
                spot.y = originY() + node.y() * (height / 2 - 69);
                spot.radius = spot.part == selected ? 48 : Math.min(32, (height - 138) * .08f);
            }
            spot.labelWidth = 0;
        }
        // Reserve the five starting labels before filling spare space with names on outer branches.
        if (selected == null) {
            Spot located = spot(camera.located);
            if (located != null) placeLabel(located);
            for (Spot spot : spots.values()) if (spot != located && spot.part.parents().isEmpty()) placeLabel(spot);
            boolean showBranches = camera.scale >= .51f || spots.size() < 40;
            for (Spot spot : spots.values()) {
                if (spot == located || spot.part.parents().isEmpty()) continue;
                // Keep discovered Hearts legible at the five tips, even when the full web is zoomed out.
                if (showBranches || (spot.known && spot.part instanceof ChampionPart p && !p.base().discount().isEmpty())) placeLabel(spot);
            }
        } else {
            for (Spot spot : spots.values()) {
                boolean used = equipped == spot.part;
                spot.labelY = spot.y + spot.radius + (spot.part == selected || used ? 8 : 4);
                spot.labelWidth = spot.part == selected ? MathUtils.clamp(spot.part.label().length() * 13, 136, 220)
                        : Math.min(136, (width - 150) / 4 - 6);
                spot.labelX = spot.x - spot.labelWidth / 2;
            }
        }
    }

    private float labelSize() {
        return MathUtils.clamp(camera.scale * 14, matchingSpell != null ? 11 : 10, 14);
    }

    private void placeLabel(Spot spot) {
        float size = labelSize();
        float w = Math.min(148, size * (.76f * spot.part.label().length() + 1.4f));
        float gap = spot.radius + 5;
        for (int option = 0; option < 8; option++) {
            float left = spot.x - w / 2, top = spot.y + gap;
            if (option == 1 || option >= 6) top = spot.y - gap - size - 8;
            if (option == 2 || option == 3) {
                left = option == 2 ? spot.x - gap - w : spot.x + gap;
                top = spot.y - size / 2 - 4;
            }
            if (option >= 4) left += w * (option % 2 == 0 ? .34f : -.34f);
            if (place(spot, left, top, w, size + 8)) return;
        }
        // Long modifier names at the hub or screen edges sometimes need a closer caption.
        if (spot.part instanceof InvocationModifier || spot.part == camera.located) {
            float compact = size * (.64f * spot.part.label().length() + 1);
            for (int i = 0; i <= 4; i++) {
                float offset = ((i + 1) / 2) * (i % 2 == 0 ? -.23f : .23f);
                float left = spot.x + compact * (offset - .5f);
                if (place(spot, left, spot.y + gap - 2, compact, size + 8)
                        || place(spot, left, spot.y - gap - size - 6, compact, size + 8)) return;
            }
            // A fourth hub node can leave room beside the icon only at the compact width.
            for (int offset : STARTER_OFFSETS) {
                float top = spot.y - size / 2 - 4 + offset;
                if (place(spot, spot.x + gap - 2, top, compact, size + 8)
                        || place(spot, spot.x - gap + 2 - compact, top, compact, size + 8)) return;
            }
        }
        // Starters can be boxed in between the center and their own children. Try a narrower
        // caption just under the icon before dropping the label like an ordinary branch.
        if (spot.part.parents().isEmpty()) {
            float compact = size * (.64f * spot.part.label().length() + .45f);
            for (int offset : STARTER_OFFSETS) {
                if (place(spot, spot.x - compact / 2 + offset, spot.y + gap - 2, compact, size + 8)) return;
            }
            // At full zoom-out the five colorless Cores occupy the usual space below Healing.
            // Try the gaps along the sides of each colored entry before giving up its caption.
            if (spot.part instanceof InvocationCore && !spot.part.central()) {
                float h = size + 8;
                for (int shift = 0; shift <= 9; shift++) {
                    float offset = (shift % 2 == 0 ? 2 : -2) * ((shift + 1) / 2);
                    float side = spot.y + offset - h / 2;
                    if (place(spot, spot.x + gap - 3, side, compact, h)
                            || place(spot, spot.x - gap + 3 - compact, side, compact, h)
                            || place(spot, spot.x + offset - compact / 2, spot.y - gap + 3 - h, compact, h)) return;
                }
            }
        }
    }

    private boolean place(Spot spot, float left, float top, float w, float h) {
        if (!clear(spot, left, top, w, h)) return false;
        spot.labelX = left;
        spot.labelY = top;
        spot.labelWidth = w;
        return true;
    }

    private boolean clear(Spot spot, float left, float top, float w, float h) {
        if (left < x || left + w > x + width || top < y || top + h > y + height) return false;
        for (Spot other : spots.values()) {
            if (spot == other) continue;
            float r = other.radius + 4;
            if (other.x + r > left && other.x - r < left + w && other.y + r > top && other.y - r < top + h) {
                if (!(spot.part instanceof InvocationCore) || !spot.part.parents().isEmpty()) return false;
                float dx = MathUtils.clamp(other.x, left, left + w) - other.x;
                float dy = MathUtils.clamp(other.y, top, top + h) - other.y;
                if (dx * dx + dy * dy < (other.radius + 1) * (other.radius + 1)) return false;
            }
            if (other.labelWidth > 0 && other.labelX + other.labelWidth + 3 > left && other.labelX < left + w + 3
                    && other.labelY + h + 3 > top && other.labelY < top + h + 3) return false;
        }
        return true;
    }

    Spot hit(float px, float py) {
        if (!contains(px, py)) return null;
        Spot best = null;
        float distance = Float.MAX_VALUE;
        for (Spot spot : spots.values()) {
            float d = (float) Math.hypot(px - spot.x, py - spot.y);
            if (spot.known && spot.labelWidth > 0 && px >= spot.labelX && px < spot.labelX + spot.labelWidth
                    && py >= spot.labelY && py < spot.labelY + (selected == null ? labelSize() + 8 : 39)) return spot;
            if (spot.known && d < distance && d <= Math.max(17, spot.radius + 5)) {
                best = spot;
                distance = d;
            }
        }
        return best;
    }

    Spot navigate(Spot current, int dx, int dy) {
        Spot best = null;
        double score = Double.MAX_VALUE;
        float cx = current == null ? originX() : current.x;
        float cy = current == null ? originY() : current.y;
        for (Spot spot : spots.values()) {
            if (spot == current || !spot.known) continue;
            float rx = spot.x - cx, ry = spot.y - cy, projection = rx * dx + ry * dy;
            if (projection <= 0) continue;
            double cost = Math.hypot(rx, ry) + 2 * Math.abs(rx * dy - ry * dx);
            if (cost < score) {
                score = cost;
                best = spot;
            }
        }
        if (best != null && selected == null) {
            pan(MathUtils.clamp(best.x, x + 65, x + width - 65) - best.x,
                    MathUtils.clamp(best.y, y + 62, y + height - 88) - best.y);
        }
        return best == null ? current : best;
    }

    Spot spot(SoulforgePart part) {
        return part == null ? null : spots.get(part.name());
    }

    void draw(SoulforgeSkin g, Spot hover) {
        if (stars) g.sprite("sky", x, y, width, height, WHITE, 1);
        float cx = originX(), cy = originY();
        double extent = 1.35 * (Math.hypot(width, height) + Math.hypot(cx - x - width / 2, cy - y - height / 2));
        // Match the aspect of focused spokes. The overview uses circular coordinates with horizontal spread.
        float aspect = selected == null ? spread : (width - 150) / (height - 138);
        double ex = extent * Math.max(1, aspect), ey = extent * Math.max(1, 1 / aspect);
        for (int c = 0; c < 5; c++) {
            double a = web.boundary(c - 1), b = web.boundary(c);
            float x1 = cx + (float) (Math.sin(a) * ex), y1 = cy - (float) (Math.cos(a) * ey);
            g.wedge(cx, cy, x1, y1, cx + (float) (Math.sin(b) * ex), cy - (float) (Math.cos(b) * ey), TINTS[c]);
            g.line(cx, cy, x1, y1, 1.3f, FAINT, .32f);
        }
        if (selected == null) {
            float diameter = ChampionWeb.CORE_RADIUS * 2 * camera.scale;
            g.icon("halo", cx, cy, diameter * 1.6f, WHITE, .28f);
            g.icon("disc", cx, cy, diameter, 0xf8f8ff, .92f);
            g.icon("dial", cx, cy, diameter, 0x41516b, .6f);
            g.icon("ring", cx, cy, diameter * 1.025f, WHITE, 1);
        } else {
            g.icon("dial", cx, cy, 225, tint(selected.color()), .16f);
        }
        for (ChampionWeb.Link link : web.links()) {
            Spot from = spot(link.from().part()), to = spot(link.to().part());
            if (from != null && to != null) edge(g, from, to, hover);
        }
        for (Spot spot : spots.values()) {
            if (inView(spot)) node(g, spot, spot == hover);
        }
        // At low zoom adjacent nodes overlap. Keep their status badges above the whole web.
        for (Spot spot : spots.values()) {
            if (!spot.known || !inView(spot)) continue;
            float r = spot.radius, bx = spot.x + r * .72f, by = spot.y + r * .69f;
            if (spot.part == equipped) badge(g, "check", bx, by, r, MINT);
            else if (progress.ready(spot.part)) badge(g, "ready", bx, by, r, ICE);
            else if (!progress.unlocked(spot.part)) badge(g, "locked", bx, by, r, FAINT);
        }
        if (hover != null && selected == null) tooltip(g, hover);
    }

    private boolean inView(Spot spot) {
        return spot.x + 100 >= x && spot.x - 100 <= x + width && spot.y + 95 >= y && spot.y - 65 <= y + height;
    }

    private void edge(SoulforgeSkin g, Spot from, Spot to, Spot hover) {
        float dx = to.x - from.x, dy = to.y - from.y;
        float distance = (float) Math.hypot(dx, dy);
        float length = distance - from.radius - to.radius;
        if (length < 1) return;
        dx /= distance;
        dy /= distance;
        float ax = from.x + dx * from.radius, ay = from.y + dy * from.radius;
        float bx = to.x - dx * to.radius, by = to.y - dy * to.radius;
        boolean active = hover == from || hover == to || (selected == null && hover == null
                && (camera.located == from.part || camera.located == to.part));
        boolean solid = progress.unlocked(from.part);
        int color = active ? WHITE : tint(from.part == selected ? to.part.color() : from.part.color());
        float opacity = active || selected != null ? 1 : solid ? .95f : .75f;
        float thickness = active ? 3 : selected != null ? 2.5f : MathUtils.clamp(camera.scale * 3.5f, 1.4f, 3);
        g.line(ax, ay, bx, by, thickness + 2, INK, .5f);
        if (solid || active || length < 29) {
            g.line(ax, ay, bx, by, thickness, color, opacity);
        } else {
            for (float k = 0; k < length; k += 9) {
                float end = Math.min(length, k + 5);
                g.line(ax + dx * k, ay + dy * k, ax + dx * end, ay + dy * end, thickness, color, opacity);
            }
        }
        float size = Math.min(length * .72f, selected == null ? MathUtils.clamp(camera.scale * 19, 8, 19) : 19);
        g.arrow(ax + length * dx * .6f, ay + length * dy * .6f, dx, dy, size + 3, INK, 1);
        g.arrow(ax + length * dx * .6f, ay + length * dy * .6f, dx, dy, size, color, opacity);
    }

    private void node(SoulforgeSkin g, Spot spot, boolean hover) {
        SoulforgePart part = spot.part;
        boolean owned = progress.unlocked(part), ready = progress.ready(part);
        boolean used = equipped == part;
        boolean compatible = !spot.known || fits(part);
        int color = compatible || hover || part == selected ? tint(part.color()) : FAINT;
        float cx = spot.x, cy = spot.y, r = spot.radius;
        if (selected == null && camera.located == part) {
            g.icon("halo", cx, cy, r * 5.1f, GOLD, .8f);
            g.icon("fit", cx, cy, r * 3.2f, GOLD, 1);
        }
        float opacity = owned || ready || hover || part == selected || r < 17 ? 1 : .78f;
        if (matchingSpell != null && spot.known && selected == null
                && part instanceof InvocationModifier mod && matchingSpell.highlights(mod)) {
            // The thin ring in the atlas vanishes after downsampling on a fully unlocked web.
            g.icon(r < 24 ? "disc" : "ring", cx, cy, 2 * r + 10, MINT, .95f);
        }
        if (used || ready || hover || part == selected || progress.tracked() == part) {
            g.icon("halo", cx, cy, 4.6f * r, ready ? ICE : color, .78f);
        }
        if (used || part == selected) g.icon("ring", cx, cy, 2.42f * r, color, 1);
        g.icon("disc", cx, cy + 2, r * 2 + 3, INK, .85f);
        // Below one pixel the atlas outline disappears. Paint a solid rim behind small nodes.
        boolean small = r < 24;
        int rim = hover ? WHITE : ready ? ICE : color;
        if (spot.known && part instanceof InvocationCore core && core.otherColor() != 0) {
            g.icon(small ? "disc" : "ring", cx, cy, 2 * r + Math.max(6, .23f * r), tint(core.otherColor()), opacity);
        }
        if (small) g.icon("disc", cx, cy, 2 * r + 2.5f, rim, opacity);
        g.icon("node", cx, cy, 2 * r, WHITE, 1);
        if (!small) g.icon("ring", cx, cy, 2 * r + 1, rim, opacity);
        if (owned || hover) g.icon("halo", cx, cy, r * 1.95f, color, .29f);
        g.icon(spot.known ? part.icon() : "mystery", cx, cy, 1.32f * r, color, opacity);
        if (r >= 10 && spot.known) {
            if (progress.tracked() == part) badge(g, "star", cx - r * .75f, cy - r * .65f, r, GOLD);
            else if (progress.isNew(part)) badge(g, "spark", cx - r * .75f, cy - r * .65f, r, MINT);
            if (crowns && progress.mastered(part)) {
                if (r >= 15 || hover) badge(g, "master", cx, cy - r, r, GOLD);
                else g.icon("disc", cx, cy - r, 4, GOLD, 1);
            } else if (used && ready) badge(g, "ready", cx, cy - r, r, ICE);
        }
        if (selected == null && spot.labelWidth == 0) return;
        float labelY = spot.labelY;
        float size = selected == null ? labelSize() : part == selected ? 17 : 13;
        String name = spot.known ? part.label() : "Unknown";
        float limit = spot.labelWidth;
        if (selected == null) cx = spot.labelX + spot.labelWidth / 2;
        float measured = g.measure(name, size, false);
        float w = Math.min(measured + 12, limit);
        float captionSize = size * Math.min(1, (w - 7) / measured);
        g.fill(cx - w / 2, labelY, w, size + 8, INK, .96f);
        g.text(name, cx - w / 2 + 3, labelY, w - 6, size + 8, captionSize, owned || part == selected ? color : PAPER, Align.center);
        if (selected != null && part != selected) {
            boolean parent = selected.parents().contains(part.name());
            g.fill(cx - 33, labelY + size + 8, 66, 18, INK, .95f);
            g.text(parent ? "Required" : "Leads to", cx - 62, labelY + size + 9, 124, 17, 10, color, Align.center);
        }
    }

    private static void badge(SoulforgeSkin g, String icon, float cx, float cy, float r, int rgb) {
        float size = MathUtils.clamp(r * .85f, 13, 25);
        g.icon("disc", cx, cy, size, INK, 1);
        g.icon("ring", cx, cy, size, rgb, .9f);
        g.icon(icon, cx, cy, size * .71f, rgb, 1);
    }

    private void tooltip(SoulforgeSkin g, Spot hover) {
        SoulforgePart part = hover.part;
        boolean mastered = progress.mastered(part);
        boolean rank = equipped == part ? equippedRank : mastered;
        String effect = SoulforgeIndex.effect(part, rank);
        if (matchingSpell != null && part instanceof InvocationModifier mod) {
            if (matchingSpell.fits(mod)) {
                var proposal = matchingSpell.with(mod, rank);
                effect += "\n" + proposal.cost(proposal.instant()) + "  ·  " + proposal.magnitudeCalculation();
            } else effect += "\nChoose another spell to use this part.";
        }
        String status;
        if (mastered) status = rank ? "Mastered" : "Base equipped  ·  Mastered available";
        else if (!progress.available(part)) status = "Requires other parts";
        else if (progress.ready(part)) status = (progress.unlocked(part) ? "Mastery ready" : "Unlock ready")
                + "  ·  " + progress.price(part) + " shards";
        else status = progress.count(part) + " / " + progress.goal(part) + "  ·  " + progress.objectiveText(part);
        float w = 300, textWidth = w - 28;
        float statusH = g.paragraphHeight(status, textWidth, 11);
        float effectH = g.paragraphHeight(effect, textWidth, 12);
        float h = 73 + effectH + statusH;
        float left = MathUtils.clamp(hover.x - w / 2, x + 3, x + width - w - 3);
        float top = hover.y - hover.radius - h - 13;
        if (top < y + 4) top = hover.y + hover.radius + 13;
        top = Math.max(y + 4, Math.min(top, y + height - h - 4));
        int color = tint(part.color());
        g.box(left, top, w, h, INK, color);
        String name = part instanceof InvocationPart spell ? part.label() + "  ·  " + spell.stage() : part.label();
        g.heading(name, left + 14, top + 5, textWidth - 20, 30, 17, color, Align.left);
        if (rank) g.icon("master", left + w - 21, top + 20, 20, GOLD, 1);
        g.paragraph(effect, left + 14, top + 40, textWidth, effectH + 1, 12, CREAM, false);
        g.fill(left + 14, top + h - statusH - 21, textWidth, 1, color, .42f);
        g.paragraph(status, left + 14, top + h - statusH - 10, textWidth, statusH + 1, 11,
                progress.ready(part) ? ICE : PAPER, false);
    }
}
