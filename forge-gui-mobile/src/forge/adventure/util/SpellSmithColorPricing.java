package forge.adventure.util;

import java.util.List;
import java.util.function.Predicate;

public final class SpellSmithColorPricing {
    private static final List<String> CASTLE_COLORS = List.of("White", "Blue", "Black", "Red", "Green");

    private SpellSmithColorPricing() {
    }

    public static boolean appliesTo(String plane) {
        return "Shandalar".equals(plane);
    }

    public static boolean isColorKey(String itemName) {
        return CASTLE_COLORS.stream().anyMatch(color -> keyName(color).equalsIgnoreCase(itemName));
    }

    public static float multiplier(String plane, List<String> colors, Predicate<String> hasItem,
                                   Predicate<String> hasQuestFlag) {
        if (colors.isEmpty()) {
            return 1.0f;
        }
        if (appliesTo(plane)) {
            Predicate<String> castleComplete = color -> hasQuestFlag.test("Ch1" + color + "CastleComplete");
            boolean waiveFee = colors.equals(List.of("Colorless"))
                    ? CASTLE_COLORS.stream().allMatch(castleComplete)
                    : colors.stream().allMatch(color -> CASTLE_COLORS.contains(color)
                            && (hasItem.test(keyName(color)) || castleComplete.test(color)));
            if (waiveFee) {
                return 1.0f;
            }
        }
        return Math.min(colors.size() * 2.5f, 6.0f);
    }

    private static String keyName(String color) {
        return color + " Key";
    }
}
