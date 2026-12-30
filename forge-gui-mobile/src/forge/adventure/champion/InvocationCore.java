package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Position;

import java.util.ArrayList;
import java.util.List;

/**
 * Names are permanent save and portrait IDs. Overview placements are radius and angle from
 * the middle of the color sector, or from due north inside the colorless hub. They are stable
 * as the web is discovered. A null placement lets the web grow another outer branch.
 * Each rank owns its entire cost, timing and M. A goal counts battle events, then charges shards.
 */
public enum InvocationCore implements InvocationPart {
    // Starters
    Healing('W', at(183, 0), "cross", true, both("W", "1W", 2), both("W", "1W", 3),
            null, goal(Feat.WHITE_MAGIC, 15, 5)),
    Dampen('U', at(183, 0), "wave", true, both("U", "1U", 3), both("U", "1U", 5),
            null, goal(Feat.BLUE_MAGIC, 15, 5)),
    Dread('B', at(183, 0), "skull", false, both("B", "2B", 0), both("B", "2B", 2),
            null, goal(Feat.BLACK_MAGIC, 15, 5)),
    Ember('R', at(183, 0), "flame", false, both("1R", "2R", 3), both("1R", "2R", 4),
            null, goal(Feat.RED_MAGIC, 15, 5)),
    Growth('G', at(183, 0), "leaf", true, both("G", "1G", 2), both("G", "1G", 4),
            null, goal(Feat.GREEN_MAGIC, 15, 5)),

    // White
    Muster('W', at(304, -26), "trumpet", false, both("1W", "2W", 3), both("1W", "2W", 4),
            goal(Feat.TOKEN, 10, 0), goal(Feat.TOKEN_ATTACK, 24, 6), Healing),
    Rebuke('W', at(307, 16), "swords", true, both("1W", "2W", 2), both("W", "1W", 4),
            goal(Feat.BLOCK, 12, 0), goal(Feat.LARGE_BLOCK, 12, 7), Healing),
    Relief('W', at(307, -5), "Charger", false, both("1W", "2W", 2), both("W", "1W", 3),
            goal(Feat.HEAL, 12, 0), goal(Feat.LIFE_WIN, 6, 7), Healing),
    Bulwark('W', at(560, 25), "Guardian", true, instant("W", 1), instant("W", 3),
            goal(Feat.TOUGH_BLOCK, 10, 0), goal(Feat.DEFENDER, 16, 7), Rebuke),
    Rescue('W', at(407, -17), "Angel", false, sorcery("1W", 2), sorcery("W", 3),
            goal(Feat.DEATH, 20, 0), goal(Feat.REVIVE, 9, 9), Muster),
    Rally('W', at(514, -26), "horn", false, both("2W", "3W", 2), both("1W", "2W", 4),
            goal(Feat.PACK, 10, 0), goal(Feat.TEAM_HIT, 9, 9), Muster),
    Dissolve('W', at(507, 15), "diamond", true, both("W", "1W", 2), both("W", "1W", 4),
            goal(Feat.ARTIFACT, 15, 0), goal(Feat.BREAK_RELIC, 12, 8), Rebuke),
    Sanctuary('W', at(661, 31), "Guardian", true, instant("1W", 1), instant("W", 2),
            goal(Feat.HEROIC, 18, 2), goal(Feat.MULTI_TARGET, 12, 10), Bulwark),
    Skywatch('W', at(625, -7), "Bird", false, both("2W", "3W", 3), both("1W", "2W", 4),
            goal(Feat.TOKEN_ATTACK, 28, 3), goal(Feat.FLYING_HIT, 55, 10), Rally),
    Armory('W', at(619, 10), "axe", false, sorcery("1W", 3), sorcery("W", 4),
            goal(Feat.EQUIPMENT, 14, 2), goal(Feat.AURA, 15, 9), Dissolve),
    Absolution('W', at(656, 20), "scythe", true, both("2W", "3W", 2), both("1W", "2W", 3),
            goal(Feat.FOE_EXILE, 10, 4), goal(Feat.WHITE_MAGIC, 36, 12), Dissolve),
    Benediction('W', at(543, 1), "cross", true, instant("2W", 1), instant("1W", 2),
            goal(Feat.LIFE, 75, 2), goal(Feat.LIFELINK, 40, 9), Relief),
    Vanguard('W', at(625, -31), "swords", false, sorcery("3W", 2), sorcery("2W", 3),
            goal(Feat.SMALL_SQUAD, 16, 3), goal(Feat.ARMY, 10, 12), Rally),
    Homecoming('W', at(507, -10), "Ghostwalk", false, sorcery("3W", 4), sorcery("2W", 6),
            goal(Feat.REVIVE, 12, 5), goal(Feat.REVIVE_WIN, 10, 13), Rescue, Relief),
    Judgment('W', at(759, 25), "anvil", false, sorcery("4WW", 2), sorcery("3WW", 4),
            goal(Feat.FOE_DEATH, 50, 8), goal(Feat.DOUBLE_WHITE, 32, 16), Sanctuary, Absolution),
    Seraphim('W', at(724, -1), "Angel", false, sorcery("3WW", 3), sorcery("3WW", 4),
            goal(Feat.ANGEL, 18, 7), goal(Feat.LIFE_WIN, 12, 14), Skywatch, Benediction),

    // Blue
    Study('U', at(308, 24), "Researcher", false, both("3U", "4U", 4), both("UU", "2U", 4),
            goal(Feat.SECOND_DRAW, 8, 0), goal(Feat.EXTRA_DRAW, 32, 7), Dampen),
    Undertow('U', at(303, -26), "anchor", true, instant("U", 2), instant("U", 4),
            goal(Feat.FLASH, 8, 0), goal(Feat.OPP_TARGET, 16, 7), Dampen),
    Foresight('U', at(420, 7), "eye", false, both("U", "1U", 1), both("U", "1U", 2),
            goal(Feat.SCRY, 14, 0), goal(Feat.SPELL_PAIR, 12, 8), Study),
    Erosion('U', at(472, 29), "wave", false, both("1U", "2U", 2), both("1U", "2U", 4),
            goal(Feat.MILL, 24, 0), goal(Feat.MILL, 85, 8), Study),
    Leak('U', at(516, -30), "bolt", false, instant("1U", 1), instant("1U", 3),
            goal(Feat.FLASH, 14, 0), goal(Feat.STACK_TARGET, 14, 10), Undertow),
    Icebind('U', at(382, -10), "anchor", true, instant("1U", 1), instant("1U", 2),
            goal(Feat.OPP_TARGET, 12, 0), goal(Feat.BLOCK, 32, 7), Undertow),
    Veil('U', at(305, 3), "Ghostwalk", true, instant("U", 1), instant("U", 2),
            goal(Feat.HEROIC, 10, 0), goal(Feat.FLASH, 22, 8), Dampen),
    Survey('U', at(545, 3), "Explorer", false, both("1U", "2U", 2), both("U", "1U", 4),
            goal(Feat.CARD, 35, 2), goal(Feat.HAND_WIN, 9, 8), Foresight),
    Undercurrent('U', at(618, 20), "fin", false, sorcery("U", 3), sorcery("U", 5),
            goal(Feat.SELF_MILL, 22, 0), goal(Feat.SURVEIL, 18, 8), Study),
    Rebound('U', at(466, -19), "wave", true, both("2U", "3U", 2), both("1U", "2U", 5),
            goal(Feat.RECALL, 10, 3), goal(Feat.FLASH, 26, 10), Undertow),
    Denial('U', at(610, -24), "diamond", false, instant("UU", 2), instant("UU", 5),
            goal(Feat.STACK_TARGET, 12, 4), goal(Feat.DOUBLE_BLUE, 25, 11), Leak),
    Reflection('U', at(668, -7), "butterfly", false, both("1UU", "2UU", 2), both("1UU", "2UU", 5),
            goal(Feat.HEROIC, 25, 4), goal(Feat.TOKEN, 50, 12), Veil, Survey),
    Commandeer('U', at(689, -17), "kraken", false, sorcery("2UU", 2), sorcery("2UU", 4),
            goal(Feat.OPP_TARGET, 28, 6), goal(Feat.DOUBLE_BLUE, 32, 13), Rebound, Denial),
    Deluge('U', at(564, -12), "wave", false, instant("3U", 3), instant("2U", 6),
            goal(Feat.BLOCK, 40, 5), goal(Feat.FLASH, 36, 12), Icebind, Rebound),
    Archives('U', at(720, 10), "Researcher", false, both("4UU", "5UU", 6), both("3UU", "4UU", 8),
            goal(Feat.EXTRA_DRAW, 45, 6), goal(Feat.HAND_WIN, 14, 14), Survey, Undercurrent),
    BorrowedTime('U', at(793, -20), "gear", false, sorcery("5UU", 1), sorcery("3UU", 2),
            goal(Feat.SPELL_CHAIN, 14, 12), goal(Feat.DOUBLE_BLUE, 48, 20), Denial, Archives),

    // Black
    Blight('B', at(309, 16), "scythe", true, both("B", "1B", 2), both("B", "1B", 3),
            goal(Feat.FOE_DEATH, 14, 0), goal(Feat.OPP_TARGET, 22, 7), Dread),
    BloodBargain('B', at(306, -4), "fang", false, both("2B", "3B", -3), both("1B", "2B", -1),
            goal(Feat.OWN_LIFE_LOSS, 12, 0), goal(Feat.EXTRA_DRAW, 25, 7), Dread),
    Exhumation('B', at(553, -3), "skull", false, both("B", "1B", 3), both("B", "1B", 6),
            goal(Feat.DEATH, 18, 0), goal(Feat.RECOVER, 9, 7), BloodBargain),
    Tribute('B', at(500, 17), "horns", false, both("2B", "3B", 1), both("1B", "2B", 2),
            goal(Feat.SACRIFICE, 10, 0), goal(Feat.FOE_DEATH, 38, 8), Blight),
    Extort('B', at(304, -26), "eye", false, sorcery("2B", 1), sorcery("2B", 3),
            goal(Feat.FOE_HAND_LOSS, 10, 0), goal(Feat.FOE_HAND_LOSS, 28, 9), Dread),
    Interrogate('B', at(514, -30), "Researcher", false, sorcery("B", 1), sorcery("B", 3),
            goal(Feat.FOE_HAND_LOSS, 20, 3), goal(Feat.BLACK_MAGIC, 32, 10), Extort),
    Thirst('B', at(568, 26), "fang", true, both("BB", "1BB", 1), both("BB", "1BB", 3),
            goal(Feat.LIFELINK, 20, 2), goal(Feat.VAMPIRE, 16, 9), Blight),
    Execution('B', at(464, 5), "axe", true, both("2B", "3B", -4), both("2B", "3B", -2),
            goal(Feat.OPP_TARGET, 24, 4), goal(Feat.OWN_LIFE_LOSS, 35, 12), Blight, BloodBargain),
    GraveMarch('B', at(752, 1), "skull", false, sorcery("2BB", 2), sorcery("1BB", 2),
            goal(Feat.ZOMBIE, 15, 2), goal(Feat.TOKEN_ATTACK, 34, 9), Exhumation),
    ProfaneStudy('B', at(527, -15), "eye", false, sorcery("1BB", 1), sorcery("1BB", 2),
            goal(Feat.SURVEIL, 10, 2), goal(Feat.GRAVE_WIN, 9, 9), BloodBargain),
    Burial('B', at(647, -15), "scythe", false, sorcery("1B", 3), sorcery("B", 5),
            goal(Feat.SELF_MILL, 45, 4), goal(Feat.GRAVE_CAST, 14, 12), Exhumation, ProfaneStudy),
    Rekindle('B', at(671, -6), "Ghostwalk", false, sorcery("1B", 2), sorcery("1B", 4),
            goal(Feat.REVIVE, 9, 4), goal(Feat.SACRIFICE, 26, 11), Exhumation),
    Plague('B', at(418, 29), "skull", false, sorcery("2BB", 2), sorcery("2BB", 4),
            goal(Feat.FOE_DEATH, 42, 5), goal(Feat.DOUBLE_BLACK, 28, 13), Blight),
    Dominion('B', at(632, 17), "horns", false, both("2B", "3B", 1), both("2B", "3B", 3),
            goal(Feat.SACRIFICE, 24, 5), goal(Feat.DEATH, 65, 13), Execution, Tribute),
    DarkPetition('B', at(626, -25), "Researcher", false, sorcery("1BB", 3), sorcery("1BB", 5),
            goal(Feat.GRAVE_WIN, 12, 8), goal(Feat.BLACK_MAGIC, 48, 16), Interrogate, ProfaneStudy),
    Necromancy('B', at(764, -12), "Ghostwalk", false, sorcery("3BB", -5), sorcery("1BB", -2),
            goal(Feat.REVIVE_WIN, 10, 10), goal(Feat.REVIVE, 26, 18), Rekindle, Burial),

    // Red
    Spark('R', at(307, -26), "bolt", true, both("R", "1R", 2), both("R", "1R", 3),
            goal(Feat.BURN, 12, 0), goal(Feat.BLAST, 28, 7), Ember),
    Rush('R', at(310, 16), "Fast", true, sorcery("R", 2), sorcery("R", 3),
            goal(Feat.HASTE, 10, 0), goal(Feat.NEW_ATTACK, 22, 6), Ember),
    Rummage('R', at(303, -4), "Researcher", false, both("2R", "3R", 3), both("1R", "2R", 4),
            goal(Feat.HAND_LOSS, 9, 0), goal(Feat.SECOND_DRAW, 16, 8), Ember),
    Shatter('R', at(587, -22), "anvil", true, instant("R", 2), instant("R", 5),
            goal(Feat.ARTIFACT, 12, 0), goal(Feat.BREAK_RELIC, 10, 8), Spark),
    Skirmish('R', at(520, 25), "swords", true, instant("1R", 1), instant("R", 2),
            goal(Feat.FIRST_STRIKE, 12, 0), goal(Feat.HEROIC, 22, 8), Rush),
    Warren('R', at(623, 19), "goblin", false, sorcery("1RR", 2), sorcery("1RR", 3),
            goal(Feat.GOBLIN, 15, 0), goal(Feat.TOKEN_ATTACK, 28, 9), Rush),
    Panic('R', at(535, 12), "horn", false, sorcery("1R", 2), sorcery("R", 2),
            goal(Feat.MENACE, 10, 0), goal(Feat.TEAM_HIT, 9, 8), Rush),
    Wildfire('R', at(512, -14), "flame", false, sorcery("1RR", 2), sorcery("1RR", 3),
            goal(Feat.BLAST, 30, 3), goal(Feat.DOUBLE_RED, 24, 11), Spark),
    Hijack('R', at(643, 7), "horns", false, sorcery("2R", 2), sorcery("1R", 5),
            goal(Feat.HASTE_HIT, 40, 3), goal(Feat.SACRIFICE, 18, 10), Panic),
    Impulse('R', at(437, 5), "eye", false, sorcery("1R", 3), sorcery("R", 4),
            goal(Feat.SECOND_SPELL, 18, 3), goal(Feat.EXILE_CAST, 18, 10), Rummage),
    Kindle('R', at(408, -9), "spark", false, sorcery("2R", 4), sorcery("2R", 5),
            goal(Feat.SPELL_PAIR, 12, 3), goal(Feat.SPELL_CHAIN, 12, 11), Rummage, Spark),
    Demolition('R', at(684, -17), "axe", false, both("1R", "2R", 0), both("1R", "2R", 2),
            goal(Feat.BREAK_RELIC, 14, 3), goal(Feat.BURN, 65, 10), Shatter),
    Frenzy('R', at(629, 30), "Claws", false, instant("2R", 1), instant("1R", 2),
            goal(Feat.FIRST_STRIKE, 22, 5), goal(Feat.DOUBLE, 36, 12), Skirmish),
    EchoBlast('R', at(545, -1), "bolt", false, instant("1R", 3), instant("R", 5),
            goal(Feat.SPELL_CHAIN, 10, 6), goal(Feat.STACK_TARGET, 18, 13), Impulse, Kindle),
    Onslaught('R', at(730, 24), "Charger", false, sorcery("4RR", 1), sorcery("3RR", 2),
            goal(Feat.TEAM_HIT, 14, 9), goal(Feat.ARMY, 16, 17), Frenzy, Warren),
    Inferno('R', at(766, -10), "dragon", false, sorcery("4RR", 4), sorcery("3RR", 5),
            goal(Feat.BLAST, 75, 8), goal(Feat.BURN, 100, 16), Wildfire, Demolition),

    // Green
    Forage('G', at(307, 20), "Explorer", false, both("G", "1G", 2), both("G", "1G", 3),
            goal(Feat.LAND, 24, 0), goal(Feat.SECOND_LAND, 12, 7), Growth),
    Hunt('G', at(307, -26), "wolf", false, both("1G", "2G", 1), both("G", "1G", 2),
            goal(Feat.MIGHT, 12, 0), goal(Feat.LARGE_ATTACK, 20, 7), Growth),
    Seedling('G', at(306, 0), "leaf", true, both("1G", "2G", 3), both("1G", "2G", 5),
            goal(Feat.COUNTERS, 16, 0), goal(Feat.MODIFIED, 24, 7), Growth),
    Trailblaze('G', at(481, 15), "Explorer", false, sorcery("1G", 1), sorcery("1G", 3),
            goal(Feat.SECOND_LAND, 8, 0), goal(Feat.RAMP, 14, 8), Forage),
    Renewal('G', at(565, 23), "Ghostwalk", false, sorcery("2G", 3), sorcery("2G", 6),
            goal(Feat.SELF_MILL, 25, 0), goal(Feat.RECOVER, 14, 9), Forage),
    Thornhide('G', at(524, -23), "Guardian", true, instant("1G", 1), instant("G", 2),
            goal(Feat.HEROIC, 14, 0), goal(Feat.FLASH, 20, 8), Hunt),
    Squall('G', at(598, -15), "bow", true, instant("G", 2), instant("G", 5),
            goal(Feat.BLOCK_FLYER, 6, 0), goal(Feat.FLYER, 22, 7), Hunt),
    Stampede('G', at(394, -13), "Trample", true, both("1G", "2G", 2), both("G", "1G", 3),
            goal(Feat.TRAMPLE, 28, 2), goal(Feat.BIG, 24, 10), Hunt),
    Sprout('G', at(432, 3), "leaf", false, sorcery("1G", 1), sorcery("1G", 3),
            goal(Feat.TOKEN, 20, 2), goal(Feat.TOKEN_ATTACK, 36, 10), Seedling),
    Rewild('G', at(711, -12), "antler", true, both("2G", "3G", 2), both("1G", "2G", 5),
            goal(Feat.BREAK_RELIC, 10, 2), goal(Feat.GREEN_MAGIC, 28, 10), Squall),
    Mist('G', at(682, -23), "wave", false, instant("2G", 2), instant("1G", 3),
            goal(Feat.BLOCK, 25, 2), goal(Feat.LIFE_WIN, 8, 10), Thornhide),
    Timberline('G', at(663, 13), "Pioneer", false, sorcery("3G", 3), sorcery("3G", 5),
            goal(Feat.RAMP, 16, 4), goal(Feat.LAND_WIN, 10, 12), Trailblaze),
    Menagerie('G', at(684, 23), "wolf", false, sorcery("2G", 3), sorcery("2G", 6),
            goal(Feat.SECOND_CREATURE, 18, 4), goal(Feat.GREEN, 45, 11), Renewal),
    Colossus('G', at(506, -8), "hydra", true, sorcery("2GG", 3), sorcery("2GG", 5),
            goal(Feat.COUNTERS, 50, 5), goal(Feat.TITANIC, 18, 12), Seedling, Stampede),
    WildCall('G', at(775, 17), "horn", false, sorcery("3GG", 2), sorcery("2GG", 4),
            goal(Feat.BIG, 32, 8), goal(Feat.LAND_WIN, 15, 16), Timberline, Menagerie),
    Overwhelm('G', at(627, -4), "Trample", false, sorcery("2GGG", 4), sorcery("2GGG", 6),
            goal(Feat.ARMY, 12, 9), goal(Feat.TRAMPLE, 100, 16), Sprout, Colossus),

    // Two colors
    Stillwater('W', at(420, 29), "anchor", false, instant("1WU", 1), instant("WU", 2),
            goal(Feat.PAIR_WU, 3, 1), goal(Feat.FLASH, 24, 9), Rebuke, Undertow),
    Truce('U', at(695, -31), "cross", false, instant("WUU", 1), instant("WUU", 3),
            goal(Feat.PAIR_WU, 6, 5), goal(Feat.STACK_TARGET, 24, 14), Leak, Relief),
    Espionage('U', at(593, 31), "eye", false, sorcery("1UB", 1), sorcery("1UB", 4),
            goal(Feat.PAIR_UB, 4, 2), goal(Feat.MILL, 75, 10), Erosion, BloodBargain),
    MindSnare('B', at(731, -32), "web", false, sorcery("UB", 2), sorcery("UB", 5),
            goal(Feat.PAIR_UB, 6, 4), goal(Feat.SURVEIL, 25, 13), Interrogate, Undercurrent),
    Scorn('B', at(417, -20), "flame", false, sorcery("1BR", 1), sorcery("1BR", 3),
            goal(Feat.PAIR_BR, 4, 2), goal(Feat.FOE_HAND_LOSS, 25, 10), Extort, Ember),
    Rupture('R', at(689, -28), "axe", false, both("BR", "1BR", 3), both("BR", "1BR", 5),
            goal(Feat.PAIR_BR, 6, 5), goal(Feat.BREAK_RELIC, 18, 13), Execution, Shatter),
    Rampage('R', at(410, 29), "Trample", true, instant("RG", 2), instant("RG", 4),
            goal(Feat.PAIR_RG, 3, 2), goal(Feat.TRAMPLE, 55, 10), Rush, Hunt),
    Ambush('G', at(607, -31), "Claws", false, sorcery("1RG", 1), sorcery("RG", 2),
            goal(Feat.PAIR_RG, 5, 4), goal(Feat.MULTI_TARGET, 16, 12), Hunt, Skirmish),
    Covenant('G', at(431, 29), "wolf", false, sorcery("1GW", 1), sorcery("GW", 3),
            goal(Feat.PAIR_GW, 3, 1), goal(Feat.TOKEN, 38, 9), Muster, Forage),
    Orchard('W', at(623, -18), "leaf", false, sorcery("2GW", 2), sorcery("2GW", 3),
            goal(Feat.PAIR_GW, 5, 4), goal(Feat.MODIFIED, 36, 12), Seedling, Rally),
    Tithe('W', at(412, 7), "fang", false, sorcery("WB", 2), sorcery("WB", 4),
            goal(Feat.PAIR_WB, 4, 2), goal(Feat.LIFE_WIN, 10, 11), Relief, BloodBargain),
    Pardon('B', at(743, 13), "Angel", true, both("2WB", "3WB", -5), both("2WB", "3WB", -3),
            goal(Feat.PAIR_WB, 7, 6), goal(Feat.FOE_EXILE, 20, 14), Execution, Absolution),
    ArcaneBolt('U', at(512, 14), "bolt", true, instant("1UR", 2), instant("1UR", 3),
            goal(Feat.PAIR_UR, 3, 2), goal(Feat.SPELL_PAIR, 16, 10), Study, Spark),
    Resonance('R', at(663, -4), "spark", false, instant("2UR", 2), instant("1UR", 4),
            goal(Feat.PAIR_UR, 7, 6), goal(Feat.SPELL_CHAIN, 16, 14), Leak, EchoBlast),
    Compost('B', at(646, 5), "leaf", false, both("BG", "1BG", 3), both("BG", "1BG", 5),
            goal(Feat.PAIR_BG, 4, 2), goal(Feat.SELF_MILL, 60, 10), Exhumation, Forage),
    Reclamation('G', at(756, 32), "Ghostwalk", false, sorcery("1BG", 2), sorcery("BG", 5),
            goal(Feat.PAIR_BG, 6, 5), goal(Feat.RECOVER, 20, 13), Rekindle, Renewal),
    Sunfire('R', at(498, -30), "flame", true, instant("RW", 2), instant("RW", 3),
            goal(Feat.PAIR_RW, 4, 2), goal(Feat.BURN, 55, 11), Healing, Spark),
    WarCry('W', at(716, -24), "trumpet", false, instant("2RW", 2), instant("1RW", 4),
            goal(Feat.PAIR_RW, 6, 4), goal(Feat.FIRST_STRIKE, 32, 12), Rally, Skirmish),
    Expedition('G', at(572, 6), "Pioneer", false, sorcery("3GU", 2), sorcery("2GU", 4),
            goal(Feat.PAIR_GU, 4, 2), goal(Feat.RAMP, 20, 11), Study, Trailblaze),
    Adaptation('U', at(655, 2), "hydra", true, both("1GU", "2GU", 1), both("GU", "1GU", 2),
            goal(Feat.PAIR_GU, 6, 4), goal(Feat.COUNTERS, 55, 12), Seedling, Survey),

    Interlude('W', at(387, 19), "Ghostwalk", true, instant("W", 2), instant("W", 4),
            goal(Feat.HEROIC, 12, 2), goal(Feat.FROM_EXILE, 12, 10), Rebuke, Veil),
    Wildwake('G', at(775, 1), "leaf", true, sorcery("2G", 3), sorcery("2G", 5),
            goal(Feat.SECOND_LAND, 16, 5), goal(Feat.COUNTERS, 60, 14), Seedling, Trailblaze),

    // Colorless
    Compass('C', at(0, 0), "Explorer", false, sorcery("2", 2), sorcery("2", 4),
            goal(Feat.COLORLESS, 15, 0), goal(Feat.NONBASIC, 18, 8)),
    Lens('C', at(81, -90), "eye", false, sorcery("3", 2), sorcery("2", 2),
            goal(Feat.SCRY, 22, 2), goal(Feat.ARTIFACT, 36, 10), Compass),
    Graft('C', at(81, 90), "anvil", true, sorcery("3", 1), sorcery("2", 2),
            goal(Feat.ARTIFACT_CREATURE, 18, 2), goal(Feat.MODIFIED, 35, 11), Compass),
    Brood('C', at(81, 180), "egg", false, sorcery("6", 2), sorcery("6", 3),
            goal(Feat.METAL_WIN, 8, 6), goal(Feat.COLORLESS, 55, 14), Graft),
    Oblivion('C', at(81, 0), "diamond", true, both("7", "8", 4), both("5", "6", 7),
            goal(Feat.LARGE_SPELL, 35, 8), goal(Feat.METAL_WIN, 15, 16), Lens, Graft);

    public static final List<InvocationCore> STARTERS = List.of(Healing, Dampen, Dread, Ember, Growth);

    private static Position at(int radius, int degrees) { return new Position(radius, degrees); }

    private record Goal(Feat feat, int amount, int shards) {}
    private record Form(String sorcery, String instant, int magnitude) {
        String cost(boolean fast) { return fast ? instant : sorcery; }
    }

    private static Form both(String slow, String fast, int m) { return new Form(slow, fast, m); }
    private static Form instant(String cost, int m) { return both(null, cost, m); }
    private static Form sorcery(String cost, int m) { return both(cost, null, m); }
    private static Goal goal(Feat feat, int amount, int shards) { return new Goal(feat, amount, shards); }

    private final String label;
    private final Position position;
    public final char color;
    public final String icon;
    final boolean splittable;
    private final Form base, mastered;
    private final Goal unlock, mastery;
    private final List<String> parents;
    private final int depth;

    InvocationCore(char sector, Position position, String icon, boolean splittable, Form base, Form mastered,
                   Goal unlock, Goal mastery, InvocationCore... prerequisites) {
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
    @Override public Feat feat() { return unlock == null ? mastery.feat : unlock.feat; }
    @Override public int target() { return unlock == null ? 0 : unlock.amount; }
    @Override public int price() { return unlock == null ? 0 : unlock.shards; }
    @Override public Feat objective() { return mastery.feat; }
    @Override public int goal() { return mastery.amount; }
    @Override public int masteryPrice() { return mastery.shards; }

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

    /** Text for web hovers and search. Do not construct a printing on every mouse move. */
    public String summary(boolean rank) {
        var build = new InvocationBuild(this, false, rank, null);
        String timing = supports(false) ? "Sorcery " + build.cost(false) : "";
        if (supports(true)) timing += (timing.isEmpty() ? "" : " / ") + "Instant " + build.cost(true);
        String text = InvocationEffect.of(this, magnitude(rank), null, false).description().replace("CARDNAME", label);
        return timing + "  ·  " + build.magnitudeCalculation() + "  ·  " + text;
    }

    static InvocationCore saved(String key) {
        for (InvocationCore core : values()) {
            if (core.name().equals(key)) return core;
        }
        return null;
    }
}
