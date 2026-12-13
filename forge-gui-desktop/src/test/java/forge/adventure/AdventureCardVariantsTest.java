package forge.adventure;

import forge.adventure.data.ConfigData;
import forge.adventure.data.DifficultyData;
import forge.adventure.data.SettingData;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.util.AdventureCardOrder;
import forge.adventure.util.AdventureProgress;
import forge.adventure.util.Config;
import forge.adventure.util.SaveFileData;
import forge.ai.AITest;
import forge.item.PaperCard;
import forge.model.FModel;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.testng.Assert.*;

public class AdventureCardVariantsTest extends AITest {
    @Test
    public void sharesFavoritesAndProtectsTheFirstFourKeptCopies() {
        var db = FModel.getMagicDb().getCommonCards();
        PaperCard first = db.getCard("Lightning Bolt", "M10");
        PaperCard foil = db.getCard("Lightning Bolt", "M11").getFoiled();
        PaperCard other = db.getCard("Llanowar Elves", "M10");
        var player = new AdventurePlayer();
        player.getCards().add(first, 3);

        assertTrue(player.setCardFavorite(first, true));
        assertTrue(player.isCardFavorite(foil));
        assertTrue(player.isCardFavorite(foil.getNoSellVersion()));
        assertFalse(player.isCardFavorite(other));
        assertFalse(player.canAutoSellReward(foil));

        player.getCards().add(foil);
        assertTrue(player.canAutoSellReward(foil));
        player.autoSellCards.add(first);
        assertFalse(player.canAutoSellReward(foil));
        assertTrue(player.setCardFavorite(foil, false));
        assertFalse(player.isCardFavorite(first));
        assertTrue(player.canAutoSellReward(foil));
    }

    @Test
    public void loadsLegacyFavoritesAndWritesOneRepresentative() {
        var db = FModel.getMagicDb().getCommonCards();
        PaperCard first = db.getCard("Lightning Bolt", "M10");
        PaperCard sibling = db.getCard("Lightning Bolt", "M11");
        var data = new SaveFileData();
        data.store("name", "Test Player");
        data.store("difficultyName", "Test Difficulty");
        data.store("deckName", "Test Deck");
        data.storeObject("deckCards", new String[0]);
        data.storeObject("cards", new String[0]);
        data.storeObject("favoriteCards", new PaperCard[] {first, sibling});
        var config = mock(Config.class);
        var configData = new ConfigData();
        configData.difficulties = new DifficultyData[0];
        when(config.getConfigData()).thenReturn(configData);
        when(config.getSettingData()).thenReturn(new SettingData());

        try (var configs = mockStatic(Config.class)) {
            configs.when(Config::instance).thenReturn(config);
            var player = new AdventurePlayer();
            player.load(data);
            assertTrue(player.isCardFavorite(sibling.getFoiled()));

            var saved = player.save();
            assertEquals((PaperCard[]) saved.readObject("favoriteCards"), new PaperCard[] {first});
            assertTrue(Arrays.equals(saved.get("favoriteCards"), player.save().get("favoriteCards")));
            player.load(saved);
            player.getCards().add(first, 2);
            player.getSelectedDeck().getMain().add(first);
            assertTrue(player.changeCardArt(first, sibling));
            assertEquals(player.getCards().count(sibling), 2);
            assertEquals(player.getSelectedDeck().getMain().count(sibling), 1);
            assertEquals((PaperCard[]) player.save().readObject("favoriteCards"), new PaperCard[] {sibling});
            assertTrue(player.setCardFavorite(first, false));
            assertFalse(player.isCardFavorite(sibling));
            assertEquals(((PaperCard[]) player.save().readObject("favoriteCards")).length, 0);

            saved.remove("favoriteCards");
            player.setCardFavorite(first, true);
            player.load(saved);
            assertFalse(player.isCardFavorite(first));
        }
    }

    @Test
    public void gathersVisiblePrintingsWithinEachBoundary() {
        var db = FModel.getMagicDb().getCommonCards();
        var first = Map.entry(db.getCard("Lightning Bolt", "M10"), 6);
        var other = Map.entry(db.getCard("Llanowar Elves", "M10"), 5);
        var separate = Map.entry(db.getCard("Lightning Bolt", "4ED"), 4);
        var sibling = Map.entry(db.getCard("Lightning Bolt", "M11").getFoiled(), 2);
        Comparator<Entry<PaperCard, Integer>> sort = Entry.<PaperCard, Integer>comparingByValue().reversed();

        var ordered = AdventureCardOrder.group(List.of(first, other, separate, sibling), sort,
                entry -> entry == separate ? "other pile" : "main pile");
        assertEquals(ordered, List.of(first, sibling, other, separate));
        assertSame(ordered.get(1), sibling);

        var filtered = AdventureCardOrder.group(List.of(other, sibling), sort, entry -> null);
        assertEquals(filtered, List.of(other, sibling));
    }

    @Test
    public void sortingTiedPrintingsDoesNotChangeSavedFavorites() {
        var db = FModel.getMagicDb().getCommonCards();
        var regular = new PaperCard(db.getCard("Lightning Bolt", "M10"), null);
        var foil = regular.getFoiled();
        var saved = new SaveFileData();
        saved.storeObject("favoriteCards", new PaperCard[] {foil});
        var progress = new AdventureProgress();
        progress.checkpoint(1, saved);

        var printings = List.of(Map.entry(foil, 1), Map.entry(regular, 1));
        var grouped = AdventureCardOrder.group(printings, Entry.comparingByValue(), entry -> null);
        assertEquals(grouped, List.of(printings.get(1), printings.get(0)));
        var afterSort = new SaveFileData();
        afterSort.storeObject("favoriteCards", new PaperCard[] {foil});
        assertFalse(progress.hasChanges(afterSort));
    }
}
