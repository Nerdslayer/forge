package forge.adventure.champion;

import forge.localinstance.properties.ForgeConstants;
import forge.util.FileUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A character-wide unlock. The key persists across display renames and also identifies body art. */
public record ChampionPart(Slot slot, String name, char color, String icon, List<String> parents, String types,
                           Form base, Form mastered, WinGoal unlockGoal, WinGoal masteryGoal,
                           String key, Position position) implements SoulforgePart {
    public enum Slot { Body, Head, Arms, Legs, Essence }

    /** The win tiers include prerequisite-only unlocks, whose unlock target is zero. */
    @Override
    public String stage() {
        if (masteryTarget() >= 50) return "Apex";
        if (masteryTarget() >= 35) return "Late";
        return masteryTarget() >= 25 ? "Mid" : "Early";
    }

    public static final String COLORS = "WUBRG";
    static final String COST_SYMBOLS = "X" + COLORS;

    /** Optional placement in the overview. Degrees are relative to the middle of this color. */
    public record Position(int radius, int degrees) {}

    /** Keep a single colored discount (-R) distinct from a generic swap (-1R). */
    public record Form(int generic, String mana, int power, int toughness, List<String> abilities, String discount) {
        public Form(int generic, String mana, int power, int toughness, List<String> abilities) {
            this(generic, mana, power, toughness, abilities, "");
        }

        private static Form parse(String value) {
            String[] fields = value.split(" ", 3);
            String cost = fields[0];
            String discount = "";
            if (cost.length() == 2 && cost.charAt(0) == '-' && COLORS.indexOf(cost.charAt(1)) >= 0) {
                discount = cost.substring(1);
                cost = "";
            }
            int pos = 0;
            while (pos < cost.length() && COST_SYMBOLS.indexOf(cost.charAt(pos)) < 0) {
                pos++;
            }
            String[] stats = fields[1].split("/");
            List<String> abilities = fields.length == 2 ? List.of() : List.of(fields[2].split(","));
            return new Form(pos == 0 ? 0 : Integer.parseInt(cost.substring(0, pos)), cost.substring(pos),
                    Integer.parseInt(stats[0]), Integer.parseInt(stats[1]), abilities, discount);
        }
    }

    private static final class Catalog {
        private static final Map<String, ChampionPart> BY_KEY = new LinkedHashMap<>();
        private static final Map<String, ChampionPart> BY_NAME = load();

        private static Map<String, ChampionPart> load() {
            Map<String, ChampionPart> parts = new LinkedHashMap<>();
            Slot slot = null;
            for (String line : FileUtil.readFile(ForgeConstants.ADVENTURE_COMMON_DIR + "world/champions.txt")) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("[")) {
                    slot = Slot.valueOf(line.substring(1, line.length() - 1));
                    continue;
                }
                String[] f = line.split("\\|");
                if (slot == null || f.length < 13 || f.length > 14) {
                    throw new IllegalArgumentException("Bad Champion part definition: " + line);
                }
                List<String> parents = f[3].isEmpty() ? List.of() : List.of(f[3].split(","));
                String[] sector = f[1].split(" ");
                Position position = sector.length == 1 ? null
                        : new Position(Integer.parseInt(sector[1]), Integer.parseInt(sector[2]));
                int wins = Integer.parseInt(f[8]);
                WinGoal unlock = wins == 0 ? null : WinGoal.goal(f[7], wins, Integer.parseInt(f[9]));
                WinGoal mastery = WinGoal.goal(f[12], Integer.parseInt(f[10]), Integer.parseInt(f[11]));
                ChampionPart part = new ChampionPart(slot, f[0], sector[0].charAt(0), f[2], parents, f[4],
                        Form.parse(f[5]), Form.parse(f[6]), unlock, mastery, f.length == 14 ? f[13] : f[0], position);
                if (parts.put(part.name, part) != null) {
                    throw new IllegalArgumentException("Duplicate Champion part " + part.name);
                }
                if (BY_KEY.put(part.key, part) != null) {
                    throw new IllegalArgumentException("Duplicate Champion save key " + part.key);
                }
            }
            for (ChampionPart part : parts.values()) {
                for (String parent : part.parents) {
                    if (!parts.containsKey(parent) || parts.get(parent).slot != part.slot) {
                        throw new IllegalArgumentException("Bad prerequisite for " + part.name + " / " + parent);
                    }
                }
            }
            return Collections.unmodifiableMap(parts);
        }
    }

    public static ChampionPart named(String name) {
        return Catalog.BY_NAME.get(name);
    }

    // Never fall back to the display name. The saved key "Bird" now belongs to Drake.
    static ChampionPart saved(String key) {
        return Catalog.BY_KEY.get(key);
    }

    public static java.util.Collection<ChampionPart> all() {
        return Catalog.BY_NAME.values();
    }

    public static List<ChampionPart> in(Slot slot) {
        List<ChampionPart> parts = new ArrayList<>();
        for (ChampionPart part : all()) {
            if (part.slot == slot) {
                parts.add(part);
            }
        }
        return parts;
    }

    public Form form(boolean useMastery) {
        return useMastery ? mastered : base;
    }
}
