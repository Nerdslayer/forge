package forge.adventure.champion;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.champion.InvocationCore.*;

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
    private static final String HALF = "0.5M";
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
        String value = formula.replace(HALF, "0").replace("M", "0");
        return new InvocationEffect(List.of(), List.of(), "", "No " + action + " at " + formula + " (" + value + ").");
    }

    private static List<String> join(List<String> first, List<String> second) {
        if (first.isEmpty()) return second;
        if (second.isEmpty()) return first;
        List<String> all = new ArrayList<>(first);
        all.addAll(second);
        return List.copyOf(all);
    }

    private InvocationEffect then(InvocationEffect next) {
        return new InvocationEffect(join(steps, next.steps), join(support, next.support),
                (text + " " + next.text).trim(), (description + " " + next.description).trim());
    }

    InvocationEffect then(String step, String rule) {
        return then(fixed(step, rule));
    }

    private InvocationEffect withVariables(String... lines) {
        return new InvocationEffect(steps, join(support, List.of(lines)), text, description);
    }

    static InvocationEffect of(InvocationCore core, int magnitude, boolean split) {
        // Only explicit life changes may cross zero. All other amounts floor at zero.
        int m = Math.max(0, magnitude);
        int half = m / 2;
        String targets = split ? TWO : "";
        String creature = split ? "up to two target creatures" : "target creature";
        return switch (core) {
            case Healing -> life(2 * magnitude, "2M");
            case Dampen, Growth, Blight, Rush, Veil, Sanctuary, Skirmish, Thornhide,
                    Bulwark, Stampede, Rampage, Frenzy -> combat(core, m, split);
            case Dread, Extort -> discard(core == Dread ? 1 : 2, magnitude);
            case Ember -> scaled("DealDamage | ValidTgts$ Opponent | NumDmg$ " + m,
                    "CARDNAME deals %s damage to target opponent.", "M", m);

            case Muster -> tokens("w_1_1_soldier", "1/1 white Soldier", half, HALF);
            case Rebuke -> scaled(EXILE + "Creature.tapped+powerLE" + m + targets,
                    "Exile " + (split ? "up to two target tapped creatures" : "target tapped creature")
                            + " with power %s or less.", "M", m);
            case Relief -> life(m, "M").then(draw(1));
            case Rescue, Homecoming, Rekindle, Exhumation, Renewal, Reclamation -> recover(core, m);
            case Rally, WarCry, Overwhelm -> team(core, half);
            case Dissolve, Shatter, Rewild, Rupture, Absolution, Oblivion -> removal(core, m);
            case Skywatch -> tokens("w_1_1_spirit_flying", "1/1 white Spirit", half, HALF);
            case Armory -> scaled(SEARCH + "Hand | ChangeType$ Aura.cmcLE" + m + ",Equipment.cmcLE" + m,
                    "Search your library for an Aura or Equipment card with mana value %s or less, reveal it, "
                            + "put it into your hand, then shuffle.", "M", m);
            case Benediction, Graft, Seedling, Orchard, Adaptation -> counters(core, m, split);
            case Vanguard -> fixed("PutCounterAll | ValidCards$ Creature.YouCtrl | CounterType$ P1P1 | CounterNum$ 1",
                    "Put a +1/+1 counter on each creature you control.").then(life(m, "M"));
            case Judgment -> fixed("DestroyAll | ValidCards$ Creature", "Destroy all creatures.").then(life(m, "M"));
            case Seraphim -> fixed("Token | TokenScript$ w_4_4_angel_flying | TokenOwner$ You",
                    "Create a 4/4 white Angel creature token with flying.").then(life(m, "M"));

            case Study, Archives -> scaledDraw(half);
            case Undertow, Rebound -> bounce(m, split).then(core == Rebound ? draw(1) : EMPTY);
            case Foresight, Lens -> scry(m).then(draw(1));
            case Erosion -> scaled("Mill | ValidTgts$ Opponent | NumCards$ " + 2 * m,
                    "Target opponent mills %s cards.", "2M", 2 * m);
            case Leak, Resonance -> tax(m).then(core == Resonance ? draw(1) : EMPTY);
            case Icebind -> fixed("Tap | ValidTgts$ Creature" + targets, "Tap " + creature + ".")
                    .then(m == 0 ? omitted("stun counters", "M") : scaled("PutCounter | Defined$ Targeted | CounterType$ STUN | CounterNum$ " + m,
                            "Put %s stun " + plural(m, "counter") + " on " + (split ? "each of them." : "it."), "M", m));
            case Survey, Undercurrent, Forage, Menagerie, Compost -> dig(core, m);
            case Denial -> scaled(COUNTER + ".cmcLE" + m, "Counter target spell with mana value %s or less.", "M", m);
            case Reflection -> scaled("CopyPermanent | ValidTgts$ Creature.YouCtrl+cmcLE" + m,
                    "Create a token that's a copy of target creature you control with mana value %s or less.", "M", m);
            case Commandeer -> scaled("GainControl | ValidTgts$ Creature.cmcLE" + m,
                    "Gain control of target creature with mana value %s or less.", "M", m);
            case Deluge -> scaled("ChangeZoneAll | ChangeType$ Creature.attacking+powerLE" + m
                            + " | Origin$ Battlefield | Destination$ Hand",
                    "Return all attacking creatures with power %s or less to their owners' hands.", "M", m);
            case BorrowedTime -> scry(m).then("AddTurn | NumTurns$ 1", "Take an extra turn after this one.")
                    .then("ChangeZone | Origin$ Stack | Destination$ Exile", "Exile CARDNAME.");

            case BloodBargain -> draw(2).then(life(magnitude, "M"));
            case Tribute -> fixed("Sacrifice | ValidTgts$ Opponent | SacValid$ Creature",
                    "Target opponent sacrifices a creature of their choice.").then(loss(m, "That player", "Targeted"));
            case Interrogate, MindSnare -> inspectHand(m).then(core == MindSnare
                    ? fixed("Surveil | Amount$ 1", "Surveil 1.") : EMPTY);
            case Thirst, Sunfire -> burn(m, false).then(life(m, "M"));
            case Execution -> fixed("Destroy | ValidTgts$ Creature", "Destroy target creature.").then(life(magnitude, "M"));
            case GraveMarch -> tokens("b_2_2_zombie", "2/2 black Zombie", half, HALF);
            case ProfaneStudy -> (m == 0 ? omitted("surveil", "M") : scaled("Surveil | Amount$ " + m, "Surveil %s.", "M", m))
                    .then(draw(2)).then("LoseLife | Defined$ You | LifeAmount$ 2", "You lose 2 life.");
            case Burial -> scaled(SEARCH + "Graveyard | ChangeType$ Creature.cmcLE" + m,
                    "Search your library for a creature card with mana value %s or less, "
                            + "put it into your graveyard, then shuffle.", "M", m);
            case Plague -> scaled("PumpAll | ValidCards$ Creature | NumAtt$ -" + m + " | NumDef$ -" + m + " | IsCurse$ True",
                    "All creatures get %s until end of turn.", "-M/-M", "-" + m + "/-" + m);
            case Dominion -> dominion(m);
            case DarkPetition -> scaled(SEARCH + "Hand | ChangeType$ Card.cmcLE" + m,
                    "Search your library for a card with mana value %s or less, reveal it, "
                            + "put it into your hand, then shuffle.", "M", m);
            case Necromancy -> fixed(RETURN + "Battlefield | GainControl$ True | ValidTgts$ Creature",
                    "Put target creature card from a graveyard onto the battlefield under your control.").then(life(magnitude, "M"));

            case Spark, ArcaneBolt -> burn(m, split).then(core == ArcaneBolt ? draw(1) : EMPTY);
            case Rummage -> scaledDraw(half).then("Discard | Defined$ You | NumCards$ 1 | Mode$ TgtChoose", "Discard a card.");
            case Warren -> tokens("r_1_1_goblin", "1/1 red Goblin", half, HALF);
            case Panic -> m == 0 ? omitted("blocking restriction", "M") : scaled("Pump | ValidTgts$ Creature | TargetMin$ 0 | TargetMax$ " + m
                            + " | KW$ HIDDEN CARDNAME can't block. | IsCurse$ True",
                    "Up to %s target " + plural(m, "creature") + " can't block this turn.", "M", m);
            case Wildfire, Inferno -> scaled("DamageAll | NumDmg$ " + m + " | ValidCards$ Creature"
                            + (core == Inferno ? " | ValidPlayers$ Player" : ""),
                    "CARDNAME deals %s damage to each creature" + (core == Inferno ? " and each player." : "."), "M", m);
            case Hijack -> scaled("GainControl | ValidTgts$ Creature.powerLE" + m + " | LoseControl$ EOT | Untap$ True | AddKWs$ Haste",
                    "Gain control of target creature with power %s or less until end of turn. Untap it. "
                            + "It gains haste until end of turn.", "M", m);
            case Impulse -> impulse(half);
            case Kindle -> scaled("Mana | Produced$ R | Amount$ " + m + " | AILogic$ ManaRitual | AINoRecursiveCheck$ True",
                    "Add %s.", "M × {R}", "{R}".repeat(m));
            case Demolition -> fixed("Destroy | ValidTgts$ Artifact", "Destroy target artifact.")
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
            case Trailblaze -> ramp(1, false).then(life(m, "M"));
            case Squall -> scaled("Destroy | ValidTgts$ Creature.withFlying+powerLE" + m,
                    "Destroy target creature with flying and power %s or less.", "M", m);
            case Sprout -> tokens("g_1_1_saproling", "1/1 green Saproling", m, "M");
            case Mist -> life(m, "M").then("Fog", "Prevent all combat damage that would be dealt this turn.");
            case Timberline -> ramp(half, true);
            case Colossus -> scaled("PutCounter | ValidTgts$ Creature.YouCtrl | CounterType$ P1P1 | CounterNum$ " + m,
                    "Put %s +1/+1 counters on target creature you control.", "M", m);
            case WildCall -> scaled(SEARCH + "Battlefield | ChangeType$ Creature.Green+cmcLE" + m + " | Tapped$ True",
                    "Search your library for a green creature card with mana value %s or less, "
                            + "put it onto the battlefield tapped, then shuffle.", "M", m);

            case Stillwater -> (m == 0 ? omitted("tap effect", "M") : scaled("Tap | ValidTgts$ Creature | TargetMin$ 0 | TargetMax$ " + m,
                    "Tap up to %s target " + plural(m, "creature") + ".", "M", m)).then(draw(1));
            case Truce -> fixed(COUNTER, "Counter target spell.").then(life(m, "M"));
            case Espionage -> (m == 0 ? omitted("mill effect", "M") : scaled("Mill | ValidTgts$ Opponent | NumCards$ " + m,
                    "Target opponent mills %s " + plural(m, "card") + ".", "M", m)).then(draw(2));
            case Scorn -> scorn(m);
            case Ambush -> ambush(m);
            case Covenant -> fixed("Token | TokenOwner$ You | TokenScript$ g_3_3_centaur",
                    "Create a 3/3 green Centaur creature token.").then(life(m, "M"));
            case Tithe -> scaled("LoseLife | ValidTgts$ Opponent | LifeAmount$ " + m,
                    "Target opponent loses %s life.", "M", m).then(life(m, "M"));
            case Pardon -> fixed(EXILE + "Permanent.nonLand", "Exile target nonland permanent.").then(life(magnitude, "M"));
            case Expedition -> scaledDraw(half).then(ramp(1, false));

            case Compass -> fixed(SEARCH + "Hand | ChangeType$ Land.Basic | ChangeTypeDesc$ basic land",
                    "Search your library for a basic land card, reveal it, put it into your hand, then shuffle.").then(life(m, "M"));
            case Brood -> tokens("c_0_1_eldrazi_spawn_sac", "0/1 colorless Eldrazi Spawn", m, "M");
        };
    }

    private static String plural(int n, String noun) {
        return n == 1 ? noun : noun + "s";
    }

    private static InvocationEffect draw(int n) {
        return fixed("Draw | Defined$ You | NumCards$ " + n, n == 1 ? "Draw a card." : "Draw " + n + " cards.");
    }

    private static InvocationEffect scaledDraw(int n) {
        return n == 0 ? omitted("draw", HALF) : scaled("Draw | Defined$ You | NumCards$ " + n,
                "Draw %s " + plural(n, "card") + ".", HALF, n);
    }

    private static InvocationEffect scry(int n) {
        return n == 0 ? omitted("scry", "M") : scaled("Scry | Defined$ You | ScryNum$ " + n, "Scry %s.", "M", n);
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

    private static InvocationEffect discard(int cards, int n) {
        String script = "Discard | ValidTgts$ Opponent | NumCards$ " + cards + " | Mode$ TgtChoose";
        String text = "Target opponent discards " + (cards == 1 ? "a card" : "two cards");
        boolean gain = n < 0;
        int amount = Math.abs(n);
        String verb = gain ? " and gains " : " and loses ";
        String formula = gain ? "-M" : "M";
        String description = text + verb + formula + " (" + amount + ") life.";
        // Show the formula even when the life change vanishes from the card.
        if (amount == 0) return new InvocationEffect(List.of(script), List.of(), text + ".", description);
        String change = (gain ? "GainLife" : "LoseLife") + " | Defined$ Targeted | LifeAmount$ " + amount;
        return new InvocationEffect(List.of(script, change), List.of(), text + verb + amount + " life.", description);
    }

    private static InvocationEffect burn(int m, boolean split) {
        if (m == 0) return omitted("damage", "M");
        return scaled("DealDamage | ValidTgts$ Creature | NumDmg$ " + m + (split ? TWO : ""),
                "CARDNAME deals %s damage to " + (split ? "each of up to two target creatures." : "target creature."), "M", m);
    }

    private static InvocationEffect tokens(String id, String type, int n, String formula) {
        if (n == 0) return omitted("tokens", formula);
        String suffix = id.endsWith("_flying") ? " with flying." : ".";
        if (id.endsWith("_sac")) suffix += " They have \"Sacrifice this creature: Add {C}.\"";
        return scaled("Token | TokenOwner$ You | TokenScript$ " + id + " | TokenAmount$ " + n,
                "Create %s " + type + " creature " + plural(n, "token") + suffix, formula, n);
    }

    private static InvocationEffect tax(int m) {
        return m == 0 ? omitted("counterspell", "M") : scaled(COUNTER + " | UnlessCost$ " + m,
                "Counter target spell unless its controller pays %s.", "M", "{" + m + "}");
    }

    private static InvocationEffect bounce(int m, boolean split) {
        return scaled("ChangeZone | Origin$ Battlefield | Destination$ Hand | ValidTgts$ Creature.powerLE" + m + (split ? TWO : ""),
                split ? "Return up to two target creatures with power %s or less to their owners' hands."
                        : "Return target creature with power %s or less to its owner's hand.", "M", m);
    }

    private static InvocationEffect combat(InvocationCore core, int m, boolean split) {
        boolean own = core == Veil || core == Thornhide;
        String subject = split ? "Up to two target creatures" : "Target creature";
        if (own) subject += " you control";
        if (split) subject += " each";
        String get = split ? " get " : " gets ";
        String gain = split ? " gain " : " gains ";
        String keyword = switch (core) {
            case Veil, Thornhide -> "Hexproof";
            case Sanctuary -> "Indestructible";
            case Skirmish -> "First Strike";
            case Frenzy -> "Double Strike";
            case Rush -> "Haste";
            case Stampede, Rampage -> "Trample";
            default -> "";
        };
        String parameters = " | ValidTgts$ Creature" + (own ? ".YouCtrl" : "") + (split ? TWO : "");
        String ability = keyword.toLowerCase(java.util.Locale.ROOT);
        boolean negative = core == Dampen || core == Blight;
        boolean defOnly = core == Veil || core == Bulwark || core == Sanctuary;
        boolean both = core == Growth || core == Blight || core == Thornhide || core == Stampede;
        String sign = negative ? "-" : "+";
        String attack = sign + (defOnly ? "0" : "M");
        String defense = sign + (defOnly || both ? "M" : "0");
        String formula = attack + "/" + defense;
        if (m == 0) {
            var zero = omitted("stat change", formula);
            if (core == Bulwark) return zero.then("Untap" + parameters,
                    split ? "Untap up to two target creatures." : "Untap target creature.");
            return keyword.isEmpty() ? zero : zero.then("Pump" + parameters + " | KW$ " + keyword,
                    subject + gain + ability + " until end of turn.");
        }
        String script = "Pump" + parameters + (negative ? " | IsCurse$ True" : "")
                + (defOnly ? "" : " | NumAtt$ " + sign + m)
                + (defOnly || both ? " | NumDef$ " + sign + m : "")
                + (keyword.isEmpty() ? "" : " | KW$ " + keyword);
        String rule = subject + get + "%s" + (keyword.isEmpty() ? "" : " and" + gain + ability) + " until end of turn.";
        InvocationEffect pump = scaled(script, rule, formula, formula.replace("M", String.valueOf(m)));
        return core == Bulwark ? pump.then("Untap | Defined$ Targeted", split ? "Untap them." : "Untap it.") : pump;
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

    private static InvocationEffect counters(InvocationCore core, int m, boolean split) {
        boolean multiple = core == Orchard || split;
        int n = core == Seedling ? m / 2 : m;
        String keyword = core == Graft ? "Vigilance" : core == Benediction ? "Lifelink" : "";
        String subject = multiple ? "each of up to two target creatures you control" : "target creature you control";
        String targets = " | ValidTgts$ Creature.YouCtrl" + (multiple ? TWO : "");
        String formula = core == Seedling ? HALF : "M";
        InvocationEffect effect = n == 0 ? omitted("counters", formula) : scaled("PutCounter" + targets + " | CounterType$ P1P1 | CounterNum$ " + n,
                "Put %s +1/+1 " + plural(n, "counter") + " on " + subject + ".", formula, n);
        if (!keyword.isEmpty()) {
            effect = effect.then("Pump" + (n == 0 ? targets : " | Defined$ Targeted") + " | KW$ " + keyword,
                    (n == 0 ? "Target creature you control" : "It") + " gains "
                            + keyword.toLowerCase(java.util.Locale.ROOT) + " until end of turn.");
        }
        return core == Adaptation ? effect.then(draw(1)) : effect;
    }

    private static InvocationEffect removal(InvocationCore core, int m) {
        String types, label;
        switch (core) {
            case Shatter -> { types = "Artifact.cmcLE" + m; label = "artifact"; }
            case Dissolve -> { types = "Artifact.cmcLE" + m + ",Enchantment.cmcLE" + m; label = "artifact or enchantment"; }
            case Rewild -> {
                types = "Artifact.cmcLE" + m + ",Enchantment.cmcLE" + m + ",Creature.withFlying+cmcLE" + m;
                label = "artifact, enchantment, or flying creature";
            }
            case Rupture -> { types = "Artifact.cmcLE" + m + ",Creature.cmcLE" + m; label = "artifact or creature"; }
            case Absolution, Oblivion -> {
                return scaled(EXILE + "Permanent.nonLand+cmcLE" + m, "Exile target nonland permanent with mana value %s or less.", "M", m);
            }
            default -> throw new IllegalArgumentException(core.name());
        }
        return scaled("Destroy | ValidTgts$ " + types, "Destroy target " + label + " with mana value %s or less.", "M", m);
    }

    private static InvocationEffect recover(InvocationCore core, int m) {
        boolean play = core == Rescue || core == Homecoming || core == Rekindle;
        boolean two = core == Reclamation;
        boolean tapped = core == Rescue;
        String type = core == Renewal ? "Card" : "Creature";
        String subject = (two ? "up to two target " : "target ") + (core == Renewal ? "" : "creature ")
                + (two ? "cards" : "card");
        String step = RETURN + (play ? "Battlefield" : "Hand") + " | ValidTgts$ " + type + ".YouOwn+cmcLE" + m
                + (two ? TWO : "") + (tapped ? " | Tapped$ True" : "");
        return scaled(step, "Return " + subject + " with mana value %s or less from your graveyard to "
                + (play ? "the battlefield" : "your hand") + (tapped ? " tapped." : "."), "M", m);
    }

    private static InvocationEffect dig(InvocationCore core, int m) {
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
        boolean grave = core == Undercurrent || core == Compost;
        if (grave) step += " | DestinationZone2$ Graveyard";
        String rest = grave ? " into your graveyard." : " on the bottom of your library in any order.";
        return scaled(step, start + choose + " Put the rest" + rest, "M", m);
    }

    private static InvocationEffect ramp(int n, boolean scale) {
        String script = SEARCH + "Battlefield | ChangeType$ Land.Basic | ChangeTypeDesc$ basic land | Tapped$ True | ChangeNum$ " + n;
        String rule = "Search your library for %s basic land " + plural(n, "card") + ", put "
                + (n == 1 ? "it" : "them") + " onto the battlefield tapped, then shuffle.";
        return scale ? scaled(script, rule.replace("for ", "for up to "), HALF, n) : fixed(script, rule.formatted("a"));
    }

    private static InvocationEffect inspectHand(int m) {
        String limit = "nonland card from it with mana value " + m + " or less";
        return scaled("Discard | ValidTgts$ Opponent | Mode$ RevealYouChoose | NumCards$ 1 | DiscardValid$ Card.nonLand+cmcLE"
                        + m + " | DiscardValidDesc$ " + limit,
                "Target opponent reveals their hand. You choose a nonland card from it with mana value %s or less. "
                        + "That player discards that card.", "M", m);
    }

    private static InvocationEffect scorn(int m) {
        String discard = "Discard | Mode$ TgtChoose | NumCards$ 2";
        if (m == 0) return omitted("damage", "M").then(discard + " | ValidTgts$ Opponent", "Target opponent discards two cards.");
        return scaled("DealDamage | ValidTgts$ Opponent | NumDmg$ " + m,
                "CARDNAME deals %s damage to target opponent.", "M", m)
                .then(discard + " | Defined$ Targeted", "That player discards two cards.");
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

    private static InvocationEffect impulse(int n) {
        return scaled("Dig | Defined$ You | DigNum$ " + n + " | ChangeNum$ All | DestinationZone$ Exile | RememberChanged$ True",
                "Exile the top %s " + plural(n, "card") + " of your library. Until end of turn, you may play "
                        + (n == 1 ? "that card." : "those cards."), HALF, n)
                .then("Effect | RememberObjects$ RememberedCard | StaticAbilities$ Play | ForgetOnMoved$ Exile", "")
                .then("Cleanup | ClearRemembered$ True", "")
                .withVariables("SVar:Play:Mode$ Continuous | MayPlay$ True | Affected$ Card.IsRemembered"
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
