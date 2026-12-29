package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Position;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static forge.adventure.champion.InvocationCore.*;

/** Permanent IDs for the parts saved with each deck. Prices apply to the whole spell, never per target. */
public enum InvocationModifier implements InvocationPart {
    Split(Slot.Shape, 'C', at(45, 112), "web", change(1, -1), change(1, 0),
            "Target up to two creatures instead of one.", null, goal(Feat.MULTI_TARGET, 10, MASTERY_PRICE)),
    Amplify(Slot.Catalyst, "bolt", change(1, 1), change(1, 2), Feat.LARGE_SPELL, 15, ""),
    Glimpse(Slot.Flourish, "eye", change(0, -1), change(0, 0), Feat.SCRY, 15, "Scry 1."),

    GrandScale('C', at(74, -47), "diamond", change(3, 2), change(3, 3), "",
            goal(Feat.LARGE_SPELL, 14, 0), goal(Feat.GREAT_SPELL, 18, 9), Split),

    // White
    BattleLine('W', at(192, 0), "swords", change(0, 1), change(0, 2),
            "Instant only. Target an attacking or blocking creature.",
            goal(Feat.BLOCK, 10, 0), goal(Feat.COMBAT_TARGET, 12, 7), Split),
    HighGround('W', at(325, -2), "Bird", change(0, -1), change(0, 0),
            "Spare all creatures with flying.",
            goal(Feat.FLYER, 14, 0), goal(Feat.FLYING_HIT, 60, 8), BattleLine),
    Banish('W', at(344, 28), "cross", change(2, 0), change(1, 0),
            "Exile instead of destroying.",
            goal(Feat.BREAK_RELIC, 12, 2), goal(Feat.FOE_EXILE, 18, 10), BattleLine),
    Selective('W', at(474, 7), "Guardian", change(2, 0), change(1, 0),
            "You may spare one creature from the sweep.",
            goal(Feat.MASS_DEATH, 10, 4), goal(Feat.MASS_DEATH, 20, 12), HighGround),

    // Blue
    Curation('U', at(192, 0), "Researcher", change(1, 0), change(1, 0),
            "Choose the cards instead of drawing. Look at %d extra.",
            goal(Feat.SECOND_DRAW, 9, 0), goal(Feat.SCRY, 24, 7), Split),
    Rebuttal('U', at(337, -18), "anchor", change(0, 1), change(0, 2),
            "Counter only noncreature spells.",
            goal(Feat.STACK_TARGET, 8, 1), goal(Feat.STACK_TARGET, 20, 9), Curation),
    Sealed('U', at(469, -11), "Essence", change(2, 0), change(1, 0),
            "This spell can't be countered.",
            goal(Feat.FLASH, 30, 3), goal(Feat.SPELL_PAIR, 20, 11), Rebuttal),
    Silt('U', at(335, 27), "wave", change(1, 1), change(1, 2),
            "Replace the Core's scry with surveil, or put the rest in your graveyard.",
            goal(Feat.SELF_MILL, 30, 1), goal(Feat.SURVEIL, 18, 8), Curation),

    // Black
    Chaos('B', at(192, 9), "skull", change(1, -1), change(1, 0),
            "The opponent discards at random.",
            goal(Feat.FOE_HAND_LOSS, 9, 0), goal(Feat.BLACK_MAGIC, 26, 7), Split),
    Precision('B', at(340, 15), "eye", change(2, -1), change(1, -1),
            "You choose the nonland cards they discard.",
            goal(Feat.FOE_HAND_LOSS, 22, 3), goal(Feat.FOE_HAND_LOSS, 32, 11), Chaos),
    Salvage('B', at(388, -22), "anvil", change(1, -1), change(1, 0),
            "You can also choose artifact cards within the same limit.",
            goal(Feat.ARTIFACT, 22, 2), goal(Feat.SCRAP, 16, 9), Silt),
    GraveClaim('B', at(521, -8), "Ghostwalk", change(1, -1), change(1, 0),
            "Take a creature from any graveyard. It enters under your control.",
            goal(Feat.REVIVE, 12, 4), goal(Feat.REVIVE_WIN, 10, 12), Salvage),

    // Red
    FreeAim('R', at(192, 0), "bow", change(2, 0), change(1, 0),
            "Deal the damage to any target.",
            goal(Feat.BLAST, 18, 0), goal(Feat.BURN, 54, 7), Split),
    Volley('R', at(325, -12), "flame", change(3, 0), change(2, 0),
            "Divide the damage as you choose among any targets.",
            goal(Feat.MULTI_TARGET, 10, 2), goal(Feat.BLAST, 76, 10), FreeAim),
    Tempest('R', at(475, 3), "dragon", change(5, 0), change(4, 0),
            "Affect each eligible opposing creature without targeting.",
            goal(Feat.MASS_DEATH, 14, 7), goal(Feat.GREAT_SPELL, 30, 16), Volley, GrandScale),

    // Green and green-white
    Masquerade('G', at(212, -21), "butterfly", change(2, 0), change(1, 0),
            "Create 1/1 colorless Shapeshifters with changeling.",
            goal(Feat.TOKEN, 12, 0), goal(Feat.KIN_CAST, 26, 7), Split),
    Wayfinding('G', at(303, 27), "Explorer", change(1, -1), change(1, 0),
            "Also find nonbasic lands with a basic land type.",
            goal(Feat.RAMP, 12, 1), goal(Feat.NONBASIC, 28, 8), GrandScale),
    Lasting('G', at(340, -27), "hydra", change(2, -1), change(2, 0),
            "Use +1/+1 or -1/-1 counters. Granted abilities still expire.",
            goal(Feat.COUNTERS, 24, 2), goal(Feat.MODIFIED, 42, 10), Masquerade),
    Bloodline('G', at(348, 1), "wolf", change(2, -1), change(2, 0),
            "Affect your creatures of one chosen type without targeting.",
            goal(Feat.KIN_CAST, 25, 3), goal(Feat.KIN_ATTACK, 9, 11), Masquerade),
    Chorus('W', at(472, -31), "trumpet", change(4, 0), change(3, 0),
            "Affect all your creatures without targeting.",
            goal(Feat.PACK, 24, 6), goal(Feat.TEAM_HIT, 14, 15), Bloodline, BattleLine);

    public enum Slot { Shape, Catalyst, Flourish }

    public static final List<InvocationModifier> STARTERS = List.of(Split, Amplify, Glimpse);
    public static final List<InvocationModifier> SHAPES = Arrays.stream(values()).filter(part -> part.slot == Slot.Shape)
            .collect(Collectors.toUnmodifiableList());

    private record Goal(Feat feat, int amount, int shards) {}
    private record Change(int mana, int magnitude) {}
    private static Goal goal(Feat feat, int amount, int price) { return new Goal(feat, amount, price); }
    private static Change change(int mana, int m) { return new Change(mana, m); }
    private static Position at(int radius, int degrees) { return new Position(radius, degrees); }

    public final Slot slot;
    public final String icon;
    private final char color;
    private final Position position;
    private final String label, rule;
    private final Change base, mastered;
    private final Goal unlock, mastery;
    private final List<String> parents;

    InvocationModifier(Slot slot, String icon, Change base, Change mastered, Feat feat, int goal, String rule) {
        this(slot, 'C', at(0, 0), icon, base, mastered, rule, null, goal(feat, goal, MASTERY_PRICE));
    }

    InvocationModifier(char color, Position position, String icon, Change base, Change mastered, String rule,
                       Goal unlock, Goal mastery, InvocationModifier... parents) {
        this(Slot.Shape, color, position, icon, base, mastered, rule, unlock, mastery, parents);
    }

    InvocationModifier(Slot slot, char color, Position position, String icon, Change base, Change mastered,
                       String rule, Goal unlock, Goal mastery, InvocationModifier... parents) {
        this.slot = slot;
        this.color = color;
        this.position = position;
        this.icon = icon;
        label = name().replaceAll("([a-z])([A-Z])", "$1 $2");
        this.base = base;
        this.mastered = mastered;
        this.rule = rule;
        this.unlock = unlock;
        this.mastery = mastery;
        this.parents = Arrays.stream(parents).map(Enum::name).collect(Collectors.toUnmodifiableList());
    }

    @Override public String label() { return label; }
    @Override public char color() { return color; }
    @Override public String icon() { return icon; }
    @Override public Position position() { return position; }
    @Override public List<String> parents() { return parents; }
    @Override public InvocationModifier parent(String key) { return valueOf(key); }
    @Override public Feat feat() { return unlock == null ? mastery.feat : unlock.feat; }
    @Override public int target() { return unlock == null ? 0 : unlock.amount; }
    @Override public int price() { return unlock == null ? 0 : unlock.shards; }
    @Override public Feat objective() { return mastery.feat; }
    @Override public int goal() { return mastery.amount; }
    @Override public int masteryPrice() { return mastery.shards; }

    // Group Cores by the instruction a Shape can actually change. Do not infer from printed text.
    public boolean supports(InvocationCore core) {
        return switch (this) {
            case Amplify, Glimpse, GrandScale, Sealed -> true;
            case Split -> core.splittable;
            case BattleLine -> COMBAT.contains(core);
            case HighGround, Selective -> SWEEPS.contains(core);
            case Banish -> DESTRUCTION.contains(core);
            case Curation -> DRAW.contains(core);
            case Rebuttal -> COUNTERS.contains(core);
            case Silt -> LIBRARY.contains(core);
            case Chaos, Precision -> DISCARD.contains(core);
            case Salvage -> RECOVERY.contains(core);
            case GraveClaim -> REVIVAL.contains(core);
            case FreeAim, Volley -> DAMAGE.contains(core);
            case Tempest -> HOSTILE.contains(core);
            case Masquerade -> TOKENS.contains(core);
            case Wayfinding -> LANDS.contains(core);
            case Lasting -> STATS.contains(core);
            case Bloodline, Chorus -> FRIENDLY.contains(core);
        };
    }

    private static final Set<InvocationCore> COMBAT = EnumSet.of(Dampen, Growth, Blight, Veil, Sanctuary, Skirmish,
            Thornhide, Stampede, Rampage, Spark, ArcaneBolt, Thirst, Sunfire);
    private static final Set<InvocationCore> SWEEPS = EnumSet.of(Judgment, Plague, Wildfire, Inferno);
    private static final Set<InvocationCore> DESTRUCTION = EnumSet.of(Dissolve, Shatter, Rewild, Rupture, Squall, Execution, Judgment, Demolition);
    private static final Set<InvocationCore> DRAW = EnumSet.of(Study, Archives, Rummage, Expedition, Espionage, BloodBargain, ProfaneStudy);
    private static final Set<InvocationCore> COUNTERS = EnumSet.of(Leak, Resonance, Denial, Truce);
    private static final Set<InvocationCore> LIBRARY = EnumSet.of(Foresight, Lens, BorrowedTime, Forage, Survey, Menagerie);
    private static final Set<InvocationCore> DISCARD = EnumSet.of(Dread, Extort, Scorn);
    private static final Set<InvocationCore> RECOVERY = EnumSet.of(Rescue, Homecoming, Rekindle, Exhumation, Reclamation, Burial);
    private static final Set<InvocationCore> REVIVAL = EnumSet.of(Rescue, Homecoming, Rekindle);
    private static final Set<InvocationCore> DAMAGE = EnumSet.of(Ember, Spark, ArcaneBolt, Thirst, Sunfire);
    private static final Set<InvocationCore> HOSTILE = EnumSet.of(Dampen, Blight, Spark, ArcaneBolt, Thirst, Sunfire, Undertow, Rebound, Rebuke, Icebind);
    private static final Set<InvocationCore> TOKENS = EnumSet.of(Muster, Warren, Sprout);
    private static final Set<InvocationCore> LANDS = EnumSet.of(Compass, Trailblaze, Timberline, Expedition);
    private static final Set<InvocationCore> STATS = EnumSet.of(Growth, Blight, Thornhide, Stampede);
    private static final Set<InvocationCore> FRIENDLY = EnumSet.of(Growth, Rush, Veil, Sanctuary, Skirmish, Thornhide,
            Stampede, Rampage, Seedling, Bulwark);

    public boolean supportsSpeed(boolean instant) { return this != BattleLine || instant; }
    public int generic(boolean rank) { return (rank ? mastered : base).mana; }
    public int adjustment(boolean rank) { return (rank ? mastered : base).magnitude; }
    static int extraCards(boolean rank) { return rank ? 4 : 2; }

    public String description(boolean rank) {
        int fee = generic(rank), change = adjustment(rank);
        String effect = this == Curation ? rule.formatted(extraCards(rank)) : rule;
        return ((fee > 0 ? "+{" + fee + "}. " : "")
                + (change == 0 ? "" : (change > 0 ? "+" : "") + change + " Magnitude. ") + effect).trim();
    }
}
