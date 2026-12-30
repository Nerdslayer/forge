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
                SoulforgePart parent = from.part;
                if (parent.color() == child.color() || (parent instanceof InvocationModifier && parent.central()
                        && to.distance() <= 320) || (side(parent, child) != 0 && child.parents().size() <= 2
                        && Math.hypot(from.x - to.x, from.y - to.y) <= (child.position() == null ? 265 : 380))) {
                    web.links.add(new Link(from, to));
                }
            }
        }
        return web;
    }

    /** In focus coordinates the center is (0,0) and each axis extends to ±1. */
    public static ChampionWeb focus(SoulforgePart center) {
        ChampionWeb web = new ChampionWeb();
        web.place(center, 0, 0);
        List<List<SoulforgePart>> lanes = new ArrayList<>();
        for (int i = 0; i < 5; i++) lanes.add(new ArrayList<>());
        List<SoulforgePart> central = new ArrayList<>();
        List<? extends SoulforgePart> parts = center instanceof ChampionPart part
                ? ChampionPart.in(part.slot()) : center instanceof InvocationModifier mod ? InvocationModifier.parts(mod.slot)
                : List.of(InvocationCore.values());
        for (SoulforgePart other : parts) {
            if (other.parents().contains(center.name()) || center.parents().contains(other.name())) {
                if (other.central()) central.add(other);
                else lanes.get(sector(other)).add(other);
            }
        }
        // A neutral neighbor uses an otherwise free direction, with its own white rim.
        for (SoulforgePart part : central) {
            lanes.stream().min(Comparator.comparingInt(List::size)).orElseThrow().add(part);
        }
        // Space the spokes along the perimeter, not by equal angle. On the short edge of a
        // rectangular map, equal angles bunch labels together near the middle of the edge.
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < lanes.size(); i++) {
            if (!lanes.get(i).isEmpty()) order.add(i);
        }
        order.sort(Comparator.comparingInt((Integer i) -> lanes.get(i).size()).reversed());
        int[] starts = new int[5];
        int places = 14;
        while (!placeLanes(lanes, order, starts, places)) places += 2;
        for (int i : order) {
            List<SoulforgePart> lane = lanes.get(i);
            double first = spoke(starts[i], places);
            double last = spoke(starts[i] + lane.size() - 1, places);
            int previous = (i + 4) % 5;
            web.boundaries[previous] = Math.min(web.boundaries[previous], first - .1 + (i == 0 ? Math.PI * 2 : 0));
            web.boundaries[i] = Math.max(web.boundaries[i], last + .1);
            for (int j = 0; j < lane.size(); j++) {
                SoulforgePart part = lane.get(j);
                double angle = spoke(starts[i] + j, places);
                web.radial(part, angle, 1 / Math.max(Math.abs(Math.sin(angle)), Math.abs(Math.cos(angle))));
                Node selected = web.node(center), other = web.node(part);
                web.links.add(center.parents().contains(part.name()) ? new Link(other, selected) : new Link(selected, other));
            }
        }
        return web;
    }

    // Four intervals along the wide edges, three along the short ones. Keep the angle unwrapped
    // when white runs past twelve o'clock so neighboring color boundaries remain ordered.
    private static double spoke(int position, int places) {
        double offset = position * 14.0 / places;
        boolean left = offset > 7;
        double t = left ? 14 - offset : offset;
        double angle = t <= 2 ? Math.atan(t / 2) : t <= 5 ? Math.atan2(1, (3.5 - t) / 1.5)
                : Math.PI - Math.atan((7 - t) / 2);
        return left ? Math.PI * 2 - angle : angle;
    }

    private static boolean placeLanes(List<List<SoulforgePart>> lanes, List<Integer> order, int[] starts, int places) {
        for (int i : order) {
            int size = lanes.get(i).size();
            if (size > places / 2) return false;
            int ideal = (int) Math.round(i * places / 5.0 - (size - 1) / 2.0);
            boolean found = false;
            for (int attempt = 0; attempt <= places / 2; attempt++) {
                int position = ideal + (attempt % 2 == 0 ? attempt / 2 : -(attempt + 1) / 2);
                boolean fits = true;
                for (int other : order) {
                    if (other == i) break;
                    int gap = Math.floorMod(position - starts[other], places);
                    if (gap < lanes.get(other).size() || gap + size > places) {
                        fits = false;
                        break;
                    }
                }
                if (fits) {
                    starts[i] = position;
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }
}
