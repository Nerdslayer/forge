package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Position;

import java.util.ArrayList;
import java.util.List;

/**
 * Names are permanent save and portrait IDs. Overview placements are radius and angle from
 * the middle of the color sector, or from due north inside the colorless hub. They are stable
 * as the web is discovered. A null placement lets the web grow another outer branch.
 * Each rank defines its cost, timing, M, qualifying wins and shard price.
 */
public enum InvocationCore implements InvocationPart {
    // Starters
    Healing('W', at(183, 0), "cross", true, both("W", "1W", 2), both("W", "1W", 3),
            null, WinGoal.goal("WHITE_MAGIC", 15, 5)),
    Dampen('U', at(183, 0), "wave", true, both("U", "1U", 3), both("U", "1U", 5),
            null, WinGoal.goal("BLUE_MAGIC", 15, 5)),
    Dread('B', at(183, 0), "skull", false, both("B", "2B", 0), both("B", "2B", 2),
            null, WinGoal.goal("BLACK_MAGIC", 15, 5)),
    Ember('R', at(183, 0), "flame", false, both("1R", "2R", 3), both("1R", "2R", 4),
            null, WinGoal.goal("RED_MAGIC", 15, 5)),
    Growth('G', at(183, 0), "leaf", true, both("G", "1G", 2), both("G", "1G", 4),
            null, WinGoal.goal("GREEN_MAGIC", 15, 5)),

    // White
    Muster('W', at(304, -26), "trumpet", false, both("1W", "2W", 3), both("1W", "2W", 4),
            WinGoal.goal("TOKEN:2", 5, 0), WinGoal.goal("TOKEN_ATTACK:2", 15, 6), Healing),
    Rebuke('W', at(307, 16), "swords", true, both("1W", "2W", 2), both("W", "1W", 4),
            WinGoal.goal("COMBAT_TARGET", 5, 0), WinGoal.goal("FOE_EXILE", 15, 7), Healing),
    Relief('W', at(307, -5), "Charger", false, both("1W", "2W", 2), both("W", "1W", 3),
            WinGoal.goal("LIFE:4", 5, 0), WinGoal.goal("LIFE_ABOVE_START:8", 15, 7), Healing),
    Bulwark('W', at(560, 25), "Guardian", true, instant("W", 1), instant("W", 3),
            WinGoal.goal("TOUGHNESS:4", 10, 0), WinGoal.goal("DEFENDER", 25, 7), Rebuke),
    Rescue('W', at(407, -17), "Angel", false, sorcery("1W", 2), sorcery("W", 3),
            WinGoal.goal("DEATH:2", 10, 0), WinGoal.goal("REVIVE", 25, 9), Muster),
    Rally('W', at(514, -26), "horn", false, both("2W", "3W", 2), both("1W", "2W", 4),
            WinGoal.goal("PACK", 10, 0), WinGoal.goal("TEAM_HIT", 25, 9), Muster),
    Dissolve('W', at(507, 15), "diamond", true, both("W", "1W", 2), both("W", "1W", 4),
            WinGoal.goal("ENCHANTMENT", 10, 0), WinGoal.goal("RELIC_TARGET", 25, 8), Rebuke),
    Sanctuary('W', at(661, 31), "Guardian", true, instant("1W", 1), instant("W", 2),
            WinGoal.goal("HEROIC:3", 20, 2), WinGoal.goal("HEROIC:4", 35, 10), Bulwark),
    Skywatch('W', at(625, -7), "Bird", false, both("2W", "3W", 4), both("1W", "2W", 4),
            WinGoal.goal("TOKEN_ATTACK:3", 20, 3), WinGoal.goal("FLYING_HIT:6", 35, 10), Rally),
    Armory('W', at(619, 10), "axe", false, sorcery("1W", 3), sorcery("W", 4),
            WinGoal.goal("EQUIPMENT", 10, 2), WinGoal.goal("AURA", 25, 9), Dissolve),
    Absolution('W', at(656, 20), "scythe", true, both("2W", "3W", 2), both("1W", "2W", 3),
            WinGoal.goal("FOE_EXILE", 20, 4), WinGoal.goal("WHITE_MAGIC:2", 35, 12), Dissolve),
    Benediction('W', at(543, 1), "cross", true, instant("2W", 1), instant("1W", 2),
            WinGoal.goal("COUNTERS+LIFE", 10, 2), WinGoal.goal("LIFELINK:4", 25, 9), Relief),
    Vanguard('W', at(625, -31), "swords", false, sorcery("3W", 2), sorcery("2W", 3),
            WinGoal.goal("SMALL_SQUAD:2", 20, 3), WinGoal.goal("SQUAD:4+COUNTERS", 35, 12), Rally),
    Homecoming('W', at(507, -10), "Ghostwalk", false, sorcery("3W", 4), sorcery("2W", 6),
            WinGoal.goal("REVIVE", 20, 5), WinGoal.goal("REVIVE:2", 35, 13), Rescue, Relief),
    Judgment('W', at(759, 25), "anvil", false, sorcery("4WW", 2), sorcery("3WW", 4),
            WinGoal.goal("DEATHS_IN_TURN:4", 30, 8), WinGoal.goal("DOUBLE_WHITE:2", 50, 16), Sanctuary, Absolution),
    Seraphim('W', at(724, -1), "Angel", false, sorcery("3WW", 3), sorcery("3WW", 4),
            WinGoal.goal("ANGEL", 30, 7), WinGoal.goal("LIFE_ABOVE_START:10", 50, 14), Skywatch, Benediction),

    // Blue
    Study('U', at(308, 24), "Researcher", false, both("3U", "4U", 4), both("UU", "2U", 4),
            WinGoal.goal("SECOND_DRAW", 5, 0), WinGoal.goal("EXTRA_DRAW:2", 15, 7), Dampen),
    Undertow('U', at(303, -26), "anchor", true, instant("U", 2), instant("U", 4),
            WinGoal.goal("FLASH", 5, 0), WinGoal.goal("BOUNCE", 15, 7), Dampen),
    Foresight('U', at(420, 7), "eye", false, both("U", "1U", 1), both("U", "1U", 2),
            WinGoal.goal("SCRY:2", 10, 0), WinGoal.goal("SCRY+EXTRA_DRAW:2", 25, 8), Study),
    Erosion('U', at(472, 29), "wave", false, both("1U", "2U", 2), both("1U", "2U", 4),
            WinGoal.goal("MILL:5", 10, 0), WinGoal.goal("MILL:10", 25, 8), Study),
    Leak('U', at(516, -30), "bolt", false, instant("1U", 1), instant("1U", 3),
            WinGoal.goal("FLASH:2", 10, 0), WinGoal.goal("STACK_TARGET", 25, 10), Undertow),
    Icebind('U', at(382, -10), "anchor", true, instant("1U", 1), instant("1U", 2),
            WinGoal.goal("OPP_TARGET", 10, 0), WinGoal.goal("FLASH+OPP_TARGET", 25, 7), Undertow),
    Veil('U', at(305, 3), "Ghostwalk", true, instant("U", 1), instant("U", 2),
            WinGoal.goal("HEROIC", 5, 0), WinGoal.goal("FLASH+HEROIC", 15, 8), Dampen),
    Survey('U', at(545, 3), "Explorer", false, both("1U", "2U", 2), both("U", "1U", 4),
            WinGoal.goal("SCRY:2", 10, 2), WinGoal.goal("EXTRA_DRAW:4", 25, 8), Foresight),
    Undercurrent('U', at(618, 20), "fin", false, sorcery("U", 3), sorcery("U", 5),
            WinGoal.goal("SELF_MILL:4", 10, 0), WinGoal.goal("SURVEIL", 25, 8), Study),
    Rebound('U', at(466, -19), "wave", true, both("2U", "3U", 2), both("1U", "2U", 5),
            WinGoal.goal("RECALL", 10, 3), WinGoal.goal("BOUNCE:2", 25, 10), Undertow),
    Denial('U', at(610, -24), "diamond", false, instant("UU", 2), instant("UU", 5),
            WinGoal.goal("STACK_TARGET:2", 20, 4), WinGoal.goal("STACK_TARGET:3", 35, 11), Leak),
    Reflection('U', at(668, -7), "butterfly", false, both("1UU", "2UU", 2), both("1UU", "2UU", 5),
            WinGoal.goal("TOKEN:2", 20, 4), WinGoal.goal("TOKEN:4", 35, 12), Veil, Survey),
    Commandeer('U', at(689, -17), "kraken", false, sorcery("2UU", 2), sorcery("2UU", 4),
            WinGoal.goal("OPP_TARGET:3", 20, 6), WinGoal.goal("BLUE_MAGIC:3", 35, 13), Rebound, Denial),
    Deluge('U', at(564, -12), "wave", false, instant("3U", 3), instant("2U", 6),
            WinGoal.goal("FLASH:3", 20, 5), WinGoal.goal("BOUNCE:3", 35, 12), Icebind, Rebound),
    Archives('U', at(720, 10), "Researcher", false, both("4UU", "5UU", 6), both("3UU", "4UU", 8),
            WinGoal.goal("EXTRA_DRAW:5", 30, 6), WinGoal.goal("EXTRA_DRAW:7", 50, 14), Survey, Undercurrent),
    BorrowedTime('U', at(793, -20), "gear", false, sorcery("5UU", 1), sorcery("3UU", 2),
            WinGoal.goal("SPELL_CHAIN", 30, 12), WinGoal.goal("GREAT_SPELL", 50, 20), Denial, Archives),

    // Black
    Blight('B', at(309, 16), "scythe", true, both("B", "1B", 2), both("B", "1B", 3),
            WinGoal.goal("OPP_TARGET:2", 5, 0), WinGoal.goal("OPP_TARGET:3", 15, 7), Dread),
    BloodBargain('B', at(306, -4), "fang", false, both("2B", "3B", -3), both("1B", "2B", -1),
            WinGoal.goal("OWN_LIFE_LOSS:2", 5, 0), WinGoal.goal("OWN_LIFE_LOSS+EXTRA_DRAW", 15, 7), Dread),
    Exhumation('B', at(553, -3), "skull", false, both("B", "1B", 3), both("B", "1B", 6),
            WinGoal.goal("DEATH:3", 10, 0), WinGoal.goal("RECOVER", 25, 7), BloodBargain),
    Tribute('B', at(500, 17), "horns", false, both("2B", "3B", 1), both("1B", "2B", 2),
            WinGoal.goal("SACRIFICE", 10, 0), WinGoal.goal("FOE_DEATH:2", 25, 8), Blight),
    Extort('B', at(304, -26), "eye", false, sorcery("2B", 1), sorcery("2B", 3),
            WinGoal.goal("FOE_HAND_LOSS", 5, 0), WinGoal.goal("FOE_HAND_LOSS:2", 15, 9), Dread),
    Interrogate('B', at(514, -30), "Researcher", false, sorcery("B", 1), sorcery("B", 3),
            WinGoal.goal("FOE_HAND_LOSS", 10, 3), WinGoal.goal("BLACK_MAGIC:2", 25, 10), Extort),
    Thirst('B', at(568, 26), "fang", true, both("BB", "1BB", 1), both("BB", "1BB", 3),
            WinGoal.goal("LIFELINK", 10, 2), WinGoal.goal("LIFE:6", 25, 9), Blight),
    Execution('B', at(464, 5), "axe", true, both("2B", "3B", -4), both("2B", "3B", -2),
            WinGoal.goal("OPP_TARGET:2", 20, 4), WinGoal.goal("OWN_LIFE_LOSS:4", 35, 12), Blight, BloodBargain),
    GraveMarch('B', at(752, 1), "skull", false, sorcery("2BB", 2), sorcery("1BB", 2),
            WinGoal.goal("ZOMBIE", 10, 2), WinGoal.goal("TOKEN_ATTACK:3", 25, 9), Exhumation),
    ProfaneStudy('B', at(527, -15), "eye", false, sorcery("1BB", 1), sorcery("1BB", 2),
            WinGoal.goal("SURVEIL", 10, 2), WinGoal.goal("GRAVE_SIZE:7", 25, 9), BloodBargain),
    Burial('B', at(647, -15), "scythe", false, sorcery("1B", 3), sorcery("B", 5),
            WinGoal.goal("SELF_MILL:6", 20, 4), WinGoal.goal("GRAVE_SIZE:8", 35, 12), Exhumation, ProfaneStudy),
    Rekindle('B', at(671, -6), "Ghostwalk", false, sorcery("1B", 2), sorcery("1B", 4),
            WinGoal.goal("REVIVE", 20, 4), WinGoal.goal("REVIVE:2", 35, 11), Exhumation),
    Plague('B', at(418, 29), "skull", false, sorcery("2BB", 2), sorcery("2BB", 4),
            WinGoal.goal("DEATHS_IN_TURN:4", 20, 5), WinGoal.goal("DOUBLE_BLACK:2", 35, 13), Blight),
    Dominion('B', at(632, 17), "horns", false, both("2B", "3B", 1), both("2B", "3B", 3),
            WinGoal.goal("SACRIFICE:3", 20, 5), WinGoal.goal("FOE_DEATH:4", 35, 13), Execution, Tribute),
    DarkPetition('B', at(626, -25), "Researcher", false, sorcery("1BB", 3), sorcery("1BB", 5),
            WinGoal.goal("GRAVE_SIZE:9", 30, 8), WinGoal.goal("BLACK_MAGIC:3", 50, 16), Interrogate, ProfaneStudy),
    Necromancy('B', at(764, -12), "Ghostwalk", false, sorcery("3BB", -5), sorcery("1BB", -2),
            WinGoal.goal("REVIVE", 30, 10), WinGoal.goal("REVIVE:2", 50, 18), Rekindle, Burial),

    // Red
    Spark('R', at(307, -26), "bolt", true, both("R", "1R", 2), both("R", "1R", 3),
            WinGoal.goal("BURN:3", 5, 0), WinGoal.goal("BLAST", 15, 7), Ember),
    Rush('R', at(310, 16), "Fast", true, sorcery("R", 2), sorcery("R", 3),
            WinGoal.goal("HASTE", 5, 0), WinGoal.goal("NEW_ATTACK:2", 15, 6), Ember),
    Rummage('R', at(303, -4), "Researcher", false, both("2R", "3R", 3), both("1R", "2R", 4),
            WinGoal.goal("HAND_LOSS", 5, 0), WinGoal.goal("HAND_LOSS+SECOND_DRAW", 15, 8), Ember),
    Shatter('R', at(587, -22), "anvil", true, instant("R", 2), instant("R", 5),
            WinGoal.goal("ARTIFACT:2", 10, 0), WinGoal.goal("ARTIFACT_TARGET", 25, 8), Spark),
    Skirmish('R', at(520, 25), "swords", true, instant("1R", 1), instant("R", 2),
            WinGoal.goal("FIRST_STRIKE", 10, 0), WinGoal.goal("HEROIC:2", 25, 8), Rush),
    Warren('R', at(623, 19), "goblin", false, sorcery("1RR", 2), sorcery("1RR", 3),
            WinGoal.goal("GOBLIN", 10, 0), WinGoal.goal("TOKEN_ATTACK+HASTE", 25, 9), Rush),
    Panic('R', at(535, 12), "horn", false, sorcery("1R", 2), sorcery("R", 2),
            WinGoal.goal("MENACE", 10, 0), WinGoal.goal("SQUAD:4", 25, 8), Rush),
    Wildfire('R', at(512, -14), "flame", false, sorcery("1RR", 2), sorcery("1RR", 3),
            WinGoal.goal("BLAST:4", 10, 3), WinGoal.goal("DOUBLE_RED", 25, 11), Spark),
    Hijack('R', at(643, 7), "horns", false, sorcery("2R", 2), sorcery("1R", 5),
            WinGoal.goal("HASTE_HIT", 10, 3), WinGoal.goal("SACRIFICE:2", 25, 10), Panic),
    Impulse('R', at(437, 5), "eye", false, sorcery("1R", 3), sorcery("R", 4),
            WinGoal.goal("SECOND_SPELL:2", 10, 3), WinGoal.goal("EXILE_CAST", 25, 10), Rummage),
    Kindle('R', at(408, -9), "spark", false, sorcery("2R", 4), sorcery("2R", 5),
            WinGoal.goal("SPELL_PAIR", 10, 3), WinGoal.goal("SPELL_PAIR:2", 25, 11), Rummage, Spark),
    Demolition('R', at(684, -17), "axe", false, both("1R", "2R", 0), both("1R", "2R", 2),
            WinGoal.goal("ARTIFACT_TARGET", 10, 3), WinGoal.goal("BURN:7", 25, 10), Shatter),
    Frenzy('R', at(629, 30), "Claws", false, instant("2R", 1), instant("1R", 2),
            WinGoal.goal("FIRST_STRIKE:2", 20, 5), WinGoal.goal("DOUBLE", 35, 12), Skirmish),
    EchoBlast('R', at(545, -1), "bolt", false, instant("1R", 3), instant("R", 5),
            WinGoal.goal("SPELL_PAIR", 20, 6), WinGoal.goal("STACK_TARGET+SPELL_PAIR", 35, 13), Impulse, Kindle),
    Onslaught('R', at(730, 24), "Charger", false, sorcery("4RR", 1), sorcery("3RR", 2),
            WinGoal.goal("TEAM_HIT", 30, 9), WinGoal.goal("SQUAD:5", 50, 17), Frenzy, Warren),
    Inferno('R', at(766, -10), "dragon", false, sorcery("4RR", 4), sorcery("3RR", 5),
            WinGoal.goal("BLAST:8", 30, 8), WinGoal.goal("BURN:12", 50, 16), Wildfire, Demolition),

    // Green
    Forage('G', at(307, 20), "Explorer", false, both("G", "1G", 2), both("G", "1G", 3),
            WinGoal.goal("NONBASIC:2", 5, 0), WinGoal.goal("SECOND_LAND", 15, 7), Growth),
    Hunt('G', at(307, -26), "wolf", false, both("1G", "2G", 1), both("G", "1G", 2),
            WinGoal.goal("MIGHT", 5, 0), WinGoal.goal("LARGE_ATTACK", 15, 7), Growth),
    Seedling('G', at(306, 0), "leaf", true, both("1G", "2G", 3), both("1G", "2G", 5),
            WinGoal.goal("COUNTERS:2", 5, 0), WinGoal.goal("MODIFIED", 15, 7), Growth),
    Trailblaze('G', at(481, 15), "Explorer", false, sorcery("1G", 1), sorcery("1G", 3),
            WinGoal.goal("SECOND_LAND", 10, 0), WinGoal.goal("RAMP", 25, 8), Forage),
    Renewal('G', at(565, 23), "Ghostwalk", false, sorcery("2G", 3), sorcery("2G", 6),
            WinGoal.goal("GRAVE_SIZE:5", 10, 0), WinGoal.goal("RECOVER", 25, 9), Forage),
    Thornhide('G', at(524, -23), "Guardian", true, instant("1G", 1), instant("G", 2),
            WinGoal.goal("HEROIC", 10, 0), WinGoal.goal("HEROIC:2", 25, 8), Hunt),
    Squall('G', at(598, -15), "bow", true, instant("G", 2), instant("G", 5),
            WinGoal.goal("REACH", 10, 0), WinGoal.goal("REACH:2", 25, 7), Hunt),
    Stampede('G', at(394, -13), "Trample", true, both("1G", "2G", 2), both("G", "1G", 3),
            WinGoal.goal("TRAMPLE:4", 10, 2), WinGoal.goal("BIG", 25, 10), Hunt),
    Sprout('G', at(432, 3), "leaf", false, sorcery("1G", 1), sorcery("1G", 3),
            WinGoal.goal("TOKEN:3", 10, 2), WinGoal.goal("COUNTERS:3", 25, 10), Seedling),
    Rewild('G', at(711, -12), "antler", true, both("2G", "3G", 2), both("1G", "2G", 5),
            WinGoal.goal("RELIC_TARGET", 10, 2), WinGoal.goal("RELIC_TARGET:2", 25, 10), Squall),
    Mist('G', at(682, -23), "wave", false, instant("2G", 2), instant("1G", 3),
            WinGoal.goal("BLOCK:2", 10, 2), WinGoal.goal("LIFE:5", 25, 10), Thornhide),
    Timberline('G', at(663, 13), "Pioneer", false, sorcery("3G", 3), sorcery("3G", 5),
            WinGoal.goal("RAMP:2", 20, 4), WinGoal.goal("LANDS:8", 35, 12), Trailblaze),
    Menagerie('G', at(684, 23), "wolf", false, sorcery("2G", 3), sorcery("2G", 6),
            WinGoal.goal("SECOND_CREATURE:2", 20, 4), WinGoal.goal("GREEN:4", 35, 11), Renewal),
    Colossus('G', at(506, -8), "hydra", true, sorcery("2GG", 3), sorcery("2GG", 5),
            WinGoal.goal("COUNTERS:5", 20, 5), WinGoal.goal("TITANIC", 35, 12), Seedling, Stampede),
    WildCall('G', at(775, 17), "horn", false, sorcery("3GG", 2), sorcery("2GG", 4),
            WinGoal.goal("BIG:2", 30, 8), WinGoal.goal("LANDS:9", 50, 16), Timberline, Menagerie),
    Overwhelm('G', at(627, -4), "Trample", false, sorcery("2GGG", 4), sorcery("2GGG", 6),
            WinGoal.goal("SQUAD:5", 30, 9), WinGoal.goal("TRAMPLE:9", 50, 16), Sprout, Colossus),

    // Two colors
    Stillwater('W', at(420, 29), "anchor", false, instant("1WU", 1), instant("WU", 2),
            WinGoal.goal("PAIR_WU", 10, 1), WinGoal.goal("FLASH:2", 25, 9), Rebuke, Undertow),
    Truce('U', at(695, -31), "cross", false, instant("WUU", 1), instant("WUU", 3),
            WinGoal.goal("PAIR_WU", 20, 5), WinGoal.goal("STACK_TARGET", 35, 14), Leak, Relief),
    Espionage('U', at(593, 31), "eye", false, sorcery("1UB", 1), sorcery("1UB", 4),
            WinGoal.goal("PAIR_UB", 10, 2), WinGoal.goal("MILL:7", 25, 10), Erosion, BloodBargain),
    MindSnare('B', at(731, -32), "web", false, sorcery("UB", 2), sorcery("UB", 5),
            WinGoal.goal("PAIR_UB", 20, 4), WinGoal.goal("SURVEIL:2", 35, 13), Interrogate, Undercurrent),
    Scorn('B', at(417, -20), "flame", false, sorcery("1BR", 1), sorcery("1BR", 3),
            WinGoal.goal("PAIR_BR", 10, 2), WinGoal.goal("FOE_HAND_LOSS:2", 25, 10), Extort, Ember),
    Rupture('R', at(689, -28), "axe", false, both("BR", "1BR", 3), both("BR", "1BR", 5),
            WinGoal.goal("PAIR_BR", 20, 5), WinGoal.goal("OPP_TARGET:3", 35, 13), Execution, Shatter),
    Rampage('R', at(410, 29), "Trample", true, instant("RG", 2), instant("RG", 4),
            WinGoal.goal("PAIR_RG", 10, 2), WinGoal.goal("TRAMPLE:5", 25, 10), Rush, Hunt),
    Ambush('G', at(607, -31), "Claws", false, sorcery("1RG", 1), sorcery("RG", 2),
            WinGoal.goal("PAIR_RG", 20, 4), WinGoal.goal("MULTI_TARGET", 35, 12), Hunt, Skirmish),
    Covenant('G', at(431, 29), "wolf", false, sorcery("1GW", 1), sorcery("GW", 3),
            WinGoal.goal("PAIR_GW", 10, 1), WinGoal.goal("TOKEN:3", 25, 9), Muster, Forage),
    Orchard('W', at(623, -18), "leaf", false, sorcery("2GW", 2), sorcery("2GW", 3),
            WinGoal.goal("PAIR_GW", 20, 4), WinGoal.goal("MODIFIED:4", 35, 12), Seedling, Rally),
    Tithe('W', at(412, 7), "fang", false, sorcery("WB", 2), sorcery("WB", 4),
            WinGoal.goal("PAIR_WB", 10, 2), WinGoal.goal("LIFE_ABOVE_START:7", 25, 11), Relief, BloodBargain),
    Pardon('B', at(743, 13), "Angel", true, both("2WB", "3WB", -5), both("2WB", "3WB", -3),
            WinGoal.goal("PAIR_WB", 30, 6), WinGoal.goal("FOE_EXILE:2", 50, 14), Execution, Absolution),
    ArcaneBolt('U', at(512, 14), "bolt", true, instant("1UR", 2), instant("1UR", 3),
            WinGoal.goal("PAIR_UR", 10, 2), WinGoal.goal("BLAST:3", 25, 10), Study, Spark),
    Resonance('R', at(663, -4), "spark", false, instant("2UR", 2), instant("1UR", 4),
            WinGoal.goal("PAIR_UR", 30, 6), WinGoal.goal("STACK_TARGET:3", 50, 14), Leak, EchoBlast),
    Compost('B', at(646, 5), "leaf", false, both("BG", "1BG", 3), both("BG", "1BG", 5),
            WinGoal.goal("PAIR_BG", 10, 2), WinGoal.goal("SELF_MILL:4", 25, 10), Exhumation, Forage),
    Reclamation('G', at(756, 32), "Ghostwalk", false, sorcery("1BG", 2), sorcery("BG", 5),
            WinGoal.goal("PAIR_BG", 20, 5), WinGoal.goal("RECOVER:2", 35, 13), Rekindle, Renewal),
    Sunfire('R', at(498, -30), "flame", true, instant("RW", 2), instant("RW", 3),
            WinGoal.goal("PAIR_RW", 10, 2), WinGoal.goal("BLAST:4", 25, 11), Healing, Spark),
    WarCry('W', at(716, -24), "trumpet", false, instant("2RW", 2), instant("1RW", 4),
            WinGoal.goal("PAIR_RW", 20, 4), WinGoal.goal("PACK", 35, 12), Rally, Skirmish),
    Expedition('G', at(572, 6), "Pioneer", false, sorcery("3GU", 2), sorcery("2GU", 4),
            WinGoal.goal("PAIR_GU", 10, 2), WinGoal.goal("RAMP+EXTRA_DRAW", 25, 11), Study, Trailblaze),
    Adaptation('U', at(655, 2), "hydra", true, both("1GU", "2GU", 1), both("GU", "1GU", 2),
            WinGoal.goal("PAIR_GU", 20, 4), WinGoal.goal("COUNTERS:5", 35, 12), Seedling, Survey),

    Interlude('W', at(387, 19), "Ghostwalk", true, instant("W", 2), instant("W", 4),
            WinGoal.goal("HEROIC", 10, 2), WinGoal.goal("FROM_EXILE", 25, 10), Rebuke, Veil),
    Wildwake('G', at(775, 1), "leaf", true, sorcery("2G", 3), sorcery("2G", 5),
            WinGoal.goal("SECOND_LAND:2", 20, 5), WinGoal.goal("LANDS:7", 35, 14), Seedling, Trailblaze),

    // Colorless
    Compass('C', at(0, 0), "Explorer", false, sorcery("2", 2), sorcery("2", 4),
            WinGoal.goal("COLORLESS", 5, 0), WinGoal.goal("NONBASIC:3", 15, 8)),
    Lens('C', at(81, -90), "eye", false, sorcery("3", 2), sorcery("2", 2),
            WinGoal.goal("SCRY", 10, 2), WinGoal.goal("ARTIFACT:3", 25, 10), Compass),
    Graft('C', at(81, 90), "anvil", true, sorcery("3", 1), sorcery("2", 2),
            WinGoal.goal("ARTIFACT_CREATURE", 10, 2), WinGoal.goal("MODIFIED:3", 25, 11), Compass),
    Brood('C', at(81, 180), "egg", false, sorcery("6", 2), sorcery("6", 3),
            WinGoal.goal("COLORLESS:3", 20, 6), WinGoal.goal("TOKEN:5", 35, 14), Graft),
    Oblivion('C', at(81, 0), "diamond", true, both("7", "8", 4), both("5", "6", 7),
            WinGoal.goal("LARGE_SPELL:3", 30, 8), WinGoal.goal("ARTIFACTS:5", 50, 16), Lens, Graft);

    public static final List<InvocationCore> STARTERS = List.of(Healing, Dampen, Dread, Ember, Growth);

    private static Position at(int radius, int degrees) { return new Position(radius, degrees); }

    private record Form(String sorcery, String instant, int magnitude) {
        String cost(boolean fast) { return fast ? instant : sorcery; }
    }

    private static Form both(String slow, String fast, int m) { return new Form(slow, fast, m); }
    private static Form instant(String cost, int m) { return both(null, cost, m); }
    private static Form sorcery(String cost, int m) { return both(cost, null, m); }

    private final String label;
    private final Position position;
    public final char color;
    public final String icon;
    final boolean splittable;
    private final Form base, mastered;
    private final WinGoal unlock, mastery;
    private final List<String> parents;
    private final int depth;

    InvocationCore(char sector, Position position, String icon, boolean splittable, Form base, Form mastered,
                   WinGoal unlock, WinGoal mastery, InvocationCore... prerequisites) {
        this.label = name().replaceAll("([a-z])([A-Z])", "$1 $2");
        this.color = sector;
        this.position = position;
        this.icon = icon;
        this.splittable = splittable;
        this.base = base;
        this.mastered = mastered;
        this.unlock = unlock;
        this.mastery = mastery;
        List<String> names = new ArrayList<>();
        int deepest = 0;
        for (InvocationCore parent : prerequisites) {
            names.add(parent.name());
            deepest = Math.max(deepest, parent.depth);
        }
        depth = deepest + 1;
        parents = List.copyOf(names);
    }

    @Override public String label() { return label; }
    @Override public Position position() { return position; }
    @Override public char color() { return color; }
    @Override public String icon() { return icon; }
    @Override public List<String> parents() { return parents; }
    @Override public WinGoal unlockGoal() { return unlock; }
    @Override public WinGoal masteryGoal() { return mastery; }

    @Override public int depth() { return depth; }

    @Override
    public String stage() {
        return switch (this) {
            case Healing, Dampen, Dread, Ember, Growth, Muster, Rebuke, Relief, Study, Undertow, Veil, Blight,
                    BloodBargain, Extort, Spark, Rush, Rummage, Forage, Hunt, Seedling, Compass -> "Early";
            case Bulwark, Rescue, Rally, Dissolve, Benediction, Armory, Foresight, Erosion, Leak, Icebind, Survey,
                    Undercurrent, Rebound, Exhumation, Tribute, Interrogate, Thirst, GraveMarch, ProfaneStudy,
                    Shatter, Skirmish, Warren, Panic, Wildfire, Hijack, Impulse, Kindle, Demolition, Trailblaze,
                    Renewal, Thornhide, Squall, Stampede, Sprout, Rewild, Mist, Stillwater, Espionage, Scorn,
                    Rampage, Covenant, Tithe, ArcaneBolt, Compost, Sunfire, Expedition, Lens, Graft, Interlude -> "Mid";
            case Sanctuary, Skywatch, Absolution, Vanguard, Homecoming, Denial, Reflection, Commandeer, Deluge,
                    Execution, Burial, Rekindle, Plague, Dominion, Frenzy, EchoBlast, Timberline, Menagerie,
                    Colossus, Truce, MindSnare, Rupture, Ambush, Orchard, Reclamation, WarCry, Adaptation, Brood, Wildwake ->
                    "Late";
            case Judgment, Seraphim, Archives, BorrowedTime, DarkPetition, Necromancy, Onslaught, Inferno, WildCall,
                    Overwhelm, Pardon, Resonance, Oblivion -> "Apex";
        };
    }

    public int magnitude(boolean rank) { return (rank ? mastered : base).magnitude; }

    /** The second ring on a two-color node shows the color outside its map sector. */
    public char otherColor() {
        String mana = base.cost(base.sorcery == null);
        for (int i = 0; i < mana.length(); i++) {
            char pip = mana.charAt(i);
            if (pip != color && ChampionPart.COLORS.indexOf(pip) >= 0) return pip;
        }
        return 0;
    }

    public boolean supports(boolean fast) { return base.cost(fast) != null; }

    public String cost(boolean fast, boolean rank) {
        return (rank ? mastered : base).cost(fast);
    }

    /** Show the Core at its own rank, before any other slot changes its cost or effect. */
    public String costAndMagnitude(boolean rank) {
        var build = new InvocationBuild(this, false, rank, null);
        String timing = supports(false) ? "Sorcery " + build.cost(false) : "";
        if (supports(true)) timing += (timing.isEmpty() ? "" : " / ") + "Instant " + build.cost(true);
        return timing + "  ·  " + build.magnitudeCalculation();
    }

    public String description(boolean rank) {
        return InvocationEffect.of(this, magnitude(rank), null, false).description().replace("CARDNAME", label);
    }

    /** Text for web hovers and search. Do not construct a printing on every mouse move. */
    public String summary(boolean rank) {
        return costAndMagnitude(rank) + "  ·  " + description(rank);
    }

    static InvocationCore saved(String key) {
        for (InvocationCore core : values()) {
            if (core.name().equals(key)) return core;
        }
        return null;
    }
}
