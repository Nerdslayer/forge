package forge.adventure.champion;

import forge.card.MagicColor;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Per-game counters and high-water marks shared by both Soulforge workshops. */
public enum Feat {
    HUMAN, ELF, GOBLIN, ZOMBIE, SHAPESHIFTER, ELEMENTAL, MERFOLK, ILLUSION, VAMPIRE,
    KNIGHT, ANGEL, SPIRIT, WIZARD, FAERIE, ROGUE, DRAGON, RAT, DEMON, CAT,
    DINOSAUR, WARRIOR, WOLF, SLIVER, SOLDIER, CLERIC,
    LEGEND("cast # legendary creature~"),
    HISTORIC("cast # historic spell~"),
    MULTICOLOR("cast # multicolored creature~"),
    WHITE("cast # white creature~"),
    BLUE("cast # blue creature~"),
    BLACK("cast # black creature~"),
    RED("cast # red creature~"),
    GREEN("cast # green creature~"),
    DOUBLE_WHITE("cast # spell~ with 2+ white mana symbols"),
    DOUBLE_BLUE("cast # spell~ with 2+ blue mana symbols"),
    DOUBLE_BLACK("cast # spell~ with 2+ black mana symbols"),
    DOUBLE_RED("cast # spell~ with 2+ red mana symbols"),
    DOUBLE_GREEN("cast # spell~ with 2+ green mana symbols"),
    DEVOTION_WHITE("reached % devotion to white"),
    DEVOTION_BLUE("reached % devotion to blue"),
    DEVOTION_BLACK("reached % devotion to black"),
    DEVOTION_RED("reached % devotion to red"),
    DEVOTION_GREEN("reached % devotion to green"),
    COLORLESS("cast # colorless spell~"),
    ENCHANTMENT_CREATURE("cast # enchantment creature~"),
    ONE_DROP("cast # creature~ of mana value 1"),
    MIGHT("cast # creature~ with power 3+"),
    BIG("cast # creature~ with power 5+"),
    TITANIC("cast # creature~ with power 6+"),
    EXPENSIVE("cast # creature~ of mana value 6+"),
    ZERO("cast # zero-power creature~"),
    FLYER("cast # creature~ with flying"),
    FLASH("cast # spell~ outside your turn"),
    NONCREATURE("cast # noncreature spell~"),
    CONVOKE("cast a spell with convoke"),
    IMPROVISE("cast a spell with improvise"),
    DELVE("cast a spell with delve"),
    STORM("cast a spell with storm"),
    CIPHER("cast a spell with cipher"),
    ARTIFACT("cast # artifact spell~"),
    ARTIFACT_CREATURE("cast # artifact creature~"),
    EQUIPMENT("cast # Equipment spell~"),
    GEAR("cast # Aura or Equipment spell~"),
    ETB_CREATURE("cast # creature~ with an enters-the-battlefield trigger"),
    AURA("cast # Aura spell~"),
    HEROIC("cast # spell~ targeting your creatures"),
    TAP_ABILITY("tapped a creature for a nonmana ability!"),
    ENCHANTMENT("cast # enchantment spell~"),
    SPELL("cast # instant or sorcery spell~"),
    GREAT_SPELL("cast # instant or sorcery spell~ of mana value 5+"),
    COMBAT_TARGET("cast # spell~ targeting an attacker or blocker"),
    DEATHS_IN_TURN("saw # creature~ die in a single turn"),
    MULTI_TARGET("cast a spell targeting 2+ creatures"),
    MULTI_PERMANENT("cast a spell targeting 2+ permanents"),
    LARGE_SPELL("cast # instant or sorcery spell~ of mana value 3+"),
    WHITE_MAGIC("cast # white instant or sorcery spell~"),
    BLUE_MAGIC("cast # blue instant or sorcery spell~"),
    BLACK_MAGIC("cast # black instant or sorcery spell~"),
    RED_MAGIC("cast # red instant or sorcery spell~"),
    GREEN_MAGIC("cast # green instant or sorcery spell~"),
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
    OPP_TARGET("cast # spell~ targeting opposing creatures"),
    STACK_TARGET("cast # spell~ targeting another spell"),
    FOE_DEATH("saw # opposing creature~ die"),
    FOE_EXILE("saw # opposing creature~ exiled from play"),
    ARTIFACT_TARGET("targeted an artifact on the battlefield with a spell or ability!"),
    RELIC_TARGET("targeted an artifact or enchantment on the battlefield with a spell or ability!"),
    RECOVER("returned # creature card~ from graveyard to hand"),
    OWN_LIFE_LOSS("lost % life on your turns"),
    SPELL_PAIR("cast 2+ instants or sorceries in ^"),
    SPELL_CHAIN("cast 3+ instants or sorceries in ^ of your own"),
    SECOND_SPELL("cast 2+ spells in ^"),
    SPELLS_IN_TURN("cast % spells in a turn"),
    SECOND_CREATURE("cast 2+ creatures in ^"),
    GRAVE_CAST("cast # spell~ from your graveyard"),
    EXILE_CAST("cast # spell~ from exile"),
    KIN_CAST("cast # creature~ matching a type you control"),
    KIN_DRAW("drew # card~ with 3+ creatures sharing a type"),
    KIN_DEATH("had # creature~ die sharing a type with another you controlled"),
    ALONE("attacked with a lone creature!"),
    NEW_ATTACK("attacked with # creature~ the turn they entered"),
    TOKEN_ATTACK("attacked with # creature token~"),
    EQUIPPED("attacked with # equipped creature~"),
    ENCHANTED("attacked with # creature~ wearing your Auras"),
    MODIFIED("attacked with # modified creature~"),
    HASTE("attacked with # creature~ with haste"),
    VIGILANCE("attacked with # creature~ with vigilance"),
    MENACE("attacked with # creature~ with menace"),
    LARGE_ATTACK("attacked with # creature~ with power 5+"),
    LEGEND_ATTACK("attacked with # legendary creature~"),
    SMALL_SQUAD("attacked with 2+ creatures of power 2 or less together!"),
    FIRST_STRIKE("attacked with # creature~ with first strike"),
    PACK("attacked with 3+ creatures together!"),
    FLOCK("attacked with 3+ flyers together"),
    BLOCK("blocked!"),
    TOUGH_BLOCK("blocked with # creature~ of toughness 4+"),
    DEFENDER("blocked with # defender~"),
    HIT("dealt % combat damage to opponents"),
    TEAM_HIT("hit opponents with 3+ creatures in ^"),
    SMALL_HIT("hit an opponent with a power 2 or smaller attacker!"),
    HASTE_HIT("dealt % combat damage to opponents with haste"),
    BURN("dealt % noncombat damage to opponents"),
    BLAST("dealt % instant/sorcery damage to opposing creatures"),
    CORRODE("saw opposing creatures get # -1/-1 counter~"),
    FLYING_HIT("dealt % combat damage to opponents with flyers"),
    SKULK("dealt % combat damage to opponents with skulk"),
    TRAMPLE("dealt % combat damage to opponents with trample"),
    DOUBLE("dealt % combat damage to opponents with double strike"),
    DEATHTOUCH("dealt % deathtouch damage to creatures"),
    POISON("gave opponents # poison counter~"),
    LIFELINK("dealt % combat damage to opponents with lifelink"),
    LIFE("gained % life"),
    HEAL("gained life!"),
    PREVENT("prevented % damage"),
    DEATH("had # creature~ of yours die"),
    SACRIFICE("sacrificed # creature~"),
    SCRAP("sacrificed # artifact~"),
    REVIVE("reanimated # creature~ from your graveyard"),
    REANIMATE("put # creature~ into play under your control from any graveyard"),
    LAND_TO_GRAVE("put # land card~ into your graveyard"),
    RECALL("returned # creature card~ from play to your hand"),
    FROM_EXILE("put # creature~ into play from exile"),
    LAND("put % lands into play"),
    NONBASIC("put # nonbasic land~ into play"),
    SECOND_LAND("put 2+ lands into play in ^"),
    RAMP("put # land~ into play from your library"),
    TOKEN("created # creature token~"),
    ARTIFACT_TOKEN("created # artifact token~"),
    COUNTERS("put # +1/+1 counter~ on your creatures"),
    SCRY("scried!"),
    SURVEIL("surveilled!"),
    SELF_MILL("put # card~ from library into your graveyard"),
    MILL("saw # opposing card~ go from library to graveyard"),
    HAND_LOSS("put # card~ from hand into your graveyard"),
    FOE_HAND_LOSS("saw # opposing card~ go from hand to graveyard"),
    EXTRA_DRAW("drew # extra card~ beyond the first per turn"),
    SECOND_DRAW("drew 2+ cards in ^"),
    CAST_FIRST_STRIKE("cast # creature~ with first strike"),
    CAST_DEFENDER("cast # creature~ with defender"),
    CAST_VIGILANCE("cast # creature~ with vigilance"),
    CAST_DEATHTOUCH("cast # creature~ with deathtouch"),
    REACH("cast # creature~ with reach"),
    CREATURE("cast # creature spell~"),
    FLASH_CREATURE("cast # creature~ outside your turn"),
    TOUGHNESS("cast a creature with % toughness"),
    SPELL_COLORS_COUNT("cast spells spanning % colors"),
    SQUAD("attacked with % creatures together"),
    TYPED_ATTACKERS("attacked with % creatures sharing a type"),
    BOUNCE("saw # creature card~ return from play to hand"),
    GRAVE_EXILE("saw a card exiled from an opposing graveyard"),
    LIFE_ABOVE_START("reached % life above your starting total"),
    GRAVE_SIZE("had % cards in your graveyard"),
    ARTIFACTS("controlled % artifacts"),
    ENCHANTMENTS("controlled % enchantments"),
    LANDS("controlled % lands"),
    KIN_BOARD("controlled % creatures sharing a type");

    static final List<Feat> CREATURE_TYPES = Arrays.stream(values())
            .filter(feat -> feat.creatureType != null).collect(Collectors.toList());
    // Indexed in WUBRG order, matching the engine's mana cost counts.
    static final List<Feat> DOUBLE_COSTS = List.of(DOUBLE_WHITE, DOUBLE_BLUE, DOUBLE_BLACK, DOUBLE_RED, DOUBLE_GREEN);
    static final List<Feat> DEVOTIONS = List.of(DEVOTION_WHITE, DEVOTION_BLUE, DEVOTION_BLACK, DEVOTION_RED, DEVOTION_GREEN);
    static final List<Feat> SPELL_COLORS = List.of(WHITE_MAGIC, BLUE_MAGIC, BLACK_MAGIC, RED_MAGIC, GREEN_MAGIC);
    static final List<Feat> PAIRS = Arrays.stream(values()).filter(f -> f.pairMask != 0).collect(Collectors.toList());
    final int pairMask;
    final String creatureType;
    private final String phrase;

    Feat() {
        pairMask = 0;
        creatureType = name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        phrase = "cast # " + creatureType + " creature~";
    }

    Feat(String first, String second) {
        pairMask = MagicColor.fromName(first) | MagicColor.fromName(second);
        creatureType = null;
        phrase = "cast separate " + first + " and " + second + " instants or sorceries";
    }

    Feat(String phrase) {
        pairMask = 0;
        creatureType = null;
        this.phrase = phrase;
    }

    // # precedes a countable noun, ~ pluralizes it. % gives a quantity, ! occurrences and ^ distinct turns.
    String describe(int minimum) {
        String count = minimum + "+";
        String text = phrase.replace("%", count).replace("~", minimum == 1 ? "" : "s")
                .replace("^", minimum == 1 ? "a turn" : "each of " + count + " turns")
                .replace("!", minimum == 1 ? "" : " " + count + " times");
        int noun = text.indexOf("# ");
        if (noun < 0) return text;
        boolean vowel = "aeiouAEIOU".indexOf(text.charAt(noun + 2)) >= 0;
        return text.replace("#", minimum > 1 ? count : vowel ? "an" : "a");
    }
}
