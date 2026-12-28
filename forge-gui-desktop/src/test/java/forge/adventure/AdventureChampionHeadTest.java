package forge.adventure;

import com.google.common.collect.HashMultimap;
import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.Feat;
import forge.game.Game;
import forge.game.GameEntity;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.*;

public class AdventureChampionHeadTest extends ChampionGameTestBase {
    @Test
    public void crownedAddsARealSupertypeInBothFormsWithoutChangingTheUnderlyingBody() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        var soldier = baseBuild("Soldier");
        for (boolean mastered : new boolean[] {false, true}) {
            var build = soldier.with(named("Crowned"), mastered);
            Card card = Card.fromPaperCard(build.card(), p);
            assertTrue(card.getType().isLegendary());
            assertTrue(card.isHistoric());
            assertTrue(card.getType().hasCreatureType("Soldier"));
            assertFalse(card.getType().hasCreatureType("Legendary"));
            assertEquals(card.getNetPower(), 3);
            assertEquals(card.getNetToughness(), 3);
            assertEquals(card.getCMC(), mastered ? 2 : 3);
        }
        Card ordinary = Card.fromPaperCard(soldier.card(), p);
        assertFalse(ordinary.isHistoric());
        assertEquals(ordinary.getNetPower(), 2);
        Card first = play(p, soldier.with(named("Crowned"), true));
        assertTrue(first.hasKeyword(Keyword.VIGILANCE));
        play(p, baseBuild("Construct", "Crowned"));
        assertEquals(p.getCreaturesInPlay().size(), 1, "The legend rule uses the Champion name across bodies");
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
    }

    @Test
    public void royalGuardAndHistoricTriggersRecognizeCrownedAndDistinguishNonlegendaryArtifacts() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 8);
        Card guard = play(p, baseBuild("Construct", "Royal Guard"));
        play(p, baseBuild("Human", "Court Historian"));
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        Card card = Card.fromPaperCard(baseBuild("Merfolk", "Crowned").card(), p);
        p.getZone(ZoneType.Hand).add(card);
        castSpell(p, card);
        castSpell(p, "Bonesplitter");
        castSpell(p, "Runeclaw Bear");
        castSpell(p, "Soul Warden");
        castSpell(p.getSingleOpponent(), "Isamaru, Hound of Konda");
        Card king = p.getCreaturesInPlay().stream().filter(c -> c.getType().isLegendary()).findFirst().orElseThrow();
        assertEquals(king.getNetPower(), 5);
        assertEquals(king.getNetToughness(), 4);
        assertTrue(king.hasKeyword(Keyword.VIGILANCE));
        assertEquals(guard.getNetPower(), 2);
        assertEquals(p.getSingleOpponent().getCreaturesInPlay().get(0).getNetPower(), 2);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        var attackers = HashMultimap.<GameEntity, Card>create();
        for (Card c : p.getCreaturesInPlay()) attackers.put(p.getSingleOpponent(), c);
        game.fireEvent(new GameEventAttackersDeclared(p, attackers));
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.LEGEND), 1);
        assertEquals(scores.get(Feat.LEGEND_ATTACK), 1);
        assertEquals(scores.get(Feat.HISTORIC), 2);
        assertEquals(scores.get(Feat.CLERIC), 1);
        assertEquals(scores.get(Feat.SECOND_SPELL), 1);
        assertEquals(scores.get(Feat.SECOND_CREATURE), 1);
        assertEquals(scores.get(Feat.SMALL_SQUAD), 1);
    }

    @Test
    public void spellDiscountsShareOnlyGenericManaAndUseTheCorrectSpellFamilies() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        play(p, baseBuild("Construct", "Chronicler"));
        play(p, baseBuild("Merfolk", "Spell Theory"));
        assertEquals(payable(p, "Thalia, Guardian of Thraben"), 1);
        assertEquals(payable(p, "The Birth of Meletis"), 1);
        assertEquals(payable(p, "Bonesplitter"), 0);
        assertEquals(payable(p, "Divination"), 2);
        assertEquals(payable(p, "Impulse"), 1);
        assertEquals(payable(p, "Runeclaw Bear"), 2);
        assertEquals(payable(p.getSingleOpponent(), "Divination"), 3);
        play(p, baseBuild("Elf", "Herdspeaker"));
        assertEquals(payable(p, "Runeclaw Bear"), 1);
        assertEquals(payable(p, "Leatherback Baloth"), 3);
        assertEquals(payable(p, "Myr Retriever"), 0);
    }

    private static void declare(Card source, Card... allies) {
        var p = source.getController();
        Game game = p.getGame();
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, p, false);
        Combat combat = new Combat(p);
        game.getPhaseHandler().setCombat(combat);
        combat.addAttacker(source, p.getSingleOpponent());
        for (Card ally : allies) combat.addAttacker(ally, p.getSingleOpponent());
        game.getStack().freezeStack(null);
        CombatUtil.checkDeclaredAttacker(game, source, combat, true);
        game.getStack().unfreezeStack();
    }

    @Test
    public void threeAttackersAreCheckedAtDeclarationAndProtectionIncludesReserves() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        Card shout = play(p, baseBuild("Goblin", "Battle Shout"));
        Card phalanx = play(p, baseBuild("Soldier", "Phalanx"));
        Card ally = addCard("Runeclaw Bear", p);
        Card reserve = addCard("Savannah Lions", p);
        int life = enemy.getLife();
        declare(shout, ally);
        resolveTriggers(game);
        assertEquals(enemy.getLife(), life);
        declare(shout, ally, phalanx);
        game.getAction().moveToGraveyard(ally, null);
        resolveTriggers(game);
        assertEquals(enemy.getLife(), life - 3);
        Card recruit = addCard("Runeclaw Bear", p);
        declare(phalanx, shout, recruit);
        resolveTriggers(game);
        assertTrue(phalanx.hasKeyword(Keyword.INDESTRUCTIBLE));
        assertTrue(reserve.hasKeyword(Keyword.INDESTRUCTIBLE));
    }

    @Test
    public void secondDrawAndDiscardTriggersArePerTurnAndPerPlayer() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 8);
        addCardsToLibrary(enemy, 12);
        play(p, baseBuild("Zombie", "Tormentor"));
        play(p, baseBuild("Merfolk", "Dreamweaver"));
        play(p, baseBuild("Human", "Whispering Mask"));
        play(p, baseBuild("Bird", "Mind Tide"));
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        int life = enemy.getLife();
        enemy.drawCards(2);
        resolveTriggers(game);
        assertEquals(enemy.getCardsIn(ZoneType.Hand).size(), 2);
        p.drawCards(3);
        resolveTriggers(game);
        assertEquals(enemy.getLife(), life - 2);
        assertEquals(enemy.getCardsIn(ZoneType.Hand).size(), 1);
        assertEquals(p.getCreaturesInPlay().stream().filter(c -> c.isToken() && c.hasKeyword(Keyword.FLYING)).count(), 1L);
        assertEquals(enemy.getCardsIn(ZoneType.Library).size(), 4);
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.SECOND_DRAW), 1);
        assertEquals(scores.get(Feat.FOE_HAND_LOSS), 1);
        assertEquals(scores.get(Feat.MILL), 6);
        assertFalse(scores.containsKey(Feat.SELF_MILL));
        assertFalse(scores.containsKey(Feat.HAND_LOSS));
    }

    @Test
    public void impulsePermissionSurvivesRemovalAndOnlyPlayingASpellFromExileDealsDamage() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p, false);
        addCardToZone("Runeclaw Bear", p, ZoneType.Library);
        addCardToZone("Savannah Lions", p, ZoneType.Library);
        play(p, baseBuild("Goblin", "Wild Magic"));
        Card source = play(p, baseBuild("Merfolk", "Flash of Insight"));
        game.getAction().moveToGraveyard(source, null);
        Card attacker = play(p, baseBuild("Soldier", "Daredevil"));
        attack(attacker);
        assertEquals(p.getCardsIn(ZoneType.Exile).size(), 2);
        for (Card card : p.getCardsIn(ZoneType.Exile)) {
            assertFalse(card.mayPlay(p).isEmpty());
            assertTrue(card.mayPlay(enemy).isEmpty());
        }
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        int life = enemy.getLife();
        castSpell(p, "Runeclaw Bear");
        assertEquals(enemy.getLife(), life);
        castSpell(p, p.getCardsIn(ZoneType.Exile).get(0));
        assertEquals(enemy.getLife(), life - 2);
        assertEquals(settle(game, battle).get(Feat.EXILE_CAST), 1);
        // Exercise the same end-of-turn queues the phase handler uses at cleanup.
        var end = game.getEndOfTurn();
        Card remaining = p.getCardsIn(ZoneType.Exile).get(0);
        end.executeUntilEndOfPhase(p);
        end.registerUntilEndCommand(p);
        end.executeUntilEndOfPhase(enemy);
        resolveTriggers(game);
        assertFalse(remaining.mayPlay(p).isEmpty());
        end.executeUntilEndOfPhase(p);
        resolveTriggers(game);
        assertTrue(remaining.mayPlay(p).isEmpty());
    }

    @Test
    public void castAndEntryPayoffsHaveDifferentTimingAndPowerThresholds() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 12);
        play(p, baseBuild("Human", "Beast Tamer"));
        play(p, baseBuild("Elf", "Voice of the Wild"));
        play(p, baseBuild("Goblin", "Fire Juggler"));
        Card rack = play(p, baseBuild("Construct", "Great Rack"));
        assertEquals(rack.getNetPower(), 5);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1, "Beast Tamer checks power after continuous effects");
        int life = enemy.getLife();
        castSpell(p, "Runeclaw Bear");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        castSpell(p, "Centaur Courser");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 4);
        castSpell(p, "Bonesplitter");
        assertEquals(enemy.getLife(), life - 2);
        assertEquals(rack.getNetToughness(), 7);
        castSpell(enemy, "Craw Wurm");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 4);
        play(p, baseBuild("Beast", "Instinct"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 5);
    }

    @Test
    public void lifeEventsAndLifePointsHaveDifferentUsesAndTheChoirWorksOnEitherTurn() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        Card choir = play(p, baseBuild("Human", "Choirmaster"));
        Card fervent = play(p, baseBuild("Soldier", "Fervent"));
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        p.gainLife(4, choir, null);
        enemy.gainLife(5, choir, null);
        phase(p, PhaseType.END_OF_TURN);
        assertEquals(p.getCreaturesInPlay().size(), 2);
        p.setLifeGainedThisTurn(0);
        p.gainLife(5, choir, null);
        phase(enemy, PhaseType.END_OF_TURN);
        assertEquals(fervent.getCounters(CounterEnumType.P1P1), 2);
        var angel = p.getCreaturesInPlay().stream().filter(Card::isToken).findFirst().orElseThrow();
        assertTrue(angel.hasKeyword(Keyword.FLYING));
        assertTrue(angel.hasKeyword(Keyword.VIGILANCE));
        assertEquals(angel.getNetPower(), 4);
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.HEAL), 2);
        assertEquals(scores.get(Feat.LIFE), 9);
    }

    @Test
    public void teamHitsCountDistinctCreaturesAndResetBetweenTurns() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        Card a = addCard("Runeclaw Bear", p), b = addCard("Goblin Guide", p);
        Card c = addCard("Savannah Lions", p), d = addCard("Craw Wurm", p);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var phases = game.getPhaseHandler();
        for (int turn = 1; turn <= 3; turn++) {
            phases.devModeSet(PhaseType.COMBAT_DAMAGE, p, false, turn);
            for (Card source : new Card[] {a, a, b, b, c, d}) {
                game.fireEvent(new GameEventPlayerDamaged(enemy.getView(), source.getView(), 2,
                        turn != 2 || source == a || source == b, false));
            }
        }
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.TEAM_HIT), 2);
        assertEquals(scores.get(Feat.HIT), 32);
        assertEquals(scores.get(Feat.BURN), 4);
    }

    @Test
    public void fieldCaptainRecruitsAnAttackingSoldierThatImmediatelyBenefitsFromAnthems() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card sergeant = play(p, baseBuild("Soldier", "Standard Bearer"));
        Card captain = play(p, baseBuild("Soldier", "Field Captain"));
        Card drums = play(p, baseBuild("Goblin", "War Drums"));
        Card herald = play(p, baseBuild("Zombie", "Plague Herald"));
        Card alpha = play(p, baseBuild("Elf", "Thunderhorn"));
        assertEquals(sergeant.getNetPower(), 2);
        assertTrue(drums.hasKeyword(Keyword.HASTE));
        assertTrue(alpha.hasKeyword(Keyword.TRAMPLE));
        assertFalse(herald.hasKeyword(Keyword.TOXIC));
        declare(captain);
        resolveTriggers(game);
        Card soldier = p.getCreaturesInPlay().stream().filter(Card::isToken).findFirst().orElseThrow();
        assertTrue(soldier.isTapped());
        assertTrue(game.getPhaseHandler().getCombat().isAttacking(soldier));
        assertTrue(soldier.hasKeyword(Keyword.HASTE));
        assertTrue(soldier.hasKeyword(Keyword.TRAMPLE));
        assertTrue(soldier.hasKeyword(Keyword.TOXIC));
        assertEquals(soldier.getNetPower(), 2);
        assertEquals(soldier.getNetToughness(), 2);
        game.getAction().moveToGraveyard(sergeant, null);
        resolveTriggers(game);
        assertEquals(soldier.getNetPower(), 1);
    }

    @Test
    public void alliesCountOnEntryButOnlyTheirControllerGetsUpkeepAndCombatTriggers() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 4);
        play(p, baseBuild("Goblin", "Rabble Rouser"));
        play(p, baseBuild("Zombie", "Midnight Counsel"));
        play(p, baseBuild("Goblin", "Thunder Chorus"));
        Card antlers = play(p, baseBuild("Elf", "Budding Antlers"));
        int life = p.getLife(), other = enemy.getLife();
        phase(enemy, PhaseType.UPKEEP);
        phase(enemy, PhaseType.COMBAT_BEGIN);
        assertEquals(p.getCreaturesInPlay().size(), 4);
        assertEquals(p.getLife(), life);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 0);
        phase(p, PhaseType.UPKEEP);
        assertEquals(p.getLife(), life - 1);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        phase(p, PhaseType.COMBAT_BEGIN);
        assertEquals(p.getCreaturesInPlay().size(), 5);
        assertEquals(antlers.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(enemy.getLife(), other - 1);
    }

    @Test
    public void spellsOnTheOpponentsTurnSeparateInstantSorceryAndNoncreaturePayoffs() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 12);
        Card watch = play(p, baseBuild("Human", "Watcher"));
        play(p, baseBuild("Goblin", "Flame Shaper"));
        play(p, baseBuild("Merfolk", "Spell Savant"));
        play(p, baseBuild("Elf", "Enchantress"));
        play(p, baseBuild("Goblin", "Spark Singer"));
        int life = enemy.getLife();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p, false);
        castSpell(p, "Glorious Anthem");
        assertEquals(watch.getCounters(CounterEnumType.P1P1), 0);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, enemy, false);
        castSpell(p, "Giant Growth", watch);
        castSpell(enemy, "Giant Growth", watch);
        assertEquals(watch.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(enemy.getLife(), life - 2);
        assertEquals(p.getCreaturesInPlay().stream().filter(Card::isToken).count(), 1L);
    }

    @Test
    public void graveyardLandPermissionAndCreatureProtectionRespectZoneTypeAndOwner() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        Card forest = addCardToZone("Forest", p, ZoneType.Graveyard);
        Card bear = addCardToZone("Runeclaw Bear", p, ZoneType.Graveyard);
        Card mountain = addCardToZone("Mountain", enemy, ZoneType.Graveyard);
        Card memory = play(p, baseBuild("Elf", "Ancestral Memory"));
        assertFalse(forest.mayPlay(p).isEmpty());
        assertTrue(bear.mayPlay(p).isEmpty());
        assertTrue(mountain.mayPlay(p).isEmpty());
        assertTrue(forest.mayPlay(enemy).isEmpty());
        game.getAction().moveToGraveyard(memory, null);
        Card warden = play(p, baseBuild("Elf", "Spell Warden"));
        assertTrue(forest.mayPlay(p).isEmpty());
        var counter = addCardToZone("Counterspell", enemy, ZoneType.Hand).getSpells().get(0);
        counter.setActivatingPlayer(enemy);
        var creature = addCardToZone("Runeclaw Bear", p, ZoneType.Hand).getSpells().get(0);
        creature.setActivatingPlayer(p);
        assertFalse(creature.isCounterableBy(counter));
        assertTrue(counter.isCounterableBy(creature));
        game.getAction().moveToGraveyard(warden, null);
        resolveTriggers(game);
        assertTrue(creature.isCounterableBy(counter));
    }

    @Test
    public void lookingAtCardsPuttingThemInHandAndDrawingThemAreDistinctEvents() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card creature = addCardToZone("Craw Wurm", p, ZoneType.Library);
        addCardsToLibrary(p, 10);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        play(p, baseBuild("Elf", "Keen Scent"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertEquals(p.getCardsIn(ZoneType.Hand).get(0).getName(), creature.getName());
        assertEquals(p.getNumDrawnThisTurn(), 0);
        play(p, baseBuild("Bird", "Deep Thought"));
        assertEquals(p.getNumDrawnThisTurn(), 1);
        Card dreamer = play(p, baseBuild("Merfolk", "Dreamweaver"));
        play(p, baseBuild("Zombie", "Blood Pact"));
        assertEquals(p.getNumDrawnThisTurn(), 3);
        assertEquals(p.getLife(), 18);
        assertEquals(p.getCreaturesInPlay().stream().filter(Card::isToken).count(), 1L);
        game.getAction().moveToGraveyard(dreamer, null);
        play(p, baseBuild("Human", "Night Watcher"));
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.SCRY), 1);
        assertEquals(scores.get(Feat.SURVEIL), 1);
        assertEquals(scores.get(Feat.SECOND_DRAW), 1);
        assertEquals(scores.get(Feat.EXTRA_DRAW), 2);
    }

    @Test
    public void discardAndRemovalHonorTargetingRestrictions() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardToZone("Craw Wurm", enemy, ZoneType.Hand);
        addCardToZone("Forest", enemy, ZoneType.Hand);
        addCardToZone("Lightning Bolt", enemy, ZoneType.Hand);
        Card safe = addCard("Centaur Courser", enemy);
        Card tapped = addCard("Runeclaw Bear", enemy);
        tapped.setTapped(true);
        Card friend = addCard("Savannah Lions", p);
        friend.setTapped(true);
        play(p, baseBuild("Zombie", "Interrogator"));
        assertEquals(enemy.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(enemy.getCardsIn(ZoneType.Graveyard).get(0).getName(), "Lightning Bolt");
        play(p, baseBuild("Merfolk", "Petrifying Gaze"));
        assertTrue(safe.isInPlay());
        assertTrue(friend.isInPlay());
        assertEquals(enemy.getCreaturesInPlay().size(), 1);
        play(p, baseBuild("Bird", "Mind Thief"));
        assertEquals(enemy.getCardsIn(ZoneType.Hand).size(), 1);
    }

    @Test
    public void spellbreakerEntersWithOrWithoutAnOpposingSpellOnTheStack() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        Card first = play(p, baseBuild("Merfolk", "Spellbreaker"));
        assertTrue(first.hasKeyword(Keyword.FLASH));
        Card threat = addCardToZone("Craw Wurm", enemy, ZoneType.Hand);
        var spell = threat.getSpells().get(0);
        spell.setActivatingPlayer(enemy);
        spell.setHostCard(game.getAction().moveToStack(threat, spell));
        game.getStack().add(spell);
        play(p, baseBuild("Bird", "Spellbreaker"));
        assertEquals(enemy.getCreaturesInPlay().size(), 0);
        assertEquals(enemy.getCardsIn(ZoneType.Graveyard).get(0).getName(), "Craw Wurm");
    }

    @Test
    public void formationHelpsOtherAttackersAndMentorTrainsJustOneSmallerAttacker() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card formation = play(p, baseBuild("Soldier", "Formation"));
        Card mentor = play(p, baseBuild("Soldier", "Drill Sergeant"));
        Card trainee = addCard("Llanowar Elves", p);
        Card reserve = addCard("Runeclaw Bear", p);
        declare(formation, trainee);
        resolveTriggers(game);
        assertEquals(trainee.getNetPower(), 2);
        assertEquals(trainee.getNetToughness(), 1);
        assertEquals(formation.getNetPower(), 2);
        assertEquals(reserve.getNetPower(), 2);
        declare(mentor, trainee);
        resolveTriggers(game);
        assertEquals(trainee.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(reserve.getCounters(CounterEnumType.P1P1), 0);
    }

    @Test
    public void dyingAllyDrainsOpponentsAndCanBeRecoveredButDoesNotReturnToPlay() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        play(p, baseBuild("Zombie", "Mourner"));
        Card doomed = play(p, baseBuild("Zombie", "Death Knell").renamed("Last Bell"));
        addCard("Craw Wurm", enemy);
        int life = p.getLife(), opposingLife = enemy.getLife();
        game.copyLastState();
        doomed.setDamage(doomed.getNetToughness());
        resolveTriggers(game);
        assertEquals(p.getLife(), life + 1);
        assertEquals(enemy.getLife(), opposingLife - 1);
        assertEquals(enemy.getCreaturesInPlay().size(), 0);
        play(p, baseBuild("Zombie", "Grave Memory"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
        assertEquals(p.getCardsIn(ZoneType.Hand).get(0).getName(), "Last Bell");
        assertEquals(p.getCreaturesInPlay().size(), 2);
    }

    @Test
    public void rummagingAndLibraryLossesUseSeparateCountersForEachPlayer() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 8);
        addCardsToLibrary(enemy, 8);
        addCardToZone("Forest", p, ZoneType.Hand);
        addCardToZone("Mountain", p, ZoneType.Hand);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        play(p, baseBuild("Goblin", "Rash Ideas"));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 2);
        game.getAction().moveToGraveyard(p.getCardsIn(ZoneType.Library).get(0), null);
        game.getAction().moveToGraveyard(enemy.getCardsIn(ZoneType.Library).get(0), null);
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.HAND_LOSS), 2);
        assertFalse(scores.containsKey(Feat.FOE_HAND_LOSS));
        assertEquals(scores.get(Feat.SELF_MILL), 1);
        assertEquals(scores.get(Feat.MILL), 1);
        assertEquals(scores.get(Feat.SECOND_DRAW), 1);
    }
}
