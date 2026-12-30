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
    Split(Slot.Shape, 'C', at(45, 112), "web", change(2, -1), change(1, -1),
            "Choose up to two legal targets. Draw and life changes happen once.", null, goal(Feat.MULTI_PERMANENT, 10, MASTERY_PRICE)),
    Amplify(Slot.Catalyst, 'C', at(0, 0), "bolt", change(1, 1), change(1, 2),
            null, goal(Feat.LARGE_SPELL, 15, MASTERY_PRICE)),
    Glimpse(Slot.Flourish, 'C', at(13, 144), "eye", change(0, -1), change(0, 0),
            null, goal(Feat.SCRY, 15, MASTERY_PRICE)),

    GrandScale('C', at(74, -47), "diamond", change(2, 2), change(2, 3), "",
            goal(Feat.LARGE_SPELL, 14, 0), goal(Feat.GREAT_SPELL, 18, 9), Split),

    // White
    BattleLine('W', at(192, 0), "swords", change(0, 1), change(0, 2),
            "Instant only. Each creature targeted by the Core must be attacking or blocking.",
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
            "Replace the Core's draw. Look at that many cards plus %d, take the original number and put the rest on the bottom in any order.",
            goal(Feat.SECOND_DRAW, 9, 0), goal(Feat.SCRY, 24, 7), Split),
    Rebuttal('U', at(337, -18), "anchor", change(0, 1), change(0, 2),
            "Counter only noncreature spells.",
            goal(Feat.STACK_TARGET, 8, 1), goal(Feat.STACK_TARGET, 20, 9), Curation),
    Sealed('U', at(469, -11), "Essence", change(1, 0), change(0, 0),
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
    Salvage('B', at(388, -22), "anvil", change(0, -2), change(0, -1),
            "You can also choose artifact cards within the same limit.",
            goal(Feat.ARTIFACT, 22, 2), goal(Feat.SCRAP, 16, 9), Silt),
    GraveClaim('B', at(521, -8), "Ghostwalk", change(1, -1), change(-1, "B", 0),
            "Take a creature from any graveyard. It enters under your control.",
            goal(Feat.REVIVE, 12, 4), goal(Feat.REVIVE_WIN, 10, 12), Salvage),

    // Red
    FreeAim('R', at(192, 0), "bow", change(1, 0), change(0, 0),
            "Deal the damage to any target.",
            goal(Feat.BLAST, 18, 0), goal(Feat.BURN, 54, 7), Split),
    Volley('R', at(325, -12), "flame", change(2, 0), change(1, 0),
            "Divide the damage as you choose among any targets.",
            goal(Feat.MULTI_TARGET, 10, 2), goal(Feat.BLAST, 76, 10), FreeAim),
    Tempest('R', at(475, 3), "dragon", change(4, 0), change(3, 0),
            "Affect each eligible opposing creature without targeting.",
            goal(Feat.MASS_DEATH, 14, 7), goal(Feat.GREAT_SPELL, 30, 16), Volley, GrandScale),

    // Green and green-white
    Masquerade('G', at(212, -21), "butterfly", change(1, 0), change(0, 0),
            "The Core creates colorless Shapeshifters with changeling. Keep their size, counters and abilities.",
            goal(Feat.TOKEN, 12, 0), goal(Feat.KIN_CAST, 26, 7), Split),
    Wayfinding('G', at(303, 27), "Explorer", change(0, -1), change(-1, "G", 0),
            "Also find nonbasic lands with a basic land type.",
            goal(Feat.RAMP, 12, 1), goal(Feat.NONBASIC, 28, 8), GrandScale),
    Lasting('G', at(340, -27), "hydra", change(2, -1), change(1, -1),
            "Use +1/+1 or -1/-1 counters. Granted abilities still expire.",
            goal(Feat.COUNTERS, 24, 2), goal(Feat.MODIFIED, 42, 10), Masquerade),
    Bloodline('G', at(348, 1), "wolf", change(2, -1), change(1, -1),
            "Affect your creatures of one chosen type without targeting.",
            goal(Feat.KIN_CAST, 25, 3), goal(Feat.KIN_ATTACK, 9, 11), Masquerade),
    Chorus('W', at(472, -31), "trumpet", change(4, 0), change(3, 0),
            "Affect all your creatures without targeting.",
            goal(Feat.PACK, 24, 6), goal(Feat.TEAM_HIT, 14, 15), Bloodline, BattleLine),

    Runeweave('W', at(501, -14), "diamond", change(1, "W", 0), change(-1, "W", 0),
            "Also allow enchantments when the Core finds cards for your hand. Keep all other limits.",
            goal(Feat.ENCHANTMENT, 18, 2), goal(Feat.ENCHANTMENT_WIN, 5, 10), Wayfinding),
    Levy('W', at(320, -29), "trumpet", change(-1, 0), change(-1, 1),
            "Apply the Core's team bonuses only to creature tokens you control.",
            goal(Feat.TOKEN_ATTACK, 24, 2), goal(Feat.KIN_ATTACK, 8, 10), Masquerade),
    Casework('U', at(316, -2), "search", change(1, "U", 0), change(-1, "U", 0),
            "Instead of gaining life from the Core, investigate once per three life, rounded down.",
            goal(Feat.ARTIFACT_TOKEN, 15, 2), goal(Feat.HEAL, 30, 10), Curation),
    TwinTide('U', at(427, 8), "wave", change(0, -1), change(0, 0),
            "Each player mills the Core's stated amount. Other instructions stay with the original player.",
            goal(Feat.SELF_MILL, 36, 2), goal(Feat.MILL, 60, 10), Curation),
    Resonator('U', at(494, -28), "bolt", change(1, 0), change(0, 0),
            "Also target activated or triggered abilities. Apply any mana value limit to the source.",
            goal(Feat.STACK_TARGET, 24, 5), goal(Feat.TAP_ABILITY, 28, 14), Rebuttal),
    Deepwater('U', at(474, 30), "fin", change(1, "U", 0), change(0, "U", 0),
            "Put creatures on the bottom of their owners' libraries in a random order instead of returning them to hand.",
            goal(Feat.COMBAT_TARGET, 20, 5), goal(Feat.LARGE_BLOCK, 30, 14), Silt),
    Ransom('R', at(448, -25), "shard", change(1, "R", -1), change(0, "R", 0),
            "You may exile one card discarded or sacrificed this way from an opponent's graveyard. "
                    + "You may play it while it remains exiled, spending mana as though it were any color.",
            goal(Feat.FOE_HAND_LOSS, 30, 5), goal(Feat.EXILE_CAST, 30, 14), Precision, FreeAim),
    Lattice('C', at(89, -141), "anvil", change(1, 0), change(0, 0),
            "The Core's creature tokens are also artifacts.",
            goal(Feat.ARTIFACT, 22, 2), goal(Feat.SCRAP, 20, 10), Masquerade),

    // Catalysts. The printed cost and Magnitude are fixed when assembling the spell.
    // InvocationCatalyst compiles the additional payments, casting discounts and reuse rules.
    Condense(Slot.Catalyst, 'C', at(76, -54), "diamond", change(-2, -3), change(-2, -2),
            goal(Feat.LARGE_SPELL, 20, 1), goal(Feat.GREAT_SPELL, 18, 9), Amplify),
    Streamline(Slot.Catalyst, 'C', at(99, 41), "Essence", change(-1, -1), change(-1, 0),
            goal(Feat.SPELL_PAIR, 24, 5), goal(Feat.SPELL_CHAIN, 18, 14), Condense),

    Contingency(Slot.Catalyst, 'C', at(86, 96), "anchor", change(0, 0), change(0, 0),
            goal(Feat.HAND_LOSS, 15, 2), goal(Feat.SECOND_DRAW, 20, 9), Amplify),

    Blessing(Slot.Catalyst, 'W', at(202, 0), "cross", change(0, 0), change(0, 0),
            goal(Feat.HEAL, 10, 0), goal(Feat.LIFE_WIN, 7, 6), Amplify),
    Choir(Slot.Catalyst, 'W', at(344, -17), "trumpet", change(1, 0), change(0, 0),
            goal(Feat.PACK, 12, 1), goal(Feat.CONVOKE, 30, 9), Blessing),
    VotiveRite(Slot.Catalyst, 'W', at(344, 17), "Guardian", change(0, 1), change(0, 2),
            goal(Feat.TAP_ABILITY, 16, 1), goal(Feat.VIGILANCE, 28, 9), Blessing),
    Afterglow(Slot.Catalyst, 'W', at(484, 16), "Angel", change(2, -1), change(1, 0),
            goal(Feat.EXILE_CAST, 15, 4), goal(Feat.WHITE_MAGIC, 42, 13), VotiveRite),
    DawnPrism(Slot.Catalyst, 'W', at(620, 0), "diamond", change(0, -1), change(0, 0),
            goal(Feat.DEVOTION_WHITE, 12, 9), goal(Feat.DOUBLE_WHITE, 45, 18), Choir, Afterglow),

    Flow(Slot.Catalyst, 'U', at(202, 0), "wave", change(0, 0), change(0, 0),
            goal(Feat.SECOND_DRAW, 8, 0), goal(Feat.EXTRA_DRAW, 32, 7), Amplify),
    Ingenuity(Slot.Catalyst, 'U', at(344, -17), "anvil", change(1, 1), change(0, 1),
            goal(Feat.ARTIFACT, 18, 1), goal(Feat.IMPROVISE, 30, 9), Flow),
    MnemonicEcho(Slot.Catalyst, 'U', at(344, 17), "Researcher", change(0, 0), change(0, 0),
            goal(Feat.SELF_MILL, 40, 3), goal(Feat.GRAVE_CAST, 24, 12), Flow),
    Refrain(Slot.Catalyst, 'U', at(484, 16), "owl", change(0, 0), change(0, 0),
            goal(Feat.HAND_WIN, 10, 5), goal(Feat.FLASH, 45, 14), MnemonicEcho),
    TidePrism(Slot.Catalyst, 'U', at(620, 0), "diamond", change(0, -1), change(0, 0),
            goal(Feat.DEVOTION_BLUE, 12, 9), goal(Feat.DOUBLE_BLUE, 45, 18), Ingenuity, Refrain),

    DeathKnell(Slot.Catalyst, 'B', at(200, 0), "skull", change(0, 0), change(0, 0),
            goal(Feat.DEATH, 14, 0), goal(Feat.FOE_DEATH, 32, 7), Amplify),
    BuriedFuel(Slot.Catalyst, 'B', at(344, -17), "scythe", change(1, 0), change(0, 0),
            goal(Feat.SELF_MILL, 32, 1), goal(Feat.DELVE, 30, 9), DeathKnell),
    BloodInk(Slot.Catalyst, 'B', at(344, 17), "bat", change(0, 1), change(0, 2),
            goal(Feat.OWN_LIFE_LOSS, 20, 2), goal(Feat.BLACK_MAGIC, 32, 10), DeathKnell),
    Offering(Slot.Catalyst, 'B', at(484, 16), "fang", change(-1, 1), change(-2, 2),
            goal(Feat.SACRIFICE, 24, 5), goal(Feat.REVIVE, 24, 14), BloodInk),
    DuskPrism(Slot.Catalyst, 'B', at(620, 0), "diamond", change(0, -1), change(0, 0),
            goal(Feat.DEVOTION_BLACK, 12, 9), goal(Feat.DOUBLE_BLACK, 45, 18), BuriedFuel, Offering),

    Warpath(Slot.Catalyst, 'R', at(202, 0), "swords", change(0, 0), change(0, 0),
            goal(Feat.ATTACK, 24, 0), goal(Feat.TEAM_HIT, 8, 7), Amplify),
    Kindling(Slot.Catalyst, 'R', at(344, -17), "flame", change(0, 2), change(0, 3),
            goal(Feat.HAND_LOSS, 14, 1), goal(Feat.SECOND_DRAW, 25, 9), Warpath),
    Overcharge(Slot.Catalyst, 'R', at(344, 17), "bolt", change(0, "R", 2), change(0, "R", 3),
            goal(Feat.BURN, 40, 2), goal(Feat.BLAST, 75, 11), Warpath),
    ChainReaction(Slot.Catalyst, 'R', at(484, 16), "dragon", change(0, 0), change(0, 0),
            goal(Feat.SPELL_PAIR, 20, 5), goal(Feat.SPELL_CHAIN, 16, 14), Overcharge),
    FlamePrism(Slot.Catalyst, 'R', at(620, 0), "diamond", change(0, -1), change(0, 0),
            goal(Feat.DEVOTION_RED, 12, 9), goal(Feat.DOUBLE_RED, 45, 18), Kindling, ChainReaction),
    Stormcall(Slot.Catalyst, 'R', at(620, 20), "spark", change(2, "R", -1), change(1, "R", -1),
            goal(Feat.TENTH_SPELL, 30, 9), goal(Feat.STORM, 30, 18), ChainReaction),

    Instinct(Slot.Catalyst, 'G', at(202, 0), "wolf", change(0, 0), change(0, 0),
            goal(Feat.MIGHT, 12, 0), goal(Feat.LARGE_ATTACK, 24, 7), Amplify),
    Uproot(Slot.Catalyst, 'G', at(344, -17), "Explorer", change(-1, 1), change(-1, 2),
            goal(Feat.SECOND_LAND, 12, 2), goal(Feat.RAMP, 24, 10), Instinct),
    Canopy(Slot.Catalyst, 'G', at(344, 17), "leaf", change(0, 0), change(0, 0),
            goal(Feat.LAND, 60, 2), goal(Feat.LAND_WIN, 10, 10), Instinct),
    DeepRoots(Slot.Catalyst, 'G', at(484, 16), "hydra", change(2, 0), change(1, 0),
            goal(Feat.RECOVER, 18, 5), goal(Feat.GRAVE_CAST, 30, 14), Canopy),
    GrovePrism(Slot.Catalyst, 'G', at(620, 0), "diamond", change(0, -1), change(0, 0),
            goal(Feat.DEVOTION_GREEN, 12, 9), goal(Feat.DOUBLE_GREEN, 45, 18), Uproot, DeepRoots),

    // Flourishes. The branch color indicates the theme. Only explicit mana symbols add colors.
    Crescendo(Slot.Flourish, 'C', at(86, -36), "diamond", change(2, 1), change(1, 2),
            goal(Feat.LARGE_SPELL, 24, 5), goal(Feat.GREAT_SPELL, 30, 14), Glimpse),

    Grace(Slot.Flourish, 'W', at(202, 0), "cross", change(0, -1), change(0, 0),
            goal(Feat.LIFE, 20, 0), goal(Feat.HEAL, 18, 5), Glimpse),
    Escort(Slot.Flourish, 'W', at(339, -17), "Guardian", change(0, "W", -1), change(0, "W", 0),
            goal(Feat.TOKEN, 9, 0), goal(Feat.TOKEN_ATTACK, 22, 7), Grace),
    SpiritBell(Slot.Flourish, 'W', at(477, -23), "Angel", change(1, "W", -1), change(0, "W", 0),
            goal(Feat.FLYER, 16, 2), goal(Feat.FLYING_HIT, 65, 8), Escort),
    Reveille(Slot.Flourish, 'W', at(339, 17), "horn", change(0, "W", 0), change(-1, "W", 0),
            goal(Feat.BLOCK, 12, 0), goal(Feat.VIGILANCE, 22, 8), Grace),
    Standard(Slot.Flourish, 'W', at(493, 2), "trumpet", change(1, "W", -1), change(0, "W", 0),
            goal(Feat.PACK, 16, 4), goal(Feat.TEAM_HIT, 14, 12), Escort, Reveille),

    Evidence(Slot.Flourish, 'U', at(202, 0), "search", change(1, -1), change(1, 0),
            goal(Feat.NONCREATURE, 12, 0), goal(Feat.ARTIFACT_TOKEN, 14, 6), Glimpse),
    Exchange(Slot.Flourish, 'U', at(339, -17), "Researcher", change(0, "U", -1), change(0, "U", 0),
            goal(Feat.EXTRA_DRAW, 12, 0), goal(Feat.HAND_LOSS, 18, 7), Evidence),
    Insight(Slot.Flourish, 'U', at(477, -15), "owl", change(1, "U", 0), change(-1, "UU", 0),
            goal(Feat.SECOND_DRAW, 16, 3), goal(Feat.SPELL_PAIR, 24, 11), Exchange),
    Riptide(Slot.Flourish, 'U', at(339, 17), "wave", change(0, "U", 0), change(-1, "U", 0),
            goal(Feat.MILL, 32, 0), goal(Feat.MILL, 90, 8), Evidence),

    GraveDust(Slot.Flourish, 'B', at(202, 0), "skull", change(0, -1), change(0, 0),
            goal(Feat.SELF_MILL, 12, 0), goal(Feat.GRAVE_CAST, 10, 7), Glimpse),
    Sift(Slot.Flourish, 'U', at(477, 26), "fin", change(0, "U", 0), change(-1, "U", 0),
            goal(Feat.SCRY, 16, 1), goal(Feat.SURVEIL, 16, 9), Riptide, GraveDust),
    Gravewind(Slot.Flourish, 'B', at(390, -29), "Ghostwalk", change(1, "B", 0), change(0, "B", 0),
            goal(Feat.MILL, 40, 2), goal(Feat.FOE_EXILE, 16, 9), GraveDust),
    BloodPrice(Slot.Flourish, 'B', at(349, -11), "bat", change(0, "B", -1), change(0, "B", -1),
            goal(Feat.OWN_LIFE_LOSS, 18, 1), goal(Feat.EXTRA_DRAW, 32, 9), GraveDust),
    Toll(Slot.Flourish, 'B', at(477, -13), "Ghostwalk", change(2, "B", -1), change(1, "B", 0),
            goal(Feat.FOE_HAND_LOSS, 18, 4), goal(Feat.FOE_HAND_LOSS, 32, 12), BloodPrice),
    Pallbearer(Slot.Flourish, 'B', at(339, 17), "scythe", change(1, "B", 0), change(1, "B", 0),
            goal(Feat.DEATH, 25, 1), goal(Feat.REVIVE, 13, 9), GraveDust),
    Virulence(Slot.Flourish, 'B', at(477, 18), "fang", change(1, "B", 0), change(0, "B", 0),
            goal(Feat.POISON, 14, 2), goal(Feat.POISON, 36, 10), Pallbearer),

    Cinders(Slot.Flourish, 'R', at(202, 0), "flame", change(0, "R", 0), change(0, "R", 0),
            goal(Feat.BURN, 20, 0), goal(Feat.BURN, 55, 6), Glimpse),
    Crossfire(Slot.Flourish, 'R', at(381, -27), "bow", change(1, "R", -1), change(0, "R", -1),
            goal(Feat.BLAST, 36, 3), goal(Feat.MASS_DEATH, 18, 11), Cinders),
    Spoils(Slot.Flourish, 'R', at(350, 23), "shard", change(0, "R", -1), change(0, "R", 0),
            goal(Feat.ARTIFACT_TOKEN, 10, 1), goal(Feat.SCRAP, 25, 9), Cinders),
    Flashpoint(Slot.Flourish, 'R', at(486, 20), "spark", change(0, "R", -1), change(0, "R", 0),
            goal(Feat.SPELL_PAIR, 14, 2), goal(Feat.EXILE_CAST, 22, 10), Spoils),
    WarDrums(Slot.Flourish, 'R', at(345, -2), "Fast", change(0, "R", -1), change(-1, "R", 0),
            goal(Feat.HASTE, 14, 2), goal(Feat.NEW_ATTACK, 26, 10), Cinders),

    Provisions(Slot.Flourish, 'G', at(202, 0), "leaf", change(0, -2), change(0, -1),
            goal(Feat.LAND, 26, 0), goal(Feat.SCRAP, 14, 6), Glimpse),
    Scouting(Slot.Flourish, 'G', at(342, -8), "Explorer", change(1, "G", 0), change(0, "G", 0),
            goal(Feat.SECOND_LAND, 8, 1), goal(Feat.RAMP, 18, 9), Provisions),
    Pathbreaker(Slot.Flourish, 'G', at(339, 17), "Trample", change(0, "G", -1), change(-1, "G", 0),
            goal(Feat.MIGHT, 14, 0), goal(Feat.TRAMPLE, 55, 7), Provisions),
    Propagation(Slot.Flourish, 'G', at(470, -26), "hydra", change(1, "G", 0), change(0, "G", 0),
            goal(Feat.COUNTERS, 36, 4), goal(Feat.MODIFIED, 48, 12), Scouting),
    SiegeDrill(Slot.Flourish, 'G', at(325, -23), "Guardian", change(0, "G", -1), change(-1, "G", 0),
            goal(Feat.TOUGH_BLOCK, 14, 2), goal(Feat.DEFENDER, 20, 9), Provisions),
    EchoingLife(Slot.Flourish, 'G', at(477, 26), "butterfly", change(2, "G", 0), change(1, "G", 0),
            goal(Feat.TOKEN, 36, 5), goal(Feat.TOKEN_ATTACK, 60, 13), Pathbreaker, Escort);

    public enum Slot {
        Shape, Catalyst, Flourish;

        public String title() {
            return this == Flourish ? "Flourishes" : name() + "s";
        }
    }

    public static final List<InvocationModifier> STARTERS = List.of(Split, Amplify, Glimpse);
    public static final List<InvocationModifier> SHAPES = in(Slot.Shape);
    public static final List<InvocationModifier> CATALYSTS = in(Slot.Catalyst);
    public static final List<InvocationModifier> FLOURISHES = in(Slot.Flourish);

    private static List<InvocationModifier> in(Slot slot) {
        return Arrays.stream(values()).filter(part -> part.slot == slot).collect(Collectors.toUnmodifiableList());
    }

    public static List<InvocationModifier> parts(Slot slot) {
        return switch (slot) {
            case Shape -> SHAPES;
            case Catalyst -> CATALYSTS;
            case Flourish -> FLOURISHES;
        };
    }

    private record Goal(Feat feat, int amount, int shards) {}
    private record Change(int mana, String colored, int magnitude) {}
    private static Goal goal(Feat feat, int amount, int price) { return new Goal(feat, amount, price); }
    private static Change change(int mana, int m) { return change(mana, "", m); }
    private static Change change(int mana, String color, int m) { return new Change(mana, color, m); }
    private static Position at(int radius, int degrees) { return new Position(radius, degrees); }

    public final Slot slot;
    public final String icon;
    private final char color;
    private final Position position;
    private final String label, rule;
    private final Change base, mastered;
    private final Goal unlock, mastery;
    private final List<String> parents;
    private final int depth;

    InvocationModifier(Slot slot, char color, Position position, String icon, Change base, Change mastered,
                       Goal unlock, Goal mastery, InvocationModifier... parents) {
        this(slot, color, position, icon, base, mastered, "", unlock, mastery, parents);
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
        depth = 1 + Arrays.stream(parents).mapToInt(parent -> parent.depth).max().orElse(0);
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
            case GrandScale, Sealed -> true;
            case DawnPrism, TidePrism, DuskPrism, FlamePrism, GrovePrism ->
                    core.cost(!core.supports(false), false).indexOf(color) >= 0;
            // The free second cast is during our upkeep. Attacker-only effects have no recipients then.
            case Afterglow -> core != BorrowedTime && core != Onslaught && core != EchoBlast && core != Deluge
                    && core != WarCry && !COUNTERS.contains(core);
            case MnemonicEcho, DeepRoots, Stormcall -> core != BorrowedTime;
            // Grand Scale lets both mana producers pay their entire cost including buyback.
            case Refrain -> core != BorrowedTime && core != Kindle && core != Brood;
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
            case Lattice -> TOKENS.contains(core) || core == Reflection;
            case Runeweave -> switch (core) {
                case Armory, Menagerie, Forage, Compost, Exhumation, Reclamation -> true;
                default -> false;
            };
            case Casework -> switch (core) {
                case Healing, Relief, Vanguard, Judgment, Seraphim, Thirst, Trailblaze, Mist, Truce, Covenant,
                        Tithe, Sunfire, Compass, Interlude -> true;
                default -> false;
            };
            case Ransom -> DISCARD.contains(core) || core == Interrogate || core == MindSnare
                    || core == Tribute || core == Dominion;
            case Levy -> core == Rally || core == Overwhelm || core == WarCry || core == Onslaught;
            case TwinTide -> core == Erosion || core == Undercurrent || core == Espionage;
            case Deepwater -> core == Deluge || core == Undertow || core == Rebound;
            case Resonator -> COUNTERS.contains(core) || core == EchoBlast;
            case Wayfinding -> LANDS.contains(core);
            case Lasting -> STATS.contains(core);
            case Bloodline, Chorus -> FRIENDLY.contains(core);
            default -> slot != Slot.Shape;
        };
    }

    private static final Set<InvocationCore> COMBAT = EnumSet.of(Dampen, Growth, Blight, Veil, Sanctuary, Skirmish,
            Thornhide, Stampede, Rampage, Spark, ArcaneBolt, Thirst, Sunfire, Hunt);
    private static final Set<InvocationCore> SWEEPS = EnumSet.of(Judgment, Plague, Wildfire, Inferno);
    private static final Set<InvocationCore> DESTRUCTION = EnumSet.of(Dissolve, Shatter, Rewild, Rupture, Squall, Execution, Judgment, Demolition);
    private static final Set<InvocationCore> DRAW = EnumSet.of(Study, Archives, Rummage, Expedition, Espionage, BloodBargain,
            ProfaneStudy, Relief, Rebound, Foresight, Lens, Undercurrent, Resonance, ArcaneBolt, Stillwater, Adaptation);
    private static final Set<InvocationCore> COUNTERS = EnumSet.of(Leak, Resonance, Denial, Truce);
    private static final Set<InvocationCore> LIBRARY = EnumSet.of(Foresight, Lens, BorrowedTime, Forage, Survey, Menagerie);
    private static final Set<InvocationCore> DISCARD = EnumSet.of(Dread, Extort, Scorn);
    private static final Set<InvocationCore> RECOVERY = EnumSet.of(Rescue, Homecoming, Rekindle, Exhumation, Reclamation, Burial);
    private static final Set<InvocationCore> REVIVAL = EnumSet.of(Rescue, Homecoming, Rekindle);
    private static final Set<InvocationCore> DAMAGE = EnumSet.of(Ember, Spark, ArcaneBolt, Thirst, Sunfire);
    private static final Set<InvocationCore> HOSTILE = EnumSet.of(Dampen, Blight, Spark, ArcaneBolt, Thirst, Sunfire, Undertow, Rebound, Rebuke, Icebind);
    private static final Set<InvocationCore> TOKENS = EnumSet.of(Muster, Warren, Sprout, Skywatch, Seraphim, GraveMarch, Covenant, Brood);
    private static final Set<InvocationCore> LANDS = EnumSet.of(Compass, Trailblaze, Timberline, Expedition);
    private static final Set<InvocationCore> STATS = EnumSet.of(Growth, Blight, Thornhide, Stampede);
    private static final Set<InvocationCore> FRIENDLY = EnumSet.of(Growth, Rush, Veil, Sanctuary, Skirmish, Thornhide,
            Stampede, Rampage, Seedling, Bulwark);

    /** Every Flourish is legal. Highlight the ones that don't require splashing another color. */
    public boolean highlightedFor(InvocationCore core) {
        if (slot != Slot.Flourish) return supports(core);
        return core.cost(!core.supports(false), false).contains(base.colored);
    }

    @Override public int depth() { return depth; }

    @Override
    public String stage() {
        return switch (this) {
            case Split, Amplify, BattleLine, Curation, Chaos, FreeAim, Masquerade, Glimpse, Grace, Evidence, GraveDust,
                    Cinders, Provisions, Blessing, Flow, DeathKnell, Warpath, Instinct -> "Early";
            case GrandScale, HighGround, Banish, Rebuttal, Silt, Precision, Salvage, Volley, Wayfinding, Lasting,
                    Bloodline, Escort, Reveille, Exchange, Riptide, BloodPrice, Pallbearer, Spoils, WarDrums, Scouting,
                    Pathbreaker, Condense, Choir, VotiveRite, Ingenuity, MnemonicEcho, BuriedFuel, BloodInk, Kindling,
                    Overcharge, Uproot, Canopy, Contingency, Runeweave, Casework, Levy, TwinTide, Lattice,
                    Gravewind, SiegeDrill -> "Mid";
            case Selective, Sealed, GraveClaim, Crescendo, SpiritBell, Insight, Sift, Toll, Virulence, Crossfire,
                    Flashpoint, Propagation, Streamline, Afterglow, Refrain, Offering, ChainReaction, DeepRoots,
                    Resonator, Deepwater, Ransom ->
                    "Late";
            case Tempest, Chorus, Standard, EchoingLife, DawnPrism, TidePrism, DuskPrism, FlamePrism, GrovePrism, Stormcall ->
                    "Apex";
        };
    }

    public boolean removesColor() { return discount() != 0; }

    /** A Prism consumes a single matching pip, even when another slot supplied it. */
    char discount() {
        return switch (this) {
            case DawnPrism, TidePrism, DuskPrism, FlamePrism, GrovePrism -> color;
            default -> 0;
        };
    }

    public boolean supportsSpeed(boolean instant) { return this != BattleLine || instant; }
    public int generic(boolean rank) { return (rank ? mastered : base).mana; }
    public String colored(boolean rank) { return (rank ? mastered : base).colored; }
    public int adjustment(boolean rank) { return (rank ? mastered : base).magnitude; }
    static int extraCards(boolean rank) { return rank ? 4 : 2; }

    public String description(boolean rank) {
        int fee = generic(rank), change = adjustment(rank);
        String pips = colored(rank);
        String cost = (fee > 0 ? "{" + fee + "}" : "") + pips.replaceAll("([WUBRG])", "{$1}");
        String effect = switch (slot) {
            case Flourish -> InvocationEffect.flourish(this, rank).text().replace("CARDNAME", "This spell");
            case Shape -> this == Curation ? rule.formatted(extraCards(rank)) : rule;
            case Catalyst -> InvocationCatalyst.describe(this, rank);
        };
        String price;
        if (discount() != 0) price = "Remove one {" + color + "} from the assembled cost. ";
        else if (fee < 0 && cost.isEmpty()) price = "−{" + -fee + "}. ";
        else if (fee < 0) price = "Replace {" + -fee + "} with " + cost + ". ";
        else price = cost.isEmpty() ? "" : "+" + cost + ". ";
        return (price
                + (change == 0 ? "" : (change > 0 ? "+" : "") + change + " Magnitude. ") + effect).trim();
    }
}
