package forge.adventure.util;

import org.testng.annotations.Test;

import java.util.List;
import java.util.Set;

import static org.testng.Assert.assertEquals;

public class SpellSmithColorPricingTest {
    private static final String SHANDALAR = "Shandalar";

    @Test
    public void matchingKeyOrCastleCompletionWaivesTheSingleColorFee() {
        for (String color : List.of("White", "Blue", "Black", "Red", "Green")) {
            List<String> selection = List.of(color);
            assertEquals(multiplier(SHANDALAR, selection, Set.of(), Set.of()), 2.5f);
            assertEquals(multiplier(SHANDALAR, selection, Set.of(color + " Key"), Set.of()), 1.0f);
            assertEquals(multiplier(SHANDALAR, selection, Set.of(), Set.of("Ch1" + color + "CastleComplete")), 1.0f);
        }
    }

    @Test
    public void allSelectedColorsMustBeUnlockedToWaiveTheFee() {
        Set<String> keys = Set.of("Blue Key");
        Set<String> castles = Set.of("Ch1RedCastleComplete");
        assertEquals(multiplier(SHANDALAR, List.of("Blue", "Red"), keys, Set.of()), 5.0f);
        assertEquals(multiplier(SHANDALAR, List.of("Blue", "Red"), keys, castles), 1.0f);
        assertEquals(multiplier(SHANDALAR, List.of("Blue", "Red", "Green"), keys, castles), 6.0f);
        assertEquals(multiplier(SHANDALAR, List.of("Blue", "Red", "Green"),
                Set.of("Blue Key", "Green Key"), castles), 1.0f);
    }

    @Test
    public void colorlessRequiresAllFiveCastleFlags() {
        List<String> colorless = List.of("Colorless");
        Set<String> fourCastles = Set.of("Ch1WhiteCastleComplete", "Ch1BlueCastleComplete",
                "Ch1BlackCastleComplete", "Ch1RedCastleComplete");
        Set<String> allCastles = Set.of("Ch1WhiteCastleComplete", "Ch1BlueCastleComplete",
                "Ch1BlackCastleComplete", "Ch1RedCastleComplete", "Ch1GreenCastleComplete");
        assertEquals(multiplier(SHANDALAR, colorless, Set.of("Green Key", "Strange Key"), fourCastles), 2.5f);
        assertEquals(multiplier(SHANDALAR, colorless, Set.of(), allCastles), 1.0f);
    }

    @Test
    public void otherPlanesAndUnfilteredPullsKeepTheirOriginalPricing() {
        assertEquals(multiplier(SHANDALAR, List.of(), Set.of(), Set.of()), 1.0f);
        assertEquals(multiplier("Shandalar Old Border", List.of("Blue"),
                Set.of("Blue Key"), Set.of("Ch1BlueCastleComplete")), 2.5f);
    }

    private static float multiplier(String plane, List<String> colors, Set<String> keys, Set<String> flags) {
        return SpellSmithColorPricing.multiplier(plane, colors, keys::contains, flags::contains);
    }
}
