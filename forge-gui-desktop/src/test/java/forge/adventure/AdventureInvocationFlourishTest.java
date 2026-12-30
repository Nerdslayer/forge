package forge.adventure;

import forge.adventure.champion.*;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;
import forge.deck.Deck;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static forge.adventure.champion.InvocationCore.*;
import static forge.adventure.champion.InvocationModifier.*;
import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

public class AdventureInvocationFlourishTest extends ChampionGameTestBase {
    private static InvocationBuild build(InvocationCore core, InvocationModifier part) {
        return new InvocationBuild(core, false, true, null).with(part, true);
    }

    private static void cast(Player player, InvocationBuild build, Card... targets) {
        var card = Card.fromPaperCard(build.card(), player);
        player.getZone(ZoneType.Hand).add(card);
        castSpell(player, card, targets);
    }

    @Test
    public void everyRankAddsItsPrintedCostAndEffectWithoutTakingAnotherSlot() {
        var effects = new HashSet<String>();
        for (var part : FLOURISHES) {
            assertEquals(part.depth(), 1 + part.parents().stream()
                    .map(part::parent).mapToInt(InvocationModifier::depth).max().orElse(0));
            assertFalse(part.stage().isBlank());
            for (boolean rank : List.of(false, true)) {
                assertTrue(effects.add(part.description(rank)), part.name());
                for (var core : InvocationCore.values()) {
                    var original = build(core, Glimpse).with(GrandScale, false).with(Amplify, true);
                    var spell = original.with(part, rank);
                    assertSame(spell.part(Slot.Flourish), part);
                    assertEquals(spell.modifiers().size(), 3);
                    assertEquals(spell.magnitude(), original.magnitude() + part.adjustment(rank));
                    var card = spell.card();
                    var face = card.getMainFace();
                    int cost = original.card().getMainFace().getManaCost().getCMC() + part.generic(rank) + part.colored(rank).length();
                    assertEquals(face.getManaCost().getCMC(), cost, spell.toString());
                    assertEquals(face.getManaCost().toString(), spell.cost(spell.instant()));
                    assertFalse(face.getOracleText().contains("M ("));
                    assertFalse(face.getOracleText().contains("CARDNAME"));
                    assertEquals(spell.without(part), original.without(Glimpse));
                }
            }
        }
    }

    @Test
    public void progressIsSharedButDecksRetainIndependentRanksAndOtherSlots() {
        var forge = new Soulforge();
        var progress = forge.progress();
        var buyer = mock(AdventurePlayer.class);
        when(buyer.getShards()).thenReturn(100);
        var first = new Deck("Clues");
        var second = new Deck("Life");
        var original = new InvocationBuild(Growth, true, false, "Fresh Start").with(Split, false).with(Amplify, false);
        var clues = original.with(Evidence, false);
        var life = original.with(Grace, false);
        assertFalse(forge.equipInvocation(first, clues));
        progress.record(Map.of(Feat.NONCREATURE, Evidence.target(), Feat.LIFE, Grace.target()));
        assertTrue(forge.equipInvocation(first, clues));
        assertTrue(forge.equipInvocation(second, life));
        assertFalse(forge.equipInvocation(first, clues.with(Evidence, true)));
        progress.track(Evidence);
        progress.record(Map.of(Feat.ARTIFACT_TOKEN, Evidence.goal()));
        var data = new SaveFileData();
        forge.save(data, List.of(first, second));
        forge.load(data, List.of(first, second));
        assertSame(progress.tracked(), Evidence);
        assertTrue(progress.master(buyer, Evidence));
        verify(buyer).takeShards(Evidence.masteryPrice());
        assertEquals(forge.invocation(first), clues);
        assertTrue(forge.equipInvocation(first, clues.with(Evidence, true)));
        forge.save(data, List.of(first, second));
        forge.load(data, List.of(first, second));
        assertEquals(forge.invocation(first), clues.with(Evidence, true));
        assertEquals(forge.invocation(second), life);
    }

    @Test
    public void aSplitSpellGetsOneRiderAndRealColorsAtBothSpeeds() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var spell = build(Spark, Insight).with(Split, true);
        assertEquals(spell.cost(false), "{U}{U}{R}");
        assertEquals(spell.cost(true), "{1}{U}{U}{R}");
        assertEquals(spell.withCore(ArcaneBolt, true).cost(true), "{1}{U}{U}{U}{R}");
        assertEquals(spell.magnitudeCalculation(), "M = 3 - 1 + 0 (2)");
        var foe = p.getSingleOpponent();
        addCardsToLibrary(p, 5);
        var first = addCard("Ornithopter", foe);
        var second = addCard("Ornithopter", foe);
        cast(p, spell, first, second);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertEquals(foe.getCardsIn(ZoneType.Graveyard).size(), 2);
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.BLUE_MAGIC).intValue(), 1);
        assertEquals(earned.get(Feat.RED_MAGIC).intValue(), 1);
        assertFalse(earned.containsKey(Feat.PAIR_UR));
    }

    @Test
    public void zeroDamageDropsTheTargetButStillCreatesTheArtifactAndAwardsOnlyItsOwnCredit() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        for (var part : List.of(Evidence, Spoils, Provisions)) {
            var spell = new InvocationBuild(Spark, false, false, null).with(Split, false).with(part, false);
            assertEquals(spell.magnitude(), part == Provisions ? -1 : 0);
            assertFalse(spell.card().getMainFace().getOracleText().contains("target"));
            cast(p, spell);
        }
        assertEquals(p.getCardsIn(ZoneType.Battlefield).size(), 3);
        for (var token : p.getCardsIn(ZoneType.Battlefield)) {
            assertTrue(token.isArtifact() && token.isToken());
            assertEquals(token.isTapped(), token.getType().hasSubtype("Treasure"));
        }
        var earned = settle(game, battle);
        assertEquals(earned.get(Feat.ARTIFACT_TOKEN).intValue(), 3);
        assertFalse(earned.containsKey(Feat.TOKEN));
    }

    @Test
    public void laterStepsSeeTheBoardAfterTheCoreResolves() {
        var p = initAndCreateGame().getPlayers().get(1);
        cast(p, build(Muster, EchoingLife));
        assertEquals(p.getCreaturesInPlay().size(), 3);
        cast(p, build(Muster, WarDrums));
        assertEquals(p.getCreaturesInPlay().size(), 5);
        for (var creature : p.getCreaturesInPlay()) assertTrue(creature.hasKeyword(Keyword.HASTE));
        cast(p, build(Judgment, Pallbearer).with(Pallbearer, false));
        assertEquals(p.getCreaturesInPlay().size(), 1);
        var token = p.getCreaturesInPlay().getFirst();
        assertTrue(token.getType().hasSubtype("Zombie"));
        assertTrue(token.isTapped());
        cast(p, build(Judgment, Pallbearer));
        assertFalse(p.getCreaturesInPlay().getFirst().isTapped());
    }

    @Test
    public void stateBasedActionsWaitUntilBothStepsFinish() {
        var p = initAndCreateGame().getPlayers().get(1);
        var ally = addCard("Centaur Courser", p);
        var enemy = addCard("Centaur Courser", p.getSingleOpponent());
        // On mastered Plague, Base Standard makes the sweep -3/-3 and grants our team +1/+1.
        // There is no state-based action check or opportunity to respond between them.
        cast(p, new InvocationBuild(Plague, false, true, null).with(Standard, false));
        assertTrue(ally.isInPlay());
        assertEquals(ally.getNetToughness(), 1);
        assertFalse(enemy.isInPlay());
    }

    @Test
    public void opposingEffectsStaySeparateFromShapedTargetsAndTheOriginalController() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var ally = addCard("Llanowar Elves", p);
        addCard("Llanowar Elves", foe);
        var bear = addCard("Runeclaw Bear", foe);
        cast(p, build(Healing, Crossfire), ally);
        assertEquals(foe.getCreaturesInPlay().size(), 1);
        assertEquals(bear.getDamage(), 1);
        assertEquals(ally.getDamage(), 0);
        cast(p, build(Growth, Cinders).with(Split, true), ally, bear);
        assertEquals(foe.getLife(), 18);
        assertEquals(p.getLife(), 24);
        assertEquals(bear.getDamage(), 1);
    }

    @Test
    public void proliferateSeesTheNewCountersAndTheOpponentsExistingPoison() {
        var p = initAndCreateGame().getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var bear = addCard("Runeclaw Bear", p);
        cast(p, build(Healing, Virulence), bear);
        assertEquals(foe.getPoisonCounters(), 1);
        cast(p, build(Growth, Propagation).with(Lasting, true), bear);
        assertEquals(bear.getCounters(CounterEnumType.P1P1), 4);
        assertEquals(foe.getPoisonCounters(), 2);
    }

    @Test
    public void flashpointKeepsBothPlayPermissionsAndDoesNotShareCardsWithAnOpponent() {
        var p = initAndCreateGame().getPlayers().get(1);
        addCardsToLibrary(p, 5);
        cast(p, build(Impulse, Flashpoint));
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 3);
        for (var card : p.getCardsIn(ZoneType.Exile)) {
            assertEquals(card.mayPlay(p).size(), 1);
            assertTrue(card.mayPlay(p.getSingleOpponent()).isEmpty());
        }
    }
}
