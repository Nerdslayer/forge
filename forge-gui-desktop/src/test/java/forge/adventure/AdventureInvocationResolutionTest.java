package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.card.MagicColor;
import forge.game.GameObject;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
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
        assertEquals(arc.cost(false), "{2}{U}{R}");
        assertEquals(arc.cost(true), "{3}{U}{R}");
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
        assertEquals(earned.get(Feat.BREAK_RELIC).intValue(), 2);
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
        assertEquals(earned.get(Feat.BREAK_RELIC).intValue(), 1);
        assertEquals(earned.get(Feat.MULTI_TARGET).intValue(), 1);
        assertEquals(earned.get(Feat.OPP_TARGET).intValue(), 2);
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
            assertEquals(frozen.getCounters(CounterEnumType.STUN), 2);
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
}
