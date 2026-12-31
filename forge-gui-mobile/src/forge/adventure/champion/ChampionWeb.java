package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Screen-independent coordinates, with positive Y pointing down. Each sector has unbounded depth. */
public final class ChampionWeb {
    public static final double SECTOR = Math.PI * 2 / 5;
    public static final float CORE_RADIUS = 117;
    public record Node(SoulforgePart part, float x, float y) {
        public float distance() {
            return (float) Math.hypot(x, y);
        }
    }
    public record Link(Node from, Node to) {}

    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final List<Link> links = new ArrayList<>();
    private final Map<String, List<Link>> connections = new HashMap<>();

    private ChampionWeb() {}

    public double boundary(int color) {
        return (Math.floorMod(color, 5) + .5) * SECTOR;
    }

    /** All incident links, including long cross-color paths omitted from the overview. */
    public List<Link> connections(SoulforgePart part) {
        return connections.getOrDefault(part.name(), List.of());
    }

    public Iterable<Node> nodes() {
        return nodes.values();
    }

    public Iterable<Link> links() {
        return links;
    }

    public Node node(SoulforgePart part) {
        return nodes.get(part.name());
    }

    private void place(SoulforgePart part, float x, float y) {
        nodes.put(part.name(), new Node(part, x, y));
    }

    private void radial(SoulforgePart part, double angle, double radius) {
        place(part, (float) (Math.sin(angle) * radius), (float) (-Math.cos(angle) * radius));
    }

    private static int sector(SoulforgePart part) {
        return ChampionPart.COLORS.indexOf(part.color());
    }

    private static int depth(SoulforgePart part, Map<SoulforgePart, Integer> depths) {
        if (depths.containsKey(part)) return depths.get(part);
        int level = 1;
        if (!part.central()) {
            for (String key : part.parents()) {
                level = Math.max(level, 1 + depth(part.parent(key), depths));
            }
        }
        depths.put(part, part.central() ? 0 : level);
        return depths.get(part);
    }

    private static int side(SoulforgePart part, SoulforgePart other) {
        if (part.central() || other.central()) return 0;
        return switch ((sector(other) - sector(part) + 5) % 5) {
            case 1 -> 1;
            case 4 -> -1;
            default -> 0;
        };
    }

    /** Build from the complete catalog, even in discovery mode, so nodes don't jump after an unlock. */
    public static ChampionWeb overview(Slot slot) {
        return overview(ChampionPart.in(slot));
    }

    public static ChampionWeb cores() {
        return overview(List.of(InvocationCore.values()));
    }

    public static ChampionWeb modifiers(InvocationModifier.Slot slot) {
        return overview(InvocationModifier.parts(slot));
    }

    private static ChampionWeb overview(List<? extends SoulforgePart> parts) {
        ChampionWeb web = new ChampionWeb();
        Map<SoulforgePart, Integer> depths = new HashMap<>();
        Map<SoulforgePart, Float> order = new HashMap<>();
        int layers = 0;
        double radius = CORE_RADIUS - 45;
        List<SoulforgePart> core = new ArrayList<>();
        for (SoulforgePart part : parts) {
            if (part.central() && part.position() == null) {
                core.add(part);
            } else if (part.position() != null) {
                // Dense, interlinked branches use authored spacing. New unpositioned branches
                // can keep growing beyond them without moving the landmarks the player knows.
                var position = part.position();
                double offset = Math.toRadians(position.degrees());
                web.radial(part, (part.central() ? 0 : sector(part) * SECTOR) + offset, position.radius());
                order.put(part, (float) (2 * offset / SECTOR));
                depths.put(part, 0);
                radius = Math.max(radius, position.radius());
            }
        }
        for (SoulforgePart part : parts) {
            layers = Math.max(layers, depth(part, depths));
        }
        // A seventh icon fits inside a six-node ring. Keep the hub in the first catalog
        // position so its branches fan out without squeezing the five starting labels.
        if (core.size() >= 7) web.radial(core.remove(0), 0, 0);
        double orbit = core.size() <= 1 ? 0 : Math.max(40, 40 / Math.sin(Math.PI / core.size()));
        for (int i = 0; i < core.size(); i++) {
            web.radial(core.get(i), Math.PI * 2 * i / core.size() - Math.PI / 2, orbit);
        }
        for (int level = 1; level <= layers; level++) {
            List<List<SoulforgePart>> lanes = new ArrayList<>();
            for (int c = 0; c < 5; c++) lanes.add(new ArrayList<>());
            for (SoulforgePart part : parts) {
                if (depths.get(part) != level) continue;
                lanes.get(sector(part)).add(part);
                float bias = 0;
                int count = 0;
                int seam = 0;
                boolean longLink = false;
                for (String name : part.parents()) {
                    SoulforgePart parent = part.parent(name);
                    if (parent.color() == part.color()) {
                        bias += order.getOrDefault(parent, 0f);
                        count++;
                        if (level - depths.get(parent) >= 3) longLink = true;
                    } else {
                        seam += side(part, parent);
                    }
                }
                for (SoulforgePart child : parts) {
                    if (child.parents().contains(part.name())) seam += side(part, child);
                }
                // A shortcut back to an early prerequisite would run over the intervening chain.
                float preferred = bias / Math.max(1, count) + 2 * Math.signum(seam);
                if (seam == 0 && longLink && count > 1 && Math.abs(preferred) < .45f) {
                    preferred = preferred > 0 ? .45f : -.45f;
                }
                order.put(part, preferred);
            }
            // Grow a ring when a lane needs more room. No fixed outside radius or final tier.
            radius += 110;
            for (List<SoulforgePart> lane : lanes) {
                radius = Math.max(radius, lane.size() * 105 / SECTOR);
            }
            for (int c = 0; c < lanes.size(); c++) {
                List<SoulforgePart> lane = lanes.get(c);
                lane.sort(Comparator.comparingDouble(order::get));
                double inset = SECTOR / 2 - 52 / radius;
                double spacing = 104 / (radius * inset);
                double previous = -1 - spacing;
                for (int i = 0; i < lane.size(); i++) {
                    SoulforgePart part = lane.get(i);
                    double preferred = level == 1 ? 0 : Math.max(-1, Math.min(1, order.get(part)));
                    if (lane.size() > 1 && level <= 3 && Math.abs(order.get(part)) <= 1) {
                        preferred = (2.0 * i / (lane.size() - 1) - 1) * .72;
                    }
                    double t = Math.max(previous + spacing, Math.min(preferred, 1 - (lane.size() - i - 1) * spacing));
                    previous = t;
                    web.radial(part, c * SECTOR + t * inset, radius);
                    order.put(part, (float) t);
                }
            }
        }
        for (SoulforgePart child : parts) {
            Node to = web.node(child);
            for (String name : child.parents()) {
                Node from = web.nodes.get(name);
                Link link = new Link(from, to);
                web.connections.computeIfAbsent(name, key -> new ArrayList<>()).add(link);
                web.connections.computeIfAbsent(child.name(), key -> new ArrayList<>()).add(link);
                SoulforgePart parent = from.part;
                if (parent.color() == child.color() || (parent instanceof InvocationModifier && parent.central()
                        && to.distance() <= 320) || (side(parent, child) != 0 && child.parents().size() <= 2
                        && Math.hypot(from.x - to.x, from.y - to.y) <= (child.position() == null ? 265 : 380))) {
                    web.links.add(link);
                }
            }
        }
        return web;
    }
}
