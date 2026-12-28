package forge.adventure.champion;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Counts in actual Adventure duels. Each part starts its own counter when all its parents are unlocked. */
public enum Feat {
    HUMAN, ELF, GOBLIN, ZOMBIE, SHAPESHIFTER, ELEMENTAL, MERFOLK, ILLUSION, VAMPIRE,
    KNIGHT, ANGEL, SPIRIT, WIZARD, FAERIE, ROGUE, DRAGON, RAT, DEMON, CAT,
    DINOSAUR, WARRIOR, WOLF, SLIVER,
    MULTICOLOR("Cast multicolored creatures"),
    WHITE("Cast white creatures"),
    BLUE("Cast blue creatures"),
    BLACK("Cast black creatures"),
    RED("Cast red creatures"),
    GREEN("Cast green creatures"),
    ONE_DROP("Cast creatures with mana value 1"),
    MIGHT("Cast creatures with power 3 or greater"),
    BIG("Cast creatures with power 5 or greater"),
    TITANIC("Cast creatures with power 6 or greater"),
    EXPENSIVE("Cast creatures with mana value 6 or greater"),
    ZERO("Cast creatures with power 0"),
    FLYER("Cast creatures with flying"),
    FLASH("Cast spells on an opponent's turn"),
    NONCREATURE("Cast noncreature spells"),
    ARTIFACT("Cast artifact spells"),
    ENCHANTMENT("Cast enchantment spells"),
    SPELL("Cast instants or sorceries"),
    SPELL_PAIR("Cast 2+ instants or sorceries in a turn"),
    SPELL_CHAIN("Cast 3+ instants or sorceries in one of your turns"),
    GRAVE_CAST("Cast spells from your graveyard"),
    KIN_CAST("Cast creatures that share a creature type with one you control"),
    KIN_DRAW("Draw cards while you control 3+ creatures sharing a creature type"),
    KIN_DEATH("Have creatures die while you control another of the same creature type"),
    KIN_ATTACK("In separate battles, attack with 5+ creatures sharing a creature type"),
    KIN_WIN("Win with 5+ creatures sharing a creature type"),
    ATTACK("Attack with creatures"),
    ALONE("Attack with exactly one creature"),
    NEW_ATTACK("Attack with creatures the turn they entered"),
    TOKEN_ATTACK("Attack with creature tokens"),
    HASTE("Attack with creatures with haste"),
    VIGILANCE("Attack with creatures with vigilance"),
    MENACE("Attack with creatures with menace"),
    LARGE_ATTACK("Attack with creatures with power 5 or greater"),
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
    SMALL_HIT("Hit opponents in combat with creatures with power 2 or less"),
    HASTE_HIT("Deal combat damage to opponents with creatures with haste"),
    BURN("Deal noncombat damage to opponents"),
    FLYING_HIT("Deal combat damage to opponents with flyers"),
    SKULK("Deal combat damage to opponents with skulk"),
    TRAMPLE("Deal combat damage to opponents with trample"),
    DOUBLE("Deal combat damage to opponents with double strike"),
    DEATHTOUCH("Deal damage to creatures with deathtouch sources"),
    POISON("Give opponents poison counters"),
    LIFELINK("Deal combat damage to opponents with lifelink"),
    LIFE("Gain life"),
    DEATH("Have your creatures die"),
    SACRIFICE("Sacrifice creatures"),
    REVIVE("Return creature cards from your graveyard to play"),
    REVIVE_WIN("Win after returning a creature from your graveyard to play"),
    RECALL("Return creature cards from the battlefield to your hand"),
    FROM_EXILE("Put creature cards onto the battlefield from exile"),
    LAND("Put lands onto the battlefield"),
    NONBASIC("Put nonbasic lands onto the battlefield"),
    SECOND_LAND("Put two or more lands onto the battlefield in a turn"),
    RAMP("Put lands from your library onto the battlefield"),
    TOKEN("Create creature tokens"),
    COUNTERS("Put +1/+1 counters on your creatures"),
    SCRY("Scry"),
    CARD("Put cards from your library into your hand after setup"),
    EXTRA_DRAW("Draw cards beyond the first each turn"),
    WIN("Win with your Champion on the battlefield");

    static final List<Feat> CREATURE_TYPES = Arrays.stream(values())
            .filter(feat -> feat.creatureType != null).collect(Collectors.toList());
    final String creatureType;
    public final String description;

    /** Bare entries are single-word creature types, including those granted by changeling. */
    Feat() {
        creatureType = name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        description = "Cast " + creatureType + " creatures";
    }

    Feat(String description) {
        this.creatureType = null;
        this.description = description;
    }
}
