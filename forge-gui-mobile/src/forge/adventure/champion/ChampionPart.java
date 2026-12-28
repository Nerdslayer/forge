package forge.adventure.champion;

import forge.localinstance.properties.ForgeConstants;
import forge.util.FileUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A permanent, character-wide unlock. Names are stable save keys, independent of web placement. */
public record ChampionPart(Slot slot, String name, char color, String icon, List<String> parents, String types,
                           Form base, Form mastered, Feat feat, int target, int price,
                           Feat masteryFeat, int masteryTarget, int masteryPrice) {
    public enum Slot { Body, Head, Arms, Legs, Essence }

    public static final String COLORS = "WUBRG";

    /** Negative generic mana can replace generic mana only. An empty color string never removes a pip. */
    public record Form(int generic, String mana, int power, int toughness, List<String> abilities) {
        private static Form parse(String value) {
            String[] fields = value.split(" ", 3);
            String cost = fields[0];
            int pos = 0;
            while (pos < cost.length() && COLORS.indexOf(cost.charAt(pos)) < 0) {
                pos++;
            }
            String[] stats = fields[1].split("/");
            List<String> abilities = fields.length == 2 ? List.of() : List.of(fields[2].split(","));
            return new Form(pos == 0 ? 0 : Integer.parseInt(cost.substring(0, pos)), cost.substring(pos),
                    Integer.parseInt(stats[0]), Integer.parseInt(stats[1]), abilities);
        }
    }

    private static final class Catalog {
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
                if (slot == null || (f.length != 12 && f.length != 13)) {
                    throw new IllegalArgumentException("Bad Champion part definition: " + line);
                }
                List<String> parents = f[3].isEmpty() ? List.of() : List.of(f[3].split(","));
                ChampionPart part = new ChampionPart(slot, f[0], f[1].charAt(0), f[2], parents, f[4],
                        Form.parse(f[5]), Form.parse(f[6]), Feat.valueOf(f[7]), Integer.parseInt(f[8]),
                        Integer.parseInt(f[9]), Feat.valueOf(f.length == 13 ? f[12] : f[7]),
                        Integer.parseInt(f[10]), Integer.parseInt(f[11]));
                if (parts.put(part.name, part) != null) {
                    throw new IllegalArgumentException("Duplicate Champion part " + part.name);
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

    public boolean central() {
        return color == 'C' || color == 'M';
    }

    public Form form(boolean useMastery) {
        return useMastery ? mastered : base;
    }
}
