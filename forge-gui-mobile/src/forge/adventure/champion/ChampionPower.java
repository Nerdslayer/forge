package forge.adventure.champion;

import java.util.Collections;
import java.util.List;

/** Custom abilities use the same scripts as printed cards. Each trigger has a distinct SVar. */
enum ChampionPower {
    Mana("{T}: Add {G}.", "A:AB$ Mana | Cost$ T | Produced$ G | SpellDescription$ Add {G}."),
    Scry("scry 1.", "Scry | ScryNum$ 1", Timing.ENTER),
    Scry2("scry 2.", "Scry | ScryNum$ 2", Timing.ENTER),
    Draw("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.ENTER),
    Draw2("draw two cards.", "Draw | Defined$ You | NumCards$ 2", Timing.ENTER),
    Draw3("draw three cards.", "Draw | Defined$ You | NumCards$ 3", Timing.ENTER),
    Discard("discard a card.", "Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose", Timing.ENTER),
    Loot("draw a card, then discard a card.", "Draw | Defined$ You | NumCards$ 1 | SubAbility$ SoulDiscard", Timing.ENTER,
            "SVar:SoulDiscard:DB$ Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose"),
    LastWord("draw two cards.", "Draw | Defined$ TriggeredCardController | NumCards$ 2", Timing.DIE),
    Tap("tap up to one target creature an opponent controls.",
            "Tap | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature to tap", Timing.ENTER),
    Raise("create a 2/2 black Zombie creature token.", "Token | TokenScript$ b_2_2_zombie | TokenOwner$ You", Timing.ENTER),
    Explore("search your library for a basic land card, put it onto the battlefield tapped, then shuffle.",
            "ChangeZone | Origin$ Library | Destination$ Battlefield | ChangeType$ Land.Basic | ChangeNum$ 1 | Tapped$ True", Timing.ENTER),
    Pioneer("search your library for up to two basic land cards, put them onto the battlefield tapped, then shuffle.",
            "ChangeZone | Origin$ Library | Destination$ Battlefield | ChangeType$ Land.Basic | ChangeNum$ 2 | Tapped$ True", Timing.ENTER),
    Swarm("create X 1/1 green Insect creature tokens, where X is its power.",
            "Token | TokenScript$ g_1_1_insect | TokenOwner$ TriggeredCardController | TokenAmount$ SoulPower", Timing.DIE,
            "SVar:SoulPower:TriggeredCard$CardPower"),
    Burn("it deals 2 damage to each opponent.", "DealDamage | Defined$ Opponent | NumDmg$ 2", Timing.DIE),
    Mirror("create a token that's a copy of it.", "CopyPermanent | Defined$ Self", Timing.NON_TOKEN),
    Leadership("Other creatures you control that share a creature type with this creature get +1/+1.",
            "S:Mode$ Continuous | Affected$ Creature.YouCtrl+Other+sharesCreatureTypeWith | AddPower$ 1 | AddToughness$ 1"),
    Warlord("Other attacking creatures you control get +2/+0.",
            "S:Mode$ Continuous | Affected$ Creature.YouCtrl+Other+attacking | AddPower$ 2"),
    Stampede("Other creatures you control have trample and haste.",
            "S:Mode$ Continuous | Affected$ Creature.YouCtrl+Other | AddKeyword$ Trample & Haste"),
    Echo("If this creature entering causes a triggered ability of this creature to trigger, it triggers an additional time.",
            "S:Mode$ Panharmonicon | ValidMode$ ChangesZone,ChangesZoneAll | ValidCard$ Card.Self | ValidCause$ Card.Self | Destination$ Battlefield"),
    Unblockable("This creature can't be blocked.", "S:Mode$ CantBlockBy | ValidAttacker$ Creature.Self"),
    Rooted("This creature doesn't untap during your untap step.",
            "R:Event$ Untap | ValidCard$ Card.Self | ValidStepTurnToController$ You | Layer$ CantHappen"),
    Thorns("Whenever this creature is dealt damage, it deals that much damage to each opponent.",
            "T:Mode$ DamageDone | ValidTarget$ Card.Self | Execute$ SoulThorns | TriggerZones$ Battlefield | TriggerDescription$ Whenever CARDNAME is dealt damage, it deals that much damage to each opponent.",
            "SVar:SoulThorns:DB$ DealDamage | Defined$ Opponent | NumDmg$ SoulDamage", "SVar:SoulDamage:TriggerCount$DamageAmount"),
    Return("You may cast this card from your graveyard.",
            "S:Mode$ Continuous | Affected$ Card.Self | AffectedZone$ Graveyard | EffectZone$ Graveyard | MayPlay$ True"),
    Ethereal("You may cast this card from your graveyard if you pay {2} more to cast it.",
            "S:Mode$ Continuous | Affected$ Card.Self | AffectedZone$ Graveyard | EffectZone$ Graveyard | MayPlay$ True | RaiseCost$ 2"),
    Ancient("This spell costs {1} less to cast for each creature card in your graveyard.",
            "S:Mode$ ReduceCost | ValidCard$ Card.Self | Type$ Spell | Amount$ SoulDead | EffectZone$ All",
            "SVar:SoulDead:Count$ValidGraveyard Creature.YouOwn");

    private enum Timing { ENTER, NON_TOKEN, DIE }

    final String text;
    private final String script;
    private final List<String> extra;

    ChampionPower(String text, String script, String... extra) {
        this.text = text;
        this.script = script.startsWith("S:") || script.startsWith("R:") ? script + " | Description$ " + text : script;
        this.extra = List.of(extra);
    }

    ChampionPower(String effect, String action, Timing timing, String... extra) {
        boolean dies = timing == Timing.DIE;
        boolean original = timing == Timing.NON_TOKEN;
        text = "When this creature " + (dies ? "dies" : "enters") + (original ? ", if it isn't a token" : "") + ", " + effect;
        String variable = "Soul" + name();
        script = "T:Mode$ ChangesZone | Origin$ " + (dies ? "Battlefield | Destination$ Graveyard" : "Any | Destination$ Battlefield")
                + " | ValidCard$ Card.Self" + (original ? "+!token" : "") + " | Execute$ " + variable
                + " | TriggerDescription$ " + text.replace("this creature", "CARDNAME")
                + "\nSVar:" + variable + ":DB$ " + action;
        this.extra = List.of(extra);
    }

    void writeTo(List<String> lines) {
        Collections.addAll(lines, script.split("\n"));
        lines.addAll(extra);
    }
}
