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
    public static final float CORE_RADIUS = 82;
    public record Node(ChampionPart part, float x, float y) {
        public float distance() {
            return (float) Math.hypot(x, y);
        }
    }
    public record Link(Node from, Node to) {}

    private final Map<String, Node> nodes = new LinkedHashMap<>();
    private final List<Link> links = new ArrayList<>();
    private final double[] boundaries = new double[5];

    private ChampionWeb() {
        for (int i = 0; i < boundaries.length; i++) boundaries[i] = (i + .5) * SECTOR;
    }

    /** Clockwise edge in radians from the top. Focus mode lends space to crowded colors. */
    public double boundary(int color) {
        return boundaries[Math.floorMod(color, boundaries.length)];
    }

    public Iterable<Node> nodes() {
        return nodes.values();
    }

    public Iterable<Link> links() {
        return links;
    }

    public Node node(ChampionPart part) {
        return nodes.get(part.name());
    }

    private void place(ChampionPart part, float x, float y) {
        nodes.put(part.name(), new Node(part, x, y));
    }

    private void radial(ChampionPart part, double angle, double radius) {
        place(part, (float) (Math.sin(angle) * radius), (float) (-Math.cos(angle) * radius));
    }

    private static int sector(ChampionPart part) {
        return ChampionPart.COLORS.indexOf(part.color());
    }

    private static int depth(ChampionPart part, Map<ChampionPart, Integer> depths) {
        if (depths.containsKey(part)) return depths.get(part);
        int level = 1;
        if (!part.central()) {
            for (String key : part.parents()) {
                level = Math.max(level, 1 + depth(ChampionPart.named(key), depths));
            }
        }
        depths.put(part, part.central() ? 0 : level);
        return depths.get(part);
    }

    private static int side(ChampionPart part, ChampionPart other) {
        if (part.central() || other.central()) return 0;
        return switch ((sector(other) - sector(part) + 5) % 5) {
            case 1 -> 1;
            case 4 -> -1;
            default -> 0;
        };
    }

    /** Build from the complete catalog, even in discovery mode, so nodes don't jump after an unlock. */
    public static ChampionWeb overview(Slot slot) {
        ChampionWeb web = new ChampionWeb();
        List<ChampionPart> parts = ChampionPart.in(slot);
        Map<ChampionPart, Integer> depths = new HashMap<>();
        Map<ChampionPart, Float> order = new HashMap<>();
        int layers = 0;
        for (ChampionPart part : parts) {
            layers = Math.max(layers, depth(part, depths));
        }
        List<ChampionPart> core = new ArrayList<>();
        for (ChampionPart part : parts) {
            if (part.central()) core.add(part);
        }
        for (int i = 0; i < core.size(); i++) {
            web.radial(core.get(i), Math.PI * 2 * i / core.size() - Math.PI / 2, core.size() == 1 ? 0 : 38);
        }
        double radius = CORE_RADIUS - 45;
        for (int level = 1; level <= layers; level++) {
            List<List<ChampionPart>> lanes = new ArrayList<>();
            for (int c = 0; c < 5; c++) lanes.add(new ArrayList<>());
            for (ChampionPart part : parts) {
                if (depths.get(part) != level) continue;
                lanes.get(sector(part)).add(part);
                float bias = 0;
                int count = 0;
                int seam = 0;
                for (String name : part.parents()) {
                    ChampionPart parent = ChampionPart.named(name);
                    if (parent.color() == part.color()) {
                        bias += order.getOrDefault(parent, 0f);
                        count++;
                    } else {
                        seam += side(part, parent);
                    }
                }
                for (ChampionPart child : parts) {
                    if (child.parents().contains(part.name())) seam += side(part, child);
                }
                order.put(part, bias / Math.max(1, count) + 2 * Math.signum(seam));
            }
            // Grow a ring when a lane needs more room. No fixed outside radius or final tier.
            radius += 110;
            for (List<ChampionPart> lane : lanes) {
                radius = Math.max(radius, lane.size() * 105 / SECTOR);
            }
            for (int c = 0; c < lanes.size(); c++) {
                List<ChampionPart> lane = lanes.get(c);
                lane.sort(Comparator.comparingDouble(order::get));
                double inset = SECTOR / 2 - 52 / radius;
                double spacing = 104 / (radius * inset);
                double previous = -1 - spacing;
                for (int i = 0; i < lane.size(); i++) {
                    ChampionPart part = lane.get(i);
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
        for (ChampionPart child : parts) {
            Node to = web.node(child);
            for (String name : child.parents()) {
                Node from = web.nodes.get(name);
                ChampionPart parent = from.part;
                if (parent.color() == child.color() || (side(parent, child) != 0 && child.parents().size() <= 2
                        && Math.hypot(from.x - to.x, from.y - to.y) <= 265)) {
                    web.links.add(new Link(from, to));
                }
            }
        }
        return web;
    }

    /** In focus coordinates the center is (0,0) and each axis extends to ±1. */
    public static ChampionWeb focus(ChampionPart center) {
        ChampionWeb web = new ChampionWeb();
        web.place(center, 0, 0);
        List<List<ChampionPart>> lanes = new ArrayList<>();
        for (int i = 0; i < 5; i++) lanes.add(new ArrayList<>());
        List<ChampionPart> central = new ArrayList<>();
        for (ChampionPart other : ChampionPart.in(center.slot())) {
            if (other.parents().contains(center.name()) || center.parents().contains(other.name())) {
                if (other.central()) central.add(other);
                else lanes.get(sector(other)).add(other);
            }
        }
        // A neutral neighbor uses an otherwise free direction, with its own white rim.
        for (ChampionPart part : central) {
            lanes.stream().min(Comparator.comparingInt(List::size)).orElseThrow().add(part);
        }
        // Work clockwise in half-steps. Place the most crowded color first. A group of four
        // can borrow a little room from an adjacent group of one without crossing its links.
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < lanes.size(); i++) {
            if (!lanes.get(i).isEmpty()) order.add(i);
        }
        order.sort(Comparator.comparingInt((Integer i) -> lanes.get(i).size()).reversed());
        int[] centers = new int[5];
        int steps = 4;
        while (!placeLanes(lanes, order, centers, steps)) steps += 2;
        double unit = SECTOR / steps;
        for (int i : order) {
            List<ChampionPart> lane = lanes.get(i);
            int first = centers[i] - lane.size() + 1;
            int last = centers[i] + lane.size() - 1;
            int previous = (i + 4) % 5;
            web.boundaries[previous] = Math.min(web.boundaries[previous],
                    (first - .75) * unit + (i == 0 ? Math.PI * 2 : 0));
            web.boundaries[i] = Math.max(web.boundaries[i], (last + .75) * unit);
            for (int j = 0; j < lane.size(); j++) {
                ChampionPart part = lane.get(j);
                double angle = (first + 2 * j) * unit;
                // Use the corners of the available rectangle as well as the middle of each edge.
                web.radial(part, angle, 1 / Math.max(Math.abs(Math.sin(angle)), Math.abs(Math.cos(angle))));
                Node selected = web.node(center), other = web.node(part);
                web.links.add(center.parents().contains(part.name()) ? new Link(other, selected) : new Link(selected, other));
            }
        }
        return web;
    }

    private static boolean placeLanes(List<List<ChampionPart>> lanes, List<Integer> order, int[] centers, int steps) {
        int circle = steps * 5;
        for (int i : order) {
            int size = lanes.get(i).size();
            if (size > steps) return false;
            boolean found = false;
            for (int attempt = 0; attempt <= steps; attempt++) {
                int position = i * steps + (attempt % 2 == 0 ? attempt / 2 : -(attempt + 1) / 2);
                boolean fits = true;
                for (int other : order) {
                    if (other == i) break;
                    int delta = Math.abs(centers[other] - position);
                    if (Math.min(delta, circle - delta) < size + lanes.get(other).size()) {
                        fits = false;
                        break;
                    }
                }
                if (fits) {
                    centers[i] = position;
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }
}
