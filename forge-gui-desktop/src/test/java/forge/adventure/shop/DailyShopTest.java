package forge.adventure.shop;

import com.badlogic.gdx.utils.Array;
import forge.adventure.character.ShopActor;
import forge.adventure.data.ShopData;
import forge.adventure.pointofintrest.PointOfInterestChanges;
import forge.adventure.stage.MapStage;
import forge.adventure.util.Reward;
import org.testng.Assert;
import org.testng.annotations.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Test(groups = { "UnitTest", "fast" })
public class DailyShopTest {
    private static final int SHOP = 7;

    private ShopActor dailyShop(MapStage stage, PointOfInterestChanges room) {
        ShopActor shop = new ShopActor(stage, SHOP, new ShopData(), room, "castle", "Castle") {
            @Override
            public void generateStock(long seed) {
                setRewardData(Array.with(new Reward(1), new Reward(2)));
            }
        };
        shop.setDailyStockSeedOffset(123L);
        return shop;
    }

    @Test
    public void dailyStockResetsPurchasesAtTheRootLocationOnlyWhenTheDayChanges() {
        MapStage stage = mock(MapStage.class);
        PointOfInterestChanges root = new PointOfInterestChanges();
        PointOfInterestChanges room = new PointOfInterestChanges();
        when(stage.getChanges()).thenReturn(root);
        root.setRotatingShopSeed(SHOP, 1L);
        root.buyCard(SHOP, 0);
        root.buyCard(SHOP, 1);
        room.setRotatingShopSeed(SHOP, 2L);

        ShopActor shop = dailyShop(stage, room);
        shop.getRewardData();
        Assert.assertFalse(root.wasCardBought(SHOP, 0));
        Assert.assertFalse(root.wasCardBought(SHOP, 1));
        long today = root.getShopSeed(SHOP);
        Assert.assertEquals(room.getShopSeed(SHOP), 2L);

        root.buyCard(SHOP, 0);
        shop = dailyShop(stage, room);
        Array<Reward> stock = shop.getRewardData();
        Assert.assertTrue(root.wasCardBought(SHOP, 0));
        Assert.assertEquals(root.getShopSeed(SHOP), today);

        // The player can stay in the room across midnight with stock already cached.
        root.setRotatingShopSeed(SHOP, today - 1);
        root.buyCard(SHOP, 1);
        Assert.assertNotSame(shop.getRewardData(), stock);
        Assert.assertFalse(root.wasCardBought(SHOP, 1));
        Assert.assertEquals(root.getShopSeed(SHOP), today);
    }
}
