package forge.adventure.champion;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.champion.InvocationCore.*;
import static forge.adventure.champion.InvocationModifier.*;

/**
 * One evaluation produces numeric Forge instructions, printed rules, and annotated workshop text.
 * Targets belong to the individual instruction that uses them. A fixed rider is never multiplied.
 */
record InvocationEffect(List<String> steps, List<String> support, String text, String description) {
    private static final String TWO = " | TargetMin$ 0 | TargetMax$ 2";
    private static final String ABILITIES = "Activated.!ManaAbility,Triggered.!ManaAbility";
    private static final String COUNTER = "Counter | TargetType$ Spell | ValidTgts$ Card";
    private static final String EXILE = "ChangeZone | Origin$ Battlefield | Destination$ Exile | ValidTgts$ ";
    private static final String RETURN = "ChangeZone | Origin$ Graveyard | Destination$ ";
    private static final String SEARCH = "ChangeZone | Origin$ Library | Destination$ ";
    private static final String HALF = "M/2";
    private static final String THIRD = "M/3";
    private static final InvocationEffect EMPTY = new InvocationEffect(List.of(), List.of(), "", "");

    private static InvocationEffect fixed(String step, String text) {
        return new InvocationEffect(List.of(step), List.of(), text, text);
    }

    private static InvocationEffect scaled(String step, String pattern, String formula, Object amount) {
        return new InvocationEffect(List.of(step), List.of(), pattern.formatted(amount),
                pattern.formatted(formula + " (" + amount + ")"));
    }

    // A player previewing a penalty should be able to see which term dropped out.
    // This explanation creates neither an instruction nor a target on the playable spell.
    private static InvocationEffect omitted(String action, String formula) {
        String value = formula.replace("2M/3", "0").replace(HALF, "0").replace(THIRD, "0").replace("2M", "0").replace("M", "0");
        return new InvocationEffect(List.of(), List.of(), "", "No " + action + " at " + formula + " (" + value + ").");
    }

    private static List<String> join(List<String> first, List<String> second) {
        if (first.isEmpty()) return second;
        if (second.isEmpty()) return first;
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        return List.copyOf(all);
    }

    InvocationEffect then(InvocationEffect next) {
        return new InvocationEffect(join(steps, next.steps), join(support, next.support),
                (text + " " + next.text).trim(), (description + " " + next.description).trim());
    }

    InvocationEffect then(String step, String rule) {
        return then(fixed(step, rule));
    }

    private InvocationEffect withVariables(String... lines) {
        return new InvocationEffect(steps, join(support, List.of(lines)), text, description);
    }

    static InvocationEffect of(InvocationCore core, int magnitude, InvocationModifier shape, boolean mastered) {
        // Only explicit life changes may cross zero. All other amounts floor at zero.
        int m = Math.max(0, magnitude);
        int half = m / 2;
        boolean split = shape == Split;
        boolean wave = shape == Tempest;
        boolean exile = shape == Banish;
        int extra = shape == Curation ? extraCards(mastered) : 0;
        boolean resonate = shape == Resonator;
        boolean ransom = shape == Ransom;
        String counter = resonate ? "Counter | TargetType$ Spell," + ABILITIES + " | ValidTgts$ " + abilitySources(null)
                : COUNTER + (shape == Rebuttal ? ".nonCreature" : "");
        String spell = resonate ? "target spell, activated ability, or triggered ability"
                : shape == Rebuttal ? "target noncreature spell" : "target spell";
        InvocationEffect coreEffect = switch (core) {
            case Healing -> fixed("PreventDamage | ValidTgts$ Any | Amount$ 1" + (split ? TWO : ""),
                    "Prevent the next 1 damage that would be dealt to "
                            + (split ? "each of up to two targets" : "any target") + " this turn.")
                    .then(life(2 * magnitude, "2M", shape));
            case Interlude -> interlude(split).then(life(m, "M", shape));
            case Wildwake -> wildwake(m, split);
            case Dampen, Growth, Blight, Rush, Veil, Sanctuary, Skirmish, Thornhide,
                    Bulwark, Stampede, Rampage, Frenzy -> combat(core, m, shape);
            case Dread, Extort -> discard(core == Dread ? 1 : 2, magnitude, shape);
            case Ember -> burn(m, shape, true);

            case Muster -> Token.SOLDIER.create(shape, half, HALF);
            case Warren -> Token.GOBLIN.create(shape, m, "M");
            case Sprout -> sprout(shape, m);
            case Rebuke -> wave ? scaled("ChangeZoneAll | Origin$ Battlefield | Destination$ Exile"
                    + " | ChangeType$ Creature.OppCtrl+tapped+powerLE" + m,
                    "Exile all tapped creatures your opponents control with power %s or less.", "M", m)
                    : scaled(EXILE + "Creature.tapped+powerLE" + m + (split ? TWO : ""),
                    "Exile " + (split ? "up to two target tapped creatures" : "target tapped creature")
                            + " with power %s or less.", "M", m);
            case Relief -> life(m, "M", shape).then(drawCards(1, false, extra));
            case Rescue, Homecoming, Rekindle, Exhumation, Reclamation -> recover(core, m, shape);
            case Renewal -> recover(core, m, shape).then("ChangeZone | Origin$ Hand | Destination$ Battlefield"
                            + " | Optional$ You | ChangeType$ Land | ChangeNum$ 1 | Tapped$ True",
                    "You may put a land card from your hand onto the battlefield tapped.");
            case Rally, WarCry, Overwhelm -> team(core, half, shape == Levy);
            case Dissolve, Shatter, Rewild, Rupture, Absolution, Oblivion -> removal(core, m, exile, split);
            case Skywatch -> Token.SPIRIT.create(shape, half, HALF);
            case Armory, DarkPetition, Compass -> findCards(core, m, shape);
            case Benediction, Graft, Seedling, Orchard, Adaptation, Colossus -> counters(core, m, shape, extra);
            case Vanguard -> fixed("PutCounterAll | ValidCards$ Creature.YouCtrl | CounterType$ P1P1 | CounterNum$ 1",
                    "Put a +1/+1 counter on each creature you control.").then(life(m, "M", shape));
            case Judgment, Wildfire, Plague, Inferno -> sweep(core, m, shape);
            case Seraphim -> Token.ANGEL.create(shape, half, HALF).then(life(m, "M", shape));

            case Study, Archives -> drawCards(half, true, extra);
            case Undertow, Rebound -> bounce(m, shape).then(core == Rebound ? drawCards(1, false, extra) : EMPTY);
            case Foresight, Lens -> selection(m, shape).then(drawCards(1, false, extra));
            case Erosion -> mill(2 * m, "2M", false, shape);
            case Leak, Resonance -> tax(m, counter, spell).then(core == Resonance ? drawCards(1, false, extra) : EMPTY);
            case Icebind -> freeze(m, shape);
            case Survey, Forage, Menagerie, Compost -> dig(core, m, shape);
            case Undercurrent -> mill(m, "M", true, shape).then(drawCards(1, false, extra));
            case Denial -> resonate ? scaled("Counter | TargetType$ Spell," + ABILITIES
                    + " | ValidTgts$ " + abilitySources(m),
                    "Counter target spell with mana value %1$s or less, or target activated or triggered ability "
                            + "from a source with mana value %1$s or less.", "M", m)
                    : scaled(counter + (shape == Rebuttal ? "+" : ".") + "cmcLE" + m,
                    "Counter " + spell + " with mana value %s or less.", "M", m);
            case Reflection -> scaled("CopyPermanent | ValidTgts$ Creature.YouCtrl+cmcLE" + m
                            + (shape == Lattice ? " | AddTypes$ Artifact" : ""),
                    "Create a token that's a copy of target creature you control with mana value %s or less"
                            + (shape == Lattice ? ", except it's an artifact in addition to its other types." : "."), "M", m);
            case Commandeer -> scaled("GainControl | ValidTgts$ Creature.cmcLE" + m,
                    "Gain control of target creature with mana value %s or less.", "M", m);
            case Deluge -> shape == Deepwater ? scaled("ChangeZoneAll | ChangeType$ Creature.attacking+powerLE" + m
                            + " | Origin$ Battlefield | Destination$ Library | LibraryPosition$ -1 | RandomOrder$ True",
                    "Put all attacking creatures with power %s or less on the bottom of their owners' libraries in a random order.", "M", m)
                    : scaled("ChangeZoneAll | ChangeType$ Creature.attacking+powerLE" + m
                            + " | Origin$ Battlefield | Destination$ Hand",
                    "Return all attacking creatures with power %s or less to their owners' hands.", "M", m);
            case BorrowedTime -> selection(m, shape).then("AddTurn | NumTurns$ 1", "Take an extra turn after this one.")
                    .then("ChangeZone | Origin$ Stack | Destination$ Exile", "Exile CARDNAME.");

            case BloodBargain -> drawCards(2, false, extra).then(life(magnitude, "M", shape));
            case Tribute -> fixed("Sacrifice | ValidTgts$ Opponent | SacValid$ Creature"
                            + (ransom ? " | RememberSacrificed$ True" : ""),
                    "Target opponent sacrifices a creature of their choice.").then(loss(m, "That player", "Targeted"));
            case Interrogate, MindSnare -> inspectHand(m, ransom).then(core == MindSnare
                    ? fixed("Surveil | Amount$ 1", "Surveil 1.") : EMPTY);
            case Thirst, Sunfire -> burn(m, shape, false).then(life(m, "M", shape));
            case Execution -> fixed(destroy(exile) + "Creature" + (split ? TWO : ""),
                    verb(exile) + (split ? " up to two target creatures." : " target creature.")).then(life(magnitude, "M", shape));
            case GraveMarch -> Token.ZOMBIE.create(shape, m, "M");
            case ProfaneStudy -> (m == 0 ? omitted("surveil", "M") : scaled("Surveil | Amount$ " + m, "Surveil %s.", "M", m))
                    .then(drawCards(2, false, extra)).then("LoseLife | Defined$ You | LifeAmount$ 2", "You lose 2 life.");
            case Burial -> scaled(SEARCH + "Graveyard | ChangeType$ " + recoverTypes(shape, false, m),
                    "Search your library for " + (shape == Salvage ? "an artifact or creature" : "a creature") + " card with mana value %s or less, "
                            + "put it into your graveyard, then shuffle.", "M", m);
            case Dominion -> dominion(m, ransom);
            case Necromancy -> fixed(RETURN + "Battlefield | GainControl$ True | ValidTgts$ Creature",
                    "Put target creature card from a graveyard onto the battlefield under your control.").then(life(magnitude, "M", shape));

            case Spark, ArcaneBolt -> burn(m, shape, false).then(core == ArcaneBolt ? drawCards(1, false, extra) : EMPTY);
            case Rummage -> drawCards(half, true, extra).then("Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose", "Discard a card.");
            case Panic -> m == 0 ? omitted("blocking restriction", "M") : scaled("Pump | ValidTgts$ Creature | TargetMin$ 0 | TargetMax$ " + m
                            + " | KW$ HIDDEN CARDNAME can't block. | IsCurse$ True",
                    "Up to %s target " + plural(m, "creature") + " can't block this turn.", "M", m);
            case Hijack -> scaled("GainControl | ValidTgts$ Creature.powerLE" + m + " | LoseControl$ EOT | Untap$ True | AddKWs$ Haste",
                    "Gain control of target creature with power %s or less until end of turn. Untap it. "
                            + "It gains haste until end of turn.", "M", m);
            case Impulse -> impulse(half, true);
            case Kindle -> m == 0 ? omitted("mana", "M") : scaled("Mana | Produced$ R | Amount$ " + m + " | AILogic$ ManaRitual | AINoRecursiveCheck$ True",
                    "Add %s.", "M × {R}", "{R}".repeat(m));
            case Demolition -> fixed(destroy(exile) + "Artifact", verb(exile) + " target artifact.")
                    .then(m == 0 ? omitted("damage to the controller", "M") : scaled("DealDamage | Defined$ TargetedController | NumDmg$ " + m,
                            "CARDNAME deals %s damage to that artifact's controller.", "M", m));
            case EchoBlast -> resonate ? scaled("CopySpellAbility | TargetType$ Instant,Sorcery," + ABILITIES
                            + " | ValidTgts$ " + abilitySources(m) + " | MayChooseTarget$ True",
                    "Copy target instant or sorcery spell with mana value %1$s or less, or target activated or triggered ability "
                            + "from a source with mana value %1$s or less. You may choose new targets for the copy.", "M", m)
                    : scaled("CopySpellAbility | ValidTgts$ Instant.cmcLE" + m + ",Sorcery.cmcLE" + m
                            + " | TargetType$ Spell | MayChooseTarget$ True",
                    "Copy target instant or sorcery spell with mana value %s or less. You may choose new targets for the copy.", "M", m);
            case Onslaught -> fixed("UntapAll | ValidCards$ Creature.attackedThisTurn", "Untap all creatures that attacked this turn.")
                    .then(m == 0 ? omitted("power bonus", "+M/+0") : scaled("PumpAll | ValidCards$ Creature.YouCtrl"
                                    + (shape == Levy ? "+token" : "") + " | NumAtt$ +" + m,
                            (shape == Levy ? "Creature tokens" : "Creatures") + " you control get %s until end of turn.",
                            "+M/+0", "+" + m + "/+0"))
                    .then("AddPhase | ExtraPhase$ Combat | FollowedBy$ Main2 | ConditionPhases$ Main1,Main2",
                            "After this main phase, there is an additional combat phase followed by an additional main phase.");

            case Hunt -> hunt(m, shape == BattleLine);
            case Trailblaze -> ramp(1, false, shape).then(life(m, "M", shape));
            case Squall -> scaled(destroy(exile) + "Creature.withFlying+powerLE" + m + (split ? TWO : ""),
                    verb(exile) + (split ? " up to two target creatures" : " target creature")
                            + " with flying and power %s or less.", "M", m);
            case Mist -> life(m, "M", shape).then("Fog", "Prevent all combat damage that would be dealt this turn.");
            case Timberline -> ramp(half, true, shape);
            case WildCall -> scaled(SEARCH + "Battlefield | ChangeType$ Creature.Green+cmcLE" + m + " | Tapped$ True",
                    "Search your library for a green creature card with mana value %s or less, "
                            + "put it onto the battlefield tapped, then shuffle.", "M", m);

            case Stillwater -> (m == 0 ? omitted("tap effect", "M") : scaled("Tap | ValidTgts$ Creature | TargetMin$ 0 | TargetMax$ " + m,
                    "Tap up to %s target " + plural(m, "creature") + ".", "M", m)).then(drawCards(1, false, extra));
            case Truce -> fixed(counter, "Counter " + spell + ".").then(life(m, "M", shape));
            case Espionage -> mill(m, "M", false, shape).then(drawCards(2, false, extra));
            case Scorn -> scorn(m, shape);
            case Ambush -> ambush(m);
            case Covenant -> Token.CENTAUR.create(shape, 1, null).then(life(m, "M", shape));
            case Tithe -> m == 0 ? omitted("life drain", "M") : scaled("LoseLife | ValidTgts$ Opponent | LifeAmount$ " + m,
                    "Target opponent loses %s life.", "M", m).then(life(m, "M", shape));
            case Pardon -> fixed(EXILE + "Permanent.nonLand" + (split ? TWO : ""),
                    split ? "Exile up to two target nonland permanents." : "Exile target nonland permanent.")
                    .then(life(magnitude, "M", shape));
            case Expedition -> drawCards(half, true, extra).then(ramp(1, false, shape));

            case Brood -> Token.SPAWN.create(shape, 2 * m, "2M");
        };
        return ransom ? coreEffect.then(ransom()) : coreEffect;
    }

    /** A Flourish has no targets of its own. Even a sweep, split, or zeroed Core appends it just once. */
    static InvocationEffect flourish(InvocationModifier part, boolean mastered) {
        return switch (part) {
            case Glimpse, Crescendo -> fixed("Scry | Defined$ You | ScryNum$ 1", "Scry 1.");
            case Grace -> fixed("GainLife | Defined$ You | LifeAmount$ 2", "You gain 2 life.");
            case Escort -> token("w_1_1_soldier", "a 1/1 white Soldier creature token");
            case SpiritBell -> token("w_1_1_spirit_flying", "a 1/1 white Spirit creature token with flying");
            case Reveille -> fixed("UntapAll | ValidCards$ Creature.YouCtrl", "Untap all creatures you control.");
            case Standard -> fixed("PumpAll | ValidCards$ Creature.YouCtrl | NumAtt$ +1 | NumDef$ +1",
                    "Creatures you control get +1/+1 until end of turn.");

            case Evidence -> fixed("Investigate", "Investigate.");
            case Exchange -> fixed("Draw | Defined$ You | NumCards$ 1", "Draw a card, then discard a card.")
                    .then("Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose", "");
            case Insight -> draw(1);
            case Riptide -> {
                int n = mastered ? 5 : 3;
                yield fixed("Mill | Defined$ Player.Opponent | NumCards$ " + n, "Each opponent mills " + n + " cards.");
            }
            case Sift -> {
                int n = mastered ? 3 : 2;
                yield fixed("Surveil | Amount$ " + n, "Surveil " + n + ".");
            }

            case Gravewind -> fixed("ChangeZoneAll | Origin$ Graveyard | Destination$ Exile | ChangeType$ Card.OppOwn",
                    "Exile each opponent's graveyard.");
            case SiegeDrill -> fixed("Effect | StaticAbilities$ SiegeAttack,SiegeDamage",
                    "This turn, creatures you control can attack as though they didn't have defender and assign combat damage "
                            + "equal to their toughness rather than their power.")
                    .withVariables("SVar:SiegeAttack:Mode$ CanAttackDefender | ValidCard$ Creature.YouCtrl",
                            "SVar:SiegeDamage:Mode$ CombatDamageToughness | ValidCard$ Creature.YouCtrl");

            case GraveDust -> fixed("Mill | Defined$ You | NumCards$ 3", "Mill three cards.");
            case BloodPrice -> {
                int n = mastered ? 3 : 4;
                yield fixed("Draw | Defined$ You | NumCards$ 1", "You draw a card and you lose " + n + " life.")
                        .then("LoseLife | Defined$ You | LifeAmount$ " + n, "");
            }
            case Pallbearer -> token("b_2_2_zombie" + (mastered ? "" : " | TokenTapped$ True"),
                    "a " + (mastered ? "" : "tapped ") + "2/2 black Zombie creature token");
            case Virulence -> fixed("Poison | Defined$ Player.Opponent | Num$ 1", "Each opponent gets a poison counter.");
            case Toll -> fixed("Discard | Defined$ Player.Opponent | NumCards$ 1 | Mode$ TgtChoose",
                    "Each opponent discards a card.");

            case Cinders -> {
                int n = mastered ? 2 : 1;
                yield fixed("DealDamage | Defined$ Player.Opponent | NumDmg$ " + n,
                        "CARDNAME deals " + n + " damage to each opponent.");
            }
            case Crossfire -> fixed("DamageAll | ValidCards$ Creature.OppCtrl | NumDmg$ 1",
                    "CARDNAME deals 1 damage to each creature your opponents control.");
            case Spoils -> token("c_a_treasure_sac | TokenTapped$ True", "a tapped Treasure token");
            case Flashpoint -> impulse(1, false);
            case WarDrums -> fixed("PumpAll | ValidCards$ Creature.YouCtrl | KW$ Haste",
                    "Creatures you control gain haste until end of turn.");

            case Provisions -> token("c_a_food_sac", "a Food token");
            case Scouting -> fixed(SEARCH + "Hand" + landFilter(null),
                    "Search your library for a basic land card, reveal it, put it into your hand, then shuffle.");
            case Pathbreaker -> fixed("PumpAll | ValidCards$ Creature.YouCtrl | KW$ Trample",
                    "Creatures you control gain trample until end of turn.");
            case Propagation -> fixed("Proliferate", "Proliferate.");
            case EchoingLife -> fixed("CopyPermanent | Populate$ True", "Populate.");
            default -> throw new IllegalArgumentException("Not a Flourish: " + part);
        };
    }

    private static InvocationEffect token(String script, String description) {
        return fixed("Token | TokenOwner$ You | TokenScript$ " + script, "Create " + description + ".");
    }

    private static String plural(int n, String noun) {
        return n == 1 ? noun : noun + "s";
    }

    private static InvocationEffect draw(int n) {
        return fixed("Draw | Defined$ You | NumCards$ " + n, n == 1 ? "Draw a card." : "Draw " + n + " cards.");
    }

    private static InvocationEffect drawCards(int n, boolean scales, int extra) {
        if (n == 0) return omitted("draw", HALF);
        if (extra == 0) return scales ? scaled("Draw | Defined$ You | NumCards$ " + n,
                "Draw %s " + plural(n, "card") + ".", HALF, n) : draw(n);
        String step = "Dig | DigNum$ " + (n + extra) + " | ChangeNum$ " + n + " | NoReveal$ True";
        String rule = "Look at the top %s cards of your library. Put %s of them into your hand and the rest"
                + " on the bottom of your library in any order.";
        String text = rule.formatted(n + extra, n);
        return new InvocationEffect(List.of(step), List.of(), text, scales
                ? rule.formatted(HALF + " + " + extra + " (" + (n + extra) + ")", HALF + " (" + n + ")") : text);
    }

    private static InvocationEffect selection(int n, InvocationModifier shape) {
        if (n == 0) return omitted(shape == Silt ? "surveil" : "scry", "M");
        if (shape == Silt) return scaled("Surveil | Amount$ " + n, "Surveil %s.", "M", n);
        return scaled("Scry | Defined$ You | ScryNum$ " + n, "Scry %s.", "M", n);
    }

    private static InvocationEffect life(int n, String formula, InvocationModifier shape) {
        if (shape == Casework && n > 0) {
            int clues = n / 3;
            String rate = formula + "/3";
            return clues == 0 ? omitted("investigation", rate)
                    : scaled("Investigate | Num$ " + clues, "Investigate %s " + plural(clues, "time") + ".", rate, clues);
        }
        boolean gain = n >= 0;
        int amount = Math.abs(n);
        InvocationEffect change = scaled((gain ? "GainLife" : "LoseLife") + " | Defined$ You | LifeAmount$ " + amount,
                gain ? "You gain %s life." : "You lose %s life.", gain ? formula : "-" + formula, amount);
        return amount == 0 ? new InvocationEffect(List.of(), List.of(), "", change.description) : change;
    }

    private static InvocationEffect loss(int n, String subject, String defined) {
        return n == 0 ? omitted("life loss", "M") : scaled("LoseLife | Defined$ " + defined + " | LifeAmount$ " + n,
                subject + " loses %s life.", "M", n);
    }

    private static InvocationEffect handAttack(int cards, InvocationModifier shape, boolean target) {
        String player = target ? "Target opponent" : "That player";
        String step = "Discard | " + (target ? "ValidTgts$ Opponent" : "Defined$ Targeted") + " | NumCards$ " + cards;
        if (shape == Ransom) step += " | RememberDiscarded$ True";
        if (shape == Precision) {
            return fixed(step + " | Mode$ RevealYouChoose | DiscardValid$ Card.nonLand",
                    player + " reveals their hand. You choose " + (cards == 1 ? "a nonland card" : "two nonland cards")
                            + " from it. That player discards " + (cards == 1 ? "that card" : "those cards") + ".");
        }
        boolean random = shape == Chaos;
        return fixed(step + " | Mode$ " + (random ? "Random" : "TgtChoose"),
                player + " discards " + (cards == 1 ? "a card" : "two cards") + (random ? " at random." : "."));
    }

    private static InvocationEffect discard(int cards, int n, InvocationModifier shape) {
        var hand = handAttack(cards, shape, true);
        String text = hand.text.substring(0, hand.text.length() - 1);
        boolean gain = n < 0;
        int amount = Math.abs(n);
        String verb = gain ? " and gains " : " and loses ";
        String formula = gain ? "-M" : "M";
        String description = text + verb + formula + " (" + amount + ") life.";
        // Show the formula even when the life change vanishes from the card.
        if (amount == 0) return new InvocationEffect(hand.steps, List.of(), hand.text, description);
        String change = (gain ? "GainLife" : "LoseLife") + " | Defined$ Targeted | LifeAmount$ " + amount;
        return new InvocationEffect(join(hand.steps, List.of(change)), List.of(), text + verb + amount + " life.", description);
    }

    private static InvocationEffect burn(int m, InvocationModifier shape, boolean face) {
        if (m == 0) return omitted("damage", "M");
        if (shape == Tempest) return scaled("DamageAll | ValidCards$ Creature.OppCtrl | NumDmg$ " + m,
                "CARDNAME deals %s damage to each creature your opponents control.", "M", m);
        String step = "DealDamage | NumDmg$ " + m + " | ValidTgts$ ";
        String rule = "CARDNAME deals %s damage ";
        if (shape == Volley && m > 1) {
            return scaled(step + "Any | TargetMin$ 1 | TargetMax$ " + m + " | DividedAsYouChoose$ " + m,
                    rule + "divided as you choose among any number of targets.", "M", m);
        }
        if (shape == Volley || shape == FreeAim) return scaled(step + "Any", rule + "to any target.", "M", m);
        if (shape == BattleLine) return scaled(step + "Creature.attacking,Creature.blocking",
                rule + "to target attacking or blocking creature.", "M", m);
        if (face) return scaled(step + "Opponent", rule + "to target opponent.", "M", m);
        return scaled(step + "Creature" + (shape == Split ? TWO : ""),
                rule + (shape == Split ? "to each of up to two target creatures." : "to target creature."), "M", m);
    }

    private static InvocationEffect interlude(boolean split) {
        String who = split ? "up to two target creatures" : "target creature";
        String back = split ? "those cards to the battlefield under their owners' control"
                : "that card to the battlefield under its owner's control";
        return fixed(EXILE + "Creature.YouCtrl" + (split ? TWO : "") + " | RememberChanged$ True",
                "Exile " + who + " you control. Return " + back + " at the beginning of the next end step.")
                .then("DelayedTrigger | Mode$ Phase | Phase$ End of Turn | Execute$ BlinkReturn"
                        + " | RememberObjects$ RememberedLKI | TriggerDescription$ Return the exiled cards to the battlefield.", "")
                .withVariables("SVar:BlinkReturn:DB$ ChangeZone | Origin$ Exile | Destination$ Battlefield"
                        + " | Defined$ DelayTriggerRememberedLKI")
                .then("Cleanup | ClearRemembered$ True", "");
    }

    private static InvocationEffect wildwake(int m, boolean split) {
        if (m == 0) return omitted("land animation", "M");
        String lands = split ? "up to two target lands" : "target land";
        return fixed("Untap | ValidTgts$ Land.YouCtrl" + (split ? TWO : ""), "Untap " + lands + " you control.")
                .then(scaled("PutCounter | Defined$ Targeted | CounterType$ P1P1 | CounterNum$ " + m,
                        "Put %s +1/+1 " + plural(m, "counter") + " on " + (split ? "each of them." : "it."), "M", m))
                .then("Animate | Defined$ Targeted | Power$ 0 | Toughness$ 0 | Types$ Creature,Elemental"
                                + " | Keywords$ Haste | Duration$ Permanent",
                        split ? "They become 0/0 Elemental creatures with haste. They're still lands."
                                : "It becomes a 0/0 Elemental creature with haste. It's still a land.");
    }

    private static InvocationEffect mill(int n, String formula, boolean self, InvocationModifier shape) {
        if (n == 0) return omitted(self ? "self-mill" : "mill effect", formula);
        boolean both = shape == TwinTide;
        String player = both ? "Defined$ Player" : self ? "Defined$ You" : "ValidTgts$ Opponent";
        String text = both ? "Each player mills" : self ? "Mill" : "Target opponent mills";
        return scaled("Mill | " + player + " | NumCards$ " + n, text + " %s " + plural(n, "card") + ".", formula, n);
    }

    // Use intrinsic token characteristics so populate and other copies retain abilities and types.
    // The Core's Shape never modifies tokens created by a Flourish.
    private enum Token {
        SOLDIER("w_1_1_soldier_lifelink", "1/1", "white Soldier", "lifelink"),
        GOBLIN("r_1_1_goblin_haste", "1/1", "red Goblin", "haste"),
        SAPROLING("g_1_1_saproling", "1/1", "green Saproling", ""),
        SPIRIT("w_1_1_spirit_flying", "1/1", "white Spirit", "flying"),
        ANGEL("w_4_4_angel_flying", "4/4", "white Angel", "flying"),
        ZOMBIE("b_2_2_zombie", "2/2", "black Zombie", ""),
        CENTAUR("g_3_3_centaur", "3/3", "green Centaur", ""),
        SPAWN("c_0_1_eldrazi_spawn_sac", "0/1", "colorless Eldrazi Spawn", "\"Sacrifice this creature: Add {C}.\"");

        final String normal, masked, artifact, size, type, ability;

        Token(String script, String size, String type, String ability) {
            this.normal = script;
            this.size = size;
            this.type = type;
            this.ability = ability;
            String stats = size.replace('/', '_');
            artifact = script.replace(stats + "_", stats + "_a_");
            masked = "c_" + stats + "_shapeshifter_changeling"
                    + (ability.isEmpty() ? "" : script.substring(script.lastIndexOf('_')));
        }

        InvocationEffect create(InvocationModifier shape, int n, String formula) {
            if (n == 0) return omitted("tokens", formula);
            boolean mask = shape == Masquerade;
            String script = mask ? masked : shape == Lattice ? artifact : normal;
            String name = mask ? "colorless Shapeshifter" : type;
            String kind = shape == Lattice ? "artifact creature" : "creature";
            String keywords = mask ? "changeling" + (ability.isEmpty() ? "" : " and " + ability) : ability;
            String step = "Token | TokenOwner$ You | TokenScript$ " + script + " | TokenAmount$ " + n;
            String rule = size + " " + name + " " + kind + " " + plural(n, "token")
                    + (keywords.isEmpty() ? "" : " with " + keywords) + (this == SPAWN ? "" : ".");
            return formula == null ? fixed(step, "Create a " + rule) : scaled(step, "Create %s " + rule, formula, n);
        }
    }

    private static InvocationEffect sprout(InvocationModifier shape, int m) {
        var token = Token.SAPROLING.create(shape, 1, null);
        if (m == 0) return token.then(omitted("+1/+1 counters", "M"));
        String rule = token.text.substring(0, token.text.length() - 1);
        return scaled(token.steps.get(0) + " | WithCountersType$ P1P1 | WithCountersAmount$ " + m,
                rule + " that enters with %s +1/+1 " + plural(m, "counter") + " on it.", "M", m);
    }

    // TargetType filters stack entries. ValidTgts checks the source card, including after it leaves play.
    private static String abilitySources(Integer cap) {
        return cap == null ? "Card,Emblem" : "Card.cmcLE" + cap + ",Emblem";
    }

    private static InvocationEffect tax(int m, String counter, String spell) {
        return m == 0 ? omitted("counterspell", "M") : scaled(counter + " | UnlessCost$ " + m,
                "Counter " + spell + " unless its controller pays %s.", "M", "{" + m + "}");
    }

    private static InvocationEffect bounce(int m, InvocationModifier shape) {
        if (shape == Deepwater) return scaled("ChangeZone | Origin$ Battlefield | Destination$ Library"
                        + " | LibraryPosition$ -1 | ValidTgts$ Creature.powerLE" + m,
                "Put target creature with power %s or less on the bottom of its owner's library.", "M", m);
        if (shape == Tempest) return scaled("ChangeZoneAll | Origin$ Battlefield | Destination$ Hand"
                        + " | ChangeType$ Creature.OppCtrl+powerLE" + m,
                "Return all creatures your opponents control with power %s or less to their owners' hands.", "M", m);
        boolean split = shape == Split;
        return scaled("ChangeZone | Origin$ Battlefield | Destination$ Hand | ValidTgts$ Creature.powerLE" + m + (split ? TWO : ""),
                split ? "Return up to two target creatures with power %s or less to their owners' hands."
                        : "Return target creature with power %s or less to its owner's hand.", "M", m);
    }

    private static InvocationEffect freeze(int m, InvocationModifier shape) {
        boolean split = shape == Split;
        boolean wave = shape == Tempest;
        String tap = wave ? "TapAll | ValidCards$ Creature.OppCtrl" : "Tap | ValidTgts$ Creature" + (split ? TWO : "");
        String put = wave ? "PutCounterAll | ValidCards$ Creature.OppCtrl" : "PutCounter | Defined$ Targeted";
        String subject = wave ? "all creatures your opponents control" : split ? "up to two target creatures" : "target creature";
        return fixed(tap, "Tap " + subject + ".")
                .then(m == 0 ? omitted("stun counters", "M") : scaled(put + " | CounterType$ STUN | CounterNum$ " + m,
                        "Put %s stun " + plural(m, "counter") + " on " + (split || wave ? "each of them." : "it."), "M", m));
    }

    private static InvocationEffect sweep(InvocationCore core, int m, InvocationModifier shape) {
        boolean spare = shape == Selective, ground = shape == HighGround;
        String valid = ground ? "Creature.withoutFlying" : spare ? "Creature.nonChosenCard" : "Creature";
        String which = ground ? " without flying" : spare ? " not chosen this way" : "";
        InvocationEffect effect;
        if (core == Judgment) {
            effect = (shape == Banish ? fixed("ChangeZoneAll | Origin$ Battlefield | Destination$ Exile | ChangeType$ Creature",
                    "Exile all creatures.") : fixed("DestroyAll | ValidCards$ " + valid, "Destroy all creatures" + which + "."))
                    .then(life(m, "M", shape));
        } else if (core == Plague) {
            effect = m == 0 ? omitted("stat change", "-M/-M")
                    : scaled("PumpAll | ValidCards$ " + valid + " | NumAtt$ -" + m + " | NumDef$ -" + m + " | IsCurse$ True",
                    "All creatures" + which + " get %s until end of turn.", "-M/-M", "-" + m + "/-" + m);
        } else {
            effect = m == 0 ? omitted("damage", "M") : scaled("DamageAll | NumDmg$ " + m + " | ValidCards$ " + valid
                            + (core == Inferno ? " | ValidPlayers$ Player" : ""),
                    "CARDNAME deals %s damage to each creature" + which + (core == Inferno ? " and each player." : "."), "M", m);
        }
        return spare && !effect.steps.isEmpty() ? fixed("ChooseCard | Defined$ You | Amount$ 1 | MinAmount$ 0 | Choices$ Creature"
                        + " | ChoiceTitle$ Choose a creature to spare | AILogic$ Duneblast", "Choose up to one creature.")
                .then(effect) : effect;
    }

    private static InvocationEffect chooseType(InvocationModifier shape, InvocationEffect effect) {
        if (shape != Bloodline || effect.steps.isEmpty()) return effect;
        return fixed("ChooseType | Defined$ You | Type$ Creature | AILogic$ MostProminentComputerControls",
                "Choose a creature type.").then(effect);
    }

    private static String groupFilter(InvocationModifier shape) {
        if (shape == Tempest) return "Creature.OppCtrl";
        return shape == Bloodline ? "Creature.YouCtrl+ChosenType" : "Creature.YouCtrl";
    }

    private static String groupSubject(InvocationModifier shape) {
        if (shape == Tempest) return "creatures your opponents control";
        return shape == Bloodline ? "creatures you control of the chosen type" : "creatures you control";
    }

    private static InvocationEffect combat(InvocationCore core, int m, InvocationModifier shape) {
        boolean own = core == Veil || core == Thornhide;
        boolean split = shape == Split, line = shape == BattleLine;
        boolean group = shape == Bloodline || shape == Chorus || shape == Tempest;
        String subject = group ? "All " + groupSubject(shape) : split ? "Up to two target creatures"
                : line ? "Target attacking or blocking creature" : "Target creature";
        if (!group && own) subject += " you control";
        if (split) subject += " each";
        String get = split || group ? " get " : " gets ";
        String gain = split || group ? " gain " : " gains ";
        String keyword = switch (core) {
            case Veil, Thornhide -> "Hexproof";
            case Sanctuary -> "Indestructible";
            case Skirmish -> "First Strike";
            case Frenzy -> "Double Strike";
            case Rush -> "Haste";
            case Stampede, Rampage -> "Trample";
            default -> "";
        };
        String valid = own ? "Creature.YouCtrl" : "Creature";
        if (line) {
            String prefix = valid + (own ? "+" : ".");
            valid = prefix + "attacking," + prefix + "blocking";
        }
        String targets = group ? "All | ValidCards$ " + groupFilter(shape) : " | ValidTgts$ " + valid + (split ? TWO : "");
        String ability = keyword.toLowerCase(java.util.Locale.ROOT);
        boolean negative = core == Dampen || core == Blight;
        boolean defOnly = core == Veil || core == Bulwark || core == Sanctuary;
        boolean both = core == Growth || core == Blight || core == Thornhide || core == Stampede;
        String sign = negative ? "-" : "+";
        if (shape == Lasting && m > 0) {
            var counters = scaled("PutCounter" + targets + " | CounterType$ " + (negative ? "M1M1" : "P1P1") + " | CounterNum$ " + m,
                    "Put %s " + sign + "1/" + sign + "1 " + plural(m, "counter") + " on target creature" + (own ? " you control." : "."), "M", m);
            return keyword.isEmpty() ? counters : counters.then("Pump | Defined$ Targeted | KW$ " + keyword,
                    "It gains " + ability + " until end of turn.");
        }
        String formula = sign + (defOnly ? "0" : "M") + "/" + sign + (defOnly || both ? "M" : "0");
        InvocationEffect effect;
        if (m == 0) {
            effect = omitted("stat change", formula);
            if (!keyword.isEmpty()) effect = effect.then("Pump" + targets + " | KW$ " + keyword,
                    subject + gain + ability + " until end of turn.");
        } else {
            String script = "Pump" + targets + (negative ? " | IsCurse$ True" : "")
                    + (defOnly ? "" : " | NumAtt$ " + sign + m)
                    + (defOnly || both ? " | NumDef$ " + sign + m : "")
                    + (keyword.isEmpty() ? "" : " | KW$ " + keyword);
            String rule = subject + get + "%s" + (keyword.isEmpty() ? "" : " and" + gain + ability) + " until end of turn.";
            effect = scaled(script, rule, formula, formula.replace("M", String.valueOf(m)));
        }
        if (core == Bulwark) {
            if (group) effect = effect.then("Untap" + targets, "Untap all " + groupSubject(shape) + ".");
            else if (m == 0) effect = effect.then("Untap" + targets, split ? "Untap up to two target creatures." : "Untap target creature.");
            else effect = effect.then("Untap | Defined$ Targeted", split ? "Untap them." : "Untap it.");
        }
        return chooseType(shape, effect);
    }

    private static InvocationEffect team(InvocationCore core, int n, boolean tokens) {
        boolean attackers = core == WarCry;
        boolean overrun = core == Overwhelm;
        String kw = overrun ? "Trample" : attackers ? "First Strike" : "";
        String text = (attackers ? "Attacking creature" : "Creature") + (tokens ? " tokens" : "s") + " you control";
        String script = "PumpAll | ValidCards$ Creature.YouCtrl" + (tokens ? "+token" : "") + (attackers ? "+attacking" : "")
                + (kw.isEmpty() ? "" : " | KW$ " + kw);
        String formula = "+" + HALF + "/+" + (overrun ? HALF : "0");
        String ability = kw.toLowerCase(java.util.Locale.ROOT);
        if (n == 0) {
            var zero = omitted("stat change", formula);
            return kw.isEmpty() ? zero : zero.then(script, text + " gain " + ability + " until end of turn.");
        }
        script += " | NumAtt$ +" + n + (overrun ? " | NumDef$ +" + n : "");
        String keyword = kw.isEmpty() ? "" : " and gain " + ability;
        return scaled(script, text + " get %s" + keyword + " until end of turn.",
                formula, formula.replace(HALF, String.valueOf(n)));
    }

    private static InvocationEffect counters(InvocationCore core, int m, InvocationModifier shape, int extra) {
        boolean split = shape == Split;
        if (shape == Chorus || shape == Bloodline) {
            int count = m / 2;
            return count == 0 ? omitted("counters", HALF) : chooseType(shape,
                    scaled("PutCounterAll | ValidCards$ " + groupFilter(shape) + " | CounterType$ P1P1 | CounterNum$ " + count,
                            "Put %s +1/+1 " + plural(count, "counter") + " on all " + groupSubject(shape) + ".", HALF, count));
        }
        boolean multiple = core == Orchard || split;
        int n = core == Seedling ? m / 2 : m;
        String keyword = core == Graft ? "Vigilance" : core == Benediction ? "Lifelink" : "";
        String subject = multiple ? "each of up to two target creatures you control" : "target creature you control";
        String targets = " | ValidTgts$ Creature.YouCtrl" + (multiple ? TWO : "");
        String formula = core == Seedling ? HALF : "M";
        InvocationEffect effect = n == 0 ? omitted("counters", formula) : scaled("PutCounter" + targets + " | CounterType$ P1P1 | CounterNum$ " + n,
                "Put %s +1/+1 " + plural(n, "counter") + " on " + subject + ".", formula, n);
        if (!keyword.isEmpty()) {
            String recipient = multiple ? (n == 0 ? "Up to two target creatures you control gain " : "They gain ")
                    : (n == 0 ? "Target creature you control gains " : "It gains ");
            effect = effect.then("Pump" + (n == 0 ? targets : " | Defined$ Targeted") + " | KW$ " + keyword,
                    recipient + keyword.toLowerCase(java.util.Locale.ROOT) + " until end of turn.");
        }
        return core == Adaptation ? effect.then(drawCards(1, false, extra)) : effect;
    }

    private static String destroy(boolean exile) {
        return exile ? EXILE : "Destroy | ValidTgts$ ";
    }

    private static String verb(boolean exile) {
        return exile ? "Exile" : "Destroy";
    }

    private static InvocationEffect removal(InvocationCore core, int m, boolean exile, boolean split) {
        String types, label;
        switch (core) {
            case Shatter -> { types = "Artifact.cmcLE" + m; label = split ? "artifacts" : "artifact"; }
            case Dissolve -> { types = "Artifact.cmcLE" + m + ",Enchantment.cmcLE" + m; label = split ? "artifacts and/or enchantments" : "artifact or enchantment"; }
            case Rewild -> {
                types = "Artifact.cmcLE" + m + ",Enchantment.cmcLE" + m + ",Creature.withFlying+cmcLE" + m;
                label = split ? "artifacts, enchantments, and/or creatures with flying" : "artifact, enchantment, or flying creature";
            }
            case Rupture -> { types = "Artifact.cmcLE" + m + ",Creature.cmcLE" + m; label = "artifact or creature"; }
            case Absolution, Oblivion -> {
                return scaled(EXILE + "Permanent.nonLand+cmcLE" + m + (split ? TWO : ""),
                        (split ? "Exile up to two target nonland permanents" : "Exile target nonland permanent")
                                + " with mana value %s or less.", "M", m);
            }
            default -> throw new IllegalArgumentException(core.name());
        }
        return scaled(destroy(exile) + types + (split ? TWO : ""), verb(exile) + (split ? " up to two target " : " target ")
                + label + " with mana value %s or less.", "M", m);
    }

    private static String recoverTypes(InvocationModifier shape, boolean own, int m) {
        String filter = (own ? ".YouOwn+" : ".") + "cmcLE" + m;
        return "Creature" + filter + (shape == Salvage ? ",Artifact" + filter
                : shape == Runeweave ? ",Enchantment" + filter : "");
    }

    private static InvocationEffect recover(InvocationCore core, int m, InvocationModifier shape) {
        boolean play = core == Rescue || core == Homecoming || core == Rekindle;
        boolean two = core == Reclamation;
        boolean tapped = core == Rescue;
        boolean steal = shape == GraveClaim;
        String types = core == Renewal ? "Card.YouOwn+cmcLE" + m : recoverTypes(shape, !steal, m);
        String kind = core == Renewal ? "" : shape == Salvage ? "artifact or creature "
                : shape == Runeweave ? "creature or enchantment " : "creature ";
        String subject = (two ? "up to two target " : "target ") + kind + (two ? "cards" : "card");
        String step = RETURN + (play ? "Battlefield" : "Hand") + " | ValidTgts$ " + types
                + (two ? TWO : "") + (tapped ? " | Tapped$ True" : "") + (steal ? " | GainControl$ True" : "");
        String source = steal ? " from a graveyard onto the battlefield" : " from your graveyard to "
                + (play ? "the battlefield" : "your hand");
        return scaled(step, (steal ? "Put " : "Return ") + subject + " with mana value %s or less" + source
                + (tapped ? " tapped" : "") + (steal ? " under your control." : "."), "M", m);
    }

    private static InvocationEffect dig(InvocationCore core, int m, InvocationModifier shape) {
        if (m == 0) return omitted("library selection", "M");
        String step = "Dig | DigNum$ " + m + " | ChangeNum$ " + (core == Menagerie ? "Any" : "1");
        String start = (core == Compost ? "Reveal" : "Look at") + " the top %s " + plural(m, "card") + " of your library. ";
        String choose;
        boolean runes = shape == Runeweave;
        String enchantments = runes ? ",Enchantment" : "";
        switch (core) {
            case Menagerie -> {
                step += " | ChangeValid$ Creature" + enchantments;
                choose = "You may reveal any number of " + (runes ? "creature or enchantment" : "creature")
                        + " cards from among them and put them into your hand.";
            }
            case Compost, Forage -> {
                step += " | ChangeValid$ Creature,Land" + enchantments + " | Optional$ True"
                        + (core == Compost ? " | Reveal$ True" : "");
                String type = runes ? "creature, land, or enchantment" : "creature or land";
                choose = core == Compost ? "You may put a " + type + " card from among them into your hand."
                        : "You may reveal a " + type + " card from among them and put it into your hand.";
            }
            default -> {
                step += " | NoReveal$ True";
                choose = "Put one of them into your hand.";
            }
        }
        boolean grave = core == Compost || shape == Silt;
        if (grave) step += " | DestinationZone2$ Graveyard";
        String rest = grave ? " into your graveyard." : " on the bottom of your library in any order.";
        return scaled(step, start + choose + " Put the rest" + rest, "M", m);
    }

    private static String landFilter(InvocationModifier shape) {
        return " | ChangeType$ Land.Basic" + (shape == Wayfinding
                ? ",Plains,Island,Swamp,Mountain,Forest | ChangeTypeDesc$ basic land or land with a basic land type"
                : " | ChangeTypeDesc$ basic land");
    }

    private static String landType(InvocationModifier shape) {
        return shape == Wayfinding ? "basic land card or a land card with a basic land type" : "basic land card";
    }

    // Compute the count after every slot has changed M. Restricted searches reveal the selected cards.
    private static InvocationEffect findCards(InvocationCore core, int m, InvocationModifier shape) {
        boolean lands = core == Compass;
        String formula = lands ? HALF : THIRD;
        int n = lands ? m / 2 : m / 3;
        InvocationEffect search;
        if (n == 0) {
            search = omitted("search", formula);
        } else {
            String filter = switch (core) {
                case Armory -> shape == Runeweave
                        ? " | ChangeType$ Enchantment,Equipment | ChangeTypeDesc$ enchantment or Equipment"
                        : " | ChangeType$ Aura,Equipment | ChangeTypeDesc$ Aura or Equipment";
                case DarkPetition -> " | ChangeType$ Card";
                case Compass -> landFilter(shape);
                default -> throw new IllegalArgumentException(core.name());
            };
            String equipment = shape == Runeweave ? "enchantment or Equipment " : "Aura or Equipment ";
            String types = lands ? landCards(n, shape) : (core == Armory ? equipment : "") + plural(n, "card");
            String object = n == 1 ? "it" : "them";
            String reveal = core == DarkPetition ? "" : "reveal " + object + ", ";
            search = scaled(SEARCH + "Hand" + filter + " | ChangeNum$ " + n,
                    "Search your library for up to %s " + types + ", " + reveal + "put " + object
                            + " into your hand, then shuffle.", formula, n);
        }
        return lands ? search.then(life(m, "M", shape)) : search;
    }

    private static String landCards(int n, InvocationModifier shape) {
        if (n == 1) return landType(shape);
        return shape == Wayfinding ? "land cards that are basic or have a basic land type" : "basic land cards";
    }

    private static InvocationEffect ramp(int n, boolean scale, InvocationModifier shape) {
        if (n == 0) return omitted("land search", HALF);
        String script = SEARCH + "Battlefield" + landFilter(shape) + " | Tapped$ True | ChangeNum$ " + n;
        String type = landCards(n, shape);
        String rule = "Search your library for " + (scale ? "up to %s " : "a ") + type + ", put "
                + (n == 1 ? "it" : "them") + " onto the battlefield tapped, then shuffle.";
        return scale ? scaled(script, rule, HALF, n) : fixed(script, rule);
    }

    private static InvocationEffect inspectHand(int m, boolean ransom) {
        String limit = "nonland card from it with mana value " + m + " or less";
        return scaled("Discard | ValidTgts$ Opponent | Mode$ RevealYouChoose | NumCards$ 1 | DiscardValid$ Card.nonLand+cmcLE"
                        + m + " | DiscardValidDesc$ " + limit + (ransom ? " | RememberDiscarded$ True" : ""),
                "Target opponent reveals their hand. You choose a nonland card from it with mana value %s or less. "
                        + "That player discards that card.", "M", m);
    }

    private static InvocationEffect scorn(int m, InvocationModifier shape) {
        if (m == 0) return omitted("damage", "M").then(handAttack(2, shape, true));
        return scaled("DealDamage | ValidTgts$ Opponent | NumDmg$ " + m,
                "CARDNAME deals %s damage to target opponent.", "M", m)
                .then(handAttack(2, shape, false));
    }

    private static InvocationEffect dominion(int m, boolean ransom) {
        // Soul Shatter selects for each player first, then sacrifices the choices simultaneously.
        return fixed("RepeatEach | RepeatPlayers$ Player.Opponent | RepeatSubAbility$ ChooseVictim",
                "Each opponent sacrifices a creature or planeswalker with the highest mana value "
                        + "among creatures and planeswalkers they control.")
                .withVariables("SVar:ChooseVictim:DB$ ChooseCard | Defined$ Player.IsRemembered"
                                + " | Choices$ Creature.RememberedPlayerCtrl+cmcEQX,Planeswalker.RememberedPlayerCtrl+cmcEQX"
                                + " | ChoiceTitle$ Choose a creature or planeswalker to sacrifice"
                                + " | Mandatory$ True | Reveal$ True | RememberChosen$ True",
                        "SVar:X:Count$Valid Creature.RememberedPlayerCtrl,Planeswalker.RememberedPlayerCtrl$GreatestCardManaCost")
                .then("SacrificeAll | ValidCards$ Card.IsRemembered" + (ransom ? " | RememberSacrificed$ True" : ""), "")
                .then(ransom ? EMPTY : fixed("Cleanup | ClearRemembered$ True", ""))
                .then(loss(m, "Each opponent", "Opponent"));
    }

    // Only choose among the cards moved by this Core. Remember just the new exile object for permission.
    private static InvocationEffect ransom() {
        return fixed("ChooseCard | Defined$ You | Amount$ 1 | MinAmount$ 0 | ChoiceZone$ Graveyard"
                        + " | Choices$ Card.IsRemembered+OppOwn+nonToken | ChoiceTitle$ Choose a card to exile and play",
                "You may exile one card discarded or sacrificed this way from an opponent's graveyard. "
                        + "For as long as it remains exiled, you may play it and spend mana as though it were any color to cast it.")
                .then("Cleanup | ClearRemembered$ True", "")
                .then("ChangeZone | Defined$ ChosenCard | Origin$ Graveyard | Destination$ Exile | RememberChanged$ True", "")
                .then("Effect | RememberObjects$ RememberedCard | StaticAbilities$ RansomPlay"
                        + " | Duration$ Permanent | ForgetOnMoved$ Exile", "")
                .then("Cleanup | ClearRemembered$ True | ClearChosenCard$ True", "")
                .withVariables("SVar:RansomPlay:Mode$ Continuous | MayPlay$ True | MayPlayIgnoreColor$ True"
                        + " | Affected$ Card.IsRemembered | AffectedZone$ Exile"
                        + " | Description$ You may play the exiled card and spend mana as though it were any color to cast it.");
    }

    private static InvocationEffect impulse(int n, boolean scales) {
        if (n == 0) return omitted("exiled cards", HALF);
        String dig = "Dig | Defined$ You | DigNum$ " + n + " | ChangeNum$ All | DestinationZone$ Exile | RememberChanged$ True";
        String text = "Exile the top %s " + plural(n, "card") + " of your library. Until end of turn, you may play "
                + (n == 1 ? "that card." : "those cards.");
        // Flashpoint can follow Impulse. Keep both play permissions independent.
        String play = scales ? "Play" : "PlayExtra";
        InvocationEffect exile = scales ? scaled(dig, text, HALF, n)
                : fixed(dig, "Exile the top card of your library. You may play it this turn.");
        return exile.then("Effect | RememberObjects$ RememberedCard | StaticAbilities$ " + play + " | ForgetOnMoved$ Exile", "")
                .then("Cleanup | ClearRemembered$ True", "")
                .withVariables("SVar:" + play + ":Mode$ Continuous | MayPlay$ True | Affected$ Card.IsRemembered"
                        + " | AffectedZone$ Exile | Description$ You may play the exiled cards this turn.");
    }

    private static InvocationEffect hunt(int m, boolean line) {
        String creature = line ? "attacking or blocking creature" : "creature";
        String own = line ? "Creature.YouCtrl+attacking,Creature.YouCtrl+blocking" : "Creature.YouCtrl";
        String foe = line ? "Creature.YouDontCtrl+attacking,Creature.YouDontCtrl+blocking" : "Creature.YouDontCtrl";
        String target = " | ValidTgts$ " + own + " | TgtPrompt$ Select target " + creature + " you control";
        String prompt = "target " + creature + " you don't control";
        String other = "Fight | Defined$ ParentTarget | ValidTgts$ " + foe + " | TgtPrompt$ Select " + prompt;
        String fighter = "Target " + creature + " you control";
        if (m == 0) return omitted("power bonus", "+M/+0").then("TargetOnly" + target,
                fighter + " fights " + prompt + ".").then(other, "");
        return scaled("Pump" + target + " | AILogic$ Fight | NumAtt$ +" + m,
                fighter + " gets %s until end of turn.", "+M/+0", "+" + m + "/+0")
                .then(other, "It fights " + prompt + ".");
    }

    private static InvocationEffect ambush(int m) {
        String target = " | ValidTgts$ Creature.YouCtrl | TgtPrompt$ Select target creature you control";
        InvocationEffect first = m == 0 ? omitted("counters", "M").then("TargetOnly" + target, "Target creature you control deals damage equal to its power")
                : scaled("PutCounter" + target + " | AILogic$ PowerDmg | CounterType$ P1P1 | CounterNum$ " + m,
                        "Put %s +1/+1 " + plural(m, "counter") + " on target creature you control. "
                                + "Then it deals damage equal to its power", "M", m);
        return first.then("DealDamage | ValidTgts$ Creature.YouDontCtrl | TgtPrompt$ Select target creature you don't control"
                        + " | DamageSource$ ParentTarget | NumDmg$ X | AILogic$ PowerDmg", "to target creature you don't control.")
                .withVariables("SVar:X:ParentTargeted$CardPower");
    }
}
