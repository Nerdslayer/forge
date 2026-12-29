package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCore;
import forge.card.MagicColor;
import forge.game.GameObject;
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
        assertEquals(blocker.getNetPower(), 7);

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
        var second = card(p, build(ArcaneBolt).with(Volley, false)).getSpells().get(0);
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
        var only = addCard("Runeclaw Bear", foe);
        stack(p, card(p, build(ArcaneBolt).with(Sealed, true)), only);
        game.getAction().moveToGraveyard(only, null);
        resolveTriggers(game);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 3);
    }

    @Test
    public void untargetedWavesBreakThroughHexproofAndCreditMassDeathOncePerTurn() {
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
        assertEquals(earned.get(Feat.MASS_DEATH).intValue(), 2);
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
        assertEquals(friendly.getNetToughness(), 6);
        assertEquals(ally.getNetToughness(), 6);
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
            var spell = stack(p, card(p, build));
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
        assertEquals(foe.getLife(), 19);
        assertEquals(foe.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(foe.getCardsIn(ZoneType.Graveyard).getFirst().getName(), "Opt");
        var chaos = new InvocationBuild(Dread, false, false, null).with(Chaos, false);
        stack(p, card(p, chaos), foe);
        resolveTriggers(game);
        assertEquals(foe.getLife(), 20);
        assertEquals(foe.getCardsIn(ZoneType.Hand).size(), 1);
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
        assertEquals(bear.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(wurm.getCounters(CounterEnumType.M1M1), 3);
        assertTrue(bear.hasKeyword(Keyword.HEXPROOF));
        game.getEndOfTurn().executeUntil();
        assertFalse(bear.hasKeyword(Keyword.HEXPROOF));
        assertEquals(bear.getNetPower(), 4);
        assertEquals(wurm.getNetPower(), 3);
    }
}
