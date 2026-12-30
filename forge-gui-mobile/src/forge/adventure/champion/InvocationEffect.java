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
        String value = formula.replace(HALF, "0").replace(THIRD, "0").replace("2M", "0").replace("M", "0");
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
        String counter = COUNTER + (shape == Rebuttal ? ".nonCreature" : "");
        String spell = shape == Rebuttal ? "target noncreature spell" : "target spell";
        return switch (core) {
            case Healing -> fixed("PreventDamage | ValidTgts$ Any | Amount$ 1",
                    "Prevent the next 1 damage that would be dealt to any target this turn.").then(life(2 * magnitude, "2M"));
            case Dampen, Growth, Blight, Rush, Veil, Sanctuary, Skirmish, Thornhide,
                    Bulwark, Stampede, Rampage, Frenzy -> combat(core, m, shape);
            case Dread, Extort -> discard(core == Dread ? 1 : 2, magnitude, shape);
            case Ember -> burn(m, shape, true);

            case Muster -> squad(shape, "w_1_1_soldier_lifelink", "white Soldier", "Lifelink", half, HALF);
            case Warren -> squad(shape, "r_1_1_goblin_haste", "red Goblin", "Haste", m, "M");
            case Sprout -> sprout(shape, m);
            case Rebuke -> wave ? scaled("ChangeZoneAll | Origin$ Battlefield | Destination$ Exile"
                    + " | ChangeType$ Creature.OppCtrl+tapped+powerLE" + m,
                    "Exile all tapped creatures your opponents control with power %s or less.", "M", m)
                    : scaled(EXILE + "Creature.tapped+powerLE" + m + (split ? TWO : ""),
                    "Exile " + (split ? "up to two target tapped creatures" : "target tapped creature")
                            + " with power %s or less.", "M", m);
            case Relief -> life(m, "M").then(draw(1));
            case Rescue, Homecoming, Rekindle, Exhumation, Reclamation -> recover(core, m, shape);
            case Renewal -> recover(core, m, shape).then("ChangeZone | Origin$ Hand | Destination$ Battlefield"
                            + " | Optional$ You | ChangeType$ Land | ChangeNum$ 1 | Tapped$ True",
                    "You may put a land card from your hand onto the battlefield tapped.");
            case Rally, WarCry, Overwhelm -> team(core, half);
            case Dissolve, Shatter, Rewild, Rupture, Absolution, Oblivion -> removal(core, m, exile, split);
            case Skywatch -> tokens("w_1_1_spirit_flying", "1/1 white Spirit", half, HALF);
            case Armory, DarkPetition, Compass -> findCards(core, m, shape);
            case Benediction, Graft, Seedling, Orchard, Adaptation, Colossus -> counters(core, m, shape);
            case Vanguard -> fixed("PutCounterAll | ValidCards$ Creature.YouCtrl | CounterType$ P1P1 | CounterNum$ 1",
                    "Put a +1/+1 counter on each creature you control.").then(life(m, "M"));
            case Judgment, Wildfire, Plague, Inferno -> sweep(core, m, shape);
            case Seraphim -> tokens("w_4_4_angel_flying", "4/4 white Angel", half, HALF).then(life(m, "M"));

            case Study, Archives -> drawCards(half, true, extra);
            case Undertow, Rebound -> bounce(m, shape).then(core == Rebound ? draw(1) : EMPTY);
            case Foresight, Lens -> selection(m, shape).then(draw(1));
            case Erosion -> m == 0 ? omitted("mill effect", "2M") : scaled("Mill | ValidTgts$ Opponent | NumCards$ " + 2 * m,
                    "Target opponent mills %s cards.", "2M", 2 * m);
            case Leak, Resonance -> tax(m, counter, spell).then(core == Resonance ? draw(1) : EMPTY);
            case Icebind -> freeze(m, shape);
            case Survey, Forage, Menagerie, Compost -> dig(core, m, shape);
            case Undercurrent -> (m == 0 ? omitted("self-mill", "M")
                    : scaled("Mill | Defined$ You | NumCards$ " + m, "Mill %s " + plural(m, "card") + ".", "M", m)).then(draw(1));
            case Denial -> scaled(counter + (shape == Rebuttal ? "+" : ".") + "cmcLE" + m,
                    "Counter " + spell + " with mana value %s or less.", "M", m);
            case Reflection -> scaled("CopyPermanent | ValidTgts$ Creature.YouCtrl+cmcLE" + m,
                    "Create a token that's a copy of target creature you control with mana value %s or less.", "M", m);
            case Commandeer -> scaled("GainControl | ValidTgts$ Creature.cmcLE" + m,
                    "Gain control of target creature with mana value %s or less.", "M", m);
            case Deluge -> scaled("ChangeZoneAll | ChangeType$ Creature.attacking+powerLE" + m
                            + " | Origin$ Battlefield | Destination$ Hand",
                    "Return all attacking creatures with power %s or less to their owners' hands.", "M", m);
            case BorrowedTime -> selection(m, shape).then("AddTurn | NumTurns$ 1", "Take an extra turn after this one.")
                    .then("ChangeZone | Origin$ Stack | Destination$ Exile", "Exile CARDNAME.");

            case BloodBargain -> drawCards(2, false, extra).then(life(magnitude, "M"));
            case Tribute -> fixed("Sacrifice | ValidTgts$ Opponent | SacValid$ Creature",
                    "Target opponent sacrifices a creature of their choice.").then(loss(m, "That player", "Targeted"));
            case Interrogate, MindSnare -> inspectHand(m).then(core == MindSnare
                    ? fixed("Surveil | Amount$ 1", "Surveil 1.") : EMPTY);
            case Thirst, Sunfire -> burn(m, shape, false).then(life(m, "M"));
            case Execution -> fixed(destroy(exile) + "Creature" + (split ? TWO : ""),
                    verb(exile) + (split ? " up to two target creatures." : " target creature.")).then(life(magnitude, "M"));
            case GraveMarch -> tokens("b_2_2_zombie", "2/2 black Zombie", m, "M");
            case ProfaneStudy -> (m == 0 ? omitted("surveil", "M") : scaled("Surveil | Amount$ " + m, "Surveil %s.", "M", m))
                    .then(drawCards(2, false, extra)).then("LoseLife | Defined$ You | LifeAmount$ 2", "You lose 2 life.");
            case Burial -> scaled(SEARCH + "Graveyard | ChangeType$ " + recoverTypes(shape, false, m),
                    "Search your library for " + (shape == Salvage ? "an artifact or creature" : "a creature") + " card with mana value %s or less, "
                            + "put it into your graveyard, then shuffle.", "M", m);
            case Dominion -> dominion(m);
            case Necromancy -> fixed(RETURN + "Battlefield | GainControl$ True | ValidTgts$ Creature",
                    "Put target creature card from a graveyard onto the battlefield under your control.").then(life(magnitude, "M"));

            case Spark, ArcaneBolt -> burn(m, shape, false).then(core == ArcaneBolt ? draw(1) : EMPTY);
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
            case EchoBlast -> scaled("CopySpellAbility | ValidTgts$ Instant.cmcLE" + m + ",Sorcery.cmcLE" + m
                            + " | TargetType$ Spell | MayChooseTarget$ True",
                    "Copy target instant or sorcery spell with mana value %s or less. You may choose new targets for the copy.", "M", m);
            case Onslaught -> fixed("UntapAll | ValidCards$ Creature.attackedThisTurn", "Untap all creatures that attacked this turn.")
                    .then(m == 0 ? omitted("power bonus", "+M/+0") : scaled("PumpAll | ValidCards$ Creature.YouCtrl | NumAtt$ +" + m,
                            "Creatures you control get %s until end of turn.", "+M/+0", "+" + m + "/+0"))
                    .then("AddPhase | ExtraPhase$ Combat | FollowedBy$ Main2 | ConditionPhases$ Main1,Main2",
                            "After this main phase, there is an additional combat phase followed by an additional main phase.");

            case Hunt -> hunt(m);
            case Trailblaze -> ramp(1, false, shape).then(life(m, "M"));
            case Squall -> scaled(destroy(exile) + "Creature.withFlying+powerLE" + m + (split ? TWO : ""),
                    verb(exile) + (split ? " up to two target creatures" : " target creature")
                            + " with flying and power %s or less.", "M", m);
            case Mist -> life(m, "M").then("Fog", "Prevent all combat damage that would be dealt this turn.");
            case Timberline -> ramp(half, true, shape);
            case WildCall -> scaled(SEARCH + "Battlefield | ChangeType$ Creature.Green+cmcLE" + m + " | Tapped$ True",
                    "Search your library for a green creature card with mana value %s or less, "
                            + "put it onto the battlefield tapped, then shuffle.", "M", m);

            case Stillwater -> (m == 0 ? omitted("tap effect", "M") : scaled("Tap | ValidTgts$ Creature | TargetMin$ 0 | TargetMax$ " + m,
                    "Tap up to %s target " + plural(m, "creature") + ".", "M", m)).then(draw(1));
            case Truce -> fixed(counter, "Counter " + spell + ".").then(life(m, "M"));
            case Espionage -> (m == 0 ? omitted("mill effect", "M") : scaled("Mill | ValidTgts$ Opponent | NumCards$ " + m,
                    "Target opponent mills %s " + plural(m, "card") + ".", "M", m)).then(drawCards(2, false, extra));
            case Scorn -> scorn(m, shape);
            case Ambush -> ambush(m);
            case Covenant -> fixed("Token | TokenOwner$ You | TokenScript$ g_3_3_centaur",
                    "Create a 3/3 green Centaur creature token.").then(life(m, "M"));
            case Tithe -> m == 0 ? omitted("life drain", "M") : scaled("LoseLife | ValidTgts$ Opponent | LifeAmount$ " + m,
                    "Target opponent loses %s life.", "M", m).then(life(m, "M"));
            case Pardon -> fixed(EXILE + "Permanent.nonLand" + (split ? TWO : ""),
                    split ? "Exile up to two target nonland permanents." : "Exile target nonland permanent.")
                    .then(life(magnitude, "M"));
            case Expedition -> drawCards(half, true, extra).then(ramp(1, false, shape));

            case Brood -> tokens("c_0_1_eldrazi_spawn_sac", "0/1 colorless Eldrazi Spawn", 2 * m, "2M");
        };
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

    private static InvocationEffect life(int n, String formula) {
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

    private static InvocationEffect squad(InvocationModifier shape, String id, String type, String keyword,
                                           int n, String formula) {
        if (n == 0) return omitted("tokens", formula);
        String ability = keyword.toLowerCase(java.util.Locale.ROOT);
        if (shape == Masquerade) {
            id = "c_1_1_shapeshifter_changeling | PumpKeywords$ " + keyword;
            type = "colorless Shapeshifter";
            ability = "changeling and " + ability;
        }
        return scaled("Token | TokenOwner$ You | TokenScript$ " + id + " | TokenAmount$ " + n,
                "Create %s 1/1 " + type + " creature " + plural(n, "token") + " with " + ability + ".", formula, n);
    }

    private static InvocationEffect sprout(InvocationModifier shape, int m) {
        boolean masked = shape == Masquerade;
        String step = "Token | TokenOwner$ You | TokenScript$ "
                + (masked ? "c_1_1_shapeshifter_changeling" : "g_1_1_saproling");
        String token = "Create a 1/1 " + (masked ? "colorless Shapeshifter creature token with changeling"
                : "green Saproling creature token");
        if (m == 0) return fixed(step, token + ".").then(omitted("+1/+1 counters", "M"));
        return scaled(step + " | WithCountersType$ P1P1 | WithCountersAmount$ " + m,
                token + " that enters with %s +1/+1 " + plural(m, "counter") + " on it.", "M", m);
    }

    private static InvocationEffect tokens(String id, String type, int n, String formula) {
        if (n == 0) return omitted("tokens", formula);
        String suffix = id.endsWith("_flying") ? " with flying." : ".";
        if (id.endsWith("_changeling")) suffix = " with changeling.";
        if (id.endsWith("_sac")) suffix += " They have \"Sacrifice this creature: Add {C}.\"";
        return scaled("Token | TokenOwner$ You | TokenScript$ " + id + " | TokenAmount$ " + n,
                "Create %s " + type + " creature " + plural(n, "token") + suffix, formula, n);
    }

    private static InvocationEffect tax(int m, String counter, String spell) {
        return m == 0 ? omitted("counterspell", "M") : scaled(counter + " | UnlessCost$ " + m,
                "Counter " + spell + " unless its controller pays %s.", "M", "{" + m + "}");
    }

    private static InvocationEffect bounce(int m, InvocationModifier shape) {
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
                    .then(life(m, "M"));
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

    private static InvocationEffect team(InvocationCore core, int n) {
        boolean attackers = core == WarCry;
        boolean overrun = core == Overwhelm;
        String kw = overrun ? "Trample" : attackers ? "First Strike" : "";
        String text = (attackers ? "Attacking creatures" : "Creatures") + " you control";
        String script = "PumpAll | ValidCards$ Creature.YouCtrl" + (attackers ? "+attacking" : "")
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

    private static InvocationEffect counters(InvocationCore core, int m, InvocationModifier shape) {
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
        return core == Adaptation ? effect.then(draw(1)) : effect;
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
        return "Creature" + filter + (shape == Salvage ? ",Artifact" + filter : "");
    }

    private static InvocationEffect recover(InvocationCore core, int m, InvocationModifier shape) {
        boolean play = core == Rescue || core == Homecoming || core == Rekindle;
        boolean two = core == Reclamation;
        boolean tapped = core == Rescue;
        boolean steal = shape == GraveClaim;
        String types = core == Renewal ? "Card.YouOwn+cmcLE" + m : recoverTypes(shape, !steal, m);
        String kind = core == Renewal ? "" : shape == Salvage ? "artifact or creature " : "creature ";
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
        switch (core) {
            case Menagerie -> {
                step += " | ChangeValid$ Creature";
                choose = "You may reveal any number of creature cards from among them and put them into your hand.";
            }
            case Compost, Forage -> {
                step += " | ChangeValid$ Creature,Land | Optional$ True" + (core == Compost ? " | Reveal$ True" : "");
                choose = core == Compost ? "You may put a creature or land card from among them into your hand."
                        : "You may reveal a creature or land card from among them and put it into your hand.";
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
                case Armory -> " | ChangeType$ Aura,Equipment | ChangeTypeDesc$ Aura or Equipment";
                case DarkPetition -> " | ChangeType$ Card";
                case Compass -> landFilter(shape);
                default -> throw new IllegalArgumentException(core.name());
            };
            String types = lands ? landCards(n, shape) : (core == Armory ? "Aura or Equipment " : "") + plural(n, "card");
            String object = n == 1 ? "it" : "them";
            String reveal = core == DarkPetition ? "" : "reveal " + object + ", ";
            search = scaled(SEARCH + "Hand" + filter + " | ChangeNum$ " + n,
                    "Search your library for up to %s " + types + ", " + reveal + "put " + object
                            + " into your hand, then shuffle.", formula, n);
        }
        return lands ? search.then(life(m, "M")) : search;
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

    private static InvocationEffect inspectHand(int m) {
        String limit = "nonland card from it with mana value " + m + " or less";
        return scaled("Discard | ValidTgts$ Opponent | Mode$ RevealYouChoose | NumCards$ 1 | DiscardValid$ Card.nonLand+cmcLE"
                        + m + " | DiscardValidDesc$ " + limit,
                "Target opponent reveals their hand. You choose a nonland card from it with mana value %s or less. "
                        + "That player discards that card.", "M", m);
    }

    private static InvocationEffect scorn(int m, InvocationModifier shape) {
        if (m == 0) return omitted("damage", "M").then(handAttack(2, shape, true));
        return scaled("DealDamage | ValidTgts$ Opponent | NumDmg$ " + m,
                "CARDNAME deals %s damage to target opponent.", "M", m)
                .then(handAttack(2, shape, false));
    }

    private static InvocationEffect dominion(int m) {
        // Soul Shatter selects for each player first, then sacrifices the choices simultaneously.
        return fixed("RepeatEach | RepeatPlayers$ Player.Opponent | RepeatSubAbility$ ChooseVictim",
                "Each opponent sacrifices a creature or planeswalker with the highest mana value "
                        + "among creatures and planeswalkers they control.")
                .withVariables("SVar:ChooseVictim:DB$ ChooseCard | Defined$ Player.IsRemembered"
                                + " | Choices$ Creature.RememberedPlayerCtrl+cmcEQX,Planeswalker.RememberedPlayerCtrl+cmcEQX"
                                + " | ChoiceTitle$ Choose a creature or planeswalker to sacrifice"
                                + " | Mandatory$ True | Reveal$ True | RememberChosen$ True",
                        "SVar:X:Count$Valid Creature.RememberedPlayerCtrl,Planeswalker.RememberedPlayerCtrl$GreatestCardManaCost")
                .then("SacrificeAll | ValidCards$ Card.IsRemembered", "")
                .then("Cleanup | ClearRemembered$ True", "")
                .then(loss(m, "Each opponent", "Opponent"));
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

    private static InvocationEffect hunt(int m) {
        String target = " | ValidTgts$ Creature.YouCtrl | TgtPrompt$ Select target creature you control";
        String other = "Fight | Defined$ ParentTarget | ValidTgts$ Creature.YouDontCtrl | TgtPrompt$ Select target creature you don't control";
        if (m == 0) return omitted("power bonus", "+M/+0").then("TargetOnly" + target,
                "Target creature you control fights target creature you don't control.").then(other, "");
        return scaled("Pump" + target + " | AILogic$ Fight | NumAtt$ +" + m,
                "Target creature you control gets %s until end of turn.", "+M/+0", "+" + m + "/+0")
                .then(other, "It fights target creature you don't control.");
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
