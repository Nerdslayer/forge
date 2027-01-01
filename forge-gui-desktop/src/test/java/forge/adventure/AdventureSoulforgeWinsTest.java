package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.Soulforge;
import forge.adventure.champion.SoulforgePart;
import forge.adventure.champion.SoulforgeRecap;
import forge.adventure.util.SaveFileData;
import forge.game.ability.AbilityKey;
import forge.game.phase.PhaseType;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.*;

public class AdventureSoulforgeWinsTest extends ChampionGameTestBase {
    @Test
    public void objectivesUseQualifyingWinsWithIndependentRanks() {
        for (SoulforgePart part : SoulforgePart.all()) {
            for (boolean mastery : List.of(false, true)) {
                var goal = mastery ? part.masteryGoal() : part.unlockGoal();
                if (goal == null) {
                    assertFalse(mastery);
                    assertTrue(part.parents().isEmpty() || Set.of("Angel", "Avatar").contains(part.name()));
                    continue;
                }
                String label = part.label() + (mastery ? " mastery" : " unlock");
                assertTrue((mastery ? Set.of(15, 25, 35, 50) : Set.of(5, 10, 20, 30)).contains(goal.wins()), label);
                assertTrue(goal.description().startsWith("Win " + goal.wins() + " games where you "), label);
                assertFalse(goal.description().matches(".*[#~%!^].*"), label);
                assertFalse(goal.description().contains("empty hand"), label);
                var conditions = goal.second() == null ? Set.of(goal.first()) : Set.of(goal.first(), goal.second());
                var events = new HashMap<Feat, Integer>();
                for (var rule : conditions) events.put(rule.feat(), rule.minimum());
                assertTrue(goal.met(events), label);
                for (var rule : conditions) {
                    events.put(rule.feat(), rule.minimum() - 1);
                    assertFalse(goal.met(events), label);
                    events.put(rule.feat(), rule.minimum());
                }
            }
        }
    }

    @Test
    public void sweepGoalsCountBothSidesButNeverCombineTurnsOrCountExile() {
        for (int peak : List.of(2, 3, 4)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            for (int turn : List.of(1, 2)) {
                game.getPhaseHandler().devModeSet(PhaseType.MAIN1, turn == 1 ? p : foe, turn);
                game.getAction().moveToGraveyard(addCard("Runeclaw Bear", p), null);
                game.getAction().moveToGraveyard(addCard("Runeclaw Bear", foe), null);
            }
            game.getAction().exile(addCard("Runeclaw Bear", foe), null, AbilityKey.newMap());
            for (int i = 2; i < peak; i++) {
                game.getAction().moveToGraveyard(addCard("Runeclaw Bear", p), null);
            }
            var feats = settle(game, battle);
            assertEquals(feats.get(Feat.DEATHS_IN_TURN), peak);
            assertEquals(InvocationModifier.DeathKnell.unlockGoal().met(feats), peak >= 3);
            assertEquals(InvocationModifier.Crossfire.masteryGoal().met(feats), peak >= 3);
            assertEquals(InvocationCore.Plague.unlockGoal().met(feats), peak >= 4);
            assertEquals(InvocationCore.Judgment.unlockGoal().met(feats), peak >= 4);
            assertEquals(InvocationModifier.Tempest.unlockGoal().met(feats), peak >= 4);
            assertFalse(InvocationModifier.Selective.unlockGoal().met(feats));
        }
    }

    @Test
    public void aWinAdvancesBothWorkshopsOnceAndNeverBanksPartialGames() {
        var progress = new ChampionProgress();
        var cleric = named("Cleric");
        var relief = InvocationCore.Relief;
        var wins = Map.of(Feat.LIFE, 500, Feat.HEAL, 80);
        assertTrue(progress.record(wins, false).isEmpty());
        progress.record(Map.of(Feat.LIFE, 2, Feat.HEAL, 1), true);
        progress.record(Map.of(Feat.LIFE, 2, Feat.HEAL, 1), true);
        assertEquals(progress.count(cleric), 0);
        assertEquals(progress.count(relief), 0);
        progress.record(wins, true);
        assertEquals(progress.count(cleric), 1);
        assertEquals(progress.count(relief), 1);
        wins(progress, 4, wins);
        assertTrue(progress.unlocked(cleric));
        assertTrue(progress.unlocked(relief));
        assertEquals(progress.count(cleric), 0);
        assertEquals(progress.count(relief), 0);
        assertEquals(progress.count(named("Seraph")), 0);
        progress.record(wins, true);
        assertEquals(progress.count(cleric), 1);
        assertEquals(progress.count(named("Seraph")), 1);
    }

    @Test
    public void sharedGoalsProgressTogetherWhileTwoConditionsMustBeMetInOneGame() {
        var progress = new ChampionProgress();
        var reach = Map.of(Feat.REACH, 1);
        var tough = Map.of(Feat.TOUGHNESS, 4);
        var spider = named("Spider");
        wins(progress, 5, Map.of(Feat.REACH, 1, Feat.TOUGHNESS, 4));
        assertTrue(progress.unlocked(spider));
        assertTrue(progress.unlocked(named("Vines")));
        progress.record(reach, true);
        progress.record(tough, true);
        assertEquals(progress.count(spider), 0);
        assertEquals(progress.count(named("Sky Snare")), 1);
        assertEquals(progress.count(named("Thorn Arrows")), 1);
        progress.record(Map.of(Feat.REACH, 3, Feat.TOUGHNESS, 4), true);
        assertEquals(progress.count(spider), 1);
        assertEquals(progress.count(named("Sky Snare")), 2);
        assertEquals(progress.count(named("Thorn Arrows")), 2);
    }

    @Test
    public void differentGamesMayHaveDifferentWinnersWithinOneMatch() {
        var battle = new ChampionBattle();
        var progress = new ChampionProgress();
        for (boolean won : List.of(true, false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            battle.trackGame(game, p.getRegisteredPlayer());
            for (int i = 0; i < 4; i++) castSpell(p, "Chaplain's Blessing");
            win(won ? p : p.getSingleOpponent());
        }
        assertEquals(progress.count(named("Cleric")), 0);
        battle.settle(progress);
        assertEquals(progress.count(named("Cleric")), 2);
        assertEquals(progress.count(InvocationCore.Healing), 2);
        var recap = progress.lastBattle();
        assertEquals(recap.games(), 3);
        assertEquals(recap.wins(), 2);
        assertTrue(recap.advances().contains(new SoulforgeRecap.Advance(named("Cleric"), false, 0, 2)));
        assertTrue(recap.advances().contains(new SoulforgeRecap.Advance(InvocationCore.Healing, true, 0, 2)));
        assertTrue(battle.settle(progress).isEmpty());
        assertSame(progress.lastBattle(), recap);
        assertEquals(progress.count(named("Cleric")), 2);
    }

    @Test
    public void recapSeparatesUnlockAndMasteryAndSurvivesReload() {
        var forge = new Soulforge();
        var progress = forge.progress();
        var feats = Map.of(Feat.HUMAN, 2, Feat.VIGILANCE, 1, Feat.FLYER, 1);
        wins(progress, 4, feats);
        var won = new ChampionBattle.Result(true, feats);
        progress.recordMatch(List.of(won, new ChampionBattle.Result(false, feats), won));
        var recap = progress.lastBattle();
        assertTrue(recap.advances().contains(new SoulforgeRecap.Advance(named("Soldier"), false, 4, 5)));
        assertTrue(recap.advances().contains(new SoulforgeRecap.Advance(named("Soldier"), true, 0, 1)));
        assertTrue(recap.advances().contains(new SoulforgeRecap.Advance(named("Angel"), false, 0, 0)));
        assertEquals(progress.count(named("Soldier")), 1);
        var save = new SaveFileData();
        forge.save(save, List.of());
        var copy = new Soulforge();
        copy.load(save, List.of());
        assertEquals(copy.progress().lastBattle(), recap);
        copy.progress().record(feats, false);
        assertEquals(copy.progress().lastBattle().wins(), 0);
        assertTrue(copy.progress().lastBattle().advances().isEmpty());
        copy.load(new SaveFileData(), List.of());
        assertEquals(copy.progress().lastBattle(), SoulforgeRecap.EMPTY);
    }

    @Test
    public void bothWorkshopsShareFivePinsAndOnlyTheCompletedGoalClears() {
        var forge = new Soulforge();
        var progress = forge.progress();
        List<SoulforgePart> goals = List.of(named("Soldier"), InvocationCore.Healing, named("Elf"),
                InvocationModifier.Split, InvocationCore.Growth);
        progress.track(named("Avatar"));
        progress.track(goals.get(0));
        goals.forEach(progress::track);
        progress.track(InvocationCore.Ember);
        assertEquals(progress.trackedGoals(), goals);
        var save = new SaveFileData();
        forge.save(save, List.of());
        forge.load(save, List.of());
        assertEquals(progress.trackedGoals(), goals);
        var notices = progress.record(Map.of(Feat.HUMAN, 1, Feat.WHITE_MAGIC, 1), true);
        assertTrue(notices.stream().anyMatch(n -> n.startsWith("Soldier")));
        assertTrue(notices.stream().anyMatch(n -> n.startsWith("Healing")));
        wins(progress, 4, Map.of(Feat.HUMAN, 1));
        assertEquals(progress.trackedGoals(), goals.subList(1, 5));
        progress.track(InvocationCore.Ember);
        progress.untrack(InvocationModifier.Split);
        assertTrue(progress.isTracked(InvocationCore.Ember));
        assertFalse(progress.isTracked(InvocationModifier.Split));
        assertEquals(progress.trackedGoals().size(), 4);
    }

    @Test
    public void losingTheBoardBeforeVictoryDoesNotUndoMilestones() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Boros Reckoner");
        castSpell(p, "Boros Reckoner");
        for (int i = 0; i < 5; i++) castSpell(p, "Memnite");
        for (var permanent : List.copyOf(p.getCreaturesInPlay())) {
            game.getAction().moveToGraveyard(permanent, null);
        }
        for (var dead : List.copyOf(p.getCardsIn(ZoneType.Graveyard))) {
            game.getAction().moveToHand(dead, null);
        }
        assertTrue(p.getCreaturesInPlay().isEmpty());
        assertTrue(p.getCardsIn(ZoneType.Graveyard).isEmpty());
        win(p);
        var feats = settle(game, battle);
        assertEquals(feats.get(Feat.DEVOTION_WHITE), 6);
        assertEquals(feats.get(Feat.DEVOTION_RED), 6);
        assertEquals(feats.get(Feat.ARTIFACTS), 5);
        assertEquals(feats.get(Feat.KIN_BOARD), 5);
        assertEquals(feats.get(Feat.GRAVE_SIZE), 7);
    }

    @Test
    public void newCastAndZoneConditionsUseThePlayersActualActions() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Giant Spider");
        castSpell(p, "Wall of Stone");
        castSpell(p, "Youthful Knight");
        castSpell(p, "Serra Angel");
        castSpell(p, "Typhoid Rats");
        castSpell(foe, "Giant Spider");
        var exiled = addCardToZone("Mountain", foe, ZoneType.Graveyard);
        game.getAction().exile(exiled, null, AbilityKey.newMap());
        var feats = settle(game, battle);
        assertEquals(feats.get(Feat.REACH), 1);
        assertEquals(feats.get(Feat.TOUGHNESS), 8);
        assertEquals(feats.get(Feat.CAST_DEFENDER), 1);
        assertEquals(feats.get(Feat.CAST_FIRST_STRIKE), 1);
        assertEquals(feats.get(Feat.CAST_VIGILANCE), 1);
        assertEquals(feats.get(Feat.CAST_DEATHTOUCH), 1);
        assertEquals(feats.get(Feat.SPELL_COLORS_COUNT), 4);
        assertEquals(feats.get(Feat.GRAVE_EXILE), 1);
    }

    @Test
    public void graveyardGoalsOnlyCountSpellsCastFromYourOwnGraveyard() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        addCardsToLibrary(p, 8);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());

        int hand = p.getCardsIn(ZoneType.Hand).size();
        castSpell(p, "Memory Plunder", addCardToZone("Divination", foe, ZoneType.Graveyard));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 2);
        castSpell(p, addCardToZone("Divination", p, ZoneType.Graveyard));
        castSpell(p, addCardToZone("Memnite", p, ZoneType.Graveyard));
        win(p);
        var feats = settle(game, battle);
        assertEquals(feats.get(Feat.SPELL), 3);
        assertEquals(feats.get(Feat.GRAVE_CAST), 2);
    }

    @Test
    public void castAndGraveyardGoalsTrackTheActionRegardlessOfTheOtherConditions() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var foe = p.getSingleOpponent();
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Lone Missionary");
        castSpell(p, "Lone Missionary");
        castSpell(foe, "Lone Missionary");
        castSpell(p, "Bonesplitter");
        castSpell(p, "Holy Strength", p.getCreaturesInPlay().getFirst());
        castSpell(p, "Memnite");
        for (var who : List.of(p, foe)) {
            game.getAction().moveToGraveyard(addCardToZone("Forest", who, ZoneType.Library), null);
            game.getAction().moveToPlay(addCardToZone("Runeclaw Bear", who, ZoneType.Graveyard), null, AbilityKey.newMap());
        }
        var feats = settle(game, battle);
        assertEquals(feats.get(Feat.ETB_CREATURE), 2);
        assertEquals(feats.get(Feat.GEAR), 2);
        assertEquals(feats.get(Feat.LAND_TO_GRAVE), 1);
        assertEquals(feats.get(Feat.REANIMATE), 1);
        assertEquals(feats.get(Feat.REVIVE), 1);
    }

    @Test
    public void legacyTotalsAreIgnoredAndNewWinsSurviveReload() {
        var legacy = new SaveFileData();
        legacy.store("unlocked:Human Soldier", true);
        legacy.store("mastered:Human Soldier", true);
        legacy.store("count:Knight", 12);
        legacy.store("casts:Ember", 15);
        legacy.store("modifierCount:Amplify", 15);
        var old = new SaveFileData();
        old.store("soulforge", legacy);
        var forge = new Soulforge();
        forge.load(old, List.of());
        var progress = forge.progress();
        assertTrue(progress.mastered(named("Soldier")));
        var parts = List.<SoulforgePart>of(named("Knight"), InvocationCore.Ember, InvocationModifier.Amplify);
        for (var part : parts) assertEquals(progress.count(part), 0);
        progress.record(Map.of(Feat.KNIGHT, 5, Feat.RED_MAGIC, 2, Feat.LARGE_SPELL, 1), true);
        var saved = new SaveFileData();
        forge.save(saved, List.of());
        forge.load(saved, List.of());
        for (var part : parts) assertEquals(progress.count(part), 1);
    }
}
