package forge.adventure;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.google.common.collect.HashMultimap;
import forge.adventure.champion.ChampionBattle;
import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionCard;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.ChampionPart.Slot;
import forge.adventure.champion.ChampionProgress;
import forge.adventure.champion.ChampionWeb;
import forge.adventure.champion.Feat;
import forge.adventure.champion.Soulforge;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.SaveFileData;
import forge.ai.AITest;
import forge.card.MagicColor;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.Game;
import forge.game.GameActionUtil;
import forge.game.GameEntity;
import forge.game.GameEntityCounterTable;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CardDamageTable;
import forge.game.card.CounterEnumType;
import forge.game.cost.CostAdjustment;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventGameOutcome;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.localinstance.properties.ForgeConstants;
import org.testng.annotations.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static forge.adventure.champion.ChampionPart.named;
import static org.testng.Assert.*;

public class AdventureChampionTest extends AITest {
    @Test
    public void duelEventsCountActualCastsAndDamageOnceForTheAdventurer() {
        Game game = initAndCreateGame();
        Player player = game.getPlayers().get(1);
        Player enemy = game.getPlayers().get(0);
        ChampionBattle battle = new ChampionBattle();
        ChampionProgress progress = new ChampionProgress();
        battle.trackGame(game, player.getRegisteredPlayer());
        for (Player who : List.of(player, enemy)) {
            castSpell(who, "Llanowar Elves");
            assertEquals(who.getCreaturesInPlay().size(), 1);
            game.fireEvent(new GameEventPlayerDamaged(who.getSingleOpponent().getView(),
                    who.getCreaturesInPlay().get(0).getView(), 3, true, false));
        }
        assertEquals(progress.count(named("Elf")), 0);
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        battle.settle(progress);
        battle.settle(progress);
        assertEquals(progress.count(named("Elf")), 1);
        assertEquals(progress.count(named("Claws")), 3);
    }

    private static ChampionProgress unlockLeadership(AdventurePlayer hero) {
        ChampionProgress progress = new ChampionProgress();
        hero.addShards(1000);
        progress.record(Map.of(Feat.WHITE, named("Courage").target()));
        progress.record(Map.of(Feat.PACK, named("Leadership").target()));
        assertTrue(progress.purchase(hero, named("Leadership"), false));
        return progress;
    }

    @Test
    public void leadershipGoalsCountActualDrawsSharedTypesAndOneMassAttackPerBattle() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        ChampionProgress progress = unlockLeadership(new AdventurePlayer());
        ChampionBattle battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        addCardsToLibrary(p, 6);
        castSpell(p, "Runeclaw Bear");
        castSpell(p, "Llanowar Elves");
        play(p, ChampionBuild.starter().with(named("Changeling"), false));
        p.drawCard(); // The Changeling matches each of the others, but no type is common to all three.
        castSpell(p, "Llanowar Elves");
        p.drawCards(2);
        game.getAction().moveToHand(p.getCardsIn(ZoneType.Library).get(0), null);
        addCards("Llanowar Elves", 2, p);
        var attackers = HashMultimap.<GameEntity, Card>create();
        for (Card c : p.getCreaturesInPlay()) {
            if (c.getType().hasCreatureType("Elf")) {
                c.setTurnInZone(game.getPhaseHandler().getTurn() - 1);
                attackers.put(p.getSingleOpponent(), c);
            }
        }
        Card newcomer = p.getCreaturesInPlay().getLast();
        newcomer.setTurnInZone(game.getPhaseHandler().getTurn());
        game.fireEvent(new GameEventAttackersDeclared(p, attackers));
        game.fireEvent(new GameEventAttackersDeclared(p, attackers));
        game.copyLastState();
        for (Card c : p.getCreaturesInPlay()) c.setDamage(c.getNetToughness());
        resolveTriggers(game);
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        battle.settle(progress);
        assertEquals(progress.count(named("High Commander")), 1);
        assertEquals(progress.count(named("Warleader")), 2);
        assertEquals(progress.count(named("Pack Alpha")), 1);
        assertEquals(progress.count(named("Loremaster")), 2);
        assertEquals(progress.count(named("Soul Harvester")), 6);
    }

    @Test
    public void crownRequiresEveryBranchAndWinsWithOneSharedTypeEvenWithoutAChampion() {
        AdventurePlayer hero = new AdventurePlayer();
        ChampionProgress progress = unlockLeadership(hero);
        ChampionPart crown = named("Crown of Unity");
        assertEquals(crown.parents(), List.of("High Commander", "Loremaster", "Soul Harvester", "Warleader", "Pack Alpha"));
        for (String name : crown.parents()) {
            ChampionPart parent = named(name);
            assertFalse(progress.available(crown));
            progress.record(Map.of(parent.feat(), parent.target(), Feat.KIN_WIN, 25));
            assertTrue(progress.purchase(hero, parent, false));
        }
        assertTrue(progress.available(crown));
        assertEquals(progress.count(crown), 0);
        for (int elves : List.of(3, 4)) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            ChampionBattle battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            addCards("Llanowar Elves", elves, p);
            addCard("Runeclaw Bear", p);
            addCard("Universal Automaton", p);
            resolveTriggers(game);
            p.getSingleOpponent().concede();
            game.getAction().checkStateEffects(true);
            assertTrue(game.isGameOver());
            battle.settle(progress);
            assertEquals(progress.count(crown), elves == 4 ? 1 : 0);
        }
        progress.record(Map.of(Feat.KIN_WIN, crown.target() - 1));
        int shards = hero.getShards();
        assertTrue(progress.purchase(hero, crown, false));
        assertEquals(hero.getShards(), shards - crown.price());
    }

    @Test
    public void masteredManaAndEnterTriggersWorkInGame() {
        Game game = initAndCreateGame();
        Player player = game.getPlayers().get(1);
        addCardsToLibrary(player, 3);
        ChampionBuild build = ChampionBuild.starter().with(named("Elf"), true).with(named("Researcher"), true);
        Card card = Card.fromPaperCard(build.card(), player);
        player.getZone(ZoneType.Hand).add(card);
        Card permanent = game.getAction().moveToPlay(card, null, AbilityKey.newMap());
        game.getAction().checkStateEffects(true);
        game.getStack().addAllTriggeredAbilitiesToStack();
        assertEquals(game.getStack().size(), 1);
        game.getStack().resolveStack();
        assertEquals(player.getCardsIn(ZoneType.Hand).size(), 1);
        var mana = permanent.getManaAbilities().get(0);
        assertTrue(mana.getPayCosts().hasTapCost());
        permanent.setSickness(false);
        mana.setActivatingPlayer(player);
        permanent.tap(true, mana, player);
        game.getStack().add(mana);
        assertEquals(player.getManaPool().getAmountOfColor(MagicColor.GREEN), 1);
    }

    private void addCardsToLibrary(Player player, int count) {
        for (int i = 0; i < count; i++)
            addCardToZone("Forest", player, ZoneType.Library);
    }

    private static Card play(Player player, ChampionBuild build) {
        Card card = Card.fromPaperCard(build.card(), player);
        player.getZone(ZoneType.Hand).add(card);
        Card permanent = player.getGame().getAction().moveToPlay(card, null, AbilityKey.newMap());
        resolveTriggers(player.getGame());
        return permanent;
    }

    private static ChampionBuild baseBuild(String... names) {
        ChampionBuild build = ChampionBuild.starter();
        for (String name : names) build = build.with(named(name), false);
        return build;
    }

    private static ChampionBuild elfWith(String head) {
        return ChampionBuild.starter().with(named("Elf"), false).with(named(head), false);
    }

    private void castSpell(Player player, String name) {
        Game game = player.getGame();
        Card card = addCardToZone(name, player, ZoneType.Hand);
        var spell = card.getSpells().get(0);
        spell.setActivatingPlayer(player);
        spell.setHostCard(game.getAction().moveToStack(card, spell));
        game.getStack().add(spell);
        resolveTriggers(game);
    }

    private static void resolveTriggers(Game game) {
        // Multiple copied permanents can each bring several doubled enter triggers.
        for (int i = 0; i < 32; i++) {
            game.getAction().checkStateEffects(true);
            game.getStack().addAllTriggeredAbilitiesToStack();
            if (game.getStack().isEmpty()) {
                return;
            }
            game.getStack().resolveStack();
        }
        fail("Champion triggers didn't terminate");
    }

    @Test
    public void enterAbilitiesAndTheirCopiesResolveOnlyAsOftenAsIntended() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 12);
        play(p, ChampionBuild.starter().with(named("Two Heads"), false).with(named("Explorer"), false));
        assertEquals(p.getLandsInPlay().size(), 2);
        play(p, ChampionBuild.starter().with(named("Pioneer"), false));
        assertEquals(p.getLandsInPlay().size(), 4);
        for (Card land : p.getLandsInPlay()) {
            assertTrue(land.isTapped());
        }
        play(p, ChampionBuild.starter().with(named("Mirrored"), false).with(named("Researcher"), false));
        assertEquals(p.getCreaturesInPlay().size(), 4);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
    }

    @Test
    public void doubledEntryCopiesKeepTheirOtherTriggersWithoutCopyingAgain() {
        Player p = initAndCreateGame().getPlayers().get(1);
        addCardsToLibrary(p, 24);
        play(p, baseBuild("Archive Wall", "Two Heads", "Pioneer", "Mirrored"));

        // Only the original makes copies. All three Walls draw and fetch twice.
        assertEquals(p.getCreaturesInPlay().size(), 3);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 6);
        assertEquals(p.getLandsInPlay().size(), 12);
        for (Card land : p.getLandsInPlay()) assertTrue(land.isTapped());
    }

    @Test
    public void teamEffectsUseControllerAndCreatureTypes() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card ally = addCard("Llanowar Elves", p);
        Card bear = addCard("Runeclaw Bear", p);
        Card enemy = addCard("Llanowar Elves", p.getSingleOpponent());
        Card leader = play(p, ChampionBuild.starter().with(named("Elf"), false)
                .with(named("Leadership"), false).with(named("Stampede"), false));
        assertEquals(ally.getNetPower(), 2);
        assertEquals(bear.getNetPower(), 2);
        assertEquals(leader.getNetPower(), 1);
        assertEquals(enemy.getNetPower(), 1);
        assertTrue(bear.hasKeyword(Keyword.TRAMPLE));
        assertTrue(ally.hasKeyword(Keyword.HASTE));
        assertFalse(enemy.hasKeyword(Keyword.HASTE));
    }

    @Test
    public void leadershipBonusesRespectOtherAndCreatureTypeIncludingChangeling() {
        for (String head : List.of("High Commander", "Divine Protector", "Warleader", "Packmaster", "Crown of Unity")) {
            Player p = initAndCreateGame().getPlayers().get(1);
            Card ally = addCard("Llanowar Elves", p);
            Card bear = addCard("Runeclaw Bear", p);
            Card enemy = addCard("Llanowar Elves", p.getSingleOpponent());
            Card changeling = play(p, ChampionBuild.starter().with(named("Changeling"), false));
            Card leader = play(p, elfWith(head).with(named(head), true));
            int bonus = switch (head) {
                case "Divine Protector" -> 0;
                case "Warleader" -> 1;
                case "Crown of Unity" -> 3;
                default -> 2;
            };
            assertEquals(ally.getNetPower(), 1 + bonus, head);
            assertEquals(changeling.getNetPower(), 2 + bonus, head);
            assertEquals(leader.getNetPower(), head.equals("Packmaster") ? 3 : 1, head);
            assertEquals(ally.getNetToughness(), head.equals("Packmaster") ? 1 : 1 + bonus, head);
            assertEquals(enemy.getNetPower(), 1, head);
            assertEquals(bear.getNetPower(), 2, head);
            List<Keyword> granted = switch (head) {
                case "High Commander" -> List.of(Keyword.VIGILANCE);
                case "Divine Protector" -> List.of(Keyword.INDESTRUCTIBLE);
                case "Warleader" -> List.of(Keyword.HASTE);
                case "Packmaster" -> List.of(Keyword.HASTE, Keyword.TRAMPLE);
                default -> List.of(Keyword.FLYING, Keyword.VIGILANCE, Keyword.DEATHTOUCH, Keyword.HASTE, Keyword.TRAMPLE);
            };
            for (Keyword keyword : granted) {
                assertTrue(ally.hasKeyword(keyword), head);
                assertEquals(leader.hasKeyword(keyword), head.equals("Packmaster"), head);
                assertFalse(enemy.hasKeyword(keyword), head);
                assertFalse(bear.hasKeyword(keyword), head);
            }
        }
    }

    @Test
    public void sharedTypeDiscountAndGraveyardPermissionFollowTheLeader() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card elf = addCardToZone("Elvish Visionary", p, ZoneType.Graveyard);
        Card bear = addCardToZone("Runeclaw Bear", p, ZoneType.Graveyard);
        Card enemy = addCardToZone("Elvish Visionary", p.getSingleOpponent(), ZoneType.Graveyard);
        Card leader = play(p, elfWith("Grave Sovereign"));
        assertEquals(elf.mayPlay(p).size(), 1);
        assertTrue(bear.mayPlay(p).isEmpty());
        assertTrue(enemy.mayPlay(p).isEmpty());
        assertTrue(enemy.mayPlay(p.getSingleOpponent()).isEmpty());
        play(p, elfWith("Ancestor's Wisdom"));
        var recast = GameActionUtil.getAlternativeCosts(elf.getSpells().get(0), p, false).get(0);
        var payable = new ManaCostBeingPaid(elf.getManaCost());
        CostAdjustment.adjust(payable, recast, p, null, true, false);
        assertEquals(payable.getConvertedManaCost(), 1);
        game.getAction().moveToGraveyard(leader, null);
        resolveTriggers(game);
        assertTrue(elf.mayPlay(p).isEmpty());
        addCardsToLibrary(p, 4);
        castSpell(p, "Runeclaw Bear");
        castSpell(p.getSingleOpponent(), "Llanowar Elves");
        assertTrue(p.getCardsIn(ZoneType.Hand).isEmpty());
        castSpell(p, "Llanowar Elves");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1);
    }

    @Test
    public void matchingCastsEntriesTokensAndDeathsAreDistinct() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 10);
        play(p, elfWith("Broodmother"));
        play(p, elfWith("Soul Harvester"));
        play(p, elfWith("Loremaster"));
        castSpell(p, "Runeclaw Bear");
        castSpell(p.getSingleOpponent(), "Llanowar Elves");
        assertTrue(p.getCardsIn(ZoneType.Hand).isEmpty());
        assertFalse(p.getCreaturesInPlay().anyMatch(Card::isToken));
        castSpell(p, "Llanowar Elves");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 1, "Only the nontoken Elf entered");
        List<Card> tokens = p.getCreaturesInPlay().filter(Card::isToken);
        assertEquals(tokens.size(), 1);
        Card token = tokens.get(0);
        assertTrue(token.isGreen());
        assertTrue(token.getType().hasCreatureType("Shapeshifter"));
        assertTrue(token.hasKeyword(Keyword.CHANGELING));
        assertEquals(token.getNetPower(), 1);
        int life = p.getLife();
        game.copyLastState();
        token.setDamage(1);
        resolveTriggers(game);
        assertEquals(p.getLife(), life - 1);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
    }

    @Test
    public void hiveMindChecksTheEnteringCreatureAndTheControllerOfTheTrigger() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player enemy = p.getSingleOpponent();
        addCardsToLibrary(p, 6);
        addCardsToLibrary(enemy, 4);
        play(p, elfWith("Hive Mind"));
        castSpell(p, "Elvish Visionary");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        castSpell(p, "Wall of Omens");
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 3);
        castSpell(enemy, "Elvish Visionary");
        assertEquals(enemy.getCardsIn(ZoneType.Hand).size(), 1);
    }

    @Test
    public void grandStrategistCountsOnlyMatchingCombatDamageSources() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 8);
        Card leader = play(p, elfWith("Grand Strategist"));
        Card ally = addCard("Llanowar Elves", p);
        Card bear = addCard("Runeclaw Bear", p);
        for (boolean combat : List.of(false, true)) {
            CardDamageTable damage = new CardDamageTable();
            for (Card source : List.of(leader, ally, bear)) damage.put(source, p.getSingleOpponent(), 2);
            game.getAction().dealDamage(combat, damage, new CardDamageTable(), new GameEntityCounterTable(), null);
            resolveTriggers(game);
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), combat ? 2 : 0);
        }
    }

    @Test
    public void deathEffectsSeeLastKnownPowerAndProduceRealAdventureProgress() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        ChampionProgress progress = new ChampionProgress();
        AdventurePlayer hero = new AdventurePlayer();
        hero.addShards(named("Verdant").price());
        progress.record(Map.of(Feat.RAMP, named("Verdant").target()));
        assertTrue(progress.purchase(hero, named("Verdant"), false));
        ChampionBattle battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        addCardsToLibrary(p, 5);
        ChampionBuild build = ChampionBuild.starter().with(named("Lich"), false)
                .with(named("Claws"), true).with(named("Swarm"), false);
        Card permanent = play(p, build);
        assertEquals(permanent.getNetPower(), 3);
        game.copyLastState();
        permanent.setDamage(permanent.getNetToughness());
        resolveTriggers(game);
        assertEquals(p.getCreaturesInPlay().size(), 3);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2);
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        battle.settle(progress);
        assertEquals(progress.count(named("Swarm")), 3);
        assertEquals(progress.count(named("Scholar")), 2);
        assertEquals(progress.count(named("Skeleton")), 1);
    }

    @Test
    public void castAgainOnlyAppliesToTheAffectedCardInItsOwnersGraveyard() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card other = addCardToZone("Llanowar Elves", p, ZoneType.Graveyard);
        Card permanent = play(p, ChampionBuild.starter().with(named("Ethereal"), false));
        assertTrue(permanent.mayPlay(p).isEmpty());
        Card dead = game.getAction().moveToGraveyard(permanent, null);
        resolveTriggers(game);
        assertEquals(dead.mayPlay(p).size(), 1);
        assertTrue(dead.mayPlay(p.getSingleOpponent()).isEmpty());
        assertTrue(other.mayPlay(p).isEmpty());
        var options = GameActionUtil.getAlternativeCosts(dead.getSpells().get(0), p, false);
        assertEquals(options.size(), 1);
        var recast = options.get(0);
        var cost = CostAdjustment.adjust(recast.getPayCosts(), recast, false);
        assertEquals(cost.getTotalMana().getCMC(), dead.getManaCost().getCMC() + 2);
    }

    @Test
    public void graveyardDiscountOnlyCountsOwnCreatureCardsAndRetainsPips() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardToZone("Llanowar Elves", p, ZoneType.Graveyard);
        addCardToZone("Forest", p, ZoneType.Graveyard);
        addCardToZone("Runeclaw Bear", p.getSingleOpponent(), ZoneType.Graveyard);
        var build = ChampionBuild.starter().with(named("Ancestral"), false);
        Card card = Card.fromPaperCard(build.card(), p);
        p.getZone(ZoneType.Hand).add(card);
        var spell = card.getSpells().get(0);
        spell.setActivatingPlayer(p);
        for (int creatures = 1; creatures <= 5; creatures++) {
            var payable = new ManaCostBeingPaid(card.getManaCost());
            CostAdjustment.adjust(payable, spell, p, null, true, false);
            assertEquals(payable.getConvertedManaCost(), Math.max(2, 5 - creatures));
            addCardToZone("Runeclaw Bear", p, ZoneType.Graveyard);
        }
    }

    @Test
    public void damageReflectionAndDeathAbilityAreSeparateAndUseRealDamage() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opponent = p.getSingleOpponent();
        ChampionBattle battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        int initial = opponent.getLife();
        Card attacker = addCard("Runeclaw Bear", opponent);
        Card champion = play(p, ChampionBuild.starter().with(named("Crown of Thorns"), false)
                .with(named("Ember"), false).with(named("Rooted"), false));
        champion.setTapped(true);
        assertFalse(champion.untap(p));
        assertTrue(champion.untap());
        game.copyLastState();
        CardDamageTable damage = new CardDamageTable();
        damage.put(attacker, champion, 2);
        game.getAction().dealDamage(false, damage, new CardDamageTable(), new GameEntityCounterTable(), null);
        resolveTriggers(game);
        assertEquals(opponent.getLife(), initial - 2);
        game.copyLastState();
        champion.setDamage(champion.getNetToughness());
        resolveTriggers(game);
        assertEquals(opponent.getLife(), initial - 4);
        ChampionProgress progress = new ChampionProgress();
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        battle.settle(progress);
        assertEquals(progress.count(named("Ember")), 4);
    }

    @Test
    public void lootingAndRaisingResolveAlongsideOtherEnterTriggers() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 8);
        play(p, ChampionBuild.starter().with(named("Intelligent"), false));
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), 0);
        assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), 1);
        Card caller = play(p, ChampionBuild.starter().with(named("Gravecaller"), false)
                .with(named("Mirrored"), false));
        assertTrue(caller.getType().hasCreatureType("Zombie"));
        assertTrue(caller.getType().hasCreatureType("Illusion"));
        assertEquals(p.getCreaturesInPlay().size(), 5);
        assertEquals(p.getCreaturesInPlay().stream().filter(c -> c.isToken() && c.getType().hasCreatureType("Zombie")
                && !c.getType().hasCreatureType("Illusion") && c.getNetPower() == 2 && c.getNetToughness() == 2).count(), 2L);
    }

    @Test
    public void variableManaKeepsTheAnnouncedValueSeparateFromOtherParts() {
        for (int x : List.of(0, 1, 4)) {
            Game game = initAndCreateGame();
            Player owner = game.getPlayers().get(1);
            addCardsToLibrary(owner, 4);
            // Researcher adds a fixed cost. Plating lets a zero-counter Hydra survive.
            var build = baseBuild("Hydra", "Researcher", "Plating").with(named("Hydra"), x > 0);
            Card card = Card.fromPaperCard(build.card(), owner);
            assertEquals(card.getManaCost().toString(), "{X}{1}{G}");
            assertEquals(card.getManaCost().getCMC(), 2);
            owner.getZone(ZoneType.Hand).add(card);
            var spell = card.getSpells().get(0);
            spell.setActivatingPlayer(owner);
            spell.setXManaCostPaid(x);
            spell.setHostCard(game.getAction().moveToStack(card, spell));
            game.getStack().add(spell);
            resolveTriggers(game);
            Card hydra = owner.getCreaturesInPlay().get(0);
            assertEquals(hydra.getCounters(CounterEnumType.P1P1), x);
            assertEquals(hydra.getNetPower(), x);
            assertEquals(hydra.getNetToughness(), x + 1);
            assertEquals(hydra.hasKeyword(Keyword.TRAMPLE), x > 0);
            assertEquals(owner.getCardsIn(ZoneType.Hand).size(), 1);
        }
        Player owner = initAndCreateGame().getPlayers().get(1);
        var discounted = baseBuild("Hydra", "Guardian");
        assertEquals(discounted.card().getMainFace().getManaCost().toString(), "{X}{G}");
        play(owner, discounted);
        assertTrue(owner.getCreaturesInPlay().isEmpty(), "Without a cast, X is zero and the unmodified 0/0 dies");
    }

    @Test
    public void specializedBodiesFollowTheirOwnBranches() {
        var progress = new ChampionProgress();
        progress.record(Map.of(Feat.HUMAN, 8, Feat.KNIGHT, 12, Feat.ZERO, 8));
        assertTrue(progress.unlocked(named("Soldier")));
        assertTrue(progress.unlocked(named("Wall")));
        assertEquals(progress.count(named("Knight")), 0);
        progress.record(Map.of(Feat.HUMAN, 12, Feat.KNIGHT, 11));
        assertFalse(progress.unlocked(named("Knight")));
        progress.record(Map.of(Feat.KNIGHT, 1));
        assertTrue(progress.unlocked(named("Knight")));

        assertEquals(named("Wall").parents(), List.of("Human"));
        assertEquals(named("Rampart").parents(), List.of("Wall"));
        assertEquals(named("Archive Wall").parents(), List.of("Rampart"));
        assertTrue(named("Spellmaw Hydra").parents().contains("Hydra"));
        assertEquals(named("Foundry Construct").parents(), List.of("Construct"));
        var p = initAndCreateGame().getPlayers().get(1);
        addCardsToLibrary(p, 3);
        for (String part : List.of("Wall", "Rampart", "Archive Wall")) {
            assertTrue(play(p, baseBuild(part)).hasKeyword(Keyword.DEFENDER));
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), part.equals("Archive Wall") ? 1 : 0);
        }
        Card basic = play(p, baseBuild("Construct"));
        play(p, baseBuild("Foundry Construct"));
        assertTrue(basic.isArtifact());
        assertEquals(basic.getNetPower(), 2);
        assertEquals(basic.getNetToughness(), 2);
        for (boolean mastered : List.of(false, true)) {
            Card tree = play(p, ChampionBuild.starter().with(named("Treefolk"), mastered));
            assertEquals(tree.getManaCost().toString(), "{1}{G}");
            assertEquals(tree.getNetPower(), 1);
            assertEquals(tree.getNetToughness(), mastered ? 4 : 3);
        }
    }

    @Test
    public void entryEffectsAndArtifactsWorkTogether() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Card advisor = play(p, baseBuild("Advisor", "Two Heads", "Alloy"));
        assertTrue(advisor.isArtifact());
        assertEquals(advisor.getCounters(CounterEnumType.P1P1), 1);
        assertEquals(p.getCardsIn(ZoneType.Battlefield).stream().filter(Card::isToken).count(), 2L);
        Card construct = play(p, baseBuild("Foundry Construct"));
        assertEquals(construct.getNetPower(), 4);
        var golem = play(p, baseBuild("Golem"));
        assertTrue(golem.isArtifact());
        assertEquals(construct.getNetPower(), 5);
        for (var caster : game.getPlayers()) {
            for (String name : List.of("Runeclaw Bear", "Myr Sire")) {
                Card test = addCardToZone(name, caster, ZoneType.Hand);
                var spell = test.getSpells().get(0);
                spell.setActivatingPlayer(caster);
                var cost = CostAdjustment.adjust(spell.getPayCosts(), spell, false);
                assertEquals(cost.getTotalMana().getCMC(), test.isArtifact() ? 2 : 3);
            }
        }
        var fungus = play(p, baseBuild("Fungus", "Two Heads"));
        assertEquals(p.getCreaturesInPlay().stream().filter(a -> a.getType().hasCreatureType("Saproling")).count(), 2L);
        assertTrue(fungus.getManaAbilities().get(0).getManaPart().isAnyMana());
    }

    @Test
    public void castAndSecondDrawTriggersArePerController() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        addCardsToLibrary(p, 10);
        var faerie = play(p, baseBuild("Faerie"));
        var hydra = play(p, baseBuild("Spellmaw Hydra"));
        var adept = play(p, baseBuild("Magus", "Wildfire"));
        var monk = play(p, baseBuild("Abbot"));
        castSpell(p.getSingleOpponent(), "Dark Ritual");
        assertEquals(adept.getNetPower(), 1);
        assertEquals(hydra.getNetPower(), 3);
        int life = p.getSingleOpponent().getLife();
        castSpell(p, "Divination");
        assertEquals(faerie.getNetPower(), 2);
        assertEquals(hydra.getNetPower(), 4);
        assertEquals(adept.getNetPower(), 3);
        assertEquals(monk.getNetPower(), 4);
        assertEquals(p.getSingleOpponent().getLife(), life - 2);
        assertEquals(p.getCreaturesInPlay().size(), 5);
        castSpell(p, "Divination");
        assertEquals(faerie.getNetPower(), 2);
        assertEquals(p.getCreaturesInPlay().size(), 6);
    }

    @Test
    public void everyPartHasAnIconAndEveryBodyHasPackagedArt() throws IOException {
        Set<String> icons = atlasRegions("ui/soulforge.atlas");
        Set<String> portraits = atlasRegions(ChampionCard.ART_ATLAS);
        for (ChampionPart part : ChampionPart.all()) {
            assertTrue(icons.contains(part.icon()), part.name());
            if (part.slot() == Slot.Body) assertTrue(portraits.contains(part.key()), part.name());
        }
    }

    private static Set<String> atlasRegions(String filename) throws IOException {
        FileHandle file = new FileHandle(ForgeConstants.ADVENTURE_COMMON_DIR + filename);
        TextureAtlasData atlas = new TextureAtlasData(file, file.parent(), false);
        Set<String> names = new HashSet<>();
        for (var page : atlas.getPages()) {
            var image = ImageIO.read(page.textureFile.file());
            assertNotNull(image, page.textureFile.path());
            for (var sprite : atlas.getRegions()) {
                if (sprite.page != page) continue;
                assertTrue(names.add(sprite.name), sprite.name);
                assertTrue(sprite.left >= 0 && sprite.top >= 0 && sprite.width > 0 && sprite.height > 0
                        && sprite.left + sprite.width <= image.getWidth()
                        && sprite.top + sprite.height <= image.getHeight(), sprite.name);
            }
        }
        return names;
    }

    @Test
    public void allPartsAreReachableAndBothFormsProducePlayableCards() {
        Player owner = initAndCreateGame().getPlayers().get(1);
        Set<String> reachable = new HashSet<>();
        int size;
        do {
            size = reachable.size();
            for (ChampionPart part : ChampionPart.all()) {
                if (reachable.containsAll(part.parents())) {
                    reachable.add(part.name());
                }
            }
        } while (size != reachable.size());
        assertEquals(reachable.size(), ChampionPart.all().size(), "Check for circular prerequisites");
        assertTrue(ChampionPart.in(Slot.Body).size() >= 100);
        // Changeling is a 2/2 for two generic mana, so the whole modifier is reflected in the printed cost.
        ChampionBuild benchmark = baseBuild("Changeling");
        Set<List<?>> forms = new HashSet<>();
        for (ChampionPart part : ChampionPart.all()) {
            assertNotEquals(part.base(), part.mastered(), part.name());
            assertTrue(part.mastered().generic() + part.mastered().mana().length()
                    <= part.base().generic() + part.base().mana().length(), part.name());
            assertTrue(part.mastered().power() >= part.base().power(), part.name());
            assertTrue(part.mastered().toughness() >= part.base().toughness(), part.name());
            for (boolean mastery : List.of(false, true)) {
                ChampionCard paper = benchmark.with(part, mastery).card();
                var face = paper.getMainFace();
                // Ignore a cosmetic type change or reordered symbols and keywords when checking for duplicates.
                assertTrue(forms.add(List.of(part.slot() == Slot.Body, face.getManaCost(), face.getPower(),
                        face.getToughness(), part.form(mastery).abilities().stream().sorted().toList())),
                        part.name() + " " + part.form(mastery));
                Card card = Card.fromPaperCard(paper, owner);
                assertTrue(card.isCreature(), part.name());
                assertFalse(card.getSpells().isEmpty(), part.name());
                assertEquals(card.getPaperCard(), paper, part.name());
            }
        }
    }

    @Test
    public void cardAssemblyKeepsColoredManaAndDoesNotStaleCache() {
        Player owner = initAndCreateGame().getPlayers().get(1);
        ChampionBuild elf = ChampionBuild.starter().with(named("Elf"), false);
        Card basic = Card.fromPaperCard(elf.card(), owner);
        assertEquals(basic.getManaCost().toString(), "{1}{G}");
        assertEquals(basic.getBasePower(), 1);
        assertEquals(basic.getManaAbilities().size(), 1);
        Card mastered = Card.fromPaperCard(elf.with(named("Elf"), true).card(), owner);
        assertEquals(mastered.getManaCost().toString(), "{G}");
        assertEquals(mastered.getManaAbilities().size(), 1);
        assertNotSame(Card.getCardForUi(elf.card()), Card.getCardForUi(elf.with(named("Elf"), true).card()));
        ChampionBuild fast = elf.with(named("Fast"), false).with(named("No Arms"), false);
        Card haste = Card.fromPaperCard(fast.card(), owner);
        assertEquals(haste.getManaCost().toString(), "{R}{G}");
        assertTrue(haste.hasKeyword(Keyword.HASTE));
        assertEquals(haste.getBasePower(), 0);
        assertEquals(Card.fromPaperCard(fast.with(named("Fast"), true).card(), owner).getManaCost().toString(), "{G}");
        Card bird = Card.fromPaperCard(elf.with(named("Bird"), false).card(), owner);
        assertEquals(bird.getManaCost().toString(), "{1}{U}");
        assertTrue(bird.hasKeyword(Keyword.FLYING));
        assertEquals(bird.getBaseToughness(), 1);
        Card changeling = Card.fromPaperCard(elf.with(named("Changeling"), false).card(), owner);
        assertEquals(changeling.getManaCost().toString(), "{2}");
        assertTrue(changeling.hasKeyword(Keyword.CHANGELING));
        assertTrue(changeling.getType().hasCreatureType("Shapeshifter"));
        Card avatar = Card.fromPaperCard(elf.with(named("Avatar"), false).card(), owner);
        assertEquals(avatar.getManaCost().toString(), "{W}{U}{B}{R}{G}");
        for (Keyword k : List.of(Keyword.FLYING, Keyword.TRAMPLE, Keyword.HASTE, Keyword.LIFELINK, Keyword.DEATHTOUCH))
            assertTrue(avatar.hasKeyword(k));
    }

    @Test
    public void startersAndTheirDiscountsKeepTheSameBodyAndAbilities() {
        var starters = Map.of("Human", "W", "Bird", "U", "Skeleton", "B", "Goblin", "R", "Elf", "G");
        var progress = new ChampionProgress();
        var p = initAndCreateGame().getPlayers().get(1);
        for (var part : ChampionPart.in(Slot.Body)) {
            assertEquals(progress.unlocked(part), starters.containsKey(part.name()), part.name());
            if (!progress.unlocked(part)) continue;
            assertTrue(part.parents().isEmpty());
            var base = part.base();
            assertEquals(base.generic(), 1);
            assertEquals(base.mana(), starters.get(part.name()));
            assertEquals(part.mastered(), new ChampionPart.Form(0, base.mana(), base.power(), base.toughness(), base.abilities()));
            for (boolean mastery : List.of(false, true)) {
                var card = Card.fromPaperCard(ChampionBuild.starter().with(part, mastery).card(), p);
                assertTrue(card.getType().hasCreatureType(part.name()));
                assertEquals(card.getManaCost().toString(), (mastery ? "" : "{1}") + "{" + base.mana() + "}");
            }
        }
        assertEquals(named("Merfolk").parents(), List.of("Bird"));
        assertEquals(named("Vampire").parents(), List.of("Bat"));
        assertEquals(named("Drake").types(), "Drake");
        assertEquals(named("Soldier").types(), "Human Soldier");
    }

    @Test
    public void powerTypeAndLifeGoalsUseActualCastAndLifeEvents() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        var progress = new ChampionProgress();
        progress.record(Map.of(Feat.MIGHT, named("Beast").target(), Feat.BLUE, named("Siren").target(),
                Feat.HUMAN, named("Soldier").target()));
        progress.record(Map.of(Feat.BIG, named("Giant").target()));
        assertTrue(progress.available(named("Green Titan")));
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        castSpell(p, "Merfolk of the Pearl Trident");
        castSpell(p, "Phantasmal Bear");
        castSpell(p, "Youthful Knight");
        castSpell(p, "Elite Vanguard");
        castSpell(p, "Centaur Courser");
        castSpell(p, "Colossal Dreadmaw");
        castSpell(p, "Spined Wurm");
        castSpell(p, "Llanowar Elves");
        castSpell(p.getSingleOpponent(), "Colossal Dreadmaw");
        castSpell(p, "Centaur Healer");
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        battle.settle(progress);
        assertEquals(progress.count(named("Merfolk")), 1);
        assertEquals(progress.count(named("Illusion")), 1);
        assertEquals(progress.count(named("Knight")), 1, "Only the Knight counts, even though both are Humans");
        assertEquals(progress.count(named("Beast")), 4);
        assertEquals(progress.count(named("Giant")), 2);
        assertEquals(progress.count(named("Green Titan")), 1);
        assertEquals(progress.count(named("Elf Scout")), 1);
        assertEquals(progress.count(named("Cleric")), 3);
    }

    @Test
    public void targetingAnIllusionWithAFriendlySpellOrOpposingAbilitySacrificesIt() {
        for (boolean ownSpell : List.of(true, false)) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            Card illusion = play(p, ChampionBuild.starter().with(named("Illusion"), !ownSpell));
            assertEquals(illusion.getManaCost().toString(), "{U}");
            assertTrue(illusion.getType().hasCreatureType("Illusion"));
            assertEquals(illusion.getBasePower(), ownSpell ? 2 : 3);
            assertEquals(illusion.getBaseToughness(), 2);
            Player caster = ownSpell ? p : p.getSingleOpponent();
            Card source = ownSpell ? addCardToZone("Giant Growth", caster, ZoneType.Hand)
                    : addCard("Prodigal Sorcerer", caster);
            var target = ownSpell ? source.getSpells().get(0)
                    : source.getSpellAbilities().stream().filter(sa -> sa.isActivatedAbility() && sa.usesTargeting())
                    .findFirst().orElseThrow();
            target.setActivatingPlayer(caster);
            target.getTargets().add(illusion);
            if (ownSpell) game.getAction().moveToStack(source, target);
            game.getStack().add(target);
            resolveTriggers(game);
            assertTrue(p.getCreaturesInPlay().isEmpty());
            assertTrue(p.getCardsIn(ZoneType.Graveyard).stream().anyMatch(c -> c.getId() == illusion.getId()));
        }
    }

    @Test
    public void phoenixReturnsAtOwnCombatOnlyAfterThreeSpellsAndCountsOneTurn() {
        for (int casts : List.of(2, 3, 4)) {
            checkPhoenix(casts, false);
        }
        checkPhoenix(3, true);
    }

    private void checkPhoenix(int casts, boolean opposingTurn) {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        var hero = new AdventurePlayer();
        hero.addShards(1000);
        var progress = new ChampionProgress();
        var ember = named("Ember");
        progress.record(Map.of(ember.feat(), ember.target()));
        assertTrue(progress.purchase(hero, ember, false));
        var battle = new ChampionBattle();
        battle.trackGame(game, p.getRegisteredPlayer());
        var bird = play(p, ChampionBuild.starter().with(named("Phoenix"), false));
        game.getAction().moveToGraveyard(bird, null);
        if (opposingTurn) game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p.getSingleOpponent());
        for (int i = 0; i < casts; i++) castSpell(p, i % 2 == 0 ? "Dark Ritual" : "Rite of Flame");
        assertTrue(p.getCreaturesInPlay().isEmpty());
        game.getPhaseHandler().devAdvanceToPhase(PhaseType.COMBAT_BEGIN, () -> resolveTriggers(game));
        resolveTriggers(game);
        int expected = !opposingTurn && casts >= 3 ? 1 : 0;
        assertEquals(p.getCreaturesInPlay().size(), expected, "casts " + casts);
        game.fireEvent(new GameEventGameOutcome(1, List.of(), "", ""));
        battle.settle(progress);
        assertEquals(progress.count(named("Phoenix")), expected);
    }

    @Test
    public void undyingRequiresAnActualReturnAndAWinInTheSameDuel() {
        for (int returns : List.of(0, 1, 2)) {
            Game game = initAndCreateGame();
            Player p = game.getPlayers().get(1);
            var hero = new AdventurePlayer();
            hero.addShards(1000);
            var progress = new ChampionProgress();
            var umbral = named("Umbral");
            progress.record(Map.of(umbral.feat(), umbral.target()));
            assertTrue(progress.purchase(hero, umbral, false));
            var battle = new ChampionBattle();
            battle.trackGame(game, p.getRegisteredPlayer());
            var card = addCard("Grizzly Bears", p);
            for (int i = 0; i <= returns; i++) {
                card = game.getAction().moveToGraveyard(card, null);
                if (i < returns) card = game.getAction().moveToPlay(card, null, AbilityKey.newMap());
            }
            (returns == 1 ? p : p.getSingleOpponent()).concede();
            game.getAction().checkStateEffects(true);
            battle.settle(progress);
            assertEquals(progress.count(named("Undying")), returns == 2 ? 1 : 0);
        }
    }

    @Test
    public void bothTiersOfPrismCrestAndResearcherKeepTheirOriginalAbility() {
        for (boolean mastered : List.of(false, true)) {
            var p = initAndCreateGame().getPlayers().get(1);
            var wall = ChampionBuild.starter().with(named("Archive Wall"), false);
            addCardsToLibrary(p, 6);
            var card = play(p, wall.with(named("Researcher"), mastered));
            assertEquals(card.getManaCost().toString(), mastered ? "{1}{W}" : "{2}{W}");
            assertEquals(p.getCardsIn(ZoneType.Hand).size(), 2, "Archive Wall and Researcher both trigger once");
            var fixer = play(p, wall.with(named("Prism Crest"), mastered));
            assertEquals(fixer.getManaCost().getCMC(), mastered ? 2 : 3);
            assertEquals(fixer.getManaAbilities().size(), 1);
            var mana = fixer.getManaAbilities().get(0);
            assertTrue(mana.getPayCosts().hasTapCost());
            assertTrue(mana.getManaPart().isAnyMana());
        }
    }

    @Test
    public void legacySaveKeysRemainStableAcrossBodyRenamesAndMasteries() {
        var old = new SaveFileData();
        old.store("unlocked:Bird", true);
        old.store("count:Bird", 12);
        old.store("tracked", "Bird");
        old.store("mastered:Hatchling", true);
        old.store("unlocked:Human Soldier", true);
        old.store("unlocked:Titan", true);
        var decks = List.of(new Deck("Flock"), new Deck("Starter"), new Deck("Infantry"), new Deck("Ramp"),
                new Deck("Defenders"), new Deck("Counters"), new Deck("Artifacts"));
        String[] ids = {"Bird", "Hatchling", "Human Soldier", "Titan", "Wall", "Hydra", "Construct"};
        String[] now = {"Drake", "Bird", "Soldier", "Green Titan", "Archive Wall", "Spellmaw Hydra", "Foundry Construct"};
        for (String key : List.of("Wall", "Hydra", "Construct")) {
            old.store("unlocked:" + key, true);
            old.store("mastered:" + key, true);
        }
        for (int i = 0; i < decks.size(); i++) {
            var slot = new SaveFileData();
            slot.store("Body", ids[i]);
            slot.store("mastered:Body", i == 1 || i >= 4);
            slot.store("section", DeckSection.Main.name());
            old.store("deck:" + i, slot);
        }
        var save = new SaveFileData();
        save.store("soulforge", old);
        var soulforge = new Soulforge();
        soulforge.load(save, decks);
        assertSame(soulforge.progress().tracked(), named("Drake"));
        assertEquals(soulforge.progress().count(named("Drake")), 12);
        for (int i = 0; i < decks.size(); i++) {
            var body = soulforge.build(decks.get(i)).get(Slot.Body);
            assertSame(body.part(), named(now[i]));
            assertEquals(body.mastered(), i == 1 || i >= 4);
            assertEquals(Soulforge.placement(decks.get(i)), DeckSection.Main);
        }
    }

    @Test
    public void onlyNewCastsAfterTheLastParentCount() {
        ChampionProgress progress = new ChampionProgress();
        ChampionPart changeling = named("Changeling");
        assertTrue(progress.visible(changeling));
        assertFalse(progress.available(changeling));
        progress.record(Map.of(Feat.SHAPESHIFTER, 100, Feat.BLUE, 15, Feat.ZOMBIE, 15));
        assertTrue(progress.unlocked(named("Siren")));
        assertTrue(progress.unlocked(named("Zombie")));
        assertFalse(progress.unlocked(named("Merfolk")));
        progress.record(Map.of(Feat.MERFOLK, named("Merfolk").target(), Feat.SHAPESHIFTER, 10));
        assertTrue(progress.available(changeling));
        assertEquals(progress.count(changeling), 0);
        progress.record(Map.of(Feat.SHAPESHIFTER, 9));
        assertFalse(progress.unlocked(changeling));
        progress.record(Map.of(Feat.SHAPESHIFTER, 1));
        assertTrue(progress.unlocked(changeling));
    }

    @Test
    public void allMasteriesAreEarnableAndAvatarRequiresAllFiveElementals() {
        ChampionProgress progress = new ChampionProgress();
        AdventurePlayer player = new AdventurePlayer();
        player.addShards(100000);
        ChampionPart avatar = named("Avatar");
        assertFalse(progress.visible(avatar));
        Set<Character> colors = new HashSet<>();
        for (String key : avatar.parents()) {
            ChampionPart elemental = named(key);
            assertEquals(elemental.types(), "Elemental");
            colors.add(elemental.color());
        }
        assertEquals(colors, Set.of('W', 'U', 'B', 'R', 'G'));
        var results = new EnumMap<Feat, Integer>(Feat.class);
        for (Feat feat : Feat.values()) results.put(feat, 1000);
        // Hold one Elemental back while the other branches reach their final tiers.
        ChampionPart last = named(avatar.parents().get(0));
        for (int i = 0; i < 15; i++) {
            progress.record(results);
            for (ChampionPart part : ChampionPart.all()) {
                if (part != last && progress.ready(part)) {
                    assertTrue(progress.purchase(player, part, progress.unlocked(part)), part.name());
                }
            }
        }
        assertTrue(progress.visible(avatar));
        assertFalse(progress.unlocked(avatar));
        assertTrue(progress.purchase(player, last, false));
        assertTrue(progress.unlocked(avatar));
        for (int i = 0; i < 5; i++) {
            progress.record(results);
            for (ChampionPart part : ChampionPart.all()) {
                if (progress.ready(part)) assertTrue(progress.purchase(player, part, progress.unlocked(part)));
            }
        }
        for (ChampionPart part : ChampionPart.all()) {
            assertTrue(progress.mastered(part), part.name());
        }
    }

    @Test
    public void websExpandOutwardAndFocusPreservesAllConnections() {
        for (Slot slot : Slot.values()) {
            ChampionWeb overview = ChampionWeb.overview(slot);
            Set<String> shown = new HashSet<>();
            for (ChampionWeb.Link link : overview.links()) {
                assertTrue(link.to().part().parents().contains(link.from().part().name()));
                shown.add(link.from().part().name() + "/" + link.to().part().name());
            }
            for (ChampionPart part : ChampionPart.in(slot)) {
                var node = overview.node(part);
                assertNotNull(node, part.name());
                if (part.central()) assertTrue(node.distance() < ChampionWeb.CORE_RADIUS);
                else assertInsideColor(overview, node);
                Set<String> neighbors = new HashSet<>(part.parents());
                for (String key : part.parents()) {
                    ChampionPart parent = named(key);
                    if (!part.central()) assertTrue(overview.node(parent).distance() < node.distance(), part.name());
                    if (part.color() == parent.color()) assertTrue(shown.contains(key + "/" + part.name()), part.name());
                }
                for (ChampionPart other : ChampionPart.in(slot)) {
                    if (other.parents().contains(part.name())) neighbors.add(other.name());
                }
                ChampionWeb focused = ChampionWeb.focus(part);
                assertEquals(focused.node(part).distance(), 0f);
                for (ChampionWeb.Link link : focused.links()) {
                    var other = link.from().part() == part ? link.to() : link.from();
                    assertTrue(neighbors.remove(other.part().name()), part.name());
                    if (!other.part().central()) assertInsideColor(focused, other);
                }
                assertTrue(neighbors.isEmpty(), "Missing connections for " + part.name());
            }
        }
    }

    private void assertInsideColor(ChampionWeb web, ChampionWeb.Node node) {
        int sector = ChampionPart.COLORS.indexOf(node.part().color());
        double angle = Math.atan2(node.x(), -node.y());
        if (angle < 0 && sector > 0) angle += Math.PI * 2;
        double start = web.boundary(sector - 1) - (sector == 0 ? Math.PI * 2 : 0);
        assertTrue(angle > start && angle < web.boundary(sector), node.part().name());
    }

    @Test
    public void newlyDiscoveredPartsRemainUnseenAcrossSavesUntilInspected() {
        Soulforge forge = new Soulforge();
        ChampionProgress progress = forge.progress();
        assertEquals(progress.newCount(), 0);
        progress.record(Map.of(Feat.FLYER, 20, Feat.HUMAN, 8));
        assertTrue(progress.isNew(named("Angel")));
        assertTrue(progress.isNew(named("Drake")));
        assertFalse(progress.isNew(named("Human")));
        progress.markSeen(named("Drake"));
        SaveFileData data = new SaveFileData();
        forge.save(data, List.of());
        Soulforge restored = new Soulforge();
        restored.load(data, List.of());
        assertFalse(restored.progress().isNew(named("Drake")));
        assertTrue(restored.progress().isNew(named("Angel")));
        restored.progress().markAllSeen();
        assertEquals(restored.progress().newCount(), 0);
        assertTrue(restored.progress().unlocked(named("Angel")));
    }

    @Test
    public void trackedGoalsFollowTheCharacterAndClearWhenEarned() {
        Soulforge forge = new Soulforge();
        var progress = forge.progress();
        progress.track(named("Avatar"));
        assertNull(progress.tracked(), "Debug reveal must not enable hidden objectives");
        ChampionPart part = named("Drake");
        progress.track(part);
        progress.record(Map.of(Feat.FLYER, 4));
        assertEquals(progress.trackedProgress(), "4 / " + part.target());
        SaveFileData save = new SaveFileData();
        forge.save(save, List.of());
        Soulforge loaded = new Soulforge();
        loaded.load(save, List.of());
        assertSame(loaded.progress().tracked(), part);
        loaded.progress().record(Map.of(Feat.FLYER, part.target() - 4));
        assertTrue(loaded.progress().unlocked(part));
        assertNull(loaded.progress().tracked());
    }

    @Test
    public void masteryUsesItsOwnObjectiveAndStartsAfterUnlock() {
        ChampionProgress progress = new ChampionProgress();
        ChampionPart fast = named("Fast");
        progress.record(Map.of(Feat.RED, fast.target(), Feat.HASTE, 100));
        assertTrue(progress.unlocked(fast));
        assertEquals(progress.count(fast), 0);
        progress.record(Map.of(Feat.RED, 100));
        assertFalse(progress.ready(fast));
        progress.record(Map.of(Feat.HASTE, fast.masteryTarget()));
        assertTrue(progress.ready(fast));
    }

    @Test
    public void progressShardsAndDeckSpecificTiersSurviveRoundTrip() {
        Soulforge forge = new Soulforge();
        AdventurePlayer player = new AdventurePlayer();
        ChampionPart elf = named("Elf");
        ChampionBuild base = ChampionBuild.starter().with(elf, false);
        ChampionBuild master = base.with(elf, true).renamed("Wildroot");
        Deck a = new Deck("Elves");
        Deck b = new Deck("Elves");
        assertFalse(forge.equip(a, master));
        forge.progress().record(Map.of(Feat.ELF, elf.masteryTarget()));
        assertFalse(forge.progress().purchase(player, elf, true));
        player.addShards(elf.masteryPrice() + 5);
        assertTrue(forge.progress().purchase(player, elf, true));
        assertFalse(forge.progress().purchase(player, elf, true));
        assertEquals(player.getShards(), 5);
        a.getMain().add(ChampionBuild.starter().card());
        assertTrue(forge.equip(a, master));
        assertTrue(forge.equip(b, base));
        assertTrue(b.isEmpty());
        b.getOrCreate(DeckSection.Sideboard).add(base.card());
        SaveFileData save = new SaveFileData();
        forge.save(save, List.of(b, a));
        assertEquals(Soulforge.printedCards(a.getMain()), new String[] {""});
        Soulforge loaded = new Soulforge();
        Deck first = new Deck("Elves");
        Deck second = new Deck("Elves");
        loaded.load(save, List.of(first, second));
        assertEquals(loaded.build(second), master);
        assertEquals(loaded.build(first), base);
        assertEquals(second.getMain().count(master.card()), 1);
        assertEquals(first.get(DeckSection.Sideboard).count(base.card()), 1);
        assertTrue(first.getMain().isEmpty());
        assertTrue(loaded.progress().mastered(elf));
    }
}
