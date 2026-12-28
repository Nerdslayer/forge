package forge.adventure.champion;

/** Counts in actual Adventure duels. Each part starts its own counter when all its parents are unlocked. */
public enum Feat {
    HUMAN("Cast Human creatures"),
    ELF("Cast Elf creatures"),
    GOBLIN("Cast Goblin creatures"),
    ZOMBIE("Cast Zombie creatures"),
    SHAPESHIFTER("Cast Shapeshifter creatures"),
    ELEMENTAL("Cast Elemental creatures"),
    MULTICOLOR("Cast multicolored creatures"),
    WHITE("Cast white creatures"),
    BLUE("Cast blue creatures"),
    BLACK("Cast black creatures"),
    RED("Cast red creatures"),
    GREEN("Cast green creatures"),
    BIG("Cast creatures with power 5 or greater"),
    EXPENSIVE("Cast creatures with mana value 6 or greater"),
    ZERO("Cast creatures with power 0"),
    FLYER("Cast creatures with flying"),
    FLASH("Cast spells on an opponent's turn"),
    NONCREATURE("Cast noncreature spells"),
    GRAVE_CAST("Cast spells from your graveyard"),
    ATTACK("Attack with creatures"),
    HASTE("Attack with creatures with haste"),
    VIGILANCE("Attack with creatures with vigilance"),
    MENACE("Attack with creatures with menace"),
    LARGE_ATTACK("Attack with creatures with power 5 or greater"),
    FIRST_STRIKE("Attack with creatures with first strike"),
    PACK("Attack with at least three creatures at once"),
    FLOCK("Attack with at least three flyers at once"),
    ARMY("Attack with at least five creatures at once"),
    BLOCK("Block with creatures"),
    DEFENDER("Block with defenders"),
    BLOCK_FLYER("Block a flying attacker"),
    FLYING_BLOCK("Block using a flyer"),
    HIT("Deal combat damage to opponents"),
    BURN("Deal noncombat damage to opponents"),
    FLYING_HIT("Deal combat damage to opponents with flyers"),
    SKULK("Deal combat damage to opponents with skulk"),
    TRAMPLE("Deal combat damage to opponents with trample"),
    DOUBLE("Deal combat damage to opponents with double strike"),
    DEATHTOUCH("Deal damage to creatures with deathtouch sources"),
    LIFE("Gain life"),
    DEATH("Have your creatures die"),
    REVIVE("Return creature cards from your graveyard to play"),
    LAND("Put lands onto the battlefield"),
    RAMP("Put lands from your library onto the battlefield"),
    TOKEN("Create creature tokens"),
    COUNTERS("Put +1/+1 counters on your creatures"),
    SCRY("Scry"),
    CARD("Put cards from your library into your hand after setup"),
    WIN("Win with your Champion on the battlefield");

    public final String description;

    Feat(String description) {
        this.description = description;
    }
}
