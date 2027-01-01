package forge.adventure;

import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.Feat;
import forge.adventure.player.AdventurePlayer;
import forge.game.Game;
import forge.game.GameEntityCounterTable;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CardDamageTable;
import forge.game.card.CounterEnumType;
import forge.game.cost.CostAdjustment;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.*;

public class AdventureChampionEssenceTest extends ChampionGameTestBase {
    private static final List<String> HEARTS = List.of("Dawnheart", "Tideheart", "Duskheart", "Flameheart", "Groveheart");

    private static String cost(ChampionBuild build) {
        return build.card().getMainFace().getManaCost().toString();
    }

    private static void earn(ChampionProgress progress, AdventurePlayer owner, String name) {
        var part = named(name);
        if (progress.unlocked(part)) return;
        for (String parent : part.parents()) earn(progress, owner, parent);
        qualify(progress, part, part.target());
        if (!progress.unlocked(part)) assertTrue(progress.purchase(owner, part, false), name);
    }

    @Test
    public void heartsRequireBothParentsAndSeparateUnlockAndMasteryProgress() {
        for (String name : HEARTS) {
            var heart = named(name);
            var progress = new ChampionProgress();
            var owner = new AdventurePlayer();
            owner.addShards(5000);
            assertFalse(progress.visible(heart));
            assertEquals(heart.parents().size(), 2);
            earn(progress, owner, heart.parents().get(0));
            assertTrue(progress.visible(heart));
            assertFalse(progress.available(heart));
            var devotion = Map.of(heart.feat(), 5, heart.masteryFeat(), 3);
            progress.record(devotion, true);
            assertEquals(progress.count(heart), 0);
            earn(progress, owner, heart.parents().get(1));
            assertTrue(progress.available(heart));
            progress.record(Map.of(heart.feat(), 4), true);
            assertEquals(progress.count(heart), 0);
            wins(progress, heart.target() - 1, devotion);
            assertFalse(progress.ready(heart));
            progress.record(devotion, true);
            assertTrue(progress.ready(heart));
            owner.setShards(99);
            assertFalse(progress.purchase(owner, heart, false));
            owner.addShards(150);
            assertTrue(progress.purchase(owner, heart, false));
            assertEquals(owner.getShards(), 149);
            assertEquals(progress.count(heart), 0);
            assertTrue(progress.canEquip(baseBuild("Human", name)));
            assertFalse(progress.canEquip(baseBuild("Human").with(heart, true)));
            wins(progress, heart.masteryTarget() - 1, devotion);
            assertFalse(progress.ready(heart));
            progress.record(Map.of(heart.masteryFeat(), 3), true);
            assertTrue(progress.ready(heart));
            assertFalse(progress.purchase(owner, heart, true));
            owner.addShards(1);
            assertTrue(progress.purchase(owner, heart, true));
            assertEquals(owner.getShards(), 0);
            assertTrue(progress.canEquip(baseBuild("Human").with(heart, true)));
        }
    }

    @Test
    public void eachHeartRemovesExactlyOnePrintedSymbolAtBothRanks() {
        var starters = List.of("Human", "Bird", "Skeleton", "Goblin", "Elf");
        for (int i = 0; i < HEARTS.size(); i++) {
            var heart = named(HEARTS.get(i));
            var starter = named(starters.get(i));
            String symbol = "{" + starter.color() + "}";
            assertEquals(heart.slot(), Slot.Essence);
            assertEquals(heart.color(), starter.color());
            String color = List.of("WHITE", "BLUE", "BLACK", "RED", "GREEN").get(i);
            assertEquals(heart.feat(), Feat.valueOf("DEVOTION_" + color));
            assertEquals(heart.masteryFeat(), Feat.valueOf("DOUBLE_" + color));
            for (boolean mastered : List.of(false, true)) {
                var build = baseBuild("Avatar").with(heart, mastered);
                assertEquals(cost(build), "{W}{U}{B}{R}{G}".replace(symbol, ""));
                assertEquals(cost(build.with(named("Construct"), false)), "{2}");
                for (var other : starters) {
                    assertEquals(cost(build.with(named(other), false)), "{1}" + (named(other) == starter ? "" : "{" + named(other).color() + "}"));
                }
                var free = build.with(starter, true);
                assertEquals(cost(free), "{0}");
                assertTrue(free.card().getMainFace().getColor().isColorless());
                assertFalse(free.card().getMainFace().getManaCost().isNoCost());
                assertEquals(cost(free.without(Slot.Essence)), symbol);
            }
        }
        assertEquals(cost(baseBuild("Colossus", "Groveheart")), "{1}{G}{G}");
        assertEquals(cost(baseBuild("Construct", "Prism Crest", "Groveheart")), "{3}");
        assertEquals(cost(baseBuild("Elf", "Fast", "Flameheart")), "{1}{G}");
        assertEquals(cost(baseBuild("Elf", "Fast", "Groveheart")), "{1}{R}");
        assertEquals(cost(baseBuild("Elf", "Fast", "Groveheart", "No Arms")), "{R}");
        assertEquals(cost(baseBuild("Goblin", "Fast", "Flameheart")), "{1}{R}");
        assertEquals(cost(baseBuild("Hydra", "Researcher", "Groveheart")), "{X}{2}");
    }

    @Test
    public void greenHeartKeepsXAndCombinesBothKindsOfEntryCounter() {
        for (boolean mastered : List.of(false, true)) {
            for (int x : List.of(0, 1, 4)) {
                var p = initAndCreateGame().getPlayers().get(1);
                var build = baseBuild("Hydra").with(named("Groveheart"), mastered);
                assertEquals(cost(build), "{X}");
                Card card = Card.fromPaperCard(build.card(), p);
                p.getZone(ZoneType.Hand).add(card);
                var spell = card.getSpells().get(0);
                spell.setXManaCostPaid(x);
                castSpell(p, card);
                if (x == 0 && !mastered) {
                    assertTrue(p.getCreaturesInPlay().isEmpty());
                } else {
                    Card hydra = p.getCreaturesInPlay().get(0);
                    assertEquals(hydra.getCounters(CounterEnumType.P1P1), x + (mastered ? 1 : 0));
                }
            }
        }
    }

    @Test
    public void zeroCostStillCastsAndMasteryUsesTheUsualEntryTriggers() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        var enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 5);
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        int life = p.getLife(), opposing = enemy.getLife();
        int i = 0;
        for (var body : List.of("Human", "Bird", "Skeleton", "Goblin", "Elf")) {
            var build = ChampionBuild.starter().with(named(body), true).with(named(HEARTS.get(i++)), true);
            var card = Card.fromPaperCard(build.card(), p);
            p.getZone(ZoneType.Hand).add(card);
            assertEquals(card.getCMC(), 0);
            castSpell(p, card);
        }
        assertEquals(p.getCreaturesInPlay().size(), 6);
        assertEquals(p.getCreaturesInPlay().stream().filter(c -> c.isToken() && c.getType().hasCreatureType("Soldier")).count(), 1L);
        assertEquals(p.getCreaturesInPlay().stream().filter(c -> c.getCounters(CounterEnumType.P1P1) == 1).count(), 1L);
        assertEquals(p.getLife(), life + 1);
        assertEquals(enemy.getLife(), opposing - 3);
        var scores = settle(game, battle);
        assertEquals(scores.get(Feat.COLORLESS), 5);
        assertEquals(scores.get(Feat.SCRY), 1);
        assertFalse(scores.containsKey(Feat.ONE_DROP));
        assertFalse(scores.containsKey(Feat.ARTIFACT));
        assertFalse(scores.containsKey(Feat.WHITE));
    }

    @Test
    public void devotionCountsEachHybridSymbolAndAllPermanentsOnlyAtVictory() {
        for (boolean win : List.of(false, true)) {
            Game game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var enemy = p.getSingleOpponent();
            addCardsToLibrary(p, 5);
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            castSpell(p, "Boros Reckoner");
            castSpell(p, "Boros Reckoner");
            castSpell(p, "Nightveil Specter");
            castSpell(p, "Nightveil Specter");
            castSpell(p, "Leatherback Baloth");
            castSpell(p, "Eidolon of Blossoms");
            castSpell(enemy, "Benalish Marshal");
            resolveTriggers(game);
            (win ? enemy : p).concede();
            game.getAction().checkStateEffects(true);
            assertTrue(game.isGameOver());
            var scores = settle(game, battle);
            for (String color : List.of("WHITE", "BLUE", "BLACK", "RED", "GREEN")) {
                assertEquals(scores.get(Feat.valueOf("DOUBLE_" + color)), 2, color);
                assertTrue(scores.get(Feat.valueOf("DEVOTION_" + color)) >= 5, color);
            }
            assertEquals(scores.get(Feat.ENCHANTMENT_CREATURE), 1);
        }
    }

    @Test
    public void positionGoalsIgnoreOpposingPermanentsAndHandSize() {
        for (int hand : List.of(0, 4, 5)) {
            var game = initAndCreateGame();
            Player p = game.getPlayers().get(1), foe = p.getSingleOpponent();
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            boolean reached = hand != 4;
            int extra = reached ? 1 : 0;
            for (int i = 0; i < hand; i++) addCardToZone("Forest", p, ZoneType.Hand);
            for (int i = 0; i < 6 + extra; i++) addCardToZone("Swamp", p, ZoneType.Graveyard);
            for (int i = 0; i < 7 + extra; i++) addCard("Mountain", p);
            for (int i = 0; i < 2 + extra; i++) play(p, baseBuild("Construct", "Consecrated"));
            addCard("Island", foe);
            play(foe, baseBuild("Construct", "Consecrated"));
            p.setLife(p.getStartingLife() + 9 + extra, null);
            foe.concede();
            game.getAction().checkStateEffects(true);
            var scores = settle(game, battle);
            // Three Consecrated trigger groups grant 2, 4 and 6 life before the final adjustment.
            assertEquals(scores.get(Feat.LIFE_ABOVE_START), reached ? 12 : 9);
            assertEquals(scores.get(Feat.ARTIFACTS), 2 + extra);
            assertEquals(scores.get(Feat.ENCHANTMENTS), 2 + extra);
            assertEquals(scores.get(Feat.LANDS), 7 + extra);
            assertEquals(scores.get(Feat.GRAVE_SIZE), 6 + extra);
        }
    }

    @Test
    public void ascendantAndLifeWinsUseTheActualStartingLifeOfEachDuel() {
        for (int start : List.of(12, 20, 37, 50)) {
            for (boolean keepBonus : List.of(false, true)) {
                var game = initAndCreateGame();
                var p = game.getPlayers().get(1);
                p.setStartingLife(start);
                var battle = new ChampionBattle();
                battle.trackGame(game, p.getRegisteredPlayer());
                var ascendant = play(p, baseBuild("Soldier").with(named("Ascendant"), keepBonus));
                assertTrue(ascendant.hasKeyword(Keyword.LIFELINK));
                for (int delta : List.of(0, 9, 10, 12, 9, keepBonus ? 10 : 0)) {
                    p.setLife(start + delta, null);
                    resolveTriggers(game);
                    int size = delta >= 10 ? 7 : 2;
                    assertEquals(ascendant.getNetPower(), size);
                    assertEquals(ascendant.getNetToughness(), size);
                    assertEquals(ascendant.hasKeyword(Keyword.FLYING), delta >= 10);
                }
                p.getSingleOpponent().concede();
                game.getAction().checkStateEffects(true);
                assertEquals(settle(game, battle).get(Feat.LIFE_ABOVE_START), 12);
            }
        }
    }

    @Test
    public void divineWakesAtFiveIncludingItsOwnSymbolsAndSleepsWhenDevotionDrops() {
        Game game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var other = p.getSingleOpponent();
        play(other, baseBuild("Soldier"));
        var god = play(p, baseBuild("Soldier", "Divine"));
        assertTrue(god.isEnchantment());
        assertFalse(god.isCreature());
        assertTrue(god.hasKeyword(Keyword.INDESTRUCTIBLE));
        castSpell(p, "Honor of the Pure");
        var fourth = play(p, baseBuild("Human"));
        assertFalse(god.isCreature());
        var fifth = play(p, baseBuild("Soldier"));
        assertTrue(god.isCreature());
        assertTrue(god.getType().hasCreatureType("God"));
        assertTrue(god.hasKeyword(Keyword.VIGILANCE));
        assertEquals(god.getNetPower(), 6);
        game.getAction().moveToGraveyard(fifth, null);
        resolveTriggers(game);
        assertTrue(god.isEnchantment());
        assertFalse(god.isCreature());
        assertTrue(fourth.isInPlay());
    }

    @Test
    public void enchantmentSoulsTriggerOnceOnThemselvesAndOnlyOnFriendlyEnchantments() {
        Game game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 8);
        int life = p.getLife(), enemyLife = p.getSingleOpponent().getLife();
        Card symbiotic = play(p, baseBuild("Eidolon", "Symbiotic"));
        assertEquals(symbiotic.getCounters(CounterEnumType.P1P1), 1);
        play(p, baseBuild("Human", "Resonant"));
        play(p, baseBuild("Human", "Consecrated"));
        play(p, baseBuild("Zombie", "Nightwoven"));
        play(p, baseBuild("Merfolk", "Starlit"));
        play(p.getSingleOpponent(), baseBuild("Goblin", "Starlit"));
        assertEquals(symbiotic.getCounters(CounterEnumType.P1P1), 5);
        assertEquals(symbiotic.getNetPower(), 8);
        assertEquals(p.getLife(), life + 6);
        assertEquals(p.getSingleOpponent().getLife(), enemyLife - 2);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 4);
    }

    @Test
    public void landfallCounterAndAttackEffectsAccumulateAndCountOnlyTheirControllersLands() {
        Game game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        addCardsToLibrary(p, 12);
        Card hydra = play(p, baseBuild("Dryad", "Hydrablood"));
        Card root = play(p, baseBuild("Elf Scout", "Rootbound"));
        play(p, baseBuild("Human", "Abundant"));
        play(p, baseBuild("Human", "Leyline"));
        assertEquals(hydra.getCounters(CounterEnumType.P1P1), 1);
        Card opposingLand = addCardToZone("Forest", p.getSingleOpponent(), ZoneType.Hand);
        game.getAction().moveToPlay(opposingLand, null, AbilityKey.newMap());
        resolveTriggers(game);
        assertEquals(hydra.getCounters(CounterEnumType.P1P1), 1);
        assertTrue(p.getCardsIn(ZoneType.Hand).isEmpty());
        for (int i = 0; i < 6; i++) {
            var land = addCardToZone("Forest", p, ZoneType.Hand);
            game.getAction().moveToPlay(land, null, AbilityKey.newMap());
            resolveTriggers(game);
            assertEquals(p.getManaPool().totalMana(), i + 1);
            assertEquals(root.hasKeyword(Keyword.TRAMPLE), i == 5);
            assertEquals(root.getNetPower(), i == 5 ? 5 : 2);
        }
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 6);
        assertEquals(hydra.getCounters(CounterEnumType.P1P1), 7);
        attack(hydra);
        assertEquals(hydra.getCounters(CounterEnumType.P1P1), 14);
    }

    @Test
    public void doublingLifeAndDamageDoesNotDoubleOtherPlayersOrOtherDamageSources() {
        Game game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        Player enemy = p.getSingleOpponent();
        Card blessed = play(p, baseBuild("Construct", "Blessed"));
        Card blood = play(p, baseBuild("Bat", "Sanguine"));
        Card ruin = play(p, baseBuild("Lizard", "Ruinous"));
        Card spite = play(enemy, baseBuild("Human", "Kindled"));
        int life = p.getLife(), theirLife = enemy.getLife();
        p.gainLife(3, blessed, null);
        resolveTriggers(game);
        assertEquals(p.getLife(), life + 6);
        assertEquals(enemy.getLife(), theirLife - 1);
        enemy.gainLife(1, spite, null);
        resolveTriggers(game);
        assertEquals(enemy.getLife(), theirLife);
        CardDamageTable damage = new CardDamageTable();
        damage.put(ruin, enemy, 2);
        damage.put(ruin, spite, 1);
        damage.put(blessed, enemy, 1);
        game.getAction().dealDamage(false, damage, new CardDamageTable(), new GameEntityCounterTable(), null);
        resolveTriggers(game);
        assertEquals(enemy.getLife(), theirLife - 5);
        assertEquals(spite.getDamage(), 2);
        assertEquals(spite.getCounters(CounterEnumType.P1P1), 2);
        assertTrue(blood.isInPlay());
    }

    @Test
    public void upkeepAndHandSizeConditionsFollowTheController() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 10);
        var lucid = play(p, baseBuild("Construct", "Lucid"));
        var hellbent = play(p, baseBuild("Construct", "Hellbent"));
        play(p, baseBuild("Elf", "Blood Price"));
        play(p, baseBuild("Human", "Wellspring"));
        int life = p.getLife();
        assertTrue(hellbent.hasKeyword(Keyword.DOUBLE_STRIKE));
        assertFalse(lucid.hasKeyword(Keyword.FLYING));
        for (int i = 1; i <= 5; i++) {
            phase(p.getSingleOpponent(), PhaseType.UPKEEP);
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), i - 1);
            phase(p, PhaseType.UPKEEP);
            assertEquals(p.getLife(), life - 2 * i);
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), i);
            assertFalse(hellbent.hasKeyword(Keyword.DOUBLE_STRIKE));
            assertEquals(lucid.hasKeyword(Keyword.FLYING), i == 5);
        }
        game.getAction().moveToPlay(p.getCardsIn(ZoneType.Hand).get(0), null, AbilityKey.newMap());
        resolveTriggers(game);
        assertFalse(lucid.hasKeyword(Keyword.FLYING));
    }

    @Test
    public void persistenceWaitsForTheNextEndStepAndChecksCountersAtDeath() {
        for (boolean mastered : List.of(false, true)) {
            var game = initAndCreateGame();
            var p = game.getPlayers().get(1);
            var foe = p.getSingleOpponent();
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            var creature = play(p, baseBuild("Construct").with(named("Persistence"), mastered));
            phase(foe, PhaseType.MAIN1);
            game.copyLastState();
            creature.setDamage(creature.getNetToughness());
            resolveTriggers(game);
            assertTrue(p.getCreaturesInPlay().isEmpty());
            phase(foe, PhaseType.MAIN2);
            assertTrue(p.getCreaturesInPlay().isEmpty());
            phase(foe, PhaseType.END_OF_TURN);
            assertEquals(p.getCreaturesInPlay().size(), 1);
            var returned = p.getCreaturesInPlay().getFirst();
            assertEquals(returned.getCounters(CounterEnumType.M1M1), 1);

            game.copyLastState();
            returned.setDamage(returned.getNetToughness());
            resolveTriggers(game);
            phase(p, PhaseType.END_OF_TURN);
            assertTrue(p.getCreaturesInPlay().isEmpty());
            assertEquals(settle(game, battle).get(Feat.REVIVE), 1);
        }
    }

    @Test
    public void delayedReturnCannotFollowACardThatLeftAndReenteredTheGraveyard() {
        var game = initAndCreateGame();
        var p = game.getPlayers().get(1);
        var creature = play(p, baseBuild("Construct", "Persistence"));
        game.copyLastState();
        creature.setDamage(creature.getNetToughness());
        resolveTriggers(game);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
        var exiled = game.getAction().exile(p.getCardsIn(ZoneType.Graveyard).getFirst(), null, AbilityKey.newMap());
        game.getAction().moveToGraveyard(exiled, null);
        phase(p, PhaseType.END_OF_TURN);
        assertTrue(p.getCreaturesInPlay().isEmpty());
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
    }

    @Test
    public void deathAndMillEffectsUpdateThresholdAndRespectBothControllers() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1), enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 10);
        Card hollow = play(p, baseBuild("Construct", "Hollow"));
        Card mire = play(p, baseBuild("Soldier", "Mirebound"));
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 3);
        assertFalse(hollow.hasKeyword(Keyword.FLYING));
        game.copyLastState();
        mire.setDamage(mire.getNetToughness());
        resolveTriggers(game);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 7);
        assertTrue(hollow.hasKeyword(Keyword.FLYING));
        assertEquals(hollow.getNetPower(), 5);
        Card foe = play(enemy, baseBuild("Human", "Last Rites"));
        Card death = play(p, baseBuild("Human", "Deathmark"));
        game.copyLastState();
        death.setDamage(death.getNetToughness());
        resolveTriggers(game);
        assertTrue(enemy.getCardsIn(ZoneType.Graveyard).contains(foe));
        assertTrue(hollow.isInPlay());
        assertEquals(enemy.getCreaturesInPlay().size(), 2);
        for (var spirit : enemy.getCreaturesInPlay()) {
            assertTrue(spirit.isToken() && spirit.getType().hasCreatureType("Spirit"));
            assertTrue(spirit.hasKeyword(Keyword.FLYING));
            assertTrue(spirit.getColor().hasWhite() && spirit.getColor().hasBlack());
        }
    }

    @Test
    public void affinityAndMetalcraftUseOnlyArtifactsAlreadyOnYourBattlefield() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card metal = play(p, baseBuild("Construct", "Perfected"));
        play(p.getSingleOpponent(), baseBuild("Construct"));
        var spellCard = Card.fromPaperCard(baseBuild("Construct", "Aethersteel").card(), p);
        p.getZone(ZoneType.Hand).add(spellCard);
        for (int count = 1; count <= 5; count++) {
            assertEquals(metal.hasKeyword(Keyword.INDESTRUCTIBLE), count >= 3);
            assertEquals(metal.getNetPower(), count >= 3 ? 4 : 2);
            var spell = spellCard.getSpells().get(0);
            spell.setActivatingPlayer(p);
            var cost = new ManaCostBeingPaid(spellCard.getManaCost());
            CostAdjustment.adjust(cost, spell, p, null, true, false);
            assertEquals(cost.getConvertedManaCost(), Math.max(1, 5 - count));
            assertEquals(spellCard.getCMC(), 5);
            play(p, baseBuild("Construct"));
        }
    }

    @Test
    public void repeatedHeartTriggersStackWithOtherSlotsButDiscountOnlyOnce() {
        var game = initAndCreateGame();
        Player p = game.getPlayers().get(1), foe = p.getSingleOpponent();
        var soldiers = baseBuild("Soldier").with(named("Dawnheart"), true).with(named("Recruiter"), true);
        assertEquals(cost(soldiers), "{1}{W}");
        play(p, soldiers);
        assertEquals(p.getCreaturesInPlay().stream().filter(Card::isToken).count(), 2L);
        int life = foe.getLife();
        play(p, baseBuild("Lizard", "Two Heads").with(named("Flameheart"), true));
        assertEquals(foe.getLife(), life - 8);
        play(foe, baseBuild("Elf"));
        play(foe, baseBuild("Human"));
        Card omen = play(p, baseBuild("Zombie", "Death Knell", "Deathmark"));
        game.copyLastState();
        omen.setDamage(omen.getNetToughness());
        resolveTriggers(game);
        assertTrue(foe.getCreaturesInPlay().isEmpty());
    }

    @Test
    public void scryAndExilePayoffsCountEventsAndActualSpellOrigins() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 8);
        var seer = play(p, baseBuild("Elf", "Farsight"));
        var impulse = play(p, baseBuild("Human", "Unleashed"));
        var storm = play(p, baseBuild("Goblin", "Stormtouched"));
        assertEquals(seer.getCounters(CounterEnumType.P1P1), 1);
        play(p, baseBuild("Bird").with(named("Tideheart"), true));
        assertEquals(seer.getCounters(CounterEnumType.P1P1), 2);
        castSpell(p, "Runeclaw Bear");
        assertEquals(impulse.getCounters(CounterEnumType.P1P1), 0);
        castSpell(p, addCardToZone("Runeclaw Bear", p, ZoneType.Exile));
        assertEquals(impulse.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(storm.getCounters(CounterEnumType.P1P1), 0);
        castSpell(p, addCardToZone("Bonesplitter", p, ZoneType.Exile));
        assertEquals(impulse.getCounters(CounterEnumType.P1P1), 2);
        assertEquals(storm.getCounters(CounterEnumType.P1P1), 1);
    }
}
