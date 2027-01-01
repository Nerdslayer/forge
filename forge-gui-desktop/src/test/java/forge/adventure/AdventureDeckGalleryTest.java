package forge.adventure;

import forge.adventure.champion.ChampionBuild;
import forge.adventure.champion.ChampionPart;
import forge.adventure.champion.Feat;
import forge.adventure.champion.InvocationBuild;
import forge.adventure.champion.InvocationCard;
import forge.adventure.champion.InvocationCore;
import forge.adventure.champion.InvocationModifier;
import forge.adventure.champion.InvocationPart;
import forge.adventure.champion.Soulforge;
import forge.adventure.data.ConfigData;
import forge.adventure.data.DifficultyData;
import forge.adventure.data.ModifierData;
import forge.adventure.data.SettingData;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.Config;
import forge.adventure.util.Reward;
import forge.adventure.util.SaveFileData;
import forge.ai.AITest;
import forge.card.ColorSet;
import forge.deck.Deck;
import forge.deck.DeckFormat;
import forge.deck.DeckSection;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.mockito.Mockito.*;
import static org.testng.Assert.*;

public class AdventureDeckGalleryTest extends AITest {
    private void withPlayer(Consumer<AdventurePlayer> check) {
        var config = mock(Config.class);
        var configData = new ConfigData();
        configData.difficulties = new DifficultyData[0];
        configData.maxNumberOfDecks = 100;
        when(config.getConfigData()).thenReturn(configData);
        var settings = new SettingData();
        settings.bindEquipmentLoadoutsToDecks = true;
        when(config.getSettingData()).thenReturn(settings);
        try (var configs = mockStatic(Config.class)) {
            configs.when(Config::instance).thenReturn(config);
            var data = new SaveFileData();
            data.store("name", "Player");
            data.store("difficultyName", "Test");
            data.store("deckName", "Starter");
            data.storeObject("deckCards", new String[0]);
            data.storeObject("cards", new String[0]);
            var player = new AdventurePlayer();
            player.load(data);
            check.accept(player);
        }
    }

    @Test
    public void mirrorMatchesNeverTurnAChampionIntoLootOrAnInventoryItem() {
        withPlayer(player -> {
            var deck = player.getSelectedDeck();
            var forest = FModel.getMagicDb().getCommonCards().getCard("Forest");
            var build = ChampionBuild.starter();
            var champion = build.card();
            deck.getMain().add(forest, 2);
            assertSame(Soulforge.rewardDeck(deck), deck);
            deck.getMain().add(champion);
            Deck loot = Soulforge.rewardDeck(deck);
            assertEquals(loot.getMain().countAll(), 2);
            assertNull(Soulforge.placement(loot));
            assertEquals(Soulforge.placement(deck), DeckSection.Main);
            player.addCards(deck.getMain());
            player.addReward(new Reward(champion));
            assertEquals(player.getCards().countAll(), 2);
            assertEquals(player.getCards().count(forest), 2);
            assertEquals(player.sellCard(champion, 1), 0);
            deck.addKeyCard(champion.getName());
            assertTrue(player.equipChampion(deck, build.renamed("Whisperwind")));
            assertTrue(deck.isKeyCard("Whisperwind"));
            assertFalse(deck.isKeyCard(champion.getName()));
        });
    }

    @Test
    public void freeInvocationPartsSavePerDeckAndRequireMasteryBeforeUse() {
        withPlayer(player -> {
            var forge = player.getSoulforge();
            var progress = forge.progress();
            var deck = player.getSelectedDeck();
            var base = new InvocationBuild(InvocationCore.Growth, true, false, null);
            for (var part : InvocationModifier.STARTERS) base = base.with(part, false);
            player.setShards(0);
            assertTrue(player.equipInvocation(deck, base));
            assertEquals(player.getShards(), 0);
            deck.getMain().add(base.card());
            int other = player.createDeck("Copy", 0);
            for (var part : InvocationModifier.STARTERS) {
                assertFalse(player.equipInvocation(deck, base.with(part, true)));
                ChampionGameTestBase.qualify(progress, part, part.goal() - 1);
            }
            player.load(player.save());
            deck = player.getDeck(0);
            assertEquals(forge.invocation(deck), base);
            var enhanced = base;
            for (var part : InvocationModifier.STARTERS) {
                assertEquals(progress.count(part), part.goal() - 1);
                assertFalse(progress.ready(part));
                ChampionGameTestBase.qualify(progress, part, 1);
                assertTrue(progress.ready(part));
                assertFalse(progress.master(player, part));
                player.setShards(InvocationPart.MASTERY_PRICE);
                assertTrue(progress.master(player, part));
                assertFalse(progress.master(player, part));
                assertEquals(player.getShards(), 0);
                enhanced = enhanced.with(part, true);
            }
            enhanced = enhanced.withSpeed(false).renamed("Twin Bloom");
            assertTrue(player.equipInvocation(deck, enhanced));
            var burn = base.withCore(InvocationCore.Ember, false);
            assertFalse(burn.has(InvocationModifier.Split));
            assertTrue(burn.has(InvocationModifier.Glimpse));
            assertTrue(player.equipInvocation(player.getDeck(other), burn));
            player.load(player.save());
            assertEquals(forge.invocation(player.getDeck(0)), enhanced);
            assertEquals(forge.invocation(player.getDeck(other)), burn);
            assertEquals(player.getDeck(0).getMain().count(enhanced.card()), 1);
            assertEquals(player.getDeck(0).getMain().countAll(), 1);
            for (var part : InvocationModifier.STARTERS) assertTrue(progress.mastered(part));
        });
    }

    @Test
    public void invocationAndChampionKeepIndependentBuildsSectionsAndMasteries() {
        withPlayer(player -> {
            var forge = player.getSoulforge();
            var deck = player.getSelectedDeck();
            var core = InvocationCore.Ember;
            var base = new InvocationBuild(core, true, false, "Sunfall Spark");
            var master = new InvocationBuild(core, true, true, "Sunfall Spark");
            var progress = forge.progress();
            assertTrue(forge.localCards(deck).isEmpty());
            assertTrue(player.equipInvocation(deck, base));
            assertNull(Soulforge.placement(deck, InvocationCard.class));
            assertFalse(player.equipInvocation(deck, master));
            deck.getMain().add(forge.build(deck).card());
            deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Forest"), 39);
            deck.getOrCreate(DeckSection.Sideboard).add(base.card());
            assertEquals(forge.localCards(deck).size(), 2);
            assertNull(DeckFormat.Adventure.getDeckConformanceProblem(deck, forge.localCards(deck)));
            assertEquals(DeckFormat.Adventure.getMaxCardCopies(base.card()), 1);
            deck.getMain().add(base.card());
            assertNotNull(DeckFormat.Adventure.getDeckConformanceProblem(deck, forge.localCards(deck)));
            deck.getMain().removeAll(base.card());
            player.setDeckCover(0, base.card());
            assertTrue(player.equipChampion(deck, forge.build(deck).renamed("Dawn Keeper")));
            assertEquals(player.getDeckCover(0), base.card());
            assertFalse(player.equipChampion(deck, forge.build(deck).renamed(base.name())));
            assertTrue(player.setCardFavorite(base.card(), true));
            assertFalse(player.isCardFavorite(forge.build(deck).card()));
            player.setShards(InvocationPart.MASTERY_PRICE);
            ChampionGameTestBase.qualify(progress, core, core.masteryTarget() - 1);
            assertFalse(progress.master(player, core));
            int other = player.createDeck("Copy", 0);
            assertEquals(forge.invocation(player.getDeck(other)), base);
            ChampionGameTestBase.qualify(progress, core, 1);
            assertTrue(progress.master(player, core));
            assertEquals(player.getShards(), 0);
            assertTrue(player.equipInvocation(deck, master));
            assertEquals(deck.get(DeckSection.Sideboard).count(master.card()), 1);
            assertEquals(deck.get(DeckSection.Sideboard).countAll(), 1);
            assertEquals(forge.invocation(player.getDeck(other)), base);
            assertTrue(player.equipInvocation(player.getDeck(other), InvocationBuild.starter()));
            player.reorderDecks(List.of(other, 0));
            player.load(player.save());
            var restored = player.getDeck(1);
            assertEquals(forge.invocation(player.getDeck(0)), InvocationBuild.starter());
            assertEquals(forge.invocation(restored), master);
            assertTrue(progress.mastered(core));
            assertTrue(player.isCardFavorite(master.card()));
            assertEquals(Soulforge.placement(restored), DeckSection.Main);
            assertEquals(Soulforge.placement(restored, InvocationCard.class), DeckSection.Sideboard);
            assertEquals(restored.get(DeckSection.Sideboard).countAll(), 1);
            assertEquals(restored.getMain().countAll(), 40);
            assertTrue(forge.localCards(Soulforge.rewardDeck(restored)).isEmpty());
            player.addReward(new Reward(master.card()));
            player.addCard(master.card());
            assertFalse(player.canAutoSellReward(master.card()));
            assertEquals(player.getCards().count(master.card()), 0);
            assertEquals(player.sellCard(master.card(), 1), 0);
        });
    }

    @Test
    public void championCommanderStaysUniqueThroughEditsCopiesAndReloads() {
        withPlayer(player -> {
            var build = commanderBuild(player);
            var forge = player.getSoulforge();
            var deck = player.getSelectedDeck();
            assertTrue(player.equipChampion(deck, build));
            deck.getOrCreate(DeckSection.Commander).add(build.card());
            deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Plains"), 99);
            assertNull(DeckFormat.Commander.getDeckConformanceProblem(deck, forge.localCards(deck)));
            assertTrue(Soulforge.rewardDeck(deck).getCommanders().isEmpty());
            assertEquals(player.getDeckCover(0), build.card());

            int copy = player.createDeck("Copy", 0);
            var edited = build.renamed("Temple Witness").with(ChampionPart.named("Crowned"), true);
            assertTrue(player.equipChampion(deck, edited));
            assertEquals(deck.getCommanders(), List.of(edited.card()));
            assertEquals(forge.localCards(deck), Map.of(edited.name(), edited.card()));
            deck.getMain().add(edited.card());
            assertNotNull(DeckFormat.Commander.getDeckConformanceProblem(deck, forge.localCards(deck)));
            deck.getMain().removeAll(edited.card());
            var save = player.save();
            for (String key : List.of("commanderCards", "commanderCards_0", "commanderCards_" + copy)) {
                assertTrue(String.join("", (String[]) save.readObject(key)).isBlank());
            }
            player.load(save);
            assertTrue(player.getUnsupportedCards().isEmpty());
            assertEquals(player.getSelectedDeck().getCommanders(), List.of(edited.card()));
            assertEquals(player.getDeck(copy).getCommanders(), List.of(build.card()));
            assertEquals(Soulforge.placement(player.getDeck(copy)), DeckSection.Commander);
            assertEquals(player.getDeck(copy).getMain().countAll(), 99);

            var ordinary = edited.without(ChampionPart.Slot.Head);
            // Network tests can leave deck legality disabled in the shared model.
            var prefs = FModel.getPreferences();
            boolean previous = prefs.getPrefBoolean(FPref.ENFORCE_DECK_LEGALITY);
            try {
                prefs.setPref(FPref.ENFORCE_DECK_LEGALITY, false);
                assertFalse(Soulforge.displacesCommander(player.getSelectedDeck(), ordinary.card()));
                prefs.setPref(FPref.ENFORCE_DECK_LEGALITY, true);
                assertTrue(Soulforge.displacesCommander(player.getSelectedDeck(), ordinary.card()));
                assertTrue(player.equipChampion(player.getSelectedDeck(), ordinary));
            } finally {
                prefs.setPref(FPref.ENFORCE_DECK_LEGALITY, previous);
            }
            assertEquals(Soulforge.placement(player.getSelectedDeck()), DeckSection.Main);
            assertTrue(player.getSelectedDeck().getCommanders().isEmpty());
            assertEquals(player.getSelectedDeck().getMain().count(ordinary.card()), 1);
            assertEquals(player.getDeck(copy).getCommanders(), List.of(build.card()));
        });
    }

    @Test
    public void legacyCommanderPrintingIsRecoveredOnlyForTheMatchingBuild() {
        withPlayer(player -> {
            var build = commanderBuild(player);
            assertTrue(player.equipChampion(player.getSelectedDeck(), build));
            int other = player.createDeck("Printed commander", 0);
            var printed = FModel.getMagicDb().getCommonCards().getCard("Isamaru, Hound of Konda");
            player.getDeck(other).getOrCreate(DeckSection.Commander).add(printed);
            var save = player.save();
            String[] old = { "1 " + build.name() + "||[1]" };
            save.storeObject("commanderCards", old);
            save.storeObject("commanderCards_0", old);
            player.load(save);
            assertTrue(player.getUnsupportedCards().isEmpty());
            assertEquals(player.getSelectedDeck().getCommanders(), List.of(build.card()));
            assertEquals(player.getDeck(other).getCommanders(), List.of(printed));
            assertNull(Soulforge.placement(player.getDeck(other)));
            player.load(player.save());
            assertEquals(player.getSelectedDeck().getCommanders(), List.of(build.card()));

            // An old duplicate must not override an explicit placement in the main deck.
            var main = player.getSelectedDeck();
            main.get(DeckSection.Commander).removeAll(build.card());
            main.getMain().add(build.card());
            var duplicate = player.save();
            duplicate.storeObject("commanderCards_0", old);
            player.load(duplicate);
            assertEquals(player.getSelectedDeck().getMain().count(build.card()), 1);
            assertTrue(player.getSelectedDeck().getCommanders().isEmpty());
            assertTrue(player.getUnsupportedCards().isEmpty());
        });
    }

    private static ChampionBuild commanderBuild(AdventurePlayer player) {
        var data = player.save();
        data.store("adventure_mode", "Commander");
        var parts = new SaveFileData();
        parts.store("unlocked:Crowned", true);
        parts.store("mastered:Crowned", true);
        data.store("soulforge", parts);
        player.load(data);
        return ChampionBuild.starter().with(ChampionPart.named("Crowned"), false).renamed("Keeper of Dawn");
    }

    @Test
    public void championFollowsDeckIdentityAndRestoresSeparatelyFromCollectionPrintings() {
        withPlayer(player -> {
            var forge = player.getSoulforge();
            var deck = player.getSelectedDeck();
            var elf = ChampionPart.named("Elf");
            var creature = ChampionBuild.starter().with(elf, false).renamed("Wildroot");
            player.equipChampion(deck, creature);
            assertNull(Soulforge.placement(deck));
            assertTrue(forge.localCards(deck).isEmpty());
            assertTrue(player.setCardFavorite(creature.card(), true));
            assertFalse(player.canAutoSellReward(creature.card()));
            deck.getMain().add(creature.card());
            deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Forest"), 39);
            player.setDeckCover(0, creature.card());
            assertNull(DeckFormat.Adventure.getDeckConformanceProblem(deck, forge.localCards(deck)));
            assertNotNull(DeckFormat.Adventure.getDeckConformanceProblem(deck));
            assertEquals(DeckFormat.Adventure.getMaxCardCopies(creature.card()), 1);
            deck.getOrCreate(DeckSection.Sideboard).add(creature.card());
            assertNotNull(DeckFormat.Adventure.getDeckConformanceProblem(deck, forge.localCards(deck)));
            deck.get(DeckSection.Sideboard).removeAll(creature.card());
            int copy = player.createDeck("Starter", 0);
            assertEquals(forge.build(player.getDeck(copy)), creature);
            assertEquals(player.getDeck(copy).getMain().count(creature.card()), 1);
            var bird = creature.with(ChampionPart.named("Bird"), false);
            player.equipChampion(player.getDeck(copy), bird);
            assertEquals(player.getDeckCover(copy), bird.card());
            assertTrue(player.isCardFavorite(bird.card()));
            assertEquals(deck.getMain().count(creature.card()), 1);
            player.reorderDecks(List.of(copy, 0));
            ChampionGameTestBase.wins(forge.progress(), 3, Map.of(Feat.ELF, 3));
            player.load(player.save());
            assertEquals(player.getSelectedDeckIndex(), 1);
            assertEquals(forge.build(player.getDeck(0)), bird);
            assertEquals(forge.build(player.getDeck(1)), creature);
            assertEquals(forge.progress().count(elf), 3);
            assertTrue(player.isCardFavorite(creature.card()));
            assertTrue(player.setCardFavorite(bird.card(), false));
            assertFalse(player.isCardFavorite(creature.card()));
            assertEquals(player.getSelectedDeck().getMain().count(creature.card()), 1);
            assertEquals(player.getSelectedDeck().getMain().countAll(), 40);
            assertEquals(player.getCards().count(creature.card()), 0);
            assertEquals(player.getSellableCards().count(creature.card()), 0);
            player.removeLostCardFromPools(creature.card());
            assertEquals(player.getSelectedDeck().getMain().count(creature.card()), 1);
            player.deleteDeck(0);
            int fresh = player.createDeck("Fresh", null);
            assertEquals(forge.build(player.getDeck(fresh)), ChampionBuild.starter());
        });
    }

    @Test
    public void deckColorsIgnoreManaProductionAndTransformedFaces() {
        var db = FModel.getMagicDb().getCommonCards();
        var deck = new Deck();
        deck.getMain().add(db.getCard("Arid Mesa"));
        deck.getMain().add(db.getCard("Mountain"));
        deck.getMain().add(db.getCard("Boros Signet"));
        assertSame(AdventurePlayer.getDeckColorIdentity(deck), ColorSet.C);

        deck.getMain().add(db.getCard("Ajani, Nacatl Pariah"));
        assertSame(AdventurePlayer.getDeckColorIdentity(deck), ColorSet.W);
        deck.getMain().add(db.getCard("Lightning Bolt"));
        assertSame(AdventurePlayer.getDeckColorIdentity(deck), ColorSet.RW);
    }

    @Test
    public void deckColorsFollowOnlyTheMainDeckEvenWithAnOffColorCover() {
        withPlayer(player -> {
            var db = FModel.getMagicDb().getCommonCards();
            var red = db.getCard("Lightning Bolt", "M10");
            var white = db.getCard("Isamaru, Hound of Konda");
            var deck = player.getSelectedDeck();
            var sideboard = deck.getOrCreate(DeckSection.Sideboard);
            sideboard.add(red);
            deck.getOrCreate(DeckSection.Commander).add(white);
            player.setDeckCover(0, red);
            player.refreshDeckColorIdentity();
            assertEquals(player.getDeckCover(0), red);
            assertSame(player.getColorIdentity(), ColorSet.C);

            sideboard.removeAll(red);
            deck.getMain().add(red);
            player.refreshDeckColorIdentity();
            assertSame(player.getColorIdentity(), ColorSet.R);

            deck.getMain().removeAll(red);
            sideboard.add(red);
            deck.getMain().add(db.getCard("Cancel", "M10"));
            player.load(player.save());
            assertEquals(player.getDeckCover(0), red);
            assertSame(player.getColorIdentity(), ColorSet.U);
        });
    }

    @Test
    public void losingTheLastCardOfAColorUpdatesOnlyTheActiveDeckIdentity() {
        withPlayer(player -> {
            var db = FModel.getMagicDb().getCommonCards();
            var red = db.getCard("Lightning Bolt", "M10");
            var blue = db.getCard("Cancel", "M10");
            var green = db.getCard("Giant Growth", "M10");
            player.addCard(red, 2);
            player.addCard(blue);
            player.addCard(green);
            player.getDeck(0).getMain().add(red, 2);
            int slot = player.createDeck("Travel", null);
            var active = player.getDeck(slot);
            active.getMain().add(blue);
            active.getMain().add(red);
            active.getOrCreate(DeckSection.Sideboard).add(green);
            player.setSelectedDeckSlot(slot);
            assertSame(player.getColorIdentity(), ColorSet.UR);

            player.removeLostCardFromPools(red);
            assertEquals(player.getDeck(0).count(red), 1);
            assertTrue(player.getColorIdentity().hasRed());
            player.removeLostCardFromPools(green);
            assertSame(player.getColorIdentity(), ColorSet.UR);
            player.removeLostCardFromPools(red);
            assertFalse(player.getColorIdentity().hasRed());
            assertTrue(player.getColorIdentity().hasBlue());
            assertSame(player.getSelectedDeck(), active);
            assertEquals(player.getSelectedDeckIndex(), slot);
        });
    }

    @Test
    public void coversFollowThePrintingAcrossCopiesReorderingAndReloads() {
        withPlayer(player -> {
            var db = FModel.getMagicDb().getCommonCards();
            var first = db.getCard("Lightning Bolt", "M10");
            var second = db.getCard("Lightning Bolt", "M11");
            var commander = db.getCard("Isamaru, Hound of Konda");
            var active = player.getSelectedDeck();
            assertNull(player.getDeckCover(0));
            active.getMain().add(first);
            active.getOrCreate(DeckSection.Sideboard).add(second);
            active.getOrCreate(DeckSection.Commander).add(commander);
            assertEquals(player.getDeckCover(0), commander);
            player.setDeckCover(0, second);
            int copy = player.createDeck("Starter", 0);
            assertEquals(player.getDeckCover(copy), second);
            player.setDeckCover(copy, first);
            player.renameDeck(copy, "Renamed");
            player.reorderDecks(List.of(copy, 0));
            assertSame(player.getSelectedDeck(), active);
            assertEquals(player.getSelectedDeckIndex(), 1);
            assertEquals(player.getDeckCover(0), first);
            assertEquals(player.getDeckCover(1), second);
            player.load(player.save());
            assertEquals(player.getDeckCover(0), first);
            assertEquals(player.getDeckCover(1), second);
            player.getSelectedDeck().get(DeckSection.Sideboard).removeAll(second);
            assertEquals(player.getDeckCover(1), commander);
            player.getCards().add(first);
            assertTrue(player.changeCardArt(first, second));
            assertEquals(player.getDeckCover(0), second);
        });
    }

    @Test
    public void artChangesOnlyMoveCoversThatLostTheirLastMatchingImage() {
        withPlayer(player -> {
            var db = FModel.getMagicDb().getCommonCards();
            var regular = db.getCard("Lightning Bolt", "M10");
            var foil = regular.getFoiled();
            var replacement = db.getCard("Lightning Bolt", "M11");
            player.addCard(regular);
            player.addCard(foil);
            player.getDeck(0).getMain().add(db.getCard("Shivan Dragon", "M10"));
            player.getDeck(0).getMain().add(foil);
            player.setDeckCover(0, foil);
            int mixed = player.createDeck("Mixed", 0);
            player.getDeck(mixed).getOrCreate(DeckSection.Sideboard).add(regular);
            int plain = player.createDeck("Regular", null);
            player.getDeck(plain).getMain().add(regular);
            player.getDeck(plain).getMain().add(db.getCard("Shivan Dragon", "M10"));
            player.setDeckCover(plain, regular);

            assertTrue(player.changeCardArt(regular, replacement));
            assertEquals(player.getDeckCover(0), foil);
            assertEquals(player.getDeckCover(mixed), foil);
            assertEquals(player.getDeck(mixed).count(replacement), 1);
            assertEquals(player.getDeckCover(plain), replacement);
            player.load(player.save());
            assertEquals(player.getDeckCover(0), foil);
            assertEquals(player.getDeckCover(mixed), foil);
            assertEquals(player.getDeckCover(plain), replacement);
        });
    }

    @Test
    public void legacyTranslatedPlaceholdersAreVacantOnlyWhenTheyHaveNoCards() {
        withPlayer(player -> {
            int draft = player.createDeck("Work in progress", null);
            int filled = player.createDeck("Deck with cards", null);
            player.getDeck(filled).getMain().add(FModel.getMagicDb().getCommonCards().getCard("Island"));
            var legacy = player.save();
            legacy.keySet().removeIf(key -> key.startsWith("deckEmpty_"));
            legacy.store("deck_name_" + filled, "Jeu de cartes vide");
            legacy.store("deck_name_3", "Jeu de cartes vide");
            legacy.store("deck_name_4", "空套牌");
            legacy.store("deck_name_5", "Baraja de cartas vacía");
            for (boolean fixedSlots : List.of(false, true)) {
                if (fixedSlots)
                    legacy.remove("deckCount");
                player.load(legacy);
                assertEquals(player.getVisibleDeckSlots(), List.of(0, draft, filled));
                assertEquals(player.getDeck(filled).getName(), "Jeu de cartes vide");
                assertEquals(player.getDeck(filled).getMain().countAll(), 1);
                assertTrue(player.save().readBool("deckEmpty_3"));
                assertEquals(player.createDeck("Next", null), 3);
            }
        });
    }

    @Test
    public void explicitVacanciesSurviveRenamingMovingAndReloadingEmptyDrafts() {
        withPlayer(player -> {
            int draft = player.createDeck("Empty Deck", null);
            assertEquals(draft, 1);
            player.setSelectedDeckSlot(2, false);
            player.renameDeck(2, "Jeu de cartes vide");
            player.setSelectedDeckSlot(0, false);
            player.reorderDecks(List.of(2, 0, draft));
            var saved = player.save();
            assertTrue(saved.containsKey("deckEmpty_0"));
            assertFalse(saved.readBool("deckEmpty_0"));
            assertTrue(saved.readBool("deckEmpty_3"));
            saved.store("deck_name_3", "Old translated label");
            player.load(saved);
            assertEquals(player.getVisibleDeckSlots(), List.of(0, 1, 2));
            assertEquals(player.getDeck(0).getName(), "Jeu de cartes vide");
            assertEquals(player.getDeck(2).getName(), "Empty Deck");
            assertEquals(player.addDeckToEmptySlot(new Deck("Reward")), 3);
            player.deleteDeck(0);
            player.load(player.save());
            assertEquals(player.getVisibleDeckSlots(), List.of(1, 2, 3));
        });
    }

    @Test
    public void movingAcrossGapsPreservesEquipmentAndRejectsInvalidOrders() {
        withPlayer(player -> {
            player.createDeck("Remove", null);
            player.createDeck("Travel", null);
            player.deleteDeck(1);
            var saved = player.save();
            saved.storeObject("deckLoadout_slots_2", new String[]{"Boots"});
            saved.storeObject("deckLoadout_items_2", new Long[]{42L});
            player.load(saved);
            assertEquals(player.getVisibleDeckSlots(), List.of(0, 2));
            assertThrows(IllegalArgumentException.class, () -> player.reorderDecks(List.of(2, 2)));
            assertThrows(IllegalArgumentException.class, () -> player.reorderDecks(List.of(0, 1)));
            int copy = player.createDeck("Copy", 2);
            assertEquals(copy, 2);
            assertEquals(player.getDeck(1).getName(), "Travel");
            player.reorderDecks(List.of(1, 2, 0));
            assertEquals(player.getSelectedDeckIndex(), 2);
            var reordered = player.save();
            for (int slot : List.of(0, 1)) {
                assertEquals((String[]) reordered.readObject("deckLoadout_slots_" + slot), new String[]{"Boots"});
                assertEquals((Long[]) reordered.readObject("deckLoadout_items_" + slot), new Long[]{42L});
            }
            player.load(reordered);
            assertEquals(player.getSelectedDeck().getName(), "Starter");
            player.deleteDeck(2);
            assertEquals(player.getVisibleDeckSlots(), List.of(0, 1, 2));
        });
    }

    @Test
    public void singleDeckAndLockedCardsRemainEnforcedForNonzeroSlots() {
        withPlayer(player -> {
            int second = player.createDeck("Other", null);
            player.setSelectedDeckSlot(second, false);
            var single = new ModifierData();
            single.name = "Single";
            single.singleDeck = true;
            var locked = new ModifierData();
            locked.name = "Locked";
            locked.lockDeckCards = true;
            Config.instance().getConfigData().modifiers = new ModifierData[]{single, locked};
            player.setModifiers(Map.of(single.name, ""));
            assertEquals(player.getVisibleDeckSlots(), List.of(second));
            assertEquals(player.createDeck("Copy", second), -1);
            assertEquals(player.createDeck("New", null), -1);
            assertThrows(IllegalArgumentException.class, () -> player.reorderDecks(List.of(second, 0)));
            player.setModifiers(Map.of(locked.name, ""));
            player.deleteDeck(0);
            assertEquals(player.getVisibleDeckSlots(), List.of(0, second));
            assertEquals(player.getSelectedDeckIndex(), second);
        });
    }

    @Test
    public void galleryCreationPreservesAnEmptyActiveSlotFromAnOldSave() {
        withPlayer(player -> {
            player.setSelectedDeckSlot(1, false);
            var active = player.getSelectedDeck();
            assertTrue(player.isEmptyDeck(1));
            assertEquals(player.createDeck("Draft", null), 2);
            assertEquals(player.createDeck("Copy", 0), 1);
            assertSame(player.getSelectedDeck(), active);
            assertEquals(player.getSelectedDeckIndex(), 2);
            assertTrue(player.isEmptyDeck(2));
            var reward = new Deck("Reward");
            assertEquals(player.addDeckToEmptySlot(reward), 2);
            assertSame(player.getSelectedDeck(), reward);
        });
    }

    @Test
    public void atCapacityReusesVacanciesAndKeepsTheActiveDeckThroughDeletion() {
        withPlayer(player -> {
            for (int i = 1; i < 100; i++)
                assertEquals(player.createDeck("Deck " + i, null), i);
            assertEquals(player.createDeck("Full", null), -1);
            var slots = new ArrayList<>(player.getVisibleDeckSlots());
            Collections.reverse(slots);
            player.reorderDecks(slots);
            var active = player.getSelectedDeck();
            player.deleteDeck(60);
            assertSame(player.getDeck(98), active);
            assertEquals(player.getSelectedDeckIndex(), 98);
            player.deleteDeck(3);
            assertEquals(player.createDeck("Last", null), 98);
            assertEquals(player.getDeck(98).getName(), "Last");
            assertSame(player.getDeck(97), active);
        });
    }
}
