package forge.adventure.champion;

import forge.card.MagicColor;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Counts in actual Adventure duels. Each part starts its own counter when all its parents are unlocked. */
public enum Feat {
    HUMAN, ELF, GOBLIN, ZOMBIE, SHAPESHIFTER, ELEMENTAL, MERFOLK, ILLUSION, VAMPIRE,
    KNIGHT, ANGEL, SPIRIT, WIZARD, FAERIE, ROGUE, DRAGON, RAT, DEMON, CAT,
    DINOSAUR, WARRIOR, WOLF, SLIVER, SOLDIER, CLERIC,
    LEGEND("Cast legendary creatures"),
    HISTORIC("Cast historic spells"),
    MULTICOLOR("Cast multicolored creatures"),
    WHITE("Cast white creatures"),
    BLUE("Cast blue creatures"),
    BLACK("Cast black creatures"),
    RED("Cast red creatures"),
    GREEN("Cast green creatures"),
    DOUBLE_WHITE("Cast spells with at least two white mana symbols in their cost"),
    DOUBLE_BLUE("Cast spells with at least two blue mana symbols in their cost"),
    DOUBLE_BLACK("Cast spells with at least two black mana symbols in their cost"),
    DOUBLE_RED("Cast spells with at least two red mana symbols in their cost"),
    DOUBLE_GREEN("Cast spells with at least two green mana symbols in their cost"),
    DEVOTION_WHITE("Win with devotion to white of 5 or more"),
    DEVOTION_BLUE("Win with devotion to blue of 5 or more"),
    DEVOTION_BLACK("Win with devotion to black of 5 or more"),
    DEVOTION_RED("Win with devotion to red of 5 or more"),
    DEVOTION_GREEN("Win with devotion to green of 5 or more"),
    COLORLESS("Cast colorless spells"),
    ENCHANTMENT_CREATURE("Cast enchantment creatures"),
    LIFE_WIN("Win with at least 10 life more than your starting life total"),
    GRAVE_WIN("Win with 7 or more cards in your graveyard"),
    HAND_WIN("Win with 5 or more cards in your hand"),
    EMPTY_WIN("Win with an empty hand"),
    LAND_WIN("Win with 8 or more lands"),
    METAL_WIN("Win with 3 or more artifacts"),
    ENCHANTMENT_WIN("Win with 3 or more enchantments"),
    ONE_DROP("Cast creatures with mana value 1"),
    MIGHT("Cast creatures with power 3 or greater"),
    BIG("Cast creatures with power 5 or greater"),
    TITANIC("Cast creatures with power 6 or greater"),
    EXPENSIVE("Cast creatures with mana value 6 or greater"),
    ZERO("Cast creatures with power 0"),
    FLYER("Cast creatures with flying"),
    FLASH("Cast spells on an opponent's turn"),
    NONCREATURE("Cast noncreature spells"),
    CONVOKE("Cast spells with convoke"),
    IMPROVISE("Cast spells with improvise"),
    DELVE("Cast spells with delve"),
    STORM("Cast spells with storm"),
    ARTIFACT("Cast artifact spells"),
    ARTIFACT_CREATURE("Cast artifact creatures"),
    EQUIPMENT("Cast Equipment spells"),
    AURA("Cast Aura spells"),
    HEROIC("Cast spells targeting one or more creatures you control"),
    TAP_ABILITY("Activate nonmana abilities of creatures by tapping them"),
    ENCHANTMENT("Cast enchantment spells"),
    SPELL("Cast instants or sorceries"),
    GREAT_SPELL("Cast instants or sorceries with mana value 5+"),
    COMBAT_TARGET("Cast spells targeting attacking or blocking creatures"),
    MASS_DEATH("Have two or more creatures die in one turn"),
    MULTI_TARGET("Cast spells targeting 2+ creatures"),
    MULTI_PERMANENT("Cast spells targeting 2+ permanents"),
    LARGE_SPELL("Cast instants or sorceries with mana value 3+"),
    WHITE_MAGIC("Cast white instants or sorceries"),
    BLUE_MAGIC("Cast blue instants or sorceries"),
    BLACK_MAGIC("Cast black instants or sorceries"),
    RED_MAGIC("Cast red instants or sorceries"),
    GREEN_MAGIC("Cast green instants or sorceries"),
    PAIR_WU("white", "blue"),
    PAIR_UB("blue", "black"),
    PAIR_BR("black", "red"),
    PAIR_RG("red", "green"),
    PAIR_GW("green", "white"),
    PAIR_WB("white", "black"),
    PAIR_UR("blue", "red"),
    PAIR_BG("black", "green"),
    PAIR_RW("red", "white"),
    PAIR_GU("green", "blue"),
    OPP_TARGET("Cast spells targeting opposing creatures"),
    STACK_TARGET("Cast spells targeting spells on the stack"),
    FOE_DEATH("Have opposing creatures die"),
    FOE_EXILE("Have opposing creatures leave play for exile"),
    BREAK_RELIC("Have artifacts or enchantments leave play for graveyards or exile"),
    RECOVER("Return creature cards from your graveyard to your hand"),
    OWN_LIFE_LOSS("Lose life during your own turns"),
    SPELL_PAIR("Cast 2+ instants or sorceries in a turn"),
    SPELL_CHAIN("Cast 3+ instants or sorceries in one of your turns"),
    SECOND_SPELL("Cast a second spell in a turn"),
    TENTH_SPELL("Cast 10+ spells in a single turn"),
    SECOND_CREATURE("Cast a second creature spell in a turn"),
    GRAVE_CAST("Cast spells from your graveyard"),
    EXILE_CAST("Cast spells from exile"),
    KIN_CAST("Cast creatures that share a creature type with one you control"),
    KIN_DRAW("Draw cards while you control 3+ creatures sharing a creature type"),
    KIN_DEATH("Have creatures die while you control another of the same creature type"),
    KIN_ATTACK("In separate battles, attack with 5+ creatures sharing a creature type"),
    KIN_WIN("Win with 5+ creatures sharing a creature type"),
    ATTACK("Attack with creatures"),
    ALONE("Attack with exactly one creature"),
    NEW_ATTACK("Attack with creatures the turn they entered"),
    TOKEN_ATTACK("Attack with creature tokens"),
    EQUIPPED("Attack with equipped creatures"),
    ENCHANTED("Attack with creatures enchanted by your Auras"),
    MODIFIED("Attack with modified creatures"),
    HASTE("Attack with creatures with haste"),
    VIGILANCE("Attack with creatures with vigilance"),
    MENACE("Attack with creatures with menace"),
    LARGE_ATTACK("Attack with creatures with power 5 or greater"),
    LEGEND_ATTACK("Attack with legendary creatures"),
    SMALL_SQUAD("Attack with at least two creatures with power 2 or less at once"),
    FIRST_STRIKE("Attack with creatures with first strike"),
    PACK("Attack with at least three creatures at once"),
    FLOCK("Attack with at least three flyers at once"),
    ARMY("Attack with at least five creatures at once"),
    BLOCK("Block with creatures"),
    LARGE_BLOCK("Block creatures with power 4 or greater"),
    TOUGH_BLOCK("Block with creatures with toughness 4 or greater"),
    DEFENDER("Block with defenders"),
    BLOCK_FLYER("Block a flying attacker"),
    FLYING_BLOCK("Block using a flyer"),
    HIT("Deal combat damage to opponents"),
    TEAM_HIT("Deal combat damage to opponents with 3 different creatures in one turn"),
    SMALL_HIT("Hit opponents in combat with creatures with power 2 or less"),
    HASTE_HIT("Deal combat damage to opponents with creatures with haste"),
    BURN("Deal noncombat damage to opponents"),
    BLAST("Deal damage to opposing creatures with instants or sorceries"),
    CORRODE("Have opposing creatures get -1/-1 counters"),
    FLYING_HIT("Deal combat damage to opponents with flyers"),
    SKULK("Deal combat damage to opponents with skulk"),
    TRAMPLE("Deal combat damage to opponents with trample"),
    DOUBLE("Deal combat damage to opponents with double strike"),
    DEATHTOUCH("Deal damage to creatures with deathtouch sources"),
    POISON("Give opponents poison counters"),
    LIFELINK("Deal combat damage to opponents with lifelink"),
    LIFE("Gain life"),
    HEAL("Gain life on separate occasions"),
    DEATH("Have your creatures die"),
    SACRIFICE("Sacrifice creatures"),
    SCRAP("Sacrifice artifacts"),
    REVIVE("Return creature cards from your graveyard to play"),
    REVIVE_WIN("Win after returning a creature from your graveyard to play"),
    RECALL("Return creature cards from the battlefield to your hand"),
    FROM_EXILE("Put creature cards onto the battlefield from exile"),
    LAND("Put lands onto the battlefield"),
    NONBASIC("Put nonbasic lands onto the battlefield"),
    SECOND_LAND("Put two or more lands onto the battlefield in a turn"),
    RAMP("Put lands from your library onto the battlefield"),
    TOKEN("Create creature tokens"),
    ARTIFACT_TOKEN("Create artifact tokens"),
    COUNTERS("Put +1/+1 counters on your creatures"),
    SCRY("Scry"),
    SURVEIL("Surveil"),
    SELF_MILL("Put cards from your library into your graveyard"),
    MILL("Have opponents put cards from their library into their graveyard"),
    HAND_LOSS("Put cards from your hand into your graveyard"),
    FOE_HAND_LOSS("Have opponents put cards from their hand into their graveyard"),
    CARD("Put cards from your library into your hand after setup"),
    EXTRA_DRAW("Draw cards beyond the first each turn"),
    SECOND_DRAW("Draw a second card in a turn"),
    WIN("Win with your Champion on the battlefield");

    static final List<Feat> CREATURE_TYPES = Arrays.stream(values())
            .filter(feat -> feat.creatureType != null).collect(Collectors.toList());
    // Indexed in WUBRG order, matching the engine's mana cost counts.
    static final List<Feat> DOUBLE_COSTS = List.of(DOUBLE_WHITE, DOUBLE_BLUE, DOUBLE_BLACK, DOUBLE_RED, DOUBLE_GREEN);
    static final List<Feat> DEVOTION_WINS = List.of(DEVOTION_WHITE, DEVOTION_BLUE, DEVOTION_BLACK, DEVOTION_RED, DEVOTION_GREEN);
    static final List<Feat> SPELL_COLORS = List.of(WHITE_MAGIC, BLUE_MAGIC, BLACK_MAGIC, RED_MAGIC, GREEN_MAGIC);
    static final List<Feat> PAIRS = Arrays.stream(values()).filter(f -> f.pairMask != 0).collect(Collectors.toList());
    final int pairMask;
    final String creatureType;
    public final String description;

    /** Bare entries are single-word creature types, including those granted by changeling. */
    Feat() {
        pairMask = 0;
        creatureType = name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        description = "Cast " + creatureType + " creatures";
    }

    Feat(String first, String second) {
        pairMask = MagicColor.fromName(first) | MagicColor.fromName(second);
        creatureType = null;
        description = "Battles casting separate " + first + " and " + second + " instants or sorceries";
    }

    Feat(String description) {
        pairMask = 0;
        this.creatureType = null;
        this.description = description;
    }
}
