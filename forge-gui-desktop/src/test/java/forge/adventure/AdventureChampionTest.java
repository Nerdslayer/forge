package forge.adventure;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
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
import forge.game.GameEntityCounterTable;
import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.card.CardDamageTable;
import forge.game.cost.CostAdjustment;
import forge.game.event.GameEventGameOutcome;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.keyword.Keyword;
import forge.game.mana.ManaCostBeingPaid;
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
            Card card = addCardToZone("Llanowar Elves", who, ZoneType.Hand);
            var spell = card.getSpells().get(0);
            spell.setActivatingPlayer(who);
            game.getAction().moveToStack(card, spell);
            game.getStack().add(spell);
            game.getStack().resolveStack();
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
        assertEquals(player.getCardsIn(ZoneType.Hand).size(), 2);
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

    private static void resolveTriggers(Game game) {
        for (int i = 0; i < 12; i++) {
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
    public void deathEffectsSeeLastKnownPowerAndProduceRealAdventureProgress() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        ChampionProgress progress = new ChampionProgress();
        progress.record(Map.of(Feat.GREEN, 6));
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
    public void everyPartHasAnIconAndEveryBodyHasPackagedArt() throws IOException {
        Set<String> icons = atlasRegions("ui/soulforge.atlas");
        Set<String> portraits = atlasRegions(ChampionCard.ART_ATLAS);
        for (ChampionPart part : ChampionPart.all()) {
            assertTrue(icons.contains(part.icon()), part.name());
            if (part.slot() == Slot.Body) assertTrue(portraits.contains(part.name()), part.name());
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
        Set<List<?>> masteredForms = new HashSet<>();
        for (ChampionPart part : ChampionPart.all()) {
            assertNotEquals(part.base(), part.mastered(), part.name());
            assertTrue(masteredForms.add(List.of(part.slot(), part.types(), part.mastered())), part.name());
            assertTrue(part.mastered().generic() + part.mastered().mana().length()
                    <= part.base().generic() + part.base().mana().length(), part.name());
            assertTrue(part.mastered().power() >= part.base().power(), part.name());
            assertTrue(part.mastered().toughness() >= part.base().toughness(), part.name());
            for (boolean mastery : List.of(false, true)) {
                ChampionCard paper = ChampionBuild.starter().with(part, mastery).card();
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
        assertEquals(basic.getManaCost().toString(), "{G}");
        assertEquals(basic.getBasePower(), 1);
        assertTrue(basic.getManaAbilities().isEmpty());
        Card mastered = Card.fromPaperCard(elf.with(named("Elf"), true).card(), owner);
        assertEquals(mastered.getManaAbilities().size(), 1);
        assertNotSame(Card.getCardForUi(elf.card()), Card.getCardForUi(elf.with(named("Elf"), true).card()));
        ChampionBuild fast = elf.with(named("Fast"), false).with(named("No Arms"), false);
        Card haste = Card.fromPaperCard(fast.card(), owner);
        assertEquals(haste.getManaCost().toString(), "{R}{G}");
        assertTrue(haste.hasKeyword(Keyword.HASTE));
        assertEquals(haste.getBasePower(), 0);
        assertEquals(Card.fromPaperCard(fast.with(named("Fast"), true).card(), owner).getManaCost().toString(), "{G}");
        Card hatchling = Card.fromPaperCard(elf.with(named("Hatchling"), false).card(), owner);
        assertTrue(hatchling.hasKeyword(Keyword.FLYING));
        assertEquals(hatchling.getBaseToughness(), 1);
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
    public void onlyNewCastsAfterTheLastParentCount() {
        ChampionProgress progress = new ChampionProgress();
        ChampionPart changeling = named("Changeling");
        assertTrue(progress.visible(changeling));
        assertFalse(progress.available(changeling));
        progress.record(Map.of(Feat.SHAPESHIFTER, 100, Feat.BLUE, 15, Feat.ZOMBIE, 15));
        assertTrue(progress.unlocked(named("Siren")));
        assertTrue(progress.unlocked(named("Zombie")));
        assertFalse(progress.unlocked(named("Merfolk")));
        progress.record(Map.of(Feat.BLUE, 10, Feat.SHAPESHIFTER, 10));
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
        assertTrue(progress.isNew(named("Bird")));
        assertFalse(progress.isNew(named("Human")));
        progress.markSeen(named("Bird"));
        SaveFileData data = new SaveFileData();
        forge.save(data, List.of());
        Soulforge restored = new Soulforge();
        restored.load(data, List.of());
        assertFalse(restored.progress().isNew(named("Bird")));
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
        ChampionPart part = named("Bird");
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
