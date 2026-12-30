package forge.adventure;

import com.google.common.collect.HashMultimap;
import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.game.Game;
import forge.game.GameEntity;
import forge.game.GameEntityCounterTable;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CardDamageTable;
import forge.game.combat.CombatUtil;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventBlockersDeclared;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static org.testng.Assert.*;

public class AdventureChampionLegsTest extends ChampionGameTestBase {
    @Test
    public void movementRespectsDefenderPowerAndTheBlockersAbilities() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        Card wall = play(p, baseBuild("Wall"));
        Card ram = play(p, baseBuild("Wall", "Battering Ram"));
        Card siege = play(p, baseBuild("Wall", "Siege Engine"));
        assertFalse(CombatUtil.canAttackNextTurn(wall, opponent));
        for (Card attacker : List.of(ram, siege)) {
            assertTrue(attacker.hasKeyword(Keyword.DEFENDER));
            assertTrue(CombatUtil.canAttackNextTurn(attacker, opponent));
        }
        assertEquals(ram.getNetCombatDamage(), 1);
        assertEquals(siege.getNetCombatDamage(), 5);
        Card small = addCard("Llanowar Elves", opponent);
        Card bear = addCard("Runeclaw Bear", opponent);
        Card reach = addCard("Giant Spider", opponent);
        Card flyer = addCard("Storm Crow", opponent);
        Card stride = play(p, baseBuild("Construct", "Surefooted"));
        assertFalse(CombatUtil.canBlock(stride, small));
        assertTrue(CombatUtil.canBlock(stride, bear));
        Card vault = play(p, baseBuild("Vault"));
        assertFalse(CombatUtil.canBlock(vault, reach));
        assertTrue(CombatUtil.canBlock(vault, flyer));
        Card phantom = play(p, baseBuild("Phantom Steps"));
        assertFalse(CombatUtil.canBlock(phantom, flyer));
        assertFalse(CombatUtil.canBlock(bear, phantom));
        assertTrue(CombatUtil.canBlock(bear, play(p, baseBuild("Ghostwalk"))));
    }

    @Test
    public void changingTerrainAndCombatRulesAreLiveOnTheBattlefield() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card slow = play(p, baseBuild("Lumbering"));
        Card runner = play(p, baseBuild("Jackrabbit"));
        Card roots = play(p, baseBuild("Deep Roots"));
        assertEquals(roots.getNetPower(), 1);
        assertEquals(runner.getNetPower(), 1);
        for (int i = 1; i <= 4; i++) {
            Card land = addCardToZone("Forest", p, ZoneType.Hand);
            game.getAction().moveToPlay(land, null, AbilityKey.newMap());
            resolveTriggers(game);
            assertEquals(CombatUtil.canAttackNextTurn(slow, p.getSingleOpponent()), i == 4);
            assertEquals(runner.getNetPower(), 1 + 2 * i);
            assertTrue(runner.hasKeyword(Keyword.FIRST_STRIKE));
        }
        for (int i = 1; i <= 3; i++) {
            game.getAction().moveToGraveyard(p.getLandsInPlay().get(0), null);
            resolveTriggers(game);
            assertEquals(roots.getNetPower(), i == 3 ? 3 : 1);
        }
        assertFalse(CombatUtil.canAttackNextTurn(slow, p.getSingleOpponent()));
        assertEquals(play(p, baseBuild("Sentinel")).canBlockAdditional(), 1);
        assertTrue(play(p, baseBuild("Last Stand")).canBlockAny());
        assertTrue(play(p, baseBuild("Sluggish")).isTapped());
    }

    @Test
    public void landPlayPermissionAndExploringAreDifferentFromRamp() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 12);
        Card walker = play(p, baseBuild("Horizon Walker"));
        Card top = p.getCardsIn(ZoneType.Library).get(0);
        assertEquals(p.getMaxLandPlays(), 2);
        assertTrue(top.mayPlayerLook(p));
        assertFalse(top.mayPlay(p).isEmpty());
        assertTrue(top.mayPlay(p.getSingleOpponent()).isEmpty());
        game.getAction().moveToGraveyard(walker, null);
        resolveTriggers(game);
        assertTrue(top.mayPlay(p).isEmpty());
        assertEquals(p.getMaxLandPlays(), 1);
        play(p, baseBuild("Wayfarer"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        play(p, baseBuild("Trail Reader", "Two Heads"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 5);
        assertTrue(p.getLandsInPlay().isEmpty());
    }

    @Test
    public void attackTriggersCheckTheIndividualAttackerAndSoloCondition() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card ally = addCard("Runeclaw Bear", p);
        Card vanguard = play(p, baseBuild("Vanguard"));
        attack(vanguard, ally);
        assertEquals(vanguard.getNetPower(), 1);
        attack(vanguard);
        assertEquals(vanguard.getNetPower(), 3);
        assertEquals(ally.getNetPower(), 2);
        Card solo = play(p, baseBuild("Breakaway"));
        attack(solo, ally);
        assertFalse(solo.hasKeyword(Keyword.DOUBLE_STRIKE));
        attack(solo);
        assertTrue(solo.hasKeyword(Keyword.DOUBLE_STRIKE));
        Player opp = p.getSingleOpponent();
        int life = opp.getLife();
        attack(play(p, baseBuild("Cinder Trail")), ally);
        assertEquals(opp.getLife(), life - 1);
        addCardsToLibrary(p, 4);
        attack(play(p, baseBuild("Expedition")));
        assertEquals(p.getLandsInPlay().size(), 1);
        assertTrue(p.getLandsInPlay().get(0).isTapped());
        attack(play(p, baseBuild("Roadside Raid")));
        Card exiled = p.getCardsIn(ZoneType.Exile).getFirst();
        assertFalse(exiled.mayPlay(p).isEmpty());
        assertTrue(exiled.mayPlay(opp).isEmpty());
    }

    @Test
    public void aSecondCombatRequiresTheFirstAttackAndNoOtherAttackers() {
        for (boolean alone : List.of(false, true)) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, p);
            Card wind = play(p, baseBuild("Second Wind"));
            wind.setTapped(true);
            assertTrue(wind.hasKeyword(Keyword.HASTE));
            if (alone) {
                attack(wind);
            } else {
                attack(wind, addCard("Runeclaw Bear", p));
                // A subsequent attack alone is no longer the first attack of the turn.
                attack(wind);
            }
            assertEquals(wind.isTapped(), !alone);
            assertEquals(game.getPhaseHandler().hasExtraPhaseAfter(PhaseType.COMBAT_END, PhaseType.COMBAT_BEGIN), alone);
        }
    }

    private static void hit(Card source, GameEntity target, int amount, boolean combat) {
        Game game = source.getGame();
        var damage = new CardDamageTable();
        damage.put(source, target, amount);
        game.getAction().dealDamage(combat, damage, new CardDamageTable(), new GameEntityCounterTable(), null);
        resolveTriggers(game);
    }

    @Test
    public void preventionCountsOnlyThePreventingPlayersActualShareAcrossHits() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var opponent = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var dawn = play(p, baseBuild("Dawnlight"));
        var enemy = play(opponent, baseBuild("Human", "Stone Stance"));
        hit(dawn, enemy, 5, true);
        hit(enemy, dawn, 2, true);
        assertEquals(enemy.getDamage(), 0);
        assertEquals(dawn.getDamage(), 0);
        var angel = addCard("Guardian Seraph", p);
        int life = p.getLife();
        hit(enemy, p, 4, false);
        assertEquals(p.getLife(), life - 3);
        // A Fog also protects the opponent, but the caster still controls the prevention effect.
        castSpell(p, "Fog");
        int otherLife = opponent.getLife();
        hit(angel, opponent, 4, true);
        assertEquals(opponent.getLife(), otherLife);
        assertEquals(settle(game, battle).get(Feat.PREVENT), 2 + 1 + 4);
    }

    @Test
    public void preventionDoesNotCountUnusedShieldsOrUnpreventableDamage() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var beast = addCard("Questing Beast", p.getSingleOpponent());
        castSpell(p, "Fog");
        int life = p.getLife();
        hit(beast, p, 4, true);
        assertEquals(p.getLife(), life - 4);
        assertFalse(settle(game, battle).containsKey(Feat.PREVENT));
    }

    @Test
    public void contactRewardsNeedTheCorrectDamageSourceAndRecipient() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        addCardsToLibrary(p, 8);
        Card spy = play(p, baseBuild("Deep Cover"));
        Card guard = play(p, baseBuild("Brace"));
        int life = p.getLife();
        hit(spy, opponent, 2, false);
        assertTrue(p.getCardsIn(ZoneType.Hand).isEmpty());
        hit(spy, opponent, 2, true);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        Card bear = addCard("Runeclaw Bear", opponent);
        hit(bear, guard, 1, false);
        assertEquals(p.getLife(), life);
        hit(bear, guard, 1, true);
        assertEquals(p.getLife(), life + 1);
        hit(play(p, baseBuild("Cutpurse")), opponent, 1, true);
        assertTrue(p.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getType().hasSubtype("Treasure")));
    }

    @Test
    public void onlyCorrespondingGameEventsAdvanceMovementGoals() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        Card p1 = addCard("Runeclaw Bear", p);
        Card p2 = addCard("Giant Spider", p);
        Card big = addCard("Craw Wurm", opponent);
        var attackers = HashMultimap.<GameEntity, Card>create();
        attackers.put(opponent, p1);
        game.fireEvent(new GameEventAttackersDeclared(p, attackers));
        attackers.put(opponent, p2);
        game.fireEvent(new GameEventAttackersDeclared(p, attackers));
        var pair = HashMultimap.<Card, Card>create();
        pair.put(big, p2);
        Card otherAttacker = addCard("Runeclaw Bear", opponent);
        pair.put(otherAttacker, big);
        game.fireEvent(new GameEventBlockersDeclared(p, Map.of(p, pair)));
        game.fireEvent(new GameEventPlayerDamaged(opponent.getView(), p1.getView(), 2, true, false));
        game.fireEvent(new GameEventPlayerDamaged(opponent.getView(), p2.getView(), 2, false, false));
        game.fireEvent(new GameEventPlayerDamaged(p.getView(), big.getView(), 6, true, false));
        for (Player who : List.of(p, opponent)) {
            for (String name : List.of("Forest", "Forest", "Evolving Wilds"))
                game.getAction().moveToPlay(addCardToZone(name, who, ZoneType.Hand), null, AbilityKey.newMap());
        }
        var counts = settle(game, battle);
        assertEquals(counts.get(Feat.ALONE), 1);
        assertEquals(counts.get(Feat.BLOCK), 1);
        assertEquals(counts.get(Feat.TOUGH_BLOCK), 1);
        assertEquals(counts.get(Feat.SMALL_HIT), 1);
        assertEquals(counts.get(Feat.NONBASIC), 1);
        assertEquals(counts.get(Feat.SECOND_LAND), 1);
    }

    @Test
    public void phasingSkipsEnterTriggersWhileVanishingRepeatsThem() {
        for (String legs : List.of("Sidestep", "Vanishing")) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            addCardsToLibrary(p, 6);
            Card creature = play(p, baseBuild("Construct", "Researcher", legs));
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
            var sa = creature.getNonManaAbilities().stream().filter(a -> a.isActivatedAbility()).findFirst().orElseThrow();
            sa.setActivatingPlayer(p);
            game.getStack().add(sa);
            resolveTriggers(game);
            if ("Sidestep".equals(legs)) {
                assertTrue(creature.isPhasedOut());
                assertTrue(p.getCardsIn(ZoneType.Exile).isEmpty());
                creature.phase(false);
                assertFalse(creature.isPhasedOut());
                assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
            } else {
                assertEquals(p.getCardsIn(ZoneType.Exile).size(), 1);
                game.getPhaseHandler().devAdvanceToPhase(PhaseType.END_OF_TURN, () -> resolveTriggers(game));
                resolveTriggers(game);
                assertEquals(p.getCardsIn(ZoneType.Exile).size(), 0);
                assertEquals(p.getCreaturesInPlay().size(), 1);
                assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
            }
        }
    }

    @Test
    public void aHitCanReturnCardsAndOnlyStealFromTheDamagedPlayersGraveyard() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        addCardToZone("Colossal Dreadmaw", p, ZoneType.Graveyard);
        addCardToZone("Runeclaw Bear", opponent, ZoneType.Graveyard);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        Card thief = play(p, baseBuild("Body Snatcher"));
        hit(thief, opponent, 2, true);
        assertTrue(p.getCreaturesInPlay().anyMatch(c -> c.getName().equals("Runeclaw Bear")));
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
        Card scavenger = play(p, baseBuild("Grave Robber"));
        hit(scavenger, opponent, 2, true);
        assertEquals(p.getCardsIn(ZoneType.Hand).getFirst().getName(), "Colossal Dreadmaw");
        Card returning = play(p, baseBuild("Riptide"));
        addCard("Craw Wurm", opponent);
        hit(returning, opponent, 1, true);
        assertEquals(opponent.getCreaturesInPlay().size(), 0);
        assertEquals(opponent.getCardsIn(ZoneType.Hand).getFirst().getName(), "Craw Wurm");
        var feats = settle(game, battle);
        assertEquals(feats.get(Feat.REANIMATE), 1);
        assertFalse(feats.containsKey(Feat.REVIVE));
        assertEquals(feats.get(Feat.RECOVER), 1);
    }

    @Test
    public void timingPartsInteractWithNoncreatureCastsAndTargets() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        Card dodger = play(p, baseBuild("Dodge"));
        dodger.setTapped(true);
        castSpell(p, "Llanowar Elves");
        assertTrue(dodger.isTapped());
        castSpell(p, "Dark Ritual");
        assertFalse(dodger.isTapped());
        Card runner = play(p, baseBuild("Outrun"));
        Card blocker = addCard("Craw Wurm", opponent);
        assertTrue(CombatUtil.canBlock(runner, blocker));
        attack(runner);
        assertFalse(CombatUtil.canBlock(runner, blocker));
        Card restless = play(p, baseBuild("Skipstep"));
        game.getPhaseHandler().devAdvanceToPhase(PhaseType.END_OF_TURN, () -> resolveTriggers(game));
        resolveTriggers(game);
        assertTrue(p.getCardsIn(ZoneType.Hand).anyMatch(c -> c.getId() == restless.getId()));
    }

    @Test
    public void returningACompanionReusesItsEnterAbilityOnlyWhenItReenters() {
        for (String part : List.of("Rescue", "Flickerstep")) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            addCardsToLibrary(p, 8);
            Card ally = addCard("Wall of Omens", p);
            Card visitor = play(p, baseBuild("Construct", part));
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1, part);
            if (part.equals("Rescue")) {
                assertTrue(p.getCardsIn(ZoneType.Hand).getFirst().isCreature());
                assertEquals(p.getCreaturesInPlay().size(), 1);
            } else {
                assertTrue(p.getCardsIn(ZoneType.Hand).getFirst().isLand());
                assertEquals(p.getCreaturesInPlay().size(), 2);
                assertNotSame(game.getCardState(ally), ally);
                assertTrue(p.getCardsIn(ZoneType.Exile).isEmpty());
                assertFalse(visitor.getRemembered().iterator().hasNext());
            }
        }
    }

    @Test
    public void replayAndBlinkActionsCountOnlyTheirOwnZoneTransitions() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), opponent = p.getSingleOpponent();
        ChampionBattle battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        for (Player who : List.of(p, opponent)) {
            var exile = addCardToZone("Runeclaw Bear", who, ZoneType.Exile);
            var creature = game.getAction().moveToPlay(exile, null, AbilityKey.newMap());
            game.getAction().moveToHand(creature, null);
            var land = addCardToZone("Forest", who, ZoneType.Exile);
            game.getAction().moveToHand(game.getAction().moveToPlay(land, null, AbilityKey.newMap()), null);
            game.getAction().moveToHand(addCardToZone("Giant Spider", who, ZoneType.Library), null);
        }
        var counts = settle(game, battle);
        assertEquals(counts.get(Feat.FROM_EXILE), 1);
        assertEquals(counts.get(Feat.RECALL), 1);
        assertEquals(counts.get(Feat.BOUNCE), 2);
    }
}
