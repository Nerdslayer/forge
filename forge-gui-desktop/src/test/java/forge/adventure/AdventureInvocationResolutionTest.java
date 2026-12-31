package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.card.MagicColor;
import forge.game.GameObject;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;

import static forge.adventure.champion.InvocationCore.*;
import static forge.adventure.champion.InvocationModifier.*;
import static org.testng.Assert.*;

/** Exercise targeting, fixed and scaling effects, and their event credit on the real game stack. */
public class AdventureInvocationResolutionTest extends ChampionGameTestBase {
    private static Card card(Player p, InvocationBuild build) {
        var result = Card.fromPaperCard(build.card(), p);
        p.getZone(ZoneType.Hand).add(result);
        return result;
    }

    private static InvocationBuild build(InvocationCore core) {
        return new InvocationBuild(core, false, true, null);
    }

    private static SpellAbility stack(Player p, Card card, GameObject... targets) {
        var game = p.getGame();
        var root = card.getSpells().get(0);
        root.setActivatingPlayer(p);
        int i = 0;
        for (var part = root; part != null; part = part.getSubAbility()) {
            if (!part.usesTargeting()) continue;
            assertTrue(i < targets.length, card.getName());
            var target = targets[i++];
            assertTrue(target instanceof SpellAbility spell ? part.canTargetSpellAbility(spell)
                    : part.canTarget(target), card.getName());
            assertTrue(part.getTargets().add(target), card.getName());
        }
        assertEquals(i, targets.length);
        root.setHostCard(game.getAction().moveToStack(card, root));
        game.getStack().add(root);
        return root;
    }

    @Test
    public void splitAppliesDamagePerCreatureButDrawScryAndSpellCreditOnlyOnce() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var a = addCard("Ornithopter", foe);
        var b = addCard("Ornithopter", foe);
        var third = addCard("Ornithopter", foe);
        addCardsToLibrary(p, 5);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var arc = build(ArcaneBolt).with(Split, true).with(Glimpse, true);
        var spell = card(p, arc);
        assertTrue(arc.instant());
        assertEquals(arc.cost(false), "");
        assertEquals(arc.cost(true), "{2}{U}{R}");
        int hand = p.getCardsIn(ZoneType.Hand).size();
        castSpell(p, spell, a, b);
        assertEquals(foe.getCardsIn(ZoneType.Graveyard).size(), 2);
        assertTrue(third.isInPlay());
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand);
        var earned = settle(game, battle);
        for (var feat : List.of(Feat.SCRY, Feat.OPP_TARGET, Feat.MULTI_TARGET, Feat.BLUE_MAGIC, Feat.RED_MAGIC)) {
            assertEquals(earned.get(feat).intValue(), 1, feat.name());
        }
        assertEquals(earned.get(Feat.FOE_DEATH).intValue(), 2);
        assertEquals(earned.get(Feat.ARTIFACT_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.RELIC_TARGET).intValue(), 1);
        assertFalse(earned.containsKey(Feat.PAIR_UR));
    }

    @Test
    public void signedLifePassesThroughZeroWithoutChangingDrawOrCreditingOpponentTurns() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        phase(p, PhaseType.MAIN1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        addCardsToLibrary(p, 12);
        int hand = p.getCardsIn(ZoneType.Hand).size();
        int start = p.getLife();
        var deal = build(BloodBargain);
        castSpell(p, card(p, deal));
        assertEquals(p.getLife(), start - 1);
        var zero = deal.with(Amplify, false);
        assertEquals(zero.card().getMainFace().getOracleText(), "Draw 2 cards.");
        castSpell(p, card(p, zero));
        assertEquals(p.getLife(), start - 1);
        castSpell(p, card(p, deal.with(Amplify, true)));
        assertEquals(p.getLife(), start);
        phase(p.getSingleOpponent(), PhaseType.MAIN1);
        castSpell(p, card(p, deal.withSpeed(true)));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 8);
        assertEquals(p.getLife(), start - 1);
        assertEquals(settle(game, battle).get(Feat.OWN_LIFE_LOSS).intValue(), 1);
    }

    @Test
    public void targetedFollowupsAndZonesUseTheRightCardsAndPlayers() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var small = addCard("Ornithopter", foe);
        var ally = addCard("Runeclaw Bear", p);
        var enemy = addCard("Serra Angel", foe);
        var grave = addCardToZone("Llanowar Elves", p, ZoneType.Graveyard);
        var another = addCardToZone("Runeclaw Bear", p, ZoneType.Graveyard);
        var big = addCardToZone("Craw Wurm", p, ZoneType.Graveyard);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());

        var reclaim = card(p, build(Reclamation));
        var sa = reclaim.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertTrue(sa.canTarget(another));
        assertFalse(sa.canTarget(big));
        castSpell(p, reclaim, grave, another);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 2);
        castSpell(p, card(p, build(Absolution)), small);
        assertEquals(foe.getCardsIn(ZoneType.Exile).size(), 1);
        stack(p, card(p, build(Ambush)), ally, enemy);
        resolveTriggers(game);
        assertEquals(ally.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(ally.getDamage(), 0);
        assertTrue(foe.getCreaturesInPlay().isEmpty());
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.RECOVER).intValue(), 2);
        assertEquals(earned.get(Feat.FOE_EXILE).intValue(), 1);
        assertEquals(earned.get(Feat.FOE_DEATH).intValue(), 1);
        assertEquals(earned.get(Feat.RELIC_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.MULTI_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.OPP_TARGET).intValue(), 2);
    }

    @Test
    public void splitRemovalRetainsRestrictionsAndCountsDistinctPermanents() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var land = addCard("Forest", foe);
        var angel = addCard("Serra Angel", foe);
        var bear = addCard("Runeclaw Bear", foe);
        var gear = addCard("Bonesplitter", foe);
        var aura = addCard("Glorious Anthem", foe);

        var limit = card(p, build(Absolution).with(Split, true)).getSpells().get(0);
        limit.setActivatingPlayer(p);
        assertFalse(limit.canTarget(land));
        assertFalse(limit.canTarget(angel));
        assertTrue(limit.canTarget(gear));
        var pardon = card(p, build(Pardon).with(Split, true));
        var exile = pardon.getSpells().get(0);
        exile.setActivatingPlayer(p);
        assertFalse(exile.canTarget(land));
        assertTrue(exile.canTarget(gear) && exile.canTarget(aura));
        castSpell(p, pardon, gear, aura);
        assertEquals(p.getLife(), 16);
        assertEquals(foe.getCardsIn(ZoneType.Exile).size(), 2);

        var kills = build(Execution).with(Split, true);
        assertEquals(kills.cost(false), "{3}{B}");
        assertEquals(kills.cost(true), "{4}{B}");
        castSpell(p, card(p, kills), bear, angel);
        assertEquals(p.getLife(), 13);
        assertEquals(foe.getCardsIn(ZoneType.Graveyard).size(), 2);
        assertTrue(land.isInPlay());
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.MULTI_PERMANENT).intValue(), 2);
        assertEquals(earned.get(Feat.RELIC_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.ARTIFACT_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.MULTI_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.OPP_TARGET).intValue(), 1);
    }

    @Test
    public void splitCountersAndKeywordsReachBothCreaturesButLifeAndCardsOnlyOnce() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var first = addCard("Runeclaw Bear", p);
        var second = addCard("Runeclaw Bear", p);
        var left = addCard("Craw Wurm", foe);
        var right = addCard("Craw Wurm", foe);
        addCardsToLibrary(p, 4);
        castSpell(p, card(p, build(Thirst).with(Split, true)), left, right);
        assertEquals(p.getLife(), 22);
        assertEquals(left.getDamage(), 2);
        assertEquals(right.getDamage(), 2);
        int hand = p.getCardsIn(ZoneType.Hand).size();
        castSpell(p, card(p, build(Rebound).with(Split, true)), first, second);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 3);
        var a = addCard("Runeclaw Bear", p);
        var b = addCard("Runeclaw Bear", p);
        var boon = card(p, build(Benediction).with(Split, true));
        var ability = boon.getSpells().get(0);
        ability.setActivatingPlayer(p);
        assertFalse(ability.canTarget(left));
        castSpell(p, boon, a, b);
        castSpell(p, card(p, build(Adaptation).with(Split, true)), a, b);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 4);
        for (var creature : List.of(a, b)) {
            assertTrue(creature.hasKeyword(Keyword.LIFELINK));
            assertEquals(creature.getCounters(CounterEnumType.P1P1), 2);
        }
        game.getEndOfTurn().executeUntil();
        assertFalse(a.hasKeyword(Keyword.LIFELINK));
        assertEquals(a.getCounters(CounterEnumType.P1P1), 2);
    }

    @Test
    public void counterCopyAndZeroTaxUseActualStackTargets() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        addCardsToLibrary(p, 12);
        addCardsToLibrary(foe, 6);
        int hand = p.getCardsIn(ZoneType.Hand).size();
        int theirs = foe.getCardsIn(ZoneType.Hand).size();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        for (var core : List.of(Denial, Resonance, EchoBlast)) {
            var spell = stack(foe, addCardToZone("Opt", foe, ZoneType.Hand));
            stack(p, card(p, build(core)), spell);
            resolveTriggers(game);
        }
        var free = new InvocationBuild(Leak, true, false, null).with(Glimpse, false);
        assertEquals(free.magnitude(), 0);
        var scry = card(p, free);
        assertFalse(scry.getSpells().get(0).usesTargeting());
        castSpell(p, scry);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 2);
        assertEquals(foe.getCardsIn(ZoneType.Hand).size(), theirs + 1);
        var results = settle(game, battle);
        assertEquals(results.get(Feat.STACK_TARGET).intValue(), 3);
        assertEquals(results.get(Feat.SPELL).intValue(), 4);
    }

    @Test
    public void restrictionsAndKeywordsSurviveZeroMagnitude() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 8);
        var foe = p.getSingleOpponent();
        var a = addCard("Runeclaw Bear", foe);
        var b = addCard("Runeclaw Bear", foe);
        var c = addCard("Runeclaw Bear", p);
        var other = addCard("Runeclaw Bear", p);

        assertTrue(CombatUtil.canBlock(a));
        castSpell(p, card(p, build(Panic)), a, b);
        assertFalse(CombatUtil.canBlock(a));
        assertFalse(CombatUtil.canBlock(b));
        castSpell(p, card(p, build(Icebind).with(Split, true)), a, b);
        for (var frozen : List.of(a, b)) {
            assertTrue(frozen.isTapped());
            assertEquals(frozen.getCounters(CounterEnumType.STUN), 1);
        }
        var veil = new InvocationBuild(Veil, true, false, null).with(Split, false).with(Glimpse, false);
        assertEquals(veil.magnitude(), -1);
        var protective = card(p, veil);
        var sa = protective.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertFalse(sa.canTarget(a));
        castSpell(p, protective, c, other);
        for (var defended : List.of(c, other)) {
            assertTrue(defended.hasKeyword(Keyword.HEXPROOF));
            assertEquals(defended.getNetToughness(), 2);
        }
    }

    @Test
    public void timingAndResourceEffectsCreateRealPermissionsAndOnlyOneExtraTurn() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 10);
        phase(p, PhaseType.MAIN2);
        castSpell(p, card(p, build(Impulse)));
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 2);
        for (var land : p.getCardsIn(ZoneType.Exile)) {
            assertFalse(land.mayPlay(p).isEmpty());
            assertTrue(land.mayPlay(p.getSingleOpponent()).isEmpty());
        }
        castSpell(p, card(p, build(Kindle).with(Amplify, true)));
        assertEquals(p.getManaPool().getAmountOfColor(MagicColor.RED), 7);
        castSpell(p, card(p, build(Onslaught).with(Amplify, true)));
        var phases = game.getPhaseHandler();
        assertTrue(phases.hasExtraPhaseAfter(PhaseType.MAIN2, PhaseType.COMBAT_BEGIN));
        castSpell(p, card(p, build(BorrowedTime).with(Amplify, true)));
        assertEquals(phases.getExtraTurnForPlayer(p), 1);
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 3);
    }

    @Test
    public void aCombatShapeKeepsOwnershipAndTracksEachCastOnce() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var attacker = addCard("Runeclaw Bear", foe);
        var blocker = addCard("Runeclaw Bear", p);
        var reserve = addCard("Runeclaw Bear", p);
        phase(foe, PhaseType.COMBAT_DECLARE_BLOCKERS);
        var combat = new Combat(foe);
        combat.addAttacker(attacker, p);
        combat.addBlocker(attacker, blocker);
        game.getPhaseHandler().setCombat(combat);

        var growth = card(p, build(Growth).with(BattleLine, true));
        var sa = growth.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertFalse(sa.canTarget(reserve));
        assertTrue(sa.canTarget(attacker));
        stack(p, growth, blocker);
        resolveTriggers(game);
        assertEquals(blocker.getNetPower(), 8);

        var veil = card(p, build(Veil).with(BattleLine, false));
        var own = veil.getSpells().get(0);
        own.setActivatingPlayer(p);
        assertFalse(own.canTarget(attacker));
        assertFalse(own.canTarget(reserve));
        assertTrue(own.canTarget(blocker));
        castSpell(p, card(p, build(Growth).with(Split, true)), attacker, blocker);
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.COMBAT_TARGET).intValue(), 2);
        assertEquals(earned.get(Feat.MULTI_TARGET).intValue(), 1);
    }

    @Test
    public void allocatingDamageSpendsOnePoolAndDrawsOnce() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        addCardsToLibrary(p, 5);
        var bear = addCard("Runeclaw Bear", foe);
        var bolt = card(p, build(ArcaneBolt).with(Volley, true));
        var sa = bolt.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertEquals(sa.getMaxTargets(), 3);
        assertTrue(sa.canTarget(bear));
        assertTrue(sa.canTarget(foe));
        sa.getTargets().add(foe);
        sa.addDividedAllocation(foe, 2);
        sa.getTargets().add(bear);
        sa.addDividedAllocation(bear, 1);
        sa.setHostCard(game.getAction().moveToStack(bolt, sa));
        game.getStack().add(sa);
        resolveTriggers(game);
        assertEquals(foe.getLife(), 18);
        assertEquals(bear.getDamage(), 1);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        stack(p, card(p, build(ArcaneBolt).with(FreeAim, true)), foe);
        resolveTriggers(game);
        assertEquals(foe.getLife(), 15);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);

        // A removed target takes its allocation with it. If none remain legal, the draw is lost too.
        var second = card(p, build(ArcaneBolt).with(Volley, false).with(Escort, true)).getSpells().get(0);
        second.setActivatingPlayer(p);
        second.getTargets().add(foe);
        second.addDividedAllocation(foe, 1);
        second.getTargets().add(bear);
        second.addDividedAllocation(bear, 2);
        second.setHostCard(game.getAction().moveToStack(second.getHostCard(), second));
        game.getStack().add(second);
        game.getAction().moveToGraveyard(bear, null);
        resolveTriggers(game);
        assertEquals(foe.getLife(), 14);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 3);
        assertEquals(p.getCreaturesInPlay().size(), 1);
        var only = addCard("Runeclaw Bear", foe);
        stack(p, card(p, build(ArcaneBolt).with(Sealed, true).with(Escort, true)), only);
        game.getAction().moveToGraveyard(only, null);
        resolveTriggers(game);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 3);
        assertEquals(p.getCreaturesInPlay().size(), 1, "No legal targets means no Flourish, even with Sealed.");
    }

    @Test
    public void untargetedWavesBreakThroughHexproofAndTrackTheDeadliestTurn() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p, 1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var ally = addCard("Runeclaw Bear", p);
        addCardsToLibrary(p, 6);
        for (int turn : List.of(1, 1, 2)) {
            game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p, turn);
            addCard("Gladecover Scout", foe);
            addCard("Ornithopter", foe);
            addCard("Runeclaw Bear", foe);
            stack(p, card(p, build(ArcaneBolt).with(Tempest, true).with(Glimpse, true)));
            resolveTriggers(game);
            assertEquals(ally.getDamage(), 0);
            assertTrue(foe.getCreaturesInPlay().isEmpty());
        }
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 3);
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.DEATHS_IN_TURN).intValue(), 6,
                "Two waves on turn one killed six creatures. The three on turn two count separately.");
        assertEquals(earned.get(Feat.GREAT_SPELL).intValue(), 3);
        assertEquals(earned.get(Feat.SCRY).intValue(), 3);
        assertFalse(earned.containsKey(Feat.OPP_TARGET));
        assertFalse(earned.containsKey(Feat.MULTI_TARGET));
    }

    @Test
    public void aGroupKeepsTheSameRecipientsForEveryStep() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var friendly = addCard("Runeclaw Bear", p);
        var ally = addCard("Runeclaw Bear", p);
        var otherType = addCard("Gladecover Scout", p);
        var untapped = addCard("Universal Automaton", foe);
        var tapped = addCard("Gladecover Scout", foe);
        friendly.setTapped(true);
        otherType.setTapped(true);
        tapped.setTapped(true);
        castSpell(p, card(p, build(Bulwark).with(Bloodline, true)));
        assertFalse(friendly.isTapped());
        assertEquals(friendly.getNetToughness(), 4);
        assertEquals(ally.getNetToughness(), 4);
        assertTrue(otherType.isTapped());
        assertEquals(otherType.getNetToughness(), 1);
        assertTrue(tapped.isTapped());
        assertEquals(untapped.getNetToughness(), 1);

        castSpell(p, card(p, build(Icebind).with(Tempest, true)));
        for (var enemy : List.of(untapped, tapped)) {
            assertTrue(enemy.isTapped());
            assertEquals(enemy.getCounters(CounterEnumType.STUN), 2);
        }
        assertFalse(friendly.isTapped());
        assertEquals(friendly.getCounters(CounterEnumType.STUN), 0);
        castSpell(p, card(p, build(Seedling).with(Chorus, true)));
        assertEquals(friendly.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(ally.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(otherType.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(untapped.getCounters(CounterEnumType.P1P1), 0);
    }

    @Test
    public void sweepsKeepTheirExceptionsAndExileSkipsDeaths() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var ours = addCard("Ornithopter", p);
        var theirs = addCard("Ornithopter", foe);
        addCard("Runeclaw Bear", p);
        addCard("Runeclaw Bear", foe);
        castSpell(p, card(p, build(Wildfire).with(HighGround, true)));
        assertTrue(ours.isInPlay() && theirs.isInPlay());
        assertEquals(p.getCreaturesInPlay().size(), 1);
        assertEquals(foe.getCreaturesInPlay().size(), 1);
        var best = addCard("Craw Wurm", p);
        castSpell(p, card(p, build(Judgment).with(Selective, true)));
        assertTrue(best.isInPlay());
        assertEquals(p.getCreaturesInPlay().size(), 1);
        assertTrue(foe.getCreaturesInPlay().isEmpty());
        addCard("Darksteel Myr", foe);
        castSpell(p, card(p, build(Judgment).with(Banish, true)));
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);
        assertEquals(foe.getCardsIn(ZoneType.Exile).size(), 1);
    }

    @Test
    public void counterRestrictionsApplyWhenChoosingSpellsAndOnResolution() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var bear = stack(foe, addCardToZone("Runeclaw Bear", foe, ZoneType.Hand));
        var counter = card(p, build(Denial).with(Rebuttal, true));
        var sa = counter.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertFalse(sa.canTargetSpellAbility(bear));
        var draw = stack(foe, addCardToZone("Opt", foe, ZoneType.Hand));
        stack(p, counter, draw);
        resolveTriggers(game);
        assertEquals(foe.getCreaturesInPlay().size(), 1);
        assertTrue(foe.getCardsIn(ZoneType.Hand).isEmpty());
        for (var build : List.of(build(Healing), build(Healing).with(Sealed, true))) {
            var spell = stack(p, card(p, build), p);
            stack(foe, addCardToZone("Counterspell", foe, ZoneType.Hand), spell);
            resolveTriggers(game);
            assertEquals(p.getLife(), 20 + (build.has(Sealed) ? 2 * build.magnitude() : 0));
        }
    }

    @Test
    public void selectionIsNotADrawAndSiltOnlyChangesThePrimaryEffect() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        addCardsToLibrary(p, 20);
        castSpell(p, card(p, build(Study).with(Curation, true)));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(p.getNumDrawnThisTurn(), 0);
        var survey = build(Survey).with(Silt, true);
        castSpell(p, card(p, survey));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 3);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 2 + survey.magnitude() - 1);
        castSpell(p, card(p, build(Foresight).with(Silt, true).with(Glimpse, true)));
        assertEquals(p.getNumDrawnThisTurn(), 1);
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.SURVEIL).intValue(), 1);
        assertEquals(earned.get(Feat.SCRY).intValue(), 1);
        assertFalse(earned.containsKey(Feat.SECOND_DRAW));
    }

    @Test
    public void chosenDiscardExcludesLandsAndRandomDiscardPreservesSignedLife() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        addCardToZone("Opt", foe, ZoneType.Hand);
        addCardToZone("Island", foe, ZoneType.Hand);
        addCardToZone("Forest", foe, ZoneType.Hand);
        stack(p, card(p, build(Extort).with(Precision, true)), foe);
        resolveTriggers(game);
        assertEquals(foe.getLife(), 18);
        assertEquals(foe.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(foe.getCardsIn(ZoneType.Graveyard).getFirst().getName(), "Opt");
        var chaos = new InvocationBuild(Dread, false, false, null).with(Chaos, false);
        stack(p, card(p, chaos), foe);
        resolveTriggers(game);
        assertEquals(foe.getLife(), 19);
        assertEquals(foe.getCardsIn(ZoneType.Hand).size(), 1);
    }

    @Test
    public void searchesScaleTheCountAfterAllModifiersWithoutCappingManaValue() {
        var p = initAndCreateGame().getPlayers().get(1);
        addCardToZone("Ornithopter", p, ZoneType.Library);
        addCardToZone("Argentum Armor", p, ZoneType.Library);
        addCardToZone("Eldrazi Conscription", p, ZoneType.Library);
        var armory = build(Armory).with(Amplify, true);
        assertTrue(armory.card().coreDescription().contains("up to M/3 (2) Aura or Equipment cards"));
        castSpell(p, card(p, armory));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(p.getCardsIn(ZoneType.Library).getFirst().getName(), "Ornithopter");

        addCardToZone("Darksteel Forge", p, ZoneType.Library);
        var petition = build(DarkPetition).with(Amplify, false);
        assertTrue(petition.card().coreDescription().contains("up to M/3 (2) cards"));
        castSpell(p, card(p, petition));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 4);
        assertTrue(p.getCardsIn(ZoneType.Library).isEmpty());

        addCardToZone("Evolving Wilds", p, ZoneType.Library);
        addCardToZone("Prairie Stream", p, ZoneType.Library);
        addCardToZone("Forest", p, ZoneType.Library);
        var lands = build(Compass).with(Wayfinding, true);
        assertTrue(lands.card().coreDescription().contains("up to M/2 (2) land cards"));
        castSpell(p, card(p, lands));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 6);
        assertEquals(p.getCardsIn(ZoneType.Library).getFirst().getName(), "Evolving Wilds");
        assertEquals(p.getLife(), 24);
    }

    @Test
    public void squadSizeUsesTheCoreMultiplierAndAnIndependentFlourish() {
        for (var core : List.of(Brood, GraveMarch)) {
            var p = initAndCreateGame().getPlayers().get(1);
            var build = build(core).with(GrandScale, true).with(Escort, true);
            int expected = core == Brood ? 12 : 5;
            assertTrue(build.card().coreDescription().contains(core == Brood ? "2M (12)" : "M (5)"));
            castSpell(p, card(p, build));
            assertEquals(p.getCreaturesInPlay().size(), expected + 1);
            assertEquals(p.getCreaturesInPlay().stream()
                    .filter(token -> token.getType().hasCreatureType(core == Brood ? "Spawn" : "Zombie")).count(), expected);
        }
    }

    @Test
    public void expandedZonesPreserveManaLimitsOwnershipAndTappedStatus() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var artifact = addCardToZone("Bonesplitter", p, ZoneType.Graveyard);
        var thief = addCardToZone("Runeclaw Bear", foe, ZoneType.Graveyard);
        var large = addCardToZone("Craw Wurm", foe, ZoneType.Graveyard);
        var claim = card(p, build(Rescue).with(GraveClaim, true));
        var sa = claim.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertFalse(sa.canTarget(artifact));
        assertFalse(sa.canTarget(large));
        stack(p, claim, thief);
        resolveTriggers(game);
        var revived = p.getCreaturesInPlay().getFirst();
        assertSame(revived.getOwner(), foe);
        assertTrue(revived.isTapped());
        stack(p, card(p, build(Exhumation).with(Salvage, false)), artifact);
        resolveTriggers(game);
        assertEquals(p.getCardsIn(ZoneType.Hand).getFirst().getName(), "Bonesplitter");
        addCardToZone("Evolving Wilds", p, ZoneType.Library);
        addCardToZone("Prairie Stream", p, ZoneType.Library);
        castSpell(p, card(p, build(Trailblaze).with(Wayfinding, true)));
        assertEquals(p.getLandsInPlay().getFirst().getName(), "Prairie Stream");
        assertTrue(p.getLandsInPlay().getFirst().isTapped());
    }

    @Test
    public void tokenScalingKeepsKeywordsAndCountersWhenReplacingCreatureTypes() {
        for (var core : List.of(Muster, Warren, Sprout, Seraphim)) {
            for (boolean masked : List.of(false, true)) {
                if (masked && !Masquerade.supports(core)) continue;
                var p = initAndCreateGame().getPlayers().get(1);
                var spell = build(core).with(Amplify, true);
                if (masked) spell = spell.with(Masquerade, true);
                int life = p.getLife();
                castSpell(p, card(p, spell));
                int m = spell.magnitude();
                int count = core == Sprout ? 1 : core == Warren ? m : m / 2;
                assertEquals(p.getCreaturesInPlay().size(), count, core.name());
                assertEquals(p.getLife(), life + (core == Seraphim ? m : 0));
                for (var token : p.getCreaturesInPlay()) {
                    assertEquals(token.getType().hasCreatureType("Shapeshifter"), masked);
                    assertEquals(token.hasKeyword(Keyword.LIFELINK), core == Muster);
                    assertEquals(token.hasKeyword(Keyword.HASTE), core == Warren);
                    assertEquals(token.hasKeyword(Keyword.FLYING), core == Seraphim);
                    assertEquals(token.getCounters(CounterEnumType.P1P1), core == Sprout ? m : 0);
                }
            }
        }
    }

    @Test
    public void selfMillDrawsTheNextCardAndRecoveryCanReplayAMilledLand() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 6);
        castSpell(p, card(p, build(Undercurrent)));
        assertTrue(p.getCardsIn(ZoneType.Library).isEmpty());
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        var land = p.getCardsIn(ZoneType.Graveyard).stream().filter(Card::isLand).findFirst().orElseThrow();
        stack(p, card(p, build(Renewal)), land);
        resolveTriggers(game);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertTrue(p.getLandsInPlay().getFirst().isTapped());
    }

    @Test
    public void equalReanimationLimitsLeaveDifferentBattlefieldStates() {
        for (var spell : List.of(build(Rescue).with(GrandScale, true), build(Homecoming))) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var wurm = addCardToZone("Craw Wurm", p, ZoneType.Graveyard);
            assertEquals(spell.cost(false), "{2}{W}");
            assertEquals(spell.magnitude(), 6);
            stack(p, card(p, spell), wurm);
            resolveTriggers(game);
            assertEquals(p.getCreaturesInPlay().getFirst().isTapped(), spell.core() == Rescue);
        }
    }

    @Test
    public void copyingAnOpposingSpellWorksWithFreeAndReplicatedCasts() {
        for (var catalyst : List.of(FlamePrism, ChainReaction)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            addCardsToLibrary(p, 8);
            addCardsToLibrary(foe, 4);
            var original = stack(foe, addCardToZone("Opt", foe, ZoneType.Hand));
            var echo = build(EchoBlast).with(Sealed, true).with(catalyst, true).with(Glimpse, true);
            var spell = card(p, echo);
            boolean replicate = catalyst == ChainReaction;
            assertEquals(echo.cost(true), replicate ? "{R}" : "{0}");
            if (replicate) {
                var keyword = spell.getKeywords(Keyword.REPLICATE).iterator().next();
                assertEquals(keyword.getOriginal(), "Replicate:R");
                spell.getSpells().get(0).setOptionalKeywordAmount(keyword, 1);
            }
            stack(p, spell, original);
            resolveTriggers(game);
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), replicate ? 2 : 1);
            assertEquals(foe.getCardsIn(ZoneType.Hand).size(), 1);
        }
    }

    @Test
    public void attackingPowerLimitLeavesReservesAndLargerAttackersInPlay() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var wurm = addCard("Craw Wurm", foe);
        var baloth = addCard("Enormous Baloth", foe);
        var reserve = addCard("Runeclaw Bear", foe);
        phase(foe, PhaseType.COMBAT_DECLARE_BLOCKERS);
        var combat = new Combat(foe);
        combat.addAttacker(wurm, p);
        combat.addAttacker(baloth, p);
        game.getPhaseHandler().setCombat(combat);
        castSpell(p, card(p, build(Deluge).with(Sealed, true)));
        assertEquals(foe.getCardsIn(ZoneType.Hand).getFirst().getName(), "Craw Wurm");
        assertTrue(baloth.isInPlay() && reserve.isInPlay());
    }

    @Test
    public void changingTypesAndCounterDurationPreservesControllerAndKeywords() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var enemy = addCard("Universal Automaton", foe);
        castSpell(p, card(p, build(Muster).with(Masquerade, true)));
        assertEquals(p.getCreaturesInPlay().size(), 2);
        for (var token : p.getCreaturesInPlay()) {
            assertTrue(token.isToken() && token.getType().hasCreatureType("Elf") && token.getType().hasCreatureType("Zombie"));
        }
        addCard("Llanowar Elves", p);
        castSpell(p, card(p, build(Growth).with(Bloodline, true)));
        for (var creature : p.getCreaturesInPlay()) assertEquals(creature.getNetPower(), 4);
        castSpell(p, card(p, build(Rush).with(Chorus, false)));
        for (var creature : p.getCreaturesInPlay()) {
            assertTrue(creature.hasKeyword(Keyword.HASTE));
            assertEquals(creature.getNetPower(), 7);
        }
        assertEquals(enemy.getNetPower(), 1);
        assertFalse(enemy.hasKeyword(Keyword.HASTE));
        var bear = addCard("Runeclaw Bear", p);
        var wurm = addCard("Craw Wurm", foe);
        stack(p, card(p, build(Thornhide).with(Lasting, true)), bear);
        resolveTriggers(game);
        stack(p, card(p, build(Blight).with(Lasting, true)), wurm);
        resolveTriggers(game);
        assertEquals(bear.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(wurm.getCounters(CounterEnumType.M1M1), 2);
        assertTrue(bear.hasKeyword(Keyword.HEXPROOF));
        game.getEndOfTurn().executeUntil();
        assertFalse(bear.hasKeyword(Keyword.HEXPROOF));
        assertEquals(bear.getNetPower(), 3);
        assertEquals(wurm.getNetPower(), 4);
    }

    @Test
    public void blinkHasNoManaValueCapAndSurvivesZeroMagnitude() {
        for (boolean split : List.of(false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var high = addCard("Craw Wurm", p);
            var blink = split ? new InvocationBuild(Interlude, true, false, null).with(Split, true).with(Glimpse, false)
                    : build(Interlude);
            addCardsToLibrary(p, 4);
            assertEquals(blink.magnitude(), split ? 0 : 4);
            if (split) castSpell(p, card(p, blink), high, addCard("Serra Angel", p));
            else castSpell(p, card(p, blink), high);
            assertEquals(p.getCardsIn(ZoneType.Exile).size(), split ? 2 : 1);
            assertEquals(p.getLife(), split ? 20 : 24);
            phase(p, PhaseType.END_OF_TURN);
            assertTrue(p.getCardsIn(ZoneType.Exile).isEmpty());
            assertEquals(p.getCreaturesInPlay().size(), split ? 2 : 1);
        }
    }

    @Test
    public void wakeUntapsBothLandsAndRepeatedAnimationRetainsCountersAndMana() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var a = addCard("Island", p);
        var b = addCard("Forest", p);
        a.setTapped(true);
        b.setTapped(true);
        castSpell(p, card(p, build(Wildwake).with(Split, true)), a, b);
        game.getEndOfTurn().executeUntil();
        for (var land : List.of(a, b)) {
            assertTrue(land.isCreature() && land.isLand() && !land.isTapped());
            assertTrue(land.hasKeyword(Keyword.HASTE));
            assertEquals(land.getNetPower(), 4);
            assertEquals(land.getCounters(CounterEnumType.P1P1), 4);
            assertFalse(land.getManaAbilities().isEmpty());
        }
        castSpell(p, card(p, build(Wildwake)), a);
        assertEquals(a.getNetToughness(), 9);
        var zero = new InvocationBuild(Wildwake, false, false, null).with(Condense, false);
        assertFalse(zero.hasEffect());
        assertFalse(card(p, zero.with(Glimpse, true)).getSpells().get(0).usesTargeting());
    }

    @Test
    public void splitHealingProtectsEachTargetButGainsLifeOnlyOnceAndCaseworkRoundsAfterScaling() {
        var p = initAndCreateGame().getPlayers().get(1);
        var a = addCard("Runeclaw Bear", p);
        var b = addCard("Runeclaw Bear", p);
        castSpell(p, card(p, build(Healing).with(Split, true)), a, b);
        for (var bear : List.of(a, b)) {
            castSpell(p, "Shock", bear);
            assertEquals(bear.getDamage(), 1);
        }
        assertEquals(p.getLife(), 24);
        var clues = build(Healing).with(Casework, true).with(Grace, true);
        assertTrue(clues.card().coreDescription().contains("2M/3 (2)"));
        castSpell(p, card(p, clues), a);
        assertEquals(p.getLife(), 26);
        assertEquals(p.getCardsIn(ZoneType.Battlefield).stream().filter(c -> c.getType().hasSubtype("Clue")).count(), 2L);
        assertFalse(Casework.supports(Execution));
    }

    @Test
    public void tokenShapesPreserveSizeAndAbilitiesWithoutChangingFlourishes() {
        for (var shape : List.of(Masquerade, Lattice)) {
            for (var core : List.of(Muster, Sprout, Skywatch, Covenant, Brood, Warren, GraveMarch, Seraphim)) {
                var p = initAndCreateGame().getPlayers().get(1);
                var built = build(core).with(shape, true).with(Escort, true);
                castSpell(p, card(p, built));
                var creatures = p.getCreaturesInPlay();
                assertTrue(creatures.size() >= 2, core.name());
                int soldiers = 0;
                for (var token : creatures) {
                    if (!token.isArtifact() && !token.hasKeyword(Keyword.CHANGELING)) {
                        assertTrue(token.getType().hasSubtype("Soldier"));
                        soldiers++;
                        continue;
                    }
                    assertEquals(token.isArtifact(), shape == Lattice);
                    assertEquals(token.hasKeyword(Keyword.CHANGELING), shape == Masquerade);
                    assertEquals(token.hasKeyword(Keyword.FLYING), core == Skywatch || core == Seraphim);
                    assertEquals(token.hasKeyword(Keyword.HASTE), core == Warren);
                    assertEquals(token.hasKeyword(Keyword.LIFELINK), core == Muster);
                    assertEquals(token.getManaAbilities().isEmpty(), core != Brood);
                    int size = switch (core) {
                        case Brood -> 0;
                        case Seraphim -> 4;
                        case Covenant -> 3;
                        case GraveMarch -> 2;
                        case Sprout -> 1 + built.magnitude();
                        default -> 1;
                    };
                    assertEquals(token.getNetPower(), size);
                    assertEquals(token.getNetToughness(), Math.max(1, size));
                }
                assertEquals(soldiers, 1);
            }
        }
        var p = initAndCreateGame().getPlayers().get(1);
        var bear = addCard("Runeclaw Bear", p);
        castSpell(p, card(p, build(Reflection).with(Lattice, true)), bear);
        assertFalse(bear.isArtifact());
        var copy = p.getCreaturesInPlay().stream().filter(Card::isToken).findFirst().orElseThrow();
        assertTrue(copy.isArtifact() && copy.getType().hasSubtype("Bear"));
    }

    @Test
    public void populateKeepsTokenShapeAndHaste() {
        for (var shape : List.of(Masquerade, Lattice)) {
            var p = initAndCreateGame().getPlayers().get(1);
            var swarm = build(Warren).with(shape, true).with(EchoingLife, true);
            castSpell(p, card(p, swarm));
            assertEquals(p.getCreaturesInPlay().size(), swarm.magnitude() + 1);
            for (var token : p.getCreaturesInPlay()) {
                assertTrue(token.hasKeyword(Keyword.HASTE));
                assertEquals(token.isArtifact(), shape == Lattice);
                assertEquals(token.hasKeyword(Keyword.CHANGELING), shape == Masquerade);
            }
        }
    }

    @Test
    public void curationAndTwinTideChangeOnlyTheRelevantCoreInstruction() {
        for (var shape : List.of(Curation, TwinTide)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var other = p.getSingleOpponent();
            addCardsToLibrary(p, 14);
            addCardsToLibrary(other, 14);
            var build = build(Undercurrent).with(shape, true).with(Insight, true);
            castSpell(p, card(p, build));
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
            assertEquals(p.getNumDrawnThisTurn(), shape == Curation ? 1 : 2);
            assertEquals(other.getCardsIn(ZoneType.Hand).size(), 0);
            assertEquals(other.getCardsIn(ZoneType.Library).size(), 14 - (shape == TwinTide ? build.magnitude() : 0));
            assertEquals(p.getCardsIn(ZoneType.Library).size(), 12 - build.magnitude());
        }
        var p = initAndCreateGame().getPlayers().get(1);
        var foe = p.getSingleOpponent();
        addCardsToLibrary(p, 12);
        addCardsToLibrary(foe, 12);
        var mill = card(p, build(Erosion).with(TwinTide, true).with(Gravewind, true));
        assertFalse(mill.getSpells().get(0).usesTargeting());
        castSpell(p, mill);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 9);
        assertEquals(foe.getCardsIn(ZoneType.Exile).size(), 8);
    }

    @Test
    public void levyAndSiegeDrillRespectTokenAndDefenderRestrictions() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var wall = addCard("Wall of Runes", p);
        var swarm = build(Rally).with(Levy, true);
        assertEquals(swarm.cost(false), "{W}");
        assertEquals(swarm.magnitude(), 5);
        assertEquals(swarm.with(Levy, false).cost(false), "{W}");
        assertEquals(swarm.with(Levy, false).magnitude(), 4);
        castSpell(p, card(p, build(Warren)));
        castSpell(p, card(p, swarm));
        assertEquals(wall.getNetPower(), 0);
        assertEquals(p.getCreaturesInPlay().stream().filter(Card::isToken).findFirst().orElseThrow().getNetPower(), 3);
        assertFalse(CombatUtil.canAttackNextTurn(wall, p.getSingleOpponent()));
        castSpell(p, card(p, build(Bulwark).with(SiegeDrill, true)), wall);
        assertEquals(wall.getNetCombatDamage(), 7);
        assertTrue(CombatUtil.canAttackNextTurn(wall, p.getSingleOpponent()));
        game.getEndOfTurn().executeUntil();
        assertFalse(CombatUtil.canAttackNextTurn(wall, p.getSingleOpponent()));
    }

    @Test
    public void ransomGrantsAContinuingPermissionForExactlyOneDiscardedOrSacrificedCard() {
        for (var core : List.of(Dread, Interrogate, MindSnare, Extort, Scorn, Tribute, Dominion)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            addCardsToLibrary(p, 2);
            addCardToZone("Island", foe, ZoneType.Graveyard);
            if (core == Tribute || core == Dominion) addCard("Runeclaw Bear", foe);
            else {
                addCardToZone("Runeclaw Bear", foe, ZoneType.Hand);
                addCardToZone("Runeclaw Bear", foe, ZoneType.Hand);
            }
            var invocation = card(p, build(core).with(Ransom, true));
            if (core == Dominion) castSpell(p, invocation);
            else {
                stack(p, invocation, foe);
                resolveTriggers(game);
            }
            game.getEndOfTurn().executeUntil();
            game.getEndOfTurn().executeUntil();
            var exiled = foe.getCardsIn(ZoneType.Exile);
            assertEquals(exiled.size(), 1, core.name());
            assertEquals(exiled.getFirst().getName(), "Runeclaw Bear");
            var options = exiled.getFirst().mayPlay(p);
            assertEquals(options.size(), 1, core.name());
            assertTrue(options.get(0).isIgnoreManaCostColor());
            assertFalse(options.get(0).isWithFlash());
        }
    }

    @Test
    public void resonatorUsesAbilitySourceManaValue() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var source = addCard("Jayemdae Tome", foe);
        addCardsToLibrary(p, 8);
        addCardsToLibrary(foe, 8);
        var draw = source.getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
        draw.setActivatingPlayer(foe);
        var land = addCard("Island", foe);
        for (var core : List.of(EchoBlast, Denial)) {
            var answer = build(core).with(Resonator, true);
            var sp = card(p, answer).getSpells().get(0);
            sp.setActivatingPlayer(p);
            assertTrue(sp.canTargetSpellAbility(draw));
            assertFalse(sp.canTargetSpellAbility(land.getManaAbilities().get(0)));
            var small = card(p, answer.with(Condense, false)).getSpells().get(0);
            small.setActivatingPlayer(p);
            assertFalse(small.canTargetSpellAbility(draw));
            game.getStack().add(draw);
            stack(p, card(p, answer), game.getStack().peekAbility());
            resolveTriggers(game);
        }
        assertEquals(p.getNumDrawnThisTurn(), 1);
        assertEquals(foe.getNumDrawnThisTurn(), 1);
    }

    @Test
    public void cyclingSkipsTheCoreAndItsFlourish() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 4);
        for (var rank : List.of(false, true)) {
            var built = build(Shatter).with(Contingency, rank).with(Grace, true);
            var cycle = card(p, built).getSpellAbilities().stream().filter(SpellAbility::isCycling).findFirst().orElseThrow();
            assertEquals(cycle.getPayCosts().getCostMana().getMana().getCMC(), rank ? 1 : 2);
            cycle.setActivatingPlayer(p);
            game.getStack().add(cycle);
            resolveTriggers(game);
        }
        assertEquals(p.getLife(), 20);
        assertEquals(p.getNumDrawnThisTurn(), 2);
    }

    @Test
    public void triggeredAbilityCanBeCopiedOrCounteredAfterItsSourceLeaves() {
        for (var core : List.of(EchoBlast, Denial)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            phase(p, PhaseType.MAIN1);
            var warden = addCard("Soul Warden", foe);
            game.getTriggerHandler().resetActiveTriggers();
            game.getAction().moveToPlay(addCardToZone("Runeclaw Bear", p, ZoneType.Hand), null, AbilityKey.newMap());
            game.getAction().checkStateEffects(true);
            game.getStack().addAllTriggeredAbilitiesToStack();
            var trigger = game.getStack().peekAbility();
            assertTrue(trigger.isTrigger());
            game.getAction().moveToGraveyard(warden, null, AbilityKey.newMap());
            stack(p, card(p, build(core).with(Resonator, true)), trigger);
            resolveTriggers(game);
            assertEquals(p.getLife(), core == EchoBlast ? 21 : 20);
            assertEquals(foe.getLife(), core == EchoBlast ? 21 : 20);
        }
    }

    @Test
    public void runeweaveRetainsOwnershipAndManaLimitsAcrossSearchDigAndRecovery() {
        for (var core : List.of(Armory, Menagerie, Forage, Compost, Exhumation, Reclamation)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var spell = card(p, build(core).with(Runeweave, true));
            if (core == Exhumation || core == Reclamation) {
                var sa = spell.getSpells().get(0);
                sa.setActivatingPlayer(p);
                assertFalse(sa.canTarget(addCardToZone("Omniscience", p, ZoneType.Graveyard)));
                assertFalse(sa.canTarget(addCardToZone("Exploration", p.getSingleOpponent(), ZoneType.Graveyard)));
                stack(p, spell, addCardToZone("Exploration", p, ZoneType.Graveyard));
                resolveTriggers(game);
            } else {
                addCardToZone("Exploration", p, ZoneType.Library);
                castSpell(p, spell);
            }
            assertTrue(p.getCardsIn(ZoneType.Hand).stream().anyMatch(c -> c.getName().equals("Exploration")), core.name());
        }
    }

    @Test
    public void deepwaterAndBattleLineUseTheRightCombatants() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var attacker = addCard("Runeclaw Bear", foe);
        var blocker = addCard("Craw Wurm", p);
        var reserve = addCard("Runeclaw Bear", p);
        var second = addCard("Serra Angel", foe);
        phase(foe, PhaseType.COMBAT_DECLARE_BLOCKERS);
        var combat = new Combat(foe);
        combat.addAttacker(attacker, p);
        combat.addAttacker(second, p);
        combat.addBlocker(attacker, blocker);
        game.getPhaseHandler().setCombat(combat);
        var fight = card(p, build(Hunt).with(BattleLine, true));
        var sa = fight.getSpells().get(0);
        sa.setActivatingPlayer(p);
        assertFalse(sa.canTarget(reserve));
        assertFalse(sa.getSubAbility().canTarget(addCard("Runeclaw Bear", foe)));
        stack(p, fight, blocker, attacker);
        resolveTriggers(game);
        assertEquals(blocker.getNetPower(), 10);
        assertFalse(attacker.isInPlay());
        addCardsToLibrary(foe, 4);
        castSpell(p, card(p, build(Deluge).with(Deepwater, true)));
        var deck = foe.getCardsIn(ZoneType.Library);
        assertEquals(deck.get(deck.size() - 1).getName(), "Serra Angel");
        assertTrue(blocker.isInPlay());
        addCardsToLibrary(p, 3);
        castSpell(p, card(p, build(Rebound).with(Deepwater, true)), reserve);
        assertEquals(p.getNumDrawnThisTurn(), 1);
        assertEquals(p.getCardsIn(ZoneType.Library).get(2).getName(), "Runeclaw Bear");
    }
}
