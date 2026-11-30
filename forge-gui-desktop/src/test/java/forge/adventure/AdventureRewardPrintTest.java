package forge.adventure;

import com.badlogic.gdx.utils.Array;
import forge.adventure.data.RewardData;
import forge.adventure.data.ShopData;
import forge.adventure.util.CardUtil;
import forge.adventure.util.Config;
import forge.ai.AITest;
import forge.card.CardDb;
import forge.item.PaperCard;
import forge.model.FModel;
import org.mockito.MockedStatic;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

public class AdventureRewardPrintTest extends AITest {
    @Test
    public void fixedEditionShopReportsExclusionsWithAnEmptyPool() {
        RewardData reward = new RewardData();
        reward.type = "card";
        reward.printingEdition = "M11";
        ShopData shop = new ShopData();
        shop.rewards = new Array<>();
        shop.rewards.add(reward);
        Config config = mock(Config.class);

        try (MockedStatic<Config> configs = mockStatic(Config.class)) {
            configs.when(Config::instance).thenReturn(config);
            when(config.appliesUserExclusions()).thenReturn(true);
            when(config.getExcludedEditionCodes()).thenReturn(Set.of("M11"));
            assertTrue(CardUtil.generateCards(List.of(), reward, 1, new Random(0)).isEmpty());
            assertTrue(shop.sellsOnlyExcludedCards());
            assertTrue(shop.losesExcludedCards());

            when(config.getExcludedEditionCodes()).thenReturn(Set.of());
            when(config.getPartlyExcludedEditionCodes()).thenReturn(Set.of("M11"));
            assertFalse(shop.sellsOnlyExcludedCards());
            assertTrue(shop.losesExcludedCards());

            when(config.appliesUserExclusions()).thenReturn(false);
            assertFalse(shop.sellsOnlyExcludedCards());
            assertFalse(shop.losesExcludedCards());
        }
    }

    @Test
    public void fixedEditionRewardsRespectPrintExclusions() {
        CardDb cardDb = FModel.getMagicDb().getCommonCards();
        PaperCard source = cardDb.getCard("Lightning Bolt", "M10");
        PaperCard fixed = cardDb.getCard("Lightning Bolt", "M11");
        RewardData reward = new RewardData();
        reward.printingEdition = "M11";
        Config config = mock(Config.class);

        RewardData.takeRewardChangedByExclusions();
        try (MockedStatic<Config> configs = mockStatic(Config.class)) {
            configs.when(Config::instance).thenReturn(config);
            cardDb.setPrintExclusion((edition, collectorNumber) -> "M11".equals(edition.getCode()));
            when(config.appliesUserExclusions()).thenReturn(true);
            assertTrue(CardUtil.generateCards(List.of(source), reward, 1, new Random(0)).isEmpty());
            assertTrue(RewardData.takeRewardChangedByExclusions());

            when(config.appliesUserExclusions()).thenReturn(false);
            assertEquals(CardUtil.generateCards(List.of(source), reward, 1, new Random(0)), List.of(fixed));
            assertFalse(RewardData.takeRewardChangedByExclusions());
        } finally {
            cardDb.setPrintExclusion(null);
            RewardData.takeRewardChangedByExclusions();
        }
    }
}
