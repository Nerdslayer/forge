package forge.adventure.champion;

import java.util.Collections;
import java.util.List;

/** Custom abilities use the same scripts as printed cards. Each trigger has a distinct SVar. */
enum ChampionPower {
    Mana("{T}: Add {G}.", "A:AB$ Mana | Cost$ T | Produced$ G | SpellDescription$ Add {G}."),
    AnyMana("{T}: Add one mana of any color.", "A:AB$ Mana | Cost$ T | Produced$ Any | SpellDescription$ Add one mana of any color."),
    ElvishMana("{T}: Add {G} for each Elf you control.",
            "A:AB$ Mana | Cost$ T | Produced$ G | Amount$ SoulElves | SpellDescription$ Add {G} for each Elf you control.",
            "SVar:SoulElves:Count$Valid Elf.YouCtrl"),
    Scry2("scry 2.", "Scry | ScryNum$ 2", Timing.ENTER),
    Draw("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.ENTER),
    Draw2("draw two cards.", "Draw | Defined$ You | NumCards$ 2", Timing.ENTER),
    Discard("discard a card.", "Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose", Timing.ENTER),
    Loot("draw a card, then discard a card.", "Draw | Defined$ You | NumCards$ 1 | SubAbility$ SoulLootDiscard", Timing.ENTER,
            "SVar:SoulLootDiscard:DB$ Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose"),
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

    // White support and enchantments
    Clue("investigate.", "Investigate", Timing.ENTER),
    Heal3("you gain 3 life.", "GainLife | Defined$ You | LifeAmount$ 3", Timing.ENTER),
    Welcome("you gain 1 life.", "GainLife | Defined$ You | LifeAmount$ 1", Timing.ALLY),
    GuardAlly("Sacrifice this creature: Another target creature you control gains indestructible until end of turn.",
            "A:AB$ Pump | Cost$ Sac<1/CARDNAME> | ValidTgts$ Creature.Other+YouCtrl | TgtPrompt$ Choose another creature you control"
                    + " | KW$ Indestructible | SpellDescription$ Another target creature you control gains indestructible until end of turn."),
    Teach("Whenever you cast a noncreature spell, create a 1/1 white Monk creature token with prowess.",
            "T:Mode$ SpellCast | ValidCard$ Card.nonCreature | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulTeach",
            "SVar:SoulTeach:DB$ Token | TokenScript$ w_1_1_monk_prowess | TokenOwner$ You"),
    Constellation("Whenever an enchantment you control enters, create a 2/2 white Pegasus creature token with flying.",
            "T:Mode$ ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Enchantment.YouCtrl | TriggerZones$ Battlefield | Execute$ SoulPegasus",
            "SVar:SoulPegasus:DB$ Token | TokenScript$ w_2_2_pegasus_flying | TokenOwner$ You"),
    Pridemate("Whenever you gain life, put a +1/+1 counter on this creature.",
            "T:Mode$ LifeGained | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulPride",
            "SVar:SoulPride:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),
    AuraGrace("This creature gets +1/+1 for each Aura attached to it.",
            "S:Mode$ Continuous | Affected$ Card.Self | AddPower$ SoulAuras | AddToughness$ SoulAuras",
            "SVar:SoulAuras:Count$Valid Aura.AttachedTo Card.Self"),
    Afterlife("create a 1/1 white Spirit creature token with flying.",
            "Token | TokenScript$ w_1_1_spirit_flying | TokenOwner$ You", Timing.LOST_ALLY),
    PreventCombat("Prevent all combat damage that would be dealt to this creature.",
            "K:Prevent all combat damage that would be dealt to CARDNAME."),

    // Blue tempo and card selection
    Study("{T}: Draw a card.", "A:AB$ Draw | Cost$ T | SpellDescription$ Draw a card."),
    Retreat("{1}{U}: Return this creature to its owner's hand.",
            "A:AB$ ChangeZone | Cost$ 1 U | Defined$ Self | Origin$ Battlefield | Destination$ Hand"
                    + " | SpellDescription$ Return CARDNAME to its owner's hand."),
    Fragile("When this creature becomes the target of a spell or ability, sacrifice it.",
            "T:Mode$ BecomesTarget | ValidTarget$ Card.Self | TriggerZones$ Battlefield | Execute$ SoulFragile",
            "SVar:SoulFragile:DB$ Sacrifice", "SVar:Targeting:Dies"),
    Bounce("return up to one other target creature to its owner's hand.",
            "ChangeZone | ValidTgts$ Creature.Other | TargetMin$ 0 | TargetMax$ 1 | Origin$ Battlefield | Destination$ Hand"
                    + " | TgtPrompt$ Choose another creature to return", Timing.ENTER, "SVar:PlayMain1:TRUE"),
    SecondDraw("Whenever you draw your second card each turn, put a +1/+1 counter on this creature.",
            "T:Mode$ Drawn | ValidCard$ Card.YouCtrl | Number$ 2 | TriggerZones$ Battlefield | Execute$ SoulVandal",
            "SVar:SoulVandal:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),
    Plunder("draw a card, then discard a card.", "Draw | Defined$ You | NumCards$ 1 | SubAbility$ SoulToss", Timing.CONNECT,
            "SVar:SoulToss:DB$ Discard | Defined$ You | Mode$ TgtChoose | NumCards$ 1"),
    Forecast("At the beginning of your upkeep, scry 1.",
            "T:Mode$ Phase | Phase$ Upkeep | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulForecast",
            "SVar:SoulForecast:DB$ Scry | ScryNum$ 1"),
    SpellScry("scry 1.", "Scry | ScryNum$ 1", Timing.SPELL),
    Flood("tap all creatures your opponents control.", "TapAll | ValidCards$ Creature.OppCtrl", Timing.ENTER, "SVar:PlayMain1:TRUE"),

    // Black attrition, life and reanimation
    Assassinate("{T}: Destroy target tapped creature.",
            "A:AB$ Destroy | Cost$ T | ValidTgts$ Creature.tapped | TgtPrompt$ Select target tapped creature"
                    + " | SpellDescription$ Destroy target tapped creature.", "SVar:NonCombatPriority:1"),
    Haunt("that player discards a card.", "Discard | Defined$ TriggeredTarget | NumCards$ 1 | Mode$ TgtChoose", Timing.CONNECT),
    EntersTapped("This creature enters tapped.",
            "R:Event$ Moved | ValidCard$ Card.Self | Destination$ Battlefield | ReplacementResult$ Updated | ReplaceWith$ SoulTapped",
            "SVar:SoulTapped:DB$ Tap | Defined$ Self | ETB$ True"),
    Shade("{B}: This creature gets +1/+1 until end of turn.",
            "A:AB$ Pump | Cost$ B | Defined$ Self | NumAtt$ +1 | NumDef$ +1 | SpellDescription$ CARDNAME gets +1/+1 until end of turn."),
    Devour("Sacrifice a creature: This creature gets +2/+1 until end of turn.",
            "A:AB$ Pump | Cost$ Sac<1/Creature> | Defined$ Self | NumAtt$ +2 | NumDef$ +1 | AILogic$ Aristocrat"
                    + " | SpellDescription$ CARDNAME gets +2/+1 until end of turn.", "SVar:AIPreference:SacCost$Creature.Other"),
    Bleed("Whenever another creature you control dies, each opponent loses 1 life and you gain 1 life.",
            "T:Mode$ ChangesZone | Origin$ Battlefield | Destination$ Graveyard | ValidCard$ Creature.Other+YouCtrl"
                    + " | TriggerZones$ Battlefield | Execute$ SoulBleed",
            "SVar:SoulBleed:DB$ LoseLife | Defined$ Player.Opponent | LifeAmount$ 1 | SubAbility$ SoulSip",
            "SVar:SoulSip:DB$ GainLife | Defined$ You | LifeAmount$ 1"),
    Retinue("Whenever you cast a Vampire creature spell, create a 1/1 white Vampire creature token with lifelink.",
            "T:Mode$ SpellCast | ValidCard$ Creature.Vampire | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulRetinue",
            "SVar:SoulRetinue:DB$ Token | TokenScript$ w_1_1_vampire_lifelink | TokenOwner$ You"),
    Harvest("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.LOST_ALLY),
    Legion("Whenever this creature enters or attacks, create a 2/2 black Zombie creature token.",
            "T:Mode$ ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Card.Self | Execute$ SoulLegion",
            "T:Mode$ Attacks | ValidCard$ Creature.Self | TriggerZones$ Battlefield | Execute$ SoulLegion | Secondary$ True",
            "SVar:SoulLegion:DB$ Token | TokenScript$ b_2_2_zombie | TokenOwner$ You", "SVar:HasAttackEffect:TRUE"),
    Drain("each opponent loses 2 life and you gain 2 life.",
            "LoseLife | Defined$ Player.Opponent | LifeAmount$ 2 | SubAbility$ SoulHeal", Timing.ENTER,
            "SVar:SoulHeal:DB$ GainLife | Defined$ You | LifeAmount$ 2"),
    Unearth("return up to one target creature card with mana value 2 or less from your graveyard to the battlefield.",
            "ChangeZone | Origin$ Graveyard | Destination$ Battlefield | ValidTgts$ Creature.cmcLE2+YouCtrl | TargetMin$ 0"
                    + " | TargetMax$ 1 | TgtPrompt$ Choose a creature card with mana value 2 or less in your graveyard", Timing.ENTER),
    Bloodthirst("put a +1/+1 counter on it.", "PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1", Timing.CONNECT),
    Wither("up to one target creature an opponent controls gets -2/-2 until end of turn.",
            "Pump | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | NumAtt$ -2 | NumDef$ -2 | IsCurse$ True"
                    + " | TgtPrompt$ Choose an opposing creature", Timing.ENTER, "SVar:PlayMain1:TRUE"),
    Curiosity("you draw a card and lose 1 life.", "Draw | Defined$ You | NumCards$ 1 | SubAbility$ SoulCuriosityLife", Timing.CONNECT,
            "SVar:SoulCuriosityLife:DB$ LoseLife | Defined$ You | LifeAmount$ 1"),

    // Red attacks, burn and spell chains
    Firebreath("{R}: This creature gets +1/+0 until end of turn.",
            "A:AB$ Pump | Cost$ R | Defined$ Self | NumAtt$ +1 | SpellDescription$ CARDNAME gets +1/+0 until end of turn."),
    NoBlock("This creature can't block.", "S:Mode$ CantBlock | ValidCard$ Card.Self"),
    Drive("it gets +2/+0 and gains haste until end of turn.",
            "Pump | Defined$ TriggeredCardLKICopy | NumAtt$ +2 | KW$ Haste", Timing.ALLY),
    Sparks("create a 1/1 red Elemental creature token.", "Token | TokenScript$ r_1_1_elemental | TokenOwner$ You", Timing.SPELL),
    Shock("it deals 2 damage to each opponent.", "DealDamage | Defined$ Player.Opponent | NumDmg$ 2", Timing.ENTER),
    Spark("it deals 2 damage to up to one target creature an opponent controls.", scorch(2), Timing.ENTER, "SVar:PlayMain1:TRUE"),
    Scorch("it deals 3 damage to up to one target creature an opponent controls.", scorch(3), Timing.ENTER, "SVar:PlayMain1:TRUE"),
    Treasure("create a Treasure token.", "Token | TokenScript$ c_a_treasure_sac | TokenOwner$ You", Timing.CONNECT),
    Expire("At the beginning of the end step, sacrifice this creature.",
            "T:Mode$ Phase | Phase$ End of Turn | TriggerZones$ Battlefield | Execute$ SoulExpire",
            "SVar:SoulExpire:DB$ Sacrifice | SacValid$ Self", "SVar:EndOfTurnLeavePlay:True"),
    Chieftain("Other Goblin creatures you control get +1/+1 and have haste.",
            "S:Mode$ Continuous | Affected$ Creature.Goblin+Other+YouCtrl | AddPower$ 1 | AddToughness$ 1 | AddKeyword$ Haste"),
    Ashes("Whenever a red instant or sorcery spell you control deals damage to an opponent, return this card from your graveyard to your hand.",
            "T:Mode$ DamageDone | ValidSource$ Spell.Instant+YouCtrl+Red,Spell.Sorcery+YouCtrl+Red"
                    + " | ValidTarget$ Opponent | TriggerZones$ Graveyard | Execute$ SoulAshes",
            "SVar:SoulAshes:DB$ ChangeZone | Defined$ Self | Origin$ Graveyard | Destination$ Hand"),
    Rekindle("At the beginning of combat on your turn, if you've cast three or more instant and sorcery spells this turn, "
                    + "return this card from your graveyard to the battlefield.",
            "T:Mode$ Phase | Phase$ BeginCombat | ValidPlayer$ You | TriggerZones$ Graveyard | CheckSVar$ SoulFlame"
                    + " | SVarCompare$ GE3 | Execute$ SoulRekindle",
            "SVar:SoulRekindle:DB$ ChangeZone | Defined$ Self | Origin$ Graveyard | Destination$ Battlefield",
            "SVar:SoulFlame:Count$ThisTurnCast_Instant.YouCtrl,Sorcery.YouCtrl"),
    Volley("this creature deals 2 damage to each opponent.", "DealDamage | Defined$ Player.Opponent | NumDmg$ 2", Timing.SPELL),
    Quake("it deals 2 damage to each other creature without flying.",
            "DamageAll | ValidCards$ Creature.Other+withoutFlying | NumDmg$ 2", Timing.ENTER),
    Scrap("Sacrifice an artifact: This creature gets +2/+2 until end of turn.",
            "A:AB$ Pump | Cost$ Sac<1/Artifact> | Defined$ Self | NumAtt$ +2 | NumDef$ +2 | SpellDescription$ CARDNAME gets +2/+2 until end of turn."),
    Ping("{T}: This creature deals 1 damage to any target.",
            "A:AB$ DealDamage | Cost$ T | ValidTgts$ Any | NumDmg$ 1 | SpellDescription$ CARDNAME deals 1 damage to any target."),

    // Green landfall, growth and combat
    Enrage("Whenever this creature is dealt damage, draw a card.",
            "T:Mode$ DamageDoneOnce | ValidTarget$ Card.Self | TriggerZones$ Battlefield | Execute$ SoulEnrage",
            "SVar:SoulEnrage:DB$ Draw | Defined$ You | NumCards$ 1"),
    Reclaim("destroy up to one target artifact or enchantment.",
            "Destroy | ValidTgts$ Artifact,Enchantment | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose an artifact or enchantment", Timing.ENTER),
    LandGrow("put a +1/+1 counter on this creature.", "PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1", Timing.LAND),
    Sow("create a 1/1 green Saproling creature token.", "Token | TokenScript$ g_1_1_saproling | TokenOwner$ You", Timing.ENTER),
    SapMana("Sacrifice a Saproling: Add one mana of any color.",
            "A:AB$ Mana | Cost$ Sac<1/Saproling> | Produced$ Any | SpellDescription$ Add one mana of any color."),
    Scavenge("{G}: Exile target card from a graveyard. If it was a creature card, put a +1/+1 counter on this creature and you gain 1 life.",
            "A:AB$ ChangeZone | Cost$ G | Origin$ Graveyard | Destination$ Exile | ValidTgts$ Card"
                    + " | TgtPrompt$ Choose target card in a graveyard | SubAbility$ SoulFeed"
                    + " | SpellDescription$ Exile target card from a graveyard. If it was a creature card, put a +1/+1 counter on CARDNAME and you gain 1 life.",
            "SVar:SoulFeed:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1 | ConditionDefined$ Targeted"
                    + " | ConditionPresent$ Creature | ConditionCompare$ EQ1 | SubAbility$ SoulNourish",
            "SVar:SoulNourish:DB$ GainLife | Defined$ You | LifeAmount$ 1 | ConditionDefined$ Targeted | ConditionPresent$ Creature | ConditionCompare$ EQ1"),
    Hatch("create a 1/1 green Insect creature token.", "Token | TokenScript$ g_1_1_insect | TokenOwner$ You", Timing.LAND),
    Trail("this creature gets +2/+2 until end of turn.", "Pump | Defined$ Self | NumAtt$ +2 | NumDef$ +2", Timing.LAND),
    Overrun("other creatures you control get +2/+2 and gain trample until end of turn.",
            "PumpAll | ValidCards$ Creature.YouCtrl+Other | NumAtt$ +2 | NumDef$ +2 | KW$ Trample", Timing.ENTER),
    Shed("create a 6/6 black Wurm creature token with trample.",
            "Token | TokenScript$ b_6_6_wurm_trample | TokenOwner$ TriggeredCardController", Timing.DIE),
    Growth("This creature enters with X +1/+1 counters on it.", "K:etbCounter:P1P1:X", "SVar:X:Count$xPaid"),
    Hydra("Whenever a player casts a spell, put a +1/+1 counter on this creature.",
            "T:Mode$ SpellCast | ValidCard$ Card | TriggerZones$ Battlefield | Execute$ SoulHydra",
            "SVar:SoulHydra:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),
    Pack("At the beginning of your end step, if you didn't cast a spell this turn, create a 2/2 green Wolf creature token.",
            "T:Mode$ Phase | Phase$ End of Turn | ValidPlayer$ You | TriggerZones$ Battlefield | CheckSVar$ SoulThisTurn"
                    + " | SVarCompare$ EQ0 | Execute$ SoulWolf",
            "SVar:SoulWolf:DB$ Token | TokenOwner$ You | TokenScript$ g_2_2_wolf", "SVar:SoulThisTurn:Count$ThisTurnCast_Card.YouCtrl"),
    Fight("it fights up to one target creature you don't control.",
            "Fight | Defined$ TriggeredCardLKICopy | ValidTgts$ Creature.YouDontCtrl | TargetMin$ 0 | TargetMax$ 1"
                    + " | TgtPrompt$ Choose a creature to fight", Timing.ENTER),
    Bark("This creature assigns combat damage equal to its toughness rather than its power.",
            "S:Mode$ CombatDamageToughness | ValidCard$ Card.Self"),
    Tower("This creature can't be blocked by creatures with power 2 or less.",
            "S:Mode$ CantBlockBy | ValidAttacker$ Creature.Self | ValidBlocker$ Creature.powerLE2"),

    // Footwork and defense. Permission to attack and assigning toughness are separate effects.
    March("This creature can attack as though it didn't have defender.",
            "S:Mode$ CanAttackDefender | ValidCard$ Card.Self"),
    SecondBlock("This creature can block an additional creature each combat.",
            "S:Mode$ Continuous | AffectedDefined$ Self | CanBlockAmount$ 1"),
    HoldLine("This creature can block any number of creatures.",
            "S:Mode$ Continuous | AffectedDefined$ Self | CanBlockAny$ True"),
    Brace("Whenever this creature is dealt combat damage, you gain that much life.",
            "T:Mode$ DamageDoneOnce | CombatDamage$ True | ValidTarget$ Card.Self | TriggerZones$ Battlefield | Execute$ SoulBrace",
            "SVar:SoulBrace:DB$ GainLife | Defined$ You | LifeAmount$ SoulBraceAmount",
            "SVar:SoulBraceAmount:TriggerCount$DamageAmount"),
    SoloCharge("it gets +2/+2 until end of turn.",
            "Pump | Defined$ Self | NumAtt$ +2 | NumDef$ +2", Timing.ALONE),
    Rescue("return a creature you control to its owner's hand.",
            "ChangeZone | Origin$ Battlefield | Destination$ Hand | Hidden$ True | Mandatory$ True"
                    + " | ChangeType$ Creature.YouCtrl | ChangeNum$ 1 | AILogic$ NeverBounceItself", Timing.ENTER),
    Flicker("exile up to one other target creature you control, then return it to the battlefield under its owner's control.",
            "ChangeZone | ValidTgts$ Creature.Other+YouCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature to exile"
                    + " | Origin$ Battlefield | Destination$ Exile | RememberChanged$ True | SubAbility$ SoulFlickerReturn", Timing.ENTER,
            "SVar:SoulFlickerReturn:DB$ ChangeZone | Defined$ Remembered | Origin$ Exile | Destination$ Battlefield | SubAbility$ SoulFlickerClear",
            "SVar:SoulFlickerClear:DB$ Cleanup | ClearRemembered$ True"),

    // Phasing keeps the original permanent. Vanishing and the two return paths change zones.
    Skip("At the beginning of your end step, return this creature to its owner's hand.",
            "T:Mode$ Phase | Phase$ End of Turn | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulSkip",
            "SVar:SoulSkip:DB$ ChangeZone | Defined$ Self | Origin$ Battlefield | Destination$ Hand"),
    Phase("{1}{U}: This creature phases out.",
            "A:AB$ Phases | Cost$ 1 U | Defined$ Self | SpellDescription$ CARDNAME phases out."),
    QuickPhase("{U}: This creature phases out.",
            "A:AB$ Phases | Cost$ U | Defined$ Self | SpellDescription$ CARDNAME phases out."),
    Vanish("{U}: Exile this creature. Return it to the battlefield under its owner's control at the beginning of the next end step.",
            "A:AB$ ChangeZone | Cost$ U | Defined$ Self | Origin$ Battlefield | Destination$ Exile | RememberChanged$ True"
                    + " | SubAbility$ SoulVanishDelay | SpellDescription$ Exile CARDNAME. Return it to the battlefield under its owner's control at the beginning of the next end step.",
            "SVar:SoulVanishDelay:DB$ DelayedTrigger | Mode$ Phase | Phase$ End of Turn | Execute$ SoulVanishReturn"
                    + " | ConditionDefined$ Remembered | ConditionPresent$ Card | RememberObjects$ Remembered",
            "SVar:SoulVanishReturn:DB$ ChangeZone | Defined$ DelayTriggerRememberedLKI | Origin$ Exile | Destination$ Battlefield"),
    Rip("return up to one target creature that player controls to its owner's hand.",
            "ChangeZone | Origin$ Battlefield | Destination$ Hand | ValidTgts$ Creature.ControlledBy TriggeredTarget"
                    + " | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature to return", Timing.CONNECT),
    Vault("This creature can't be blocked except by creatures with flying.",
            "S:Mode$ CantBlockBy | ValidAttacker$ Creature.Self | ValidBlocker$ Creature.withoutFlying"),
    Intel("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.CONNECT),
    Rebound("Whenever you cast a noncreature spell, untap this creature.",
            "T:Mode$ SpellCast | ValidCard$ Card.nonCreature | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulDodge",
            "SVar:SoulDodge:DB$ Untap | Defined$ Self"),

    // Infiltration and pursuit
    Recover("return up to one target creature card from your graveyard to your hand.",
            "ChangeZone | Origin$ Graveyard | Destination$ Hand | ValidTgts$ Creature.YouOwn"
                    + " | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature card to return", Timing.CONNECT),
    StealBody("put up to one target creature card from that player's graveyard onto the battlefield under your control.",
            "ChangeZone | Origin$ Graveyard | Destination$ Battlefield | GainControl$ True | ValidTgts$ Creature"
                    + " | TargetsWithDefinedController$ TriggeredTarget | TargetMin$ 0 | TargetMax$ 1"
                    + " | TgtPrompt$ Choose a creature card from that player's graveyard", Timing.CONNECT),
    EscapeRaid("Whenever this creature deals combat damage to a player, you may return it to its owner's hand.",
            "T:Mode$ DamageDone | ValidSource$ Card.Self | ValidTarget$ Player | CombatDamage$ True"
                    + " | TriggerZones$ Battlefield | OptionalDecider$ You | Execute$ SoulEscapeRaid",
            "SVar:SoulEscapeRaid:DB$ ChangeZone | Defined$ Self | Origin$ Battlefield | Destination$ Hand"),
    Trip("up to one target creature an opponent controls can't block this turn.",
            "Pump | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature that can't block"
                    + " | KW$ HIDDEN CARDNAME can't block. | IsCurse$ True", Timing.ATTACK),
    SoloStrike("it gains double strike until end of turn.", "Pump | Defined$ Self | KW$ Double Strike", Timing.ALONE),
    Scald("it deals 1 damage to each opponent.", "DealDamage | Defined$ Player.Opponent | NumDmg$ 1", Timing.ATTACK),
    Rush("this creature gets +2/+0 and gains first strike until end of turn.",
            "Pump | Defined$ Self | NumAtt$ +2 | KW$ First Strike", Timing.LAND),
    Forage("exile the top card of your library. You may play that card this turn.",
            "Dig | Defined$ You | DigNum$ 1 | ChangeNum$ All | DestinationZone$ Exile | RememberChanged$ True | SubAbility$ SoulRaidEffect",
            Timing.ATTACK,
            "SVar:SoulRaidEffect:DB$ Effect | StaticAbilities$ SoulRaidPlay | RememberObjects$ Remembered"
                    + " | ForgetOnMoved$ Exile | SubAbility$ SoulRaidCleanup",
            "SVar:SoulRaidPlay:Mode$ Continuous | MayPlay$ True | Affected$ Card.IsRemembered | AffectedZone$ Exile"
                    + " | Description$ You may play this card this turn.",
            "SVar:SoulRaidCleanup:DB$ Cleanup | ClearRemembered$ True"),
    SecondWind("Whenever this creature attacks, if it's attacking alone and it's the first time it attacked this turn, untap it. After this phase, there is an additional combat phase.",
            "T:Mode$ Attacks | ValidCard$ Creature.Self | TriggerZones$ Battlefield | Alone$ True | FirstAttack$ True | Execute$ SoulWind",
            "SVar:SoulWind:DB$ Untap | Defined$ Self | SubAbility$ SoulExtraCombat",
            "SVar:SoulExtraCombat:DB$ AddPhase | ExtraPhase$ Combat | AfterPhase$ EndCombat"),

    // Ground, landfall and exploration
    Stride("Creatures with power less than this creature's power can't block it.",
            "S:Mode$ CantBlockBy | ValidAttacker$ Creature.Self | ValidBlocker$ Creature.powerLTSoulStride",
            "SVar:SoulStride:Count$CardPower"),
    Lure("All creatures able to block this creature do so.", "K:All creatures able to block CARDNAME do so."),
    ExtraLand("You may play an additional land on each of your turns.",
            "S:Mode$ Continuous | Affected$ You | AdjustLandPlays$ 1"),
    Horizon("You may look at the top card of your library any time. You may play lands from the top of your library.",
            "S:Mode$ Continuous | Affected$ Card.TopLibrary+YouCtrl | AffectedZone$ Library | MayLookAt$ Player",
            "S:Mode$ Continuous | Affected$ Land.TopLibrary+YouCtrl | AffectedZone$ Library | MayPlay$ True | Secondary$ True"),
    ScoutLand("it explores.", "Explore", Timing.ENTER),
    ScoutTwice("it explores, then it explores again.", "Explore | Num$ 2", Timing.ENTER),
    Expedition("search your library for a basic land card, put it onto the battlefield tapped, then shuffle.",
            "ChangeZone | Origin$ Library | Destination$ Battlefield | ChangeType$ Land.Basic | ChangeNum$ 1 | Tapped$ True",
            Timing.ATTACK),
    SlowStart("This creature can't attack unless you control four or more lands.",
            "S:Mode$ CantAttack | ValidCard$ Card.Self | IsPresent$ Land.YouCtrl | PresentCompare$ LE3"),
    Soil("This creature gets +2/+2 as long as there are three or more land cards in your graveyard.",
            "S:Mode$ Continuous | AffectedDefined$ Self | AddPower$ 2 | AddToughness$ 2"
                    + " | IsPresent$ Land.YouOwn | PresentZone$ Graveyard | PresentCompare$ GE3"),

    // Colorless and shared creature types
    Lodestone("Nonartifact spells cost {1} more to cast.",
            "S:Mode$ RaiseCost | ValidCard$ Card.nonArtifact | Type$ Spell | Amount$ 1"),
    Assault("This creature attacks each combat if able.", "S:Mode$ MustAttack | ValidCreature$ Card.Self"),
    Metal("This creature gets +1/+1 for each other artifact you control.",
            "S:Mode$ Continuous | Affected$ Card.Self | AddPower$ SoulMetal | AddToughness$ SoulMetal",
            "SVar:SoulMetal:Count$Valid Artifact.Other+YouCtrl"),
    Slivers("Other Sliver creatures you control get +1/+1.",
            "S:Mode$ Continuous | Affected$ Creature.Sliver+Other+YouCtrl | AddPower$ 1 | AddToughness$ 1"),
    Leadership("Other creatures you control that share a creature type with this creature get +1/+1.",
            otherKin(1, "")),
    HighCommander("Other creatures you control that share a creature type with this creature get +2/+2 and have vigilance.",
            otherKin(2, "Vigilance")),
    Loremaster("Whenever another nontoken creature you control that shares a creature type with this creature enters, draw a card.",
            "T:Mode$ ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Creature.YouCtrl+Other+!token+sharesCreatureTypeWith"
                    + " | TriggerZones$ Battlefield | Execute$ SoulLore",
            "SVar:SoulLore:DB$ Draw | Defined$ You | NumCards$ 1"),
    SoulHarvester("Whenever another creature you control that shares a creature type with this creature dies, you draw a card and lose 1 life.",
            "T:Mode$ ChangesZone | Origin$ Battlefield | Destination$ Graveyard | ValidCard$ Creature.YouCtrl+Other+sharesCreatureTypeWith"
                    + " | TriggerZones$ Battlefield | Execute$ SoulHarvest",
            "SVar:SoulHarvest:DB$ Draw | Defined$ You | NumCards$ 1 | SubAbility$ SoulHarvestLife",
            "SVar:SoulHarvestLife:DB$ LoseLife | Defined$ You | LifeAmount$ 1"),
    Warleader("Other creatures you control that share a creature type with this creature get +1/+1 and have haste.",
            otherKin(1, "Haste")),
    PackAlpha("Creature spells you cast that share a creature type with this creature cost {1} less to cast.",
            "S:Mode$ ReduceCost | ValidCard$ Creature.sharesCreatureTypeWith | Type$ Spell | Activator$ You | Amount$ 1"),
    GraveSovereign("You may cast creature spells that share a creature type with this creature from your graveyard.",
            "S:Mode$ Continuous | Affected$ Creature.YouOwn+nonLand+sharesCreatureTypeWith | AffectedZone$ Graveyard | MayPlay$ True"),
    GrandStrategist("Whenever one or more creatures you control that share a creature type with this creature deal combat damage to a player, draw a card for each of those creatures.",
            "T:Mode$ DamageDoneOnce | CombatDamage$ True | ValidSource$ Creature.YouCtrl+sharesCreatureTypeWith | ValidTarget$ Player"
                    + " | TriggerZones$ Battlefield | Execute$ SoulStrategy",
            "SVar:SoulStrategy:DB$ Draw | Defined$ You | NumCards$ SoulSources", "SVar:SoulSources:TriggerObjectsSources$Amount"),
    Packmaster("Creatures you control that share a creature type with this creature get +2/+0 and have trample and haste.",
            "S:Mode$ Continuous | Affected$ Creature.YouCtrl+sharesCreatureTypeWith | AddPower$ 2 | AddKeyword$ Trample & Haste"),
    Broodmother("Whenever you cast a creature spell that shares a creature type with this creature, create a 1/1 green Shapeshifter creature token with changeling.",
            onKinCast("SoulBrood"),
            "SVar:SoulBrood:DB$ Token | TokenScript$ c_1_1_shapeshifter_changeling | TokenColors$ Green | TokenOwner$ You"),
    DivineProtector("Other creatures you control that share a creature type with this creature have indestructible.",
            otherKin(0, "Indestructible")),
    HiveMind("If a creature that shares a creature type with this creature entering causes a triggered ability of a permanent you control to trigger, that ability triggers an additional time.",
            "S:Mode$ Panharmonicon | ValidMode$ ChangesZone,ChangesZoneAll | ValidCard$ Permanent.YouCtrl"
                    + " | ValidCause$ Creature.sharesCreatureTypeWith | Destination$ Battlefield"),
    Wisdom("Whenever you cast a creature spell that shares a creature type with this creature, draw a card.",
            onKinCast("SoulWisdom"), "SVar:SoulWisdom:DB$ Draw | Defined$ You | NumCards$ 1"),
    Crown("Other creatures you control that share a creature type with this creature get +2/+2 and have flying, vigilance, deathtouch, haste, and trample.",
            otherKin(2, "Flying & Vigilance & Deathtouch & Haste & Trample")),
    CrownMastered("Other creatures you control that share a creature type with this creature get +3/+3 and have flying, vigilance, deathtouch, haste, and trample.",
            otherKin(3, "Flying & Vigilance & Deathtouch & Haste & Trample")),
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
            "T:Mode$ DamageDone | ValidTarget$ Card.Self | Execute$ SoulThorns | TriggerZones$ Battlefield",
            "SVar:SoulThorns:DB$ DealDamage | Defined$ Opponent | NumDmg$ SoulDamage", "SVar:SoulDamage:TriggerCount$DamageAmount"),
    Return("You may cast this card from your graveyard.",
            "S:Mode$ Continuous | Affected$ Card.Self | AffectedZone$ Graveyard | EffectZone$ Graveyard | MayPlay$ True"),
    Ethereal("You may cast this card from your graveyard if you pay {2} more to cast it.",
            "S:Mode$ Continuous | Affected$ Card.Self | AffectedZone$ Graveyard | EffectZone$ Graveyard | MayPlay$ True | RaiseCost$ 2"),
    Ancient("This spell costs {1} less to cast for each creature card in your graveyard.",
            "S:Mode$ ReduceCost | ValidCard$ Card.Self | Type$ Spell | Amount$ SoulDead | EffectZone$ All",
            "SVar:SoulDead:Count$ValidGraveyard Creature.YouOwn");

    // Keep a shared rules-text prefix and the matching Forge event together. The actions below
    // are local to a Champion, so combining any slots must never reuse another action's SVar.
    private enum Timing {
        ENTER("When this creature enters, ",
                "ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Card.Self"),
        NON_TOKEN("When this creature enters, if it isn't a token, ",
                "ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Card.Self+!token"),
        DIE("When this creature dies, ",
                "ChangesZone | Origin$ Battlefield | Destination$ Graveyard | ValidCard$ Card.Self"),
        ALLY("Whenever another creature you control enters, ",
                "ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Creature.Other+YouCtrl | TriggerZones$ Battlefield"),
        LOST_ALLY("Whenever another nontoken creature you control dies, ",
                "ChangesZone | Origin$ Battlefield | Destination$ Graveyard | ValidCard$ Creature.Other+YouCtrl+!token | TriggerZones$ Battlefield"),
        CONNECT("Whenever this creature deals combat damage to a player, ",
                "DamageDone | ValidSource$ Card.Self | ValidTarget$ Player | CombatDamage$ True | TriggerZones$ Battlefield"),
        ATTACK("Whenever this creature attacks, ",
                "Attacks | ValidCard$ Creature.Self | TriggerZones$ Battlefield"),
        ALONE("Whenever this creature attacks alone, ",
                "Attacks | ValidCard$ Creature.Self | Alone$ True | TriggerZones$ Battlefield"),
        SPELL("Whenever you cast an instant or sorcery spell, ",
                "SpellCast | ValidCard$ Instant,Sorcery | ValidActivatingPlayer$ You | TriggerZones$ Battlefield"),
        LAND("Whenever a land you control enters, ",
                "ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Land.YouCtrl | TriggerZones$ Battlefield");

        private final String prefix;
        private final String mode;

        Timing(String prefix, String mode) {
            this.prefix = prefix;
            this.mode = mode;
        }
    }

    private static String scorch(int damage) {
        return "DealDamage | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | NumDmg$ " + damage
                + " | TgtPrompt$ Choose an opposing creature";
    }

    private static String otherKin(int bonus, String keywords) {
        return "S:Mode$ Continuous | Affected$ Creature.YouCtrl+Other+sharesCreatureTypeWith"
                + (bonus == 0 ? "" : " | AddPower$ " + bonus + " | AddToughness$ " + bonus)
                + (keywords.isEmpty() ? "" : " | AddKeyword$ " + keywords);
    }

    private static String onKinCast(String variable) {
        return "T:Mode$ SpellCast | ValidCard$ Creature.sharesCreatureTypeWith | ValidActivatingPlayer$ You"
                + " | TriggerZones$ Battlefield | Execute$ " + variable;
    }

    final String text;
    private final String script;
    private final List<String> extra;

    ChampionPower(String text, String script, String... extra) {
        this.text = text;
        this.script = script + switch (script.charAt(0)) {
            case 'S', 'R' -> " | Description$ " + text;
            case 'T' -> " | TriggerDescription$ " + text.replace("this creature", "CARDNAME");
            default -> "";
        };
        this.extra = List.of(extra);
    }

    ChampionPower(String effect, String action, Timing timing, String... extra) {
        text = timing.prefix + effect;
        String variable = "SoulTrigger" + name();
        script = "T:Mode$ " + timing.mode + " | Execute$ " + variable
                + " | TriggerDescription$ " + text.replace("this creature", "CARDNAME")
                + "\nSVar:" + variable + ":DB$ " + action;
        this.extra = List.of(extra);
    }

    boolean stacks() {
        return script.startsWith("T:") || this == Ancient;
    }

    void writeTo(List<String> lines) {
        Collections.addAll(lines, script.split("\n"));
        lines.addAll(extra);
    }
}
