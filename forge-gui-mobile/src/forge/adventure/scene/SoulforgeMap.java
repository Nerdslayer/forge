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
import forge.adventure.champion.SoulforgePart;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static forge.adventure.scene.SoulforgeSkin.*;

/** The map owns only display state. Discovery and equip checks always come from ChampionProgress. */
final class SoulforgeMap {
    private static final int[] STARTER_OFFSETS = {0, -4, 4, -8, 8};

    private static final class Camera {
        float scale, dx, dy, fit, spread, centerY;
        SoulforgePart located;
    }

    static final class Spot {
        final SoulforgePart part;
        final boolean known;
        boolean connected;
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
    float x, y, width, height;

    void reset() {
        views.clear();
        modifierCameras.clear();
        coreCamera = null;
    }

    void update(float left, float top, float w, float h, Slot slot, ChampionPart focus, ChampionProgress unlocks,
                ChampionBuild.Pick picked, boolean debug) {
        matchingSpell = null;
        web = webs.computeIfAbsent(slot, ChampionWeb::overview);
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
        web = cores;
        camera = coreCamera;
        equipped = build.core();
        equippedRank = build.mastered();
        layout(left, top, w, h, focus, unlocks, debug);
    }

    void updateModifiers(float left, float top, float w, float h, InvocationModifier.Slot slot, InvocationModifier focus,
                         ChampionProgress unlocks, InvocationBuild build, InvocationBuild current, boolean debug) {
        web = modifierWebs.computeIfAbsent(slot, ChampionWeb::modifiers);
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
        // Opening a detail panel changes the clipping area, not the coordinates of the web.
        if (camera.scale == 0) {
            camera.spread = matchingSpell != null ? MathUtils.clamp(w / h * 1.12f, 1, 2.8f)
                    : MathUtils.clamp(w / h, 1, 1.45f);
        }
        progress = unlocks;
        reveal = debug;
        boolean changed = selected != focus;
        if (changed) camera.located = null;
        selected = focus;
        spots.clear();
        for (Node node : web.nodes()) {
            SoulforgePart part = node.part();
            if (reveal || progress.visible(part)) spots.put(part.name(), new Spot(part, true));
        }
        if (selected != null) {
            for (var link : web.connections(selected)) {
                SoulforgePart other = link.from().part() == selected ? link.to().part() : link.from().part();
                // Reveal only the existence of an undiscovered neighbor, never its identity.
                spots.computeIfAbsent(other.name(), key -> new Spot(other, false)).connected = true;
            }
        }
        boolean atHome = camera.scale == camera.fit && camera.dx == 0 && camera.dy == 0;
        if (camera.scale == 0 || atHome && selected == null) {
            fit();
        } else {
            position();
            if (changed && selected != null) {
                // Keep the web still unless the detail panel would cover a connection.
                // Manual zoom and pan always take priority over fitting the neighborhood.
                if (atHome && clippedConnection()) fit();
                else keepVisible(spot(selected));
            }
        }
    }

    private boolean clippedConnection() {
        for (Spot spot : spots.values()) {
            if (spot.part != selected && !spot.connected) continue;
            float r = spot.radius + 5;
            if (!contains(spot.x - r, spot.y - r) || !contains(spot.x + r, spot.y + r)) return true;
        }
        return false;
    }

    void fit() {
        float extentX = 0, extentY = 0;
        for (Node node : web.nodes()) {
            SoulforgePart part = node.part();
            // Include the next playable step, but don't zoom out for a distant multi-color hint.
            Spot spot = spot(part);
            if (reveal || progress.unlocked(part) || progress.available(part) || selected == part
                    || spot != null && spot.connected) {
                extentX = Math.max(extentX, Math.abs(node.x()) * camera.spread + 64);
                extentY = Math.max(extentY, Math.abs(node.y()) + 72);
            }
        }
        camera.centerY = height / 2;
        camera.scale = camera.fit = Math.min((width - 16) / (2 * extentX), (height - 16) / (2 * extentY));
        camera.dx = camera.dy = 0;
        camera.located = null;
        position();
    }

    /** Center the part at a readable zoom without clearing its connections. */
    void locate(SoulforgePart part) {
        Spot found = spot(part);
        if (found == null || !found.known) return;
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
        float next = MathUtils.clamp(camera.scale * factor, camera.fit * .5f, Math.max(2.2f, camera.fit * 3));
        float ratio = next / camera.scale;
        camera.dx += (anchorX - originX()) * (1 - ratio);
        camera.dy += (anchorY - originY()) * (1 - ratio);
        camera.scale = next;
        position();
    }

    void pan(float dx, float dy) {
        camera.dx += dx;
        camera.dy += dy;
        position();
    }

    private void keepVisible(Spot target) {
        float dx = MathUtils.clamp(target.x, x + 65, x + width - 65) - target.x;
        float dy = MathUtils.clamp(target.y, y + 62, y + height - 88) - target.y;
        if (dx != 0 || dy != 0) pan(dx, dy);
    }

    private float originX() {
        return x + width / 2 + camera.dx;
    }

    private float originY() {
        return y + camera.centerY + camera.dy;
    }

    boolean contains(float px, float py) {
        return px >= x && px < x + width && py >= y && py < y + height;
    }

    private void position() {
        int central = 0;
        for (Spot spot : spots.values()) if (spot.known && spot.part.central()) central++;
        for (Spot spot : spots.values()) {
            Node node = web.node(spot.part);
            boolean solo = central == 1 && spot.known && spot.part.central();
            spot.x = originX() + (solo ? 0 : node.x() * camera.scale * (spot.part.central() ? 1 : camera.spread));
            spot.y = originY() + (solo ? 0 : node.y() * camera.scale);
            float radius = spot.part.central() ? 29 : spot.part.parents().isEmpty() ? 37 : camera.scale < .65f ? 36 : 31;
            if (matchingSpell != null) radius = spot.part.central() ? 34 : 39;
            spot.radius = MathUtils.clamp(radius * camera.scale, 8, 53);
            spot.labelWidth = 0;
        }
        Spot priority = spot(selected != null ? selected : camera.located);
        if (priority != null) placeLabel(priority);
        for (Spot spot : spots.values()) {
            if (spot.known && spot != priority && (spot.connected || spot.part.parents().isEmpty())) placeLabel(spot);
        }
        boolean showBranches = camera.scale >= .51f || spots.size() < 40;
        for (Spot spot : spots.values()) {
            if (!spot.known || spot == priority || spot.connected || spot.part.parents().isEmpty()) continue;
            if (showBranches || (spot.part instanceof ChampionPart p && !p.base().discount().isEmpty())) placeLabel(spot);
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
        if (spot.part instanceof InvocationModifier || spot.part == camera.located || spot.part == selected) {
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
                    && py >= spot.labelY && py < spot.labelY + labelSize() + 8) return spot;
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
        if (best != null) keepVisible(best);
        return best == null ? current : best;
    }

    Spot spot(SoulforgePart part) {
        return part == null ? null : spots.get(part.name());
    }

    void draw(SoulforgeSkin g, Spot hover) {
        if (stars) g.sprite("sky", x, y, width, height, WHITE, 1);
        float cx = originX(), cy = originY();
        double extent = 1.35 * (Math.hypot(width, height) + Math.hypot(cx - x - width / 2, cy - y - height / 2));
        float aspect = camera.spread;
        double ex = extent * Math.max(1, aspect), ey = extent * Math.max(1, 1 / aspect);
        for (int c = 0; c < 5; c++) {
            double a = web.boundary(c - 1), b = web.boundary(c);
            float x1 = cx + (float) (Math.sin(a) * ex), y1 = cy - (float) (Math.cos(a) * ey);
            g.wedge(cx, cy, x1, y1, cx + (float) (Math.sin(b) * ex), cy - (float) (Math.cos(b) * ey), TINTS[c]);
            g.line(cx, cy, x1, y1, 1.3f, FAINT, .32f);
        }
        float diameter = ChampionWeb.CORE_RADIUS * 2 * camera.scale;
        g.icon("halo", cx, cy, diameter * 1.6f, WHITE, .28f);
        g.icon("disc", cx, cy, diameter, 0xf8f8ff, .92f);
        g.icon("dial", cx, cy, diameter, 0x41516b, .6f);
        g.icon("ring", cx, cy, diameter * 1.025f, WHITE, 1);
        for (ChampionWeb.Link link : web.links()) {
            Spot from = spot(link.from().part()), to = spot(link.to().part());
            if (from != null && to != null && from.known && to.known && from.part != selected && to.part != selected)
                edge(g, from, to, selected == null && (hover == from || hover == to || hover == null
                        && (camera.located == from.part || camera.located == to.part)));
        }
        // Highlight the complete neighborhood last, including omitted cross-color links.
        if (selected != null) {
            for (var link : web.connections(selected)) edge(g, spot(link.from().part()), spot(link.to().part()), true);
        }
        for (Spot spot : spots.values()) {
            if (inView(spot)) node(g, spot, spot == hover);
        }
        // At low zoom adjacent nodes overlap. Keep their status badges above the whole web.
        for (Spot spot : spots.values()) {
            if (!spot.known || !inView(spot)) continue;
            float r = spot.radius, bx = spot.x + r * .72f, by = spot.y + r * .69f;
            if (progress.tracked() == spot.part) badge(g, "star", spot.x - r * .75f, spot.y - r * .65f, r, GOLD);
            else if (progress.isNew(spot.part)) badge(g, "spark", spot.x - r * .75f, spot.y - r * .65f, r, MINT);
            if (spot.part == equipped) badge(g, "check", bx, by, r, MINT);
            else if (progress.ready(spot.part)) badge(g, "ready", bx, by, r, ICE);
            else if (!progress.unlocked(spot.part)) badge(g, "locked", bx, by, r, FAINT);
        }
        if (hover != null && hover.part != selected) tooltip(g, hover);
    }

    private boolean inView(Spot spot) {
        return spot.x + 100 >= x && spot.x - 100 <= x + width && spot.y + 95 >= y && spot.y - 65 <= y + height;
    }

    private void edge(SoulforgeSkin g, Spot from, Spot to, boolean active) {
        float dx = to.x - from.x, dy = to.y - from.y;
        float distance = (float) Math.hypot(dx, dy);
        float length = distance - from.radius - to.radius;
        if (length < 1) return;
        dx /= distance;
        dy /= distance;
        float ax = from.x + dx * from.radius, ay = from.y + dy * from.radius;
        float bx = to.x - dx * to.radius, by = to.y - dy * to.radius;
        boolean solid = progress.unlocked(from.part);
        int color = active ? WHITE : tint(from.part.color());
        float opacity = active ? 1 : selected != null ? .28f : solid ? .95f : .75f;
        float thickness = active ? 3 : MathUtils.clamp(camera.scale * 3.5f, 1.4f, 3);
        g.line(ax, ay, bx, by, thickness + 2, INK, active ? .9f : opacity * .5f);
        if (solid || active || length < 29) {
            g.line(ax, ay, bx, by, thickness, color, opacity);
        } else {
            for (float k = 0; k < length; k += 9) {
                float end = Math.min(length, k + 5);
                g.line(ax + dx * k, ay + dy * k, ax + dx * end, ay + dy * end, thickness, color, opacity);
            }
        }
        float size = Math.min(length * .72f, active ? 19 : MathUtils.clamp(camera.scale * 19, 8, 19));
        g.arrow(ax + length * dx * .6f, ay + length * dy * .6f, dx, dy, size + 3, INK, opacity);
        g.arrow(ax + length * dx * .6f, ay + length * dy * .6f, dx, dy, size, color, opacity);
    }

    private void node(SoulforgeSkin g, Spot spot, boolean hover) {
        SoulforgePart part = spot.part;
        boolean owned = progress.unlocked(part), ready = progress.ready(part);
        boolean used = equipped == part;
        boolean compatible = !spot.known || fits(part);
        int color = compatible || hover || part == selected ? tint(part.color()) : FAINT;
        float cx = spot.x, cy = spot.y, r = spot.radius;
        if (selected == part || selected == null && camera.located == part) {
            g.icon("halo", cx, cy, r * 5.1f, GOLD, .8f);
            g.icon("fit", cx, cy, r * 3.2f, GOLD, 1);
        }
        float opacity = owned || ready || hover || part == selected || r < 17 ? 1 : .78f;
        if (matchingSpell != null && spot.known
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
        int rim = selected == part ? GOLD : hover || spot.connected ? WHITE : ready ? ICE : color;
        if (spot.known && part instanceof InvocationCore core && core.otherColor() != 0) {
            g.icon(small ? "disc" : "ring", cx, cy, 2 * r + Math.max(6, .23f * r), tint(core.otherColor()), opacity);
        }
        if (spot.connected) {
            // Leave a visible endpoint where a long line runs through unrelated nodes.
            g.icon("disc", cx, cy, 2 * r + 6, WHITE, .95f);
            g.icon("disc", cx, cy, 2 * r + 3, INK, 1);
        } else if (small) g.icon("disc", cx, cy, 2 * r + 2.5f, rim, opacity);
        g.icon("node", cx, cy, 2 * r, WHITE, 1);
        if (!small) g.icon("ring", cx, cy, 2 * r + 1, rim, opacity);
        if (owned || hover) g.icon("halo", cx, cy, r * 1.95f, color, .29f);
        g.icon(spot.known ? part.icon() : "mystery", cx, cy, 1.32f * r, color, opacity);
        if (r >= 10 && spot.known) {
            if (crowns && progress.mastered(part)) {
                if (r >= 15 || hover) badge(g, "master", cx, cy - r, r, GOLD);
                else g.icon("disc", cx, cy - r, 4, GOLD, 1);
            } else if (used && ready) badge(g, "ready", cx, cy - r, r, ICE);
        }
        if (spot.labelWidth == 0) return;
        float labelY = spot.labelY;
        float size = labelSize();
        String name = part.label();
        float limit = spot.labelWidth;
        cx = spot.labelX + spot.labelWidth / 2;
        float measured = g.measure(name, size, false);
        float w = Math.min(measured + 12, limit);
        float captionSize = size * Math.min(1, (w - 7) / measured);
        g.fill(cx - w / 2, labelY, w, size + 8, INK, .96f);
        g.text(name, cx - w / 2 + 3, labelY, w - 6, size + 8, captionSize, owned || part == selected ? color : PAPER, Align.center);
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
        String name = part.label() + "  ·  " + part.stage();
        g.heading(name, left + 14, top + 5, textWidth - 20, 30, 17, color, Align.left);
        if (rank) g.icon("master", left + w - 21, top + 20, 20, GOLD, 1);
        g.paragraph(effect, left + 14, top + 40, textWidth, effectH + 1, 12, CREAM, false);
        g.fill(left + 14, top + h - statusH - 21, textWidth, 1, color, .42f);
        g.paragraph(status, left + 14, top + h - statusH - 10, textWidth, statusH + 1, 11,
                progress.ready(part) ? ICE : PAPER, false);
    }
}
