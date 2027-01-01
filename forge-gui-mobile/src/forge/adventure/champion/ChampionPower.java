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
    SpellRecall("return up to one target instant or sorcery card from your graveyard to your hand.",
            "ChangeZone | Origin$ Graveyard | Destination$ Hand | ValidTgts$ Instant.YouOwn,Sorcery.YouOwn"
                    + " | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose an instant or sorcery card in your graveyard", Timing.ENTER),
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
    Breath("it deals 1 damage to up to one target creature or planeswalker an opponent controls.",
            breath(1), Timing.ENTER, "SVar:PlayMain1:TRUE"),
    HotBreath("it deals 2 damage to up to one target creature or planeswalker an opponent controls.",
            breath(2), Timing.ENTER, "SVar:PlayMain1:TRUE"),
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

    // Head: coordinating attackers, caring for a group, and inspiring followers.
    Muster("create a 1/1 white Soldier creature token.",
            "Token | TokenScript$ w_1_1_soldier | TokenOwner$ You", Timing.ENTER),
    Reinforce("create a 1/1 white Soldier creature token that's tapped and attacking.",
            "Token | TokenScript$ w_1_1_soldier | TokenOwner$ You | TokenTapped$ True | TokenAttacking$ True",
            Timing.ATTACK, "SVar:HasAttackEffect:TRUE"),
    Battalion("creatures you control gain indestructible until end of turn.",
            "PumpAll | ValidCards$ Creature.YouCtrl | KW$ Indestructible", Timing.BATTALION),
    Anthem("Other creatures you control get +1/+1.",
            "S:Mode$ Continuous | Affected$ Creature.Other+YouCtrl | AddPower$ 1 | AddToughness$ 1"),
    Choir("At the beginning of each end step, if you gained 5 or more life this turn, create a 4/4 white Angel creature token with flying and vigilance.",
            "T:Mode$ Phase | Phase$ End of Turn | TriggerZones$ Battlefield | CheckSVar$ SoulHealed | SVarCompare$ GE5 | Execute$ SoulChorus",
            "SVar:SoulHealed:Count$LifeYouGainedThisTurn",
            "SVar:SoulChorus:DB$ Token | TokenScript$ w_4_4_angel_flying_vigilance | TokenOwner$ You"),
    Court("Other legendary creatures you control get +2/+1 and have vigilance.",
            "S:Mode$ Continuous | Affected$ Creature.Legendary+Other+YouCtrl | AddPower$ 2 | AddToughness$ 1 | AddKeyword$ Vigilance"),
    Chronicler("Historic spells you cast cost {1} less to cast.",
            "S:Mode$ ReduceCost | ValidCard$ Card.Historic | Type$ Spell | Activator$ You | Amount$ 1"),
    History("Whenever you cast a historic spell, draw a card.",
            "T:Mode$ SpellCast | ValidCard$ Card.Historic | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulHistory",
            "SVar:SoulHistory:DB$ Draw | Defined$ You | NumCards$ 1"),

    // Planning, countermagic and memory
    Ponder("scry 2, then draw a card.",
            "Scry | ScryNum$ 2 | SubAbility$ SoulPonderDraw", Timing.ENTER,
            "SVar:SoulPonderDraw:DB$ Draw | Defined$ You | NumCards$ 1"),
    Watch("surveil 2.", "Surveil | Amount$ 2", Timing.ENTER),
    Erode("target player mills four cards.", "Mill | ValidTgts$ Player | NumCards$ 4", Timing.ENTER),
    CorruptThought("Whenever you draw a card, each opponent mills two cards.",
            "T:Mode$ Drawn | ValidCard$ Card.YouCtrl | TriggerZones$ Battlefield | Execute$ SoulErosion",
            "SVar:SoulErosion:DB$ Mill | Defined$ Opponent | NumCards$ 2"),
    Dream("Whenever you draw your second card each turn, create a 1/1 blue Faerie creature token with flying.",
            "T:Mode$ Drawn | ValidCard$ Card.YouCtrl | Number$ 2 | TriggerZones$ Battlefield | Execute$ SoulDream",
            "SVar:SoulDream:DB$ Token | TokenScript$ u_1_1_faerie_flying | TokenOwner$ You"),
    AirCommand("Other creatures you control with flying get +1/+1.",
            "S:Mode$ Continuous | Affected$ Creature.withFlying+Other+YouCtrl | AddPower$ 1 | AddToughness$ 1"),
    Rehearsal("Instant and sorcery spells you cast cost {1} less to cast.",
            "S:Mode$ ReduceCost | ValidCard$ Instant,Sorcery | Type$ Spell | Activator$ You | Amount$ 1"),
    Mastery("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.SPELL),
    Rebuttal("When this creature enters, you may counter target spell.",
            "T:Mode$ ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Card.Self"
                    + " | OptionalDecider$ You | Execute$ SoulRebuttal",
            "SVar:SoulRebuttal:DB$ Counter | TargetType$ Spell | ValidTgts$ Card | TgtPrompt$ Choose a spell to counter"),
    Vigil("Whenever you cast a spell during an opponent's turn, put a +1/+1 counter on this creature.",
            "T:Mode$ SpellCast | ValidActivatingPlayer$ You | OpponentTurn$ True | TriggerZones$ Battlefield | Execute$ SoulVigil",
            "SVar:SoulVigil:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),

    // Fear, bargains and the dead
    Whisper("each opponent discards a card.",
            "Discard | Defined$ Opponent | NumCards$ 1 | Mode$ TgtChoose", Timing.ENTER),
    MindLink("Whenever you draw your second card each turn, each opponent discards a card.",
            "T:Mode$ Drawn | ValidCard$ Card.YouCtrl | Number$ 2 | TriggerZones$ Battlefield | Execute$ SoulMindLink",
            "SVar:SoulMindLink:DB$ Discard | Defined$ Opponent | NumCards$ 1 | Mode$ TgtChoose"),
    Interrogate("target opponent reveals their hand. You choose a noncreature, nonland card from it. That player discards that card.",
            "Discard | ValidTgts$ Opponent | Mode$ RevealYouChoose | DiscardValid$ Card.nonCreature+nonLand | NumCards$ 1", Timing.ENTER),
    Torment("Whenever an opponent discards a card, that player loses 2 life.",
            "T:Mode$ Discarded | ValidCard$ Card.OppOwn | TriggerZones$ Battlefield | Execute$ SoulTorment",
            "SVar:SoulTorment:DB$ LoseLife | Defined$ TriggeredCardController | LifeAmount$ 2"),
    Bargain("you draw two cards and you lose 2 life.",
            "Draw | Defined$ You | NumCards$ 2 | SubAbility$ SoulBargainCost", Timing.ENTER,
            "SVar:SoulBargainCost:DB$ LoseLife | Defined$ You | LifeAmount$ 2"),
    Midnight("At the beginning of your upkeep, you draw a card and you lose 1 life.",
            "T:Mode$ Phase | Phase$ Upkeep | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulMidnight",
            "SVar:SoulMidnight:DB$ Draw | Defined$ You | NumCards$ 1 | SubAbility$ SoulMidnightCost",
            "SVar:SoulMidnightCost:DB$ LoseLife | Defined$ You | LifeAmount$ 1"),
    Remember("return up to one target creature card from your graveyard to your hand.",
            "ChangeZone | Origin$ Graveyard | Destination$ Hand | ValidTgts$ Creature.YouCtrl | TargetMin$ 0 | TargetMax$ 1"
                    + " | TgtPrompt$ Choose a creature card in your graveyard", Timing.ENTER),
    DeathCurse("each opponent sacrifices a creature.",
            "Sacrifice | Defined$ Player.Opponent | SacValid$ Creature", Timing.DIE),
    Petrify("destroy up to one target tapped creature an opponent controls.",
            "Destroy | ValidTgts$ Creature.tapped+OppCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a tapped opposing creature",
            Timing.ENTER),
    PoisonChorus("Other creatures you control have toxic 1.",
            "S:Mode$ Continuous | Affected$ Creature.Other+YouCtrl | AddKeyword$ Toxic:1"),

    // War cries, impulsive decisions and spells in quick succession
    WarDrums("Creatures you control have haste.",
            "S:Mode$ Continuous | Affected$ Creature.YouCtrl | AddKeyword$ Haste"),
    Howl("Other creatures you control have menace.",
            "S:Mode$ Continuous | Affected$ Creature.Other+YouCtrl | AddKeyword$ Menace"),
    Incite("At the beginning of combat on your turn, create a 1/1 red Goblin creature token with haste.",
            "T:Mode$ Phase | Phase$ BeginCombat | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulIncite",
            "SVar:SoulIncite:DB$ Token | TokenScript$ r_1_1_goblin_haste | TokenOwner$ You"),
    BattleShout("this creature deals 3 damage to each opponent.",
            "DealDamage | Defined$ Opponent | NumDmg$ 3", Timing.BATTALION),
    EchoingRoar("this creature deals 1 damage to each opponent.",
            "DealDamage | Defined$ Opponent | NumDmg$ 1", Timing.ALLY),
    Kindle("Whenever you cast a noncreature spell, this creature deals 1 damage to each opponent.",
            "T:Mode$ SpellCast | ValidCard$ Card.nonCreature | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulKindle",
            "SVar:SoulKindle:DB$ DealDamage | Defined$ Opponent | NumDmg$ 1"),
    ChainReaction("Whenever you cast your second spell each turn, this creature deals 2 damage to each opponent.",
            "T:Mode$ SpellCast | ValidActivatingPlayer$ You | ActivatorThisTurnCast$ EQ2 | TriggerZones$ Battlefield | Execute$ SoulChainReaction",
            "SVar:SoulChainReaction:DB$ DealDamage | Defined$ Opponent | NumDmg$ 2"),
    Rethink("discard two cards, then draw two cards.",
            "Discard | Defined$ You | NumCards$ 2 | Mode$ TgtChoose | SubAbility$ SoulRethink", Timing.ENTER,
            "SVar:SoulRethink:DB$ Draw | Defined$ You | NumCards$ 2"),
    Impulse("exile the top card of your library. Until the end of your next turn, you may play that card.",
            impulseAction(), Timing.ENTER, impulseEffects()),
    Daring("exile the top card of your library. Until the end of your next turn, you may play that card.",
            impulseAction(), Timing.ATTACK, impulseEffects()),
    WildMagic("Whenever you cast a spell from exile, this creature deals 2 damage to each opponent.",
            "T:Mode$ SpellCast | ValidCard$ Card.wasCastFromExile | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulWildMagic",
            "SVar:SoulWildMagic:DB$ DealDamage | Defined$ Opponent | NumDmg$ 2"),

    // Tracking, communion with nature and the size of the pack
    Seek("look at the top five cards of your library. You may reveal a creature card from among them and put it into your hand."
            + " Put the rest on the bottom of your library in any order.",
            "Dig | Defined$ You | DigNum$ 5 | ChangeNum$ 1 | Optional$ True | ChangeValid$ Creature", Timing.ENTER),
    NatureLore("You may play lands from your graveyard.",
            "S:Mode$ Continuous | Affected$ Land.YouOwn | MayPlay$ True | AffectedZone$ Graveyard"),
    Enchantress("Whenever you cast an enchantment spell, draw a card.",
            "T:Mode$ SpellCast | ValidCard$ Enchantment | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulEnchantress",
            "SVar:SoulEnchantress:DB$ Draw | Defined$ You | NumCards$ 1"),
    GreatBeasts("Whenever another creature you control with power 3 or greater enters, draw a card.",
            "T:Mode$ ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Creature.powerGE3+Other+YouCtrl"
                    + " | TriggerZones$ Battlefield | Execute$ SoulBeasts",
            "SVar:SoulBeasts:DB$ Draw | Defined$ You | NumCards$ 1"),
    BeastWhisper("Whenever you cast a creature spell, draw a card.",
            "T:Mode$ SpellCast | ValidCard$ Creature | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulWildDraw",
            "SVar:SoulWildDraw:DB$ Draw | Defined$ You | NumCards$ 1"),
    Unstoppable("Creature spells you control can't be countered.",
            "R:Event$ Counter | ValidSA$ Spell.Creature+YouCtrl | Layer$ CantHappen | ActiveZones$ Battlefield"),
    Rumble("Creatures you control have trample.",
            "S:Mode$ Continuous | Affected$ Creature.YouCtrl | AddKeyword$ Trample"),
    HerdStrength("This creature gets +1/+1 for each other creature you control.",
            "S:Mode$ Continuous | Affected$ Card.Self | AddPower$ SoulHerd | AddToughness$ SoulHerd",
            "SVar:SoulHerd:Count$Valid Creature.Other+YouCtrl"),
    Nurturing("put a +1/+1 counter on this creature.",
            "PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1", Timing.ALLY),
    Calling("Creature spells you cast cost {1} less to cast.",
            "S:Mode$ ReduceCost | ValidCard$ Creature | Type$ Spell | Activator$ You | Amount$ 1"),

    // Arms. Auras and Equipment share the workshop, but check the actual attachment in combat.
    ShieldCounter("This creature enters with a shield counter on it.", "K:etbCounter:SHIELD:1"),
    Mend("{T}: Prevent the next 1 damage that would be dealt to any target this turn.",
            "A:AB$ PreventDamage | Cost$ T | ValidTgts$ Any | Amount$ 1"
                    + " | SpellDescription$ Prevent the next 1 damage that would be dealt to any target this turn."),
    Shelter("{T}: Another target creature you control gains indestructible until end of turn.",
            "A:AB$ Pump | Cost$ T | ValidTgts$ Creature.Other+YouCtrl | TgtPrompt$ Choose another creature you control"
                    + " | KW$ Indestructible | SpellDescription$ Another target creature you control gains indestructible until end of turn."),
    Heroic("Whenever you cast a spell that targets this creature, put a +1/+1 counter on it.",
            "T:Mode$ SpellCast | ValidActivatingPlayer$ You | TargetsValid$ Card.Self | TriggerZones$ Battlefield | Execute$ SoulGrip",
            "SVar:SoulGrip:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),
    AuraStrike("As long as this creature is enchanted, it has double strike.",
            "S:Mode$ Continuous | AffectedDefined$ Self | Affected$ Card.enchanted | AddKeyword$ Double Strike",
            "SVar:EnchantMe:Once"),
    ArmedStrike("As long as this creature is equipped, it has double strike.",
            "S:Mode$ Continuous | AffectedDefined$ Self | Affected$ Card.equipped | AddKeyword$ Double Strike",
            "SVar:EquipMe:Once"),
    LightEquip("Equip abilities you activate cost {1} less to activate.",
            "S:Mode$ ReduceCost | ValidCard$ Card | ValidSpell$ Activated.Equip | Activator$ You | Amount$ 1"),
    Magnet("{1}{W}: Attach all Equipment you control to this creature.",
            "A:AB$ RepeatEach | Cost$ 1 W | RepeatSubAbility$ SoulAttach | RepeatCards$ Equipment.YouCtrl | AILogic$ EquipAll"
                    + " | SpellDescription$ Attach all Equipment you control to CARDNAME.",
            "SVar:SoulAttach:DB$ Attach | Object$ Remembered | Defined$ Self"),
    FindGear("search your library for an Equipment card, reveal it, put it into your hand, then shuffle.",
            "ChangeZone | Origin$ Library | Destination$ Hand | ChangeType$ Card.Equipment | ChangeNum$ 1", Timing.ENTER),
    ForgeDiscount("Aura and Equipment spells you cast cost {1} less to cast.",
            "S:Mode$ ReduceCost | ValidCard$ Aura,Equipment | Type$ Spell | Activator$ You | Amount$ 1"),
    ForgeDraw("Whenever you cast an Aura or Equipment spell, draw a card.",
            "T:Mode$ SpellCast | ValidCard$ Aura,Equipment | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulBracers",
            "SVar:SoulBracers:DB$ Draw | Defined$ You | NumCards$ 1"),
    GearRead("draw a card for each Aura and Equipment attached to it.",
            "Draw | Defined$ You | NumCards$ SoulAttached", Timing.ATTACK,
            "SVar:SoulAttached:Count$Valid Equipment.Attached,Aura.Attached", "SVar:EnchantMe:Multiple", "SVar:EquipMe:Multiple"),

    // Flight, tap effects and artifacts
    Freeze("tap up to one target creature an opponent controls and put a stun counter on it.",
            freezeTarget("SoulFreeze"), Timing.ENTER, "SVar:SoulFreeze:DB$ PutCounter | Defined$ Targeted | CounterType$ STUN | CounterNum$ 1"),
    Bind("{U}, {T}: Tap target creature.",
            "A:AB$ Tap | Cost$ U T | ValidTgts$ Creature | SpellDescription$ Tap target creature."),
    Clutch("tap up to one target creature an opponent controls and put a stun counter on it.",
            freezeTarget("SoulClutch"), Timing.ATTACK, "SVar:SoulClutch:DB$ PutCounter | Defined$ Targeted | CounterType$ STUN | CounterNum$ 1"),
    SpellBind("tap up to one target creature an opponent controls.",
            "Tap | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature to tap", Timing.SPELL),
    Filter("{T}: Draw a card, then discard a card.",
            "A:AB$ Draw | Cost$ T | Defined$ You | NumCards$ 1 | SubAbility$ SoulFilter | SpellDescription$ Draw a card, then discard a card.",
            "SVar:SoulFilter:DB$ Discard | Defined$ You | Mode$ TgtChoose | NumCards$ 1"),
    ShapeMetal("Artifact spells you cast cost {1} less to cast.",
            "S:Mode$ ReduceCost | ValidCard$ Artifact | Type$ Spell | Activator$ You | Amount$ 1"),
    Thopters("create a 1/1 colorless Thopter artifact creature token with flying.",
            "Token | TokenOwner$ You | TokenScript$ c_1_1_a_thopter_flying", Timing.ARTIFACT),
    MetalLift("As long as you control three or more artifacts, this creature gets +2/+2.",
            "S:Mode$ Continuous | AffectedDefined$ Self | AddPower$ 2 | AddToughness$ 2 | Condition$ Metalcraft"),
    Fabricator("put a +1/+1 counter on this creature.",
            "PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1", Timing.ARTIFACT),
    Rivets("{T}: Put a +1/+1 counter on each artifact creature you control.",
            "A:AB$ PutCounterAll | Cost$ T | ValidCards$ Artifact.Creature+YouCtrl | CounterType$ P1P1 | CounterNum$ 1"
                    + " | AILogic$ AtEOTOrBlock | SpellDescription$ Put a +1/+1 counter on each artifact creature you control."),

    // Blades and sacrifice outlets. Each outlet that benefits its wielder spends another creature.
    Leech("each opponent loses 2 life and you gain 2 life.",
            "LoseLife | Defined$ Player.Opponent | LifeAmount$ 2 | SubAbility$ SoulLeech", Timing.ENTER,
            "SVar:SoulLeech:DB$ GainLife | Defined$ You | LifeAmount$ 2"),
    Needle("Sacrifice this creature: Put a -1/-1 counter on target creature.",
            "A:AB$ PutCounter | Cost$ Sac<1/CARDNAME> | ValidTgts$ Creature | IsCurse$ True | CounterType$ M1M1 | CounterNum$ 1"
                    + " | SpellDescription$ Put a -1/-1 counter on target creature."),
    Corrosion("put three -1/-1 counters on up to one target creature an opponent controls.",
            "PutCounter | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | CounterType$ M1M1 | CounterNum$ 3 | IsCurse$ True"
                    + " | TgtPrompt$ Choose an opposing creature", Timing.ENTER),
    Offer("Sacrifice another creature: Scry 1.",
            "A:AB$ Scry | Cost$ Sac<1/Creature.Other> | ScryNum$ 1 | SpellDescription$ Scry 1."),
    Graft("Sacrifice another creature: Put a +1/+1 counter on this creature.",
            "A:AB$ PutCounter | Cost$ Sac<1/Creature.Other> | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"
                    + " | AILogic$ AristocratCounters | SpellDescription$ Put a +1/+1 counter on CARDNAME."),
    Butcher("Sacrifice another creature: This creature gets +2/+2 until end of turn.",
            "A:AB$ Pump | Cost$ Sac<1/Creature.Other> | Defined$ Self | NumAtt$ +2 | NumDef$ +2 | AILogic$ Aristocrat"
                    + " | SpellDescription$ CARDNAME gets +2/+2 until end of turn."),
    Reap("destroy up to one target creature an opponent controls.",
            "Destroy | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose an opposing creature",
            Timing.ENTER, "SVar:PlayMain1:TRUE"),
    Cull("{B}, Sacrifice another creature: Destroy target nonblack creature.",
            "A:AB$ Destroy | Cost$ B Sac<1/Creature.Other> | ValidTgts$ Creature.nonBlack | TgtPrompt$ Choose a nonblack creature"
                    + " | SpellDescription$ Destroy target nonblack creature."),
    Stitch("{1}{B}, {T}: Return target creature card from your graveyard to your hand.",
            "A:AB$ ChangeZone | Cost$ 1 B T | ValidTgts$ Creature.YouCtrl | Origin$ Graveyard | Destination$ Hand"
                    + " | TgtPrompt$ Choose a creature card in your graveyard | SpellDescription$ Return target creature card from your graveyard to your hand."),

    // Projectiles and tools
    MakeGold("create a Treasure token.", "Token | TokenScript$ c_a_treasure_sac | TokenOwner$ You", Timing.ENTER),
    Shrapnel("{1}, Sacrifice an artifact: This creature deals 2 damage to any target.",
            "A:AB$ DealDamage | Cost$ 1 Sac<1/Artifact> | ValidTgts$ Any | NumDmg$ 2"
                    + " | SpellDescription$ CARDNAME deals 2 damage to any target."),
    Hurl("{1}, Sacrifice this creature: It deals 2 damage to any target.",
            "A:AB$ DealDamage | Cost$ 1 Sac<1/CARDNAME> | ValidTgts$ Any | NumDmg$ 2"
                    + " | SpellDescription$ CARDNAME deals 2 damage to any target."),
    Ballista("{R}, {T}: This creature deals 2 damage to target creature.",
            "A:AB$ DealDamage | Cost$ R T | ValidTgts$ Creature | NumDmg$ 2 | SpellDescription$ CARDNAME deals 2 damage to target creature."),
    Spikeshot("{R}, {T}: This creature deals damage equal to its power to any target.",
            "A:AB$ DealDamage | Cost$ R T | ValidTgts$ Any | NumDmg$ SoulBow"
                    + " | SpellDescription$ CARDNAME deals damage equal to its power to any target.", "SVar:SoulBow:Count$CardPower"),
    FinalShot("it deals damage equal to its power to any target.",
            "DealDamage | ValidTgts$ Any | NumDmg$ SoulAxe", Timing.DIE, "SVar:SoulAxe:TriggeredCard$CardPower"),
    Plummet("destroy up to one target creature with flying.",
            "Destroy | ValidTgts$ Creature.withFlying | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature with flying", Timing.ENTER),
    Scatter("{T}: This creature deals 1 damage to each creature with flying.",
            "A:AB$ DamageAll | Cost$ T | ValidCards$ Creature.withFlying | NumDmg$ 1 | ValidDescription$ each creature with flying."
                    + " | SpellDescription$ CARDNAME deals 1 damage to each creature with flying."),

    // Grappling and growth
    GripBlock("As long as this creature is blocking, it gets +2/+2.",
            "S:Mode$ Continuous | AffectedDefined$ Self | Affected$ Card.blocking | AddPower$ 2 | AddToughness$ 2"),
    Wrestle("{G}, {T}: This creature fights target creature you don't control.",
            "A:AB$ Fight | Cost$ G T | Defined$ Self | ValidTgts$ Creature.YouDontCtrl | TgtPrompt$ Choose a creature to fight"
                    + " | SpellDescription$ CARDNAME fights target creature you don't control."),
    Bite("it deals damage equal to its power to up to one target creature you don't control.",
            "DealDamage | ValidTgts$ Creature.YouDontCtrl | TargetMin$ 0 | TargetMax$ 1 | NumDmg$ SoulCrush | TgtPrompt$ Choose a creature",
            Timing.ENTER, "SVar:SoulCrush:TriggeredCard$CardPower"),
    Train("{1}, {T}: Put a +1/+1 counter on this creature.",
            "A:AB$ PutCounter | Cost$ 1 T | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"
                    + " | SpellDescription$ Put a +1/+1 counter on CARDNAME."),
    Nurture("{T}: Put a +1/+1 counter on target creature you control.",
            "A:AB$ PutCounter | Cost$ T | ValidTgts$ Creature.YouCtrl | CounterType$ P1P1 | CounterNum$ 1 | TgtPrompt$ Choose a creature you control"
                    + " | SpellDescription$ Put a +1/+1 counter on target creature you control."),
    WildStrike("put a +1/+1 counter on it.", "PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1", Timing.ATTACK),
    TwinMana("{T}: Add {G}{G}.", "A:AB$ Mana | Cost$ T | Produced$ G | Amount$ 2 | SpellDescription$ Add {G}{G}."),
    PowerMana("{T}: Add an amount of {G} equal to this creature's power.",
            "A:AB$ Mana | Cost$ T | Produced$ G | Amount$ SoulRoots | SpellDescription$ Add an amount of {G} equal to CARDNAME's power.",
            "SVar:SoulRoots:Count$CardPower"),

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

    // Alternate uses of the card from hand and graveyard. The keyword cost is separate from its casting cost.
    FindTrail("Basic landcycling {2}", "K:TypeCycling:Basic:2"),
    ShortTrail("Basic landcycling {1}", "K:TypeCycling:Basic:1"),
    GraveRush("Unearth {3}{B}", "K:Unearth:3 B"),
    SwiftRush("Unearth {2}{B}", "K:Unearth:2 B"),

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
    // Essence changes what the creature is, what sustains it, or what survives its death.
    Persistence("When this creature dies, if it had no -1/-1 counters on it, return it to the battlefield under its owner's control "
                    + "with a -1/-1 counter on it at the beginning of the next end step.",
            "T:Mode$ ChangesZone | Origin$ Battlefield | Destination$ Graveyard | ValidCard$ Card.Self+counters_EQ0_M1M1"
                    + " | TriggerZones$ Battlefield | Execute$ SoulPersistenceDelay",
            "SVar:SoulPersistenceDelay:DB$ DelayedTrigger | Mode$ Phase | Phase$ End of Turn | RememberObjects$ TriggeredNewCardLKICopy"
                    + " | Execute$ SoulPersistenceReturn | TriggerDescription$ Return CARDNAME to the battlefield under its owner's control with a -1/-1 counter on it.",
            "SVar:SoulPersistenceReturn:DB$ ChangeZone | Defined$ DelayTriggerRememberedLKI | Origin$ Graveyard | Destination$ Battlefield"
                    + " | WithCountersType$ M1M1"),
    Procession("create two 1/1 white and black Spirit creature tokens with flying.",
            "Token | TokenScript$ wb_1_1_spirit_flying | TokenAmount$ 2 | TokenOwner$ TriggeredCardController", Timing.DIE),
    Blessing("If you would gain life, you gain twice that much life instead.",
            "R:Event$ GainLife | ActiveZones$ Battlefield | ValidPlayer$ You | ReplaceWith$ SoulBlessing | AILogic$ DoubleLife",
            "SVar:SoulBlessing:DB$ ReplaceEffect | VarName$ LifeGained | VarValue$ SoulBlessed",
            "SVar:SoulBlessed:ReplaceCount$LifeGained/Twice"),
    Ascend("As long as you have at least 10 life more than your starting life total, this creature gets +5/+5 and has flying.",
            "S:Mode$ Continuous | AffectedDefined$ Self | AddPower$ 5 | AddToughness$ 5 | AddKeyword$ Flying"
                    + " | CheckSVar$ SoulLife | SVarCompare$ GESoulAscension",
            "SVar:SoulLife:Count$YourLifeTotal", "SVar:SoulAscension:Count$YourStartingLife/Plus.10"),
    Consecrate("you gain 2 life.", "GainLife | Defined$ You | LifeAmount$ 2", Timing.ENCHANTMENT),
    Starlight("creatures you control get +1/+1 until end of turn.",
            "PumpAll | ValidCards$ Creature.YouCtrl | NumAtt$ +1 | NumDef$ +1", Timing.ENCHANTMENT),
    Divine("As long as your devotion to white is less than five, this permanent isn't a creature.",
            "S:Mode$ Continuous | AffectedDefined$ Self | RemoveType$ Creature | CheckSVar$ SoulFaith | SVarCompare$ LT5",
            "SVar:SoulFaith:Count$Devotion.White"),

    Insight("Whenever you scry, put a +1/+1 counter on this creature.",
            "T:Mode$ Scry | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulInsight",
            "SVar:SoulInsight:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),
    Mindform("As long as you have five or more cards in hand, this creature gets +2/+2 and has flying.",
            "S:Mode$ Continuous | AffectedDefined$ Self | AddPower$ 2 | AddToughness$ 2 | AddKeyword$ Flying"
                    + " | CheckSVar$ SoulHand | SVarCompare$ GE5", "SVar:SoulHand:Count$ValidHand Card.YouOwn"),
    Wellspring("At the beginning of your upkeep, draw a card.",
            "T:Mode$ Phase | Phase$ Upkeep | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulSpring",
            "SVar:SoulSpring:DB$ Draw | Defined$ You | NumCards$ 1"),
    Affinity("Affinity for artifacts", "K:Affinity:Artifact"),
    Spellflux("Whenever you cast a noncreature spell, put a +1/+1 counter on this creature.",
            "T:Mode$ SpellCast | ValidCard$ Card.nonCreature | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulFlux",
            "SVar:SoulFlux:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),
    Resonance("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.ENCHANTMENT),

    Toll("each opponent loses 1 life and you gain 1 life.",
            "LoseLife | Defined$ Player.Opponent | LifeAmount$ 1 | SubAbility$ SoulToll", Timing.ENTER,
            "SVar:SoulToll:DB$ GainLife | Defined$ You | LifeAmount$ 1"),
    Tribute("At the beginning of your upkeep, you lose 2 life.",
            "T:Mode$ Phase | Phase$ Upkeep | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulTribute",
            "SVar:SoulTribute:DB$ LoseLife | Defined$ You | LifeAmount$ 2"),
    Hunger("Whenever you gain life, each opponent loses 1 life.",
            "T:Mode$ LifeGained | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulHunger",
            "SVar:SoulHunger:DB$ LoseLife | Defined$ Player.Opponent | LifeAmount$ 1"),
    Threshold("As long as there are seven or more cards in your graveyard, this creature gets +3/+3 and has flying.",
            "S:Mode$ Continuous | AffectedDefined$ Self | Condition$ Threshold | AddPower$ 3 | AddToughness$ 3 | AddKeyword$ Flying"),
    Burial("When this creature enters or dies, mill three cards.",
            "T:Mode$ ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Card.Self | Execute$ SoulBury",
            "T:Mode$ ChangesZone | Origin$ Battlefield | Destination$ Graveyard | ValidCard$ Card.Self | Execute$ SoulBury | Secondary$ True",
            "SVar:SoulBury:DB$ Mill | Defined$ You | NumCards$ 3"),
    Blight("each opponent loses 1 life.", "LoseLife | Defined$ Player.Opponent | LifeAmount$ 1", Timing.ENCHANTMENT),

    Hellbent("As long as you have no cards in hand, this creature gets +2/+0 and has double strike.",
            "S:Mode$ Continuous | AffectedDefined$ Self | Condition$ Hellbent | AddPower$ 2 | AddKeyword$ Double Strike"),
    Inferno("If this creature would deal damage, it deals double that damage instead.",
            "R:Event$ DamageDone | ActiveZones$ Battlefield | ValidSource$ Card.Self | ValidTarget$ Permanent,Player | ReplaceWith$ SoulInferno",
            "SVar:SoulInferno:DB$ ReplaceEffect | VarName$ DamageAmount | VarValue$ SoulDoubleDamage",
            "SVar:SoulDoubleDamage:ReplaceCount$DamageAmount/Twice"),
    Tremors("this creature deals 1 damage to each opponent.",
            "DealDamage | Defined$ Player.Opponent | NumDmg$ 1", Timing.ALLY),
    Combust("Whenever you discard a card, this creature deals 1 damage to each opponent.",
            "T:Mode$ Discarded | ValidPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulCombust",
            "SVar:SoulCombust:DB$ DealDamage | Defined$ Player.Opponent | NumDmg$ 1"),
    Spite("Whenever this creature is dealt damage, put that many +1/+1 counters on it.",
            "T:Mode$ DamageDone | ValidTarget$ Card.Self | TriggerZones$ Battlefield | Execute$ SoulSpite",
            "SVar:SoulSpite:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ SoulSpiteSize",
            "SVar:SoulSpiteSize:TriggerCount$DamageAmount"),
    Breakthrough("Whenever you cast a spell from exile, put a +1/+1 counter on this creature.",
            "T:Mode$ SpellCast | ValidCard$ Card.wasCastFromExile | ValidActivatingPlayer$ You | TriggerZones$ Battlefield | Execute$ SoulBreak",
            "SVar:SoulBreak:DB$ PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1"),

    Seed("This creature enters with a +1/+1 counter on it.", "K:etbCounter:P1P1:1"),
    Abundance("draw a card.", "Draw | Defined$ You | NumCards$ 1", Timing.LAND),
    Bloom("add one mana of any color.", "Mana | Produced$ Any", Timing.LAND),
    ForestBound("As long as you control six or more lands, this creature gets +3/+3 and has trample.",
            "S:Mode$ Continuous | AffectedDefined$ Self | IsPresent$ Land.YouCtrl | PresentCompare$ GE6"
                    + " | AddPower$ 3 | AddToughness$ 3 | AddKeyword$ Trample"),
    Multiply("double the number of +1/+1 counters on this creature.",
            "MultiplyCounter | Defined$ Self | CounterType$ P1P1", Timing.ATTACK),
    Symbiosis("put a +1/+1 counter on this creature.",
            "PutCounter | Defined$ Self | CounterType$ P1P1 | CounterNum$ 1", Timing.ENCHANTMENT),
    GrowthRings("Whenever one or more +1/+1 counters are put on this creature, draw a card. This ability triggers only once each turn.",
            "T:Mode$ CounterAddedOnce | ValidCard$ Card.Self | CounterType$ P1P1 | TriggerZones$ Battlefield"
                    + " | ActivationLimit$ 1 | Execute$ SoulGrowthRings",
            "SVar:SoulGrowthRings:DB$ Draw | Defined$ You | NumCards$ 1"),
    Metalcraft("As long as you control three or more artifacts, this creature gets +2/+2 and has indestructible.",
            "S:Mode$ Continuous | AffectedDefined$ Self | Condition$ Metalcraft | AddPower$ 2 | AddToughness$ 2 | AddKeyword$ Indestructible"),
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
        BATTALION("Whenever this creature and at least two other creatures attack, ",
                "Attacks | ValidCard$ Card.Self | TriggerZones$ Battlefield | IsPresent$ Creature.attacking+Other"
                        + " | NoResolvingCheck$ True | PresentCompare$ GE2"),
        ALONE("Whenever this creature attacks alone, ",
                "Attacks | ValidCard$ Creature.Self | Alone$ True | TriggerZones$ Battlefield"),
        SPELL("Whenever you cast an instant or sorcery spell, ",
                "SpellCast | ValidCard$ Instant,Sorcery | ValidActivatingPlayer$ You | TriggerZones$ Battlefield"),
        ARTIFACT("Whenever you cast an artifact spell, ",
                "SpellCast | ValidCard$ Artifact | ValidActivatingPlayer$ You | TriggerZones$ Battlefield"),
        ENCHANTMENT("Whenever an enchantment you control enters, ",
                "ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Enchantment.YouCtrl | TriggerZones$ Battlefield"),
        LAND("Whenever a land you control enters, ",
                "ChangesZone | Origin$ Any | Destination$ Battlefield | ValidCard$ Land.YouCtrl | TriggerZones$ Battlefield");

        private final String prefix;
        private final String mode;

        Timing(String prefix, String mode) {
            this.prefix = prefix;
            this.mode = mode;
        }
    }

    private static String impulseAction() {
        return "Dig | Defined$ You | DigNum$ 1 | ChangeNum$ All | DestinationZone$ Exile | RememberChanged$ True | SubAbility$ SoulImpulse";
    }

    // Each resolution creates a separate permission that outlives its source and follows only the exiled card.
    private static String[] impulseEffects() {
        return new String[] {
                "SVar:SoulImpulse:DB$ Effect | RememberObjects$ RememberedCard | StaticAbilities$ SoulImpulsePlay"
                        + " | SubAbility$ SoulImpulseClear | ExileOnMoved$ Exile | Duration$ UntilTheEndOfYourNextTurn",
                "SVar:SoulImpulsePlay:Mode$ Continuous | MayPlay$ True | Affected$ Card.IsRemembered | AffectedZone$ Exile"
                        + " | Description$ Until the end of your next turn, you may play the exiled card.",
                "SVar:SoulImpulseClear:DB$ Cleanup | ClearRemembered$ True"
        };
    }

    private static String freezeTarget(String action) {
        return "Tap | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | TgtPrompt$ Choose a creature to tap"
                + " | SubAbility$ " + action;
    }

    private static String scorch(int damage) {
        return "DealDamage | ValidTgts$ Creature.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | NumDmg$ " + damage
                + " | TgtPrompt$ Choose an opposing creature";
    }

    private static String breath(int damage) {
        return "DealDamage | ValidTgts$ Creature.OppCtrl,Planeswalker.OppCtrl | TargetMin$ 0 | TargetMax$ 1 | NumDmg$ " + damage
                + " | TgtPrompt$ Choose an opposing creature or planeswalker";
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
        return script.startsWith("T:") || this == Ancient || this == Affinity;
    }

    void writeTo(List<String> lines) {
        Collections.addAll(lines, script.split("\n"));
        lines.addAll(extra);
    }
}
