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
            "Choose up to two legal targets. Draw and life changes happen once.", null, WinGoal.goal("MULTI_PERMANENT", 15, MASTERY_PRICE)),
    Amplify(Slot.Catalyst, 'C', at(0, 0), "bolt", change(1, 1), change(1, 2),
            null, WinGoal.goal("LARGE_SPELL", 15, MASTERY_PRICE)),
    Glimpse(Slot.Flourish, 'C', at(13, 144), "eye", change(0, -1), change(0, 0),
            null, WinGoal.goal("SCRY", 15, MASTERY_PRICE)),

    GrandScale('C', at(74, -47), "diamond", change(2, 2), change(2, 3), "",
            WinGoal.goal("LARGE_SPELL:2", 10, 0), WinGoal.goal("GREAT_SPELL", 25, 9), Split),

    // White
    BattleLine('W', at(192, 0), "swords", change(0, 1), change(0, 2),
            "Instant only. Each creature targeted by the Core must be attacking or blocking.",
            WinGoal.goal("COMBAT_TARGET", 5, 0), WinGoal.goal("COMBAT_TARGET:2", 15, 7), Split),
    HighGround('W', at(325, -2), "Bird", change(0, -1), change(0, 0),
            "Spare all creatures with flying.",
            WinGoal.goal("FLYER:2", 10, 0), WinGoal.goal("FLYING_HIT:5", 25, 8), BattleLine),
    Banish('W', at(344, 28), "cross", change(2, 0), change(1, 0),
            "Exile instead of destroying.",
            WinGoal.goal("FOE_DEATH+OPP_TARGET", 10, 2), WinGoal.goal("FOE_EXILE", 25, 10), BattleLine),
    Selective('W', at(474, 7), "Guardian", change(2, 0), change(1, 0),
            "You may spare one creature from the sweep.",
            WinGoal.goal("HEROIC:2", 20, 4), WinGoal.goal("HEROIC:3", 35, 12), HighGround),

    // Blue
    Curation('U', at(192, 0), "Researcher", change(1, 0), change(1, 0),
            "Replace the Core's draw. Look at that many cards plus %d, take the original number and put the rest on the bottom in any order.",
            WinGoal.goal("SCRY", 5, 0), WinGoal.goal("SCRY:3", 15, 7), Split),
    Rebuttal('U', at(337, -18), "anchor", change(0, 1), change(0, 2),
            "Counter only noncreature spells.",
            WinGoal.goal("STACK_TARGET", 10, 1), WinGoal.goal("STACK_TARGET:2", 25, 9), Curation),
    Sealed('U', at(469, -11), "Essence", change(1, 0), change(0, 0),
            "This spell can't be countered.",
            WinGoal.goal("FLASH:3", 20, 3), WinGoal.goal("STACK_TARGET:2", 35, 11), Rebuttal),
    Silt('U', at(335, 27), "wave", change(1, 1), change(1, 2),
            "Replace the Core's scry with surveil, or put the rest in your graveyard.",
            WinGoal.goal("SELF_MILL:3", 10, 1), WinGoal.goal("SELF_MILL+SURVEIL", 25, 8), Curation),

    // Black
    Chaos('B', at(192, 9), "skull", change(1, -1), change(1, 0),
            "The opponent discards at random.",
            WinGoal.goal("FOE_HAND_LOSS", 5, 0), WinGoal.goal("FOE_HAND_LOSS:2", 15, 7), Split),
    Precision('B', at(340, 15), "eye", change(2, -1), change(1, -1),
            "You choose the nonland cards they discard.",
            WinGoal.goal("FOE_HAND_LOSS:2", 10, 3), WinGoal.goal("FOE_HAND_LOSS:3", 25, 11), Chaos),
    Salvage('B', at(388, -22), "anvil", change(0, -2), change(0, -1),
            "You can also choose artifact cards within the same limit.",
            WinGoal.goal("ARTIFACT:2", 10, 2), WinGoal.goal("SCRAP", 25, 9), Silt),
    GraveClaim('B', at(521, -8), "Ghostwalk", change(1, -1), change(-1, "B", 0),
            "Take a creature from any graveyard. It enters under your control.",
            WinGoal.goal("REANIMATE", 20, 4), WinGoal.goal("REANIMATE:2", 35, 12), Salvage),

    // Red
    FreeAim('R', at(192, 0), "bow", change(1, 0), change(0, 0),
            "Deal the damage to any target.",
            WinGoal.goal("BLAST:2", 5, 0), WinGoal.goal("BURN:5", 15, 7), Split),
    Volley('R', at(325, -12), "flame", change(2, 0), change(1, 0),
            "Divide the damage as you choose among any targets.",
            WinGoal.goal("MULTI_TARGET", 10, 2), WinGoal.goal("BLAST:7", 25, 10), FreeAim),
    Tempest('R', at(475, 3), "dragon", change(4, 0), change(3, 0),
            "Affect each eligible opposing creature without targeting.",
            WinGoal.goal("DEATHS_IN_TURN:4", 30, 7), WinGoal.goal("GREAT_SPELL:2", 50, 16), Volley, GrandScale),

    // Green and green-white
    Masquerade('G', at(212, -21), "butterfly", change(1, 0), change(0, 0),
            "The Core creates colorless Shapeshifters with changeling. Keep their size, counters and abilities.",
            WinGoal.goal("KIN_CAST", 5, 0), WinGoal.goal("TOKEN+KIN_BOARD:3", 15, 7), Split),
    Wayfinding('G', at(303, 27), "Explorer", change(0, -1), change(-1, "G", 0),
            "Also find nonbasic lands with a basic land type.",
            WinGoal.goal("NONBASIC:2", 10, 1), WinGoal.goal("NONBASIC:4", 25, 8), GrandScale),
    Lasting('G', at(340, -27), "hydra", change(2, -1), change(1, -1),
            "Use +1/+1 or -1/-1 counters. Granted abilities still expire.",
            WinGoal.goal("COUNTERS:3", 10, 2), WinGoal.goal("MODIFIED:2", 25, 10), Masquerade),
    Bloodline('G', at(348, 1), "wolf", change(2, -1), change(1, -1),
            "Affect your creatures of one chosen type without targeting.",
            WinGoal.goal("KIN_BOARD:3", 10, 3), WinGoal.goal("TYPED_ATTACKERS:4", 25, 11), Masquerade),
    Chorus('W', at(472, -31), "trumpet", change(4, 0), change(3, 0),
            "Affect all your creatures without targeting.",
            WinGoal.goal("SQUAD:5", 30, 6), WinGoal.goal("TEAM_HIT:2", 50, 15), Bloodline, BattleLine),

    Runeweave('W', at(501, -14), "diamond", change(1, "W", 0), change(-1, "W", 0),
            "Also allow enchantments when the Core finds cards for your hand. Keep all other limits.",
            WinGoal.goal("ENCHANTMENT:2", 10, 2), WinGoal.goal("ENCHANTMENTS:3", 25, 10), Wayfinding),
    Levy('W', at(320, -29), "trumpet", change(-1, 0), change(-1, 1),
            "Apply the Core's team bonuses only to creature tokens you control.",
            WinGoal.goal("TOKEN_ATTACK:4", 10, 2), WinGoal.goal("TOKEN_ATTACK:5", 25, 10), Masquerade),
    Casework('U', at(316, -2), "search", change(1, "U", 0), change(-1, "U", 0),
            "Instead of gaining life from the Core, investigate once per three life, rounded down.",
            WinGoal.goal("LIFE:5", 10, 2), WinGoal.goal("ARTIFACT_TOKEN:2", 25, 10), Curation),
    TwinTide('U', at(427, 8), "wave", change(0, -1), change(0, 0),
            "Each player mills the Core's stated amount. Other instructions stay with the original player.",
            WinGoal.goal("SELF_MILL:7", 10, 2), WinGoal.goal("MILL:8", 25, 10), Curation),
    Resonator('U', at(494, -28), "bolt", change(1, 0), change(0, 0),
            "Also target activated or triggered abilities. Apply any mana value limit to the source.",
            WinGoal.goal("TAP_ABILITY:2", 20, 5), WinGoal.goal("TAP_ABILITY:3", 35, 14), Rebuttal),
    Deepwater('U', at(474, 30), "fin", change(1, "U", 0), change(0, "U", 0),
            "Put creatures on the bottom of their owners' libraries in a random order instead of returning them to hand.",
            WinGoal.goal("BOUNCE:2", 20, 5), WinGoal.goal("BOUNCE:3", 35, 14), Silt),
    Ransom('R', at(448, -25), "shard", change(1, "R", -1), change(0, "R", 0),
            "You may exile one card discarded or sacrificed this way from an opponent's graveyard. "
                    + "You may play it while it remains exiled, spending mana as though it were any color.",
            WinGoal.goal("FOE_HAND_LOSS:2", 20, 5), WinGoal.goal("EXILE_CAST:2", 35, 14), Precision, FreeAim),
    Lattice('C', at(89, -141), "anvil", change(1, 0), change(0, 0),
            "The Core's creature tokens are also artifacts.",
            WinGoal.goal("ARTIFACT_TOKEN:2", 10, 2), WinGoal.goal("ARTIFACTS:4", 25, 10), Masquerade),

    // Catalysts. The printed cost and Magnitude are fixed when assembling the spell.
    // InvocationCatalyst compiles the additional payments, casting discounts and reuse rules.
    Condense(Slot.Catalyst, 'C', at(76, -54), "diamond", change(-2, -3), change(-2, -2),
            WinGoal.goal("LARGE_SPELL", 10, 1), WinGoal.goal("GREAT_SPELL", 25, 9), Amplify),
    Streamline(Slot.Catalyst, 'C', at(99, 41), "Essence", change(-1, -1), change(-1, 0),
            WinGoal.goal("SPELL_PAIR:2", 20, 5), WinGoal.goal("SPELL_CHAIN", 35, 14), Condense),

    Contingency(Slot.Catalyst, 'C', at(86, 96), "anchor", change(0, 0), change(0, 0),
            WinGoal.goal("HAND_LOSS:2", 10, 2), WinGoal.goal("HAND_LOSS+EXTRA_DRAW:2", 25, 9), Amplify),

    Blessing(Slot.Catalyst, 'W', at(202, 0), "cross", change(0, 0), change(0, 0),
            WinGoal.goal("HEAL:2", 5, 0), WinGoal.goal("LIFE_ABOVE_START:6", 15, 6), Amplify),
    Choir(Slot.Catalyst, 'W', at(344, -17), "trumpet", change(1, 0), change(0, 0),
            WinGoal.goal("TOKEN:6", 30, 9), WinGoal.goal("CONVOKE", 50, 18), Blessing),
    VotiveRite(Slot.Catalyst, 'W', at(344, 17), "Guardian", change(0, 1), change(0, 2),
            WinGoal.goal("TAP_ABILITY", 10, 1), WinGoal.goal("VIGILANCE:2", 25, 9), Blessing),
    Afterglow(Slot.Catalyst, 'W', at(484, 16), "Angel", change(2, -1), change(1, 0),
            WinGoal.goal("EXILE_CAST", 20, 4), WinGoal.goal("EXILE_CAST:2", 35, 13), VotiveRite),
    DawnPrism(Slot.Catalyst, 'W', at(620, 0), "diamond", change(0, -1), change(0, 0),
            WinGoal.goal("DEVOTION_WHITE:5", 30, 9), WinGoal.goal("DOUBLE_WHITE:3", 50, 18), Choir, Afterglow),

    Flow(Slot.Catalyst, 'U', at(202, 0), "wave", change(0, 0), change(0, 0),
            WinGoal.goal("EXTRA_DRAW", 5, 0), WinGoal.goal("SECOND_DRAW:2", 15, 7), Amplify),
    Ingenuity(Slot.Catalyst, 'U', at(344, -17), "anvil", change(1, 1), change(0, 1),
            WinGoal.goal("ARTIFACTS:3", 10, 1), WinGoal.goal("IMPROVISE", 25, 9), Flow),
    MnemonicEcho(Slot.Catalyst, 'U', at(344, 17), "Researcher", change(0, 0), change(0, 0),
            WinGoal.goal("SELF_MILL:5", 10, 3), WinGoal.goal("GRAVE_CAST", 25, 12), Flow),
    Refrain(Slot.Catalyst, 'U', at(484, 16), "owl", change(0, 0), change(0, 0),
            WinGoal.goal("EXTRA_DRAW:3", 20, 5), WinGoal.goal("FLASH:4", 35, 14), MnemonicEcho),
    TidePrism(Slot.Catalyst, 'U', at(620, 0), "diamond", change(0, -1), change(0, 0),
            WinGoal.goal("DEVOTION_BLUE:5", 30, 9), WinGoal.goal("DOUBLE_BLUE:3", 50, 18), Ingenuity, Refrain),
    Infiltration(Slot.Catalyst, 'U', at(590, 25), "Sneaky", change(1, "U", -1), change(0, "U", -1),
            WinGoal.goal("SMALL_HIT:3", 30, 9), WinGoal.goal("CIPHER", 50, 18), Refrain),

    DeathKnell(Slot.Catalyst, 'B', at(200, 0), "skull", change(0, 0), change(0, 0),
            WinGoal.goal("DEATHS_IN_TURN:3", 5, 0), WinGoal.goal("FOE_DEATH:3", 15, 7), Amplify),
    BuriedFuel(Slot.Catalyst, 'B', at(344, -17), "scythe", change(1, 0), change(0, 0),
            WinGoal.goal("GRAVE_SIZE:9", 30, 9), WinGoal.goal("DELVE", 50, 18), DeathKnell),
    BloodInk(Slot.Catalyst, 'B', at(344, 17), "bat", change(0, 1), change(0, 2),
            WinGoal.goal("OWN_LIFE_LOSS:3", 10, 2), WinGoal.goal("OWN_LIFE_LOSS:4", 25, 10), DeathKnell),
    Offering(Slot.Catalyst, 'B', at(484, 16), "fang", change(-1, 1), change(-2, 2),
            WinGoal.goal("SACRIFICE:2", 20, 5), WinGoal.goal("SACRIFICE:3", 35, 14), BloodInk),
    DuskPrism(Slot.Catalyst, 'B', at(620, 0), "diamond", change(0, -1), change(0, 0),
            WinGoal.goal("DEVOTION_BLACK:5", 30, 9), WinGoal.goal("DOUBLE_BLACK:3", 50, 18), BuriedFuel, Offering),

    Warpath(Slot.Catalyst, 'R', at(202, 0), "swords", change(0, 0), change(0, 0),
            WinGoal.goal("NEW_ATTACK", 5, 0), WinGoal.goal("PACK", 15, 7), Amplify),
    Kindling(Slot.Catalyst, 'R', at(344, -17), "flame", change(0, 2), change(0, 3),
            WinGoal.goal("HAND_LOSS:2", 10, 1), WinGoal.goal("HAND_LOSS:3", 25, 9), Warpath),
    Overcharge(Slot.Catalyst, 'R', at(344, 17), "bolt", change(0, "R", 2), change(0, "R", 3),
            WinGoal.goal("BURN:5", 10, 2), WinGoal.goal("BLAST:5", 25, 11), Warpath),
    ChainReaction(Slot.Catalyst, 'R', at(484, 16), "dragon", change(0, 0), change(0, 0),
            WinGoal.goal("SECOND_SPELL:2", 20, 5), WinGoal.goal("SPELL_CHAIN", 35, 14), Overcharge),
    FlamePrism(Slot.Catalyst, 'R', at(620, 0), "diamond", change(0, -1), change(0, 0),
            WinGoal.goal("DEVOTION_RED:5", 30, 9), WinGoal.goal("DOUBLE_RED:3", 50, 18), Kindling, ChainReaction),
    Stormcall(Slot.Catalyst, 'R', at(620, 20), "spark", change(2, "R", -1), change(1, "R", -1),
            WinGoal.goal("SPELLS_IN_TURN:7", 30, 9), WinGoal.goal("STORM", 50, 18), ChainReaction),

    Instinct(Slot.Catalyst, 'G', at(202, 0), "wolf", change(0, 0), change(0, 0),
            WinGoal.goal("MIGHT:2", 5, 0), WinGoal.goal("MIGHT:3", 15, 7), Amplify),
    Uproot(Slot.Catalyst, 'G', at(344, -17), "Explorer", change(-1, 1), change(-1, 2),
            WinGoal.goal("SECOND_LAND", 10, 2), WinGoal.goal("LAND_TO_GRAVE", 25, 10), Instinct),
    Canopy(Slot.Catalyst, 'G', at(344, 17), "leaf", change(0, 0), change(0, 0),
            WinGoal.goal("LANDS:7", 10, 2), WinGoal.goal("LAND:9", 25, 10), Instinct),
    DeepRoots(Slot.Catalyst, 'G', at(484, 16), "hydra", change(2, 0), change(1, 0),
            WinGoal.goal("LAND_TO_GRAVE", 20, 5), WinGoal.goal("GRAVE_CAST", 35, 14), Canopy),
    GrovePrism(Slot.Catalyst, 'G', at(620, 0), "diamond", change(0, -1), change(0, 0),
            WinGoal.goal("DEVOTION_GREEN:5", 30, 9), WinGoal.goal("DOUBLE_GREEN:3", 50, 18), Uproot, DeepRoots),

    // Flourishes. The branch color indicates the theme. Only explicit mana symbols add colors.
    Crescendo(Slot.Flourish, 'C', at(86, -36), "diamond", change(2, 1), change(1, 2),
            WinGoal.goal("LARGE_SPELL:2", 20, 5), WinGoal.goal("GREAT_SPELL", 35, 14), Glimpse),

    Grace(Slot.Flourish, 'W', at(202, 0), "cross", change(0, -1), change(0, 0),
            WinGoal.goal("LIFE:3", 5, 0), WinGoal.goal("HEAL:3", 15, 5), Glimpse),
    Escort(Slot.Flourish, 'W', at(339, -17), "Guardian", change(0, "W", -1), change(0, "W", 0),
            WinGoal.goal("TOKEN:2", 10, 0), WinGoal.goal("SOLDIER", 25, 7), Grace),
    SpiritBell(Slot.Flourish, 'W', at(477, -23), "Angel", change(1, "W", -1), change(0, "W", 0),
            WinGoal.goal("TOKEN:3", 20, 2), WinGoal.goal("FLYING_HIT:9", 35, 8), Escort),
    Reveille(Slot.Flourish, 'W', at(339, 17), "horn", change(0, "W", 0), change(-1, "W", 0),
            WinGoal.goal("VIGILANCE", 10, 0), WinGoal.goal("PACK:2", 25, 8), Grace),
    Standard(Slot.Flourish, 'W', at(493, 2), "trumpet", change(1, "W", -1), change(0, "W", 0),
            WinGoal.goal("SQUAD:6", 30, 4), WinGoal.goal("TEAM_HIT:2", 50, 12), Escort, Reveille),

    Evidence(Slot.Flourish, 'U', at(202, 0), "search", change(1, -1), change(0, -1),
            WinGoal.goal("ARTIFACT", 5, 0), WinGoal.goal("ARTIFACT_TOKEN", 15, 6), Glimpse),
    Exchange(Slot.Flourish, 'U', at(339, -17), "Researcher", change(0, "U", -1), change(0, "U", 0),
            WinGoal.goal("HAND_LOSS", 10, 0), WinGoal.goal("HAND_LOSS:2+EXTRA_DRAW", 25, 7), Evidence),
    Insight(Slot.Flourish, 'U', at(477, -15), "owl", change(1, "U", 0), change(-1, "UU", 0),
            WinGoal.goal("EXTRA_DRAW:2", 20, 3), WinGoal.goal("EXTRA_DRAW:3", 35, 11), Exchange),
    Riptide(Slot.Flourish, 'U', at(339, 17), "wave", change(0, "U", 0), change(-1, "U", 0),
            WinGoal.goal("MILL:4", 10, 0), WinGoal.goal("MILL:9", 25, 8), Evidence),

    GraveDust(Slot.Flourish, 'B', at(202, 0), "skull", change(0, -1), change(0, 0),
            WinGoal.goal("SELF_MILL:3", 5, 0), WinGoal.goal("GRAVE_CAST", 15, 7), Glimpse),
    Sift(Slot.Flourish, 'U', at(477, 26), "fin", change(0, "U", 0), change(-1, "U", 0),
            WinGoal.goal("SCRY:4", 20, 1), WinGoal.goal("SURVEIL:3", 35, 9), Riptide, GraveDust),
    Gravewind(Slot.Flourish, 'B', at(390, -29), "Ghostwalk", change(1, "B", 0), change(0, "B", 0),
            WinGoal.goal("MILL:3", 10, 2), WinGoal.goal("GRAVE_EXILE", 25, 9), GraveDust),
    BloodPrice(Slot.Flourish, 'B', at(349, -11), "bat", change(0, "B", -1), change(0, "B", -1),
            WinGoal.goal("OWN_LIFE_LOSS:2", 10, 1), WinGoal.goal("OWN_LIFE_LOSS:2+EXTRA_DRAW:2", 25, 9), GraveDust),
    Toll(Slot.Flourish, 'B', at(477, -13), "Ghostwalk", change(2, "B", -1), change(1, "B", 0),
            WinGoal.goal("FOE_HAND_LOSS:2", 20, 4), WinGoal.goal("FOE_HAND_LOSS:3", 35, 12), BloodPrice),
    Pallbearer(Slot.Flourish, 'B', at(339, 17), "scythe", change(1, "B", 0), change(1, "B", 0),
            WinGoal.goal("DEATH:2", 10, 1), WinGoal.goal("ZOMBIE:2", 25, 9), GraveDust),
    Virulence(Slot.Flourish, 'B', at(477, 18), "fang", change(1, "B", 0), change(0, "B", 0),
            WinGoal.goal("POISON:2", 20, 2), WinGoal.goal("POISON:5", 35, 10), Pallbearer),

    Cinders(Slot.Flourish, 'R', at(202, 0), "flame", change(0, "R", 0), change(0, "R", 0),
            WinGoal.goal("BURN:2", 5, 0), WinGoal.goal("BURN:6", 15, 6), Glimpse),
    Crossfire(Slot.Flourish, 'R', at(381, -27), "bow", change(1, "R", -1), change(0, "R", -1),
            WinGoal.goal("BLAST:5", 20, 3), WinGoal.goal("DEATHS_IN_TURN:3", 35, 11), Cinders),
    Spoils(Slot.Flourish, 'R', at(350, 23), "shard", change(0, "R", -1), change(0, "R", 0),
            WinGoal.goal("ARTIFACT_TOKEN", 10, 1), WinGoal.goal("SCRAP:2", 25, 9), Cinders),
    Flashpoint(Slot.Flourish, 'R', at(486, 20), "spark", change(0, "R", -1), change(0, "R", 0),
            WinGoal.goal("EXILE_CAST", 20, 2), WinGoal.goal("EXILE_CAST:2", 35, 10), Spoils),
    WarDrums(Slot.Flourish, 'R', at(345, -2), "Fast", change(0, "R", -1), change(-1, "R", 0),
            WinGoal.goal("HASTE:2", 10, 2), WinGoal.goal("NEW_ATTACK:3", 25, 10), Cinders),

    Provisions(Slot.Flourish, 'G', at(202, 0), "leaf", change(0, -2), change(0, -1),
            WinGoal.goal("LIFE:3", 5, 0), WinGoal.goal("ARTIFACT_TOKEN", 15, 6), Glimpse),
    Scouting(Slot.Flourish, 'G', at(342, -8), "Explorer", change(1, "G", 0), change(0, "G", 0),
            WinGoal.goal("NONBASIC:2", 10, 1), WinGoal.goal("RAMP", 25, 9), Provisions),
    Pathbreaker(Slot.Flourish, 'G', at(339, 17), "Trample", change(0, "G", -1), change(-1, "G", 0),
            WinGoal.goal("MIGHT:2", 10, 0), WinGoal.goal("TRAMPLE:6", 25, 7), Provisions),
    Propagation(Slot.Flourish, 'G', at(470, -26), "hydra", change(1, "G", 0), change(0, "G", 0),
            WinGoal.goal("COUNTERS:6", 20, 4), WinGoal.goal("MODIFIED:5", 35, 12), Scouting),
    SiegeDrill(Slot.Flourish, 'G', at(325, -23), "Guardian", change(0, "G", -1), change(-1, "G", 0),
            WinGoal.goal("CAST_DEFENDER", 10, 2), WinGoal.goal("TOUGH_BLOCK", 25, 9), Provisions),
    EchoingLife(Slot.Flourish, 'G', at(477, 26), "butterfly", change(2, "G", 0), change(1, "G", 0),
            WinGoal.goal("TOKEN:6", 30, 5), WinGoal.goal("TOKEN_ATTACK:6", 50, 13), Pathbreaker, Escort);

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

    private record Change(int mana, String colored, int magnitude) {}
    private static Change change(int mana, int m) { return change(mana, "", m); }
    private static Change change(int mana, String color, int m) { return new Change(mana, color, m); }
    private static Position at(int radius, int degrees) { return new Position(radius, degrees); }

    public final Slot slot;
    public final String icon;
    private final char color;
    private final Position position;
    private final String label, rule;
    private final Change base, mastered;
    private final WinGoal unlock, mastery;
    private final List<String> parents;
    private final int depth;

    InvocationModifier(Slot slot, char color, Position position, String icon, Change base, Change mastered,
                       WinGoal unlock, WinGoal mastery, InvocationModifier... parents) {
        this(slot, color, position, icon, base, mastered, "", unlock, mastery, parents);
    }

    InvocationModifier(char color, Position position, String icon, Change base, Change mastered, String rule,
                       WinGoal unlock, WinGoal mastery, InvocationModifier... parents) {
        this(Slot.Shape, color, position, icon, base, mastered, rule, unlock, mastery, parents);
    }

    InvocationModifier(Slot slot, char color, Position position, String icon, Change base, Change mastered,
                       String rule, WinGoal unlock, WinGoal mastery, InvocationModifier... parents) {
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
    @Override public WinGoal unlockGoal() { return unlock; }
    @Override public WinGoal masteryGoal() { return mastery; }

    // Group Cores by the instruction a Shape can actually change. Do not infer from printed text.
    public boolean supports(InvocationCore core) {
        return switch (this) {
            case GrandScale, Sealed -> true;
            case DawnPrism, TidePrism, DuskPrism, FlamePrism, GrovePrism ->
                    core.cost(!core.supports(false), false).indexOf(color) >= 0;
            // The free second cast is during our upkeep. Attacker-only effects have no recipients then.
            case Afterglow -> core != BorrowedTime && core != Onslaught && core != EchoBlast && core != Deluge
                    && core != WarCry && !COUNTERS.contains(core);
            // Keep extra turns off a repeatable hit. Combat damage is outside a main phase and
            // normally leaves no spell to target, but attackers and blockers are still in combat.
            case Infiltration -> core != BorrowedTime && core != Onslaught && core != EchoBlast && !COUNTERS.contains(core);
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
                    Pathbreaker, Condense, VotiveRite, Ingenuity, MnemonicEcho, BloodInk, Kindling,
                    Overcharge, Uproot, Canopy, Contingency, Runeweave, Casework, Levy, TwinTide, Lattice,
                    Gravewind, SiegeDrill -> "Mid";
            case Selective, Sealed, GraveClaim, Crescendo, SpiritBell, Insight, Sift, Toll, Virulence, Crossfire,
                    Flashpoint, Propagation, Streamline, Afterglow, Refrain, Offering, ChainReaction, DeepRoots,
                    Resonator, Deepwater, Ransom ->
                    "Late";
            case Tempest, Chorus, Standard, EchoingLife, Choir, BuriedFuel, DawnPrism, TidePrism, DuskPrism,
                    FlamePrism, GrovePrism, Stormcall, Infiltration -> "Apex";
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
