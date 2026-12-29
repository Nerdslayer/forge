package forge.adventure.champion;

import forge.adventure.champion.ChampionPart.Form;
import forge.adventure.champion.ChampionPart.Slot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ChampionCard extends SoulforgeCard {
    private static final long serialVersionUID = 1L;

    ChampionCard(ChampionBuild build) {
        super(build.get(Slot.Body).part().key(), compile(build));
    }

    private static List<String> compile(ChampionBuild build) {
        // Generic discounts and color swaps can spend the slot cost just like body mana.
        int generic = build.slotCost();
        int power = 0;
        int toughness = 0;
        StringBuilder mana = new StringBuilder();
        Set<String> types = new LinkedHashSet<>();
        List<String> abilities = new ArrayList<>();
        for (Slot slot : Slot.values()) {
            ChampionBuild.Pick pick = build.get(slot);
            if (pick == null) {
                continue;
            }
            Form form = pick.form();
            generic += form.generic();
            power += form.power();
            toughness += form.toughness();
            mana.append(form.mana());
            if (!pick.part().types().isEmpty()) {
                Collections.addAll(types, pick.part().types().split(" "));
            }
            for (String ability : form.abilities()) {
                // A Wall with Researcher draws twice. Extra instances of flying (for example)
                // are redundant, but triggers, toxic, prowess and ward resolve independently.
                if (!abilities.contains(ability) || stacks(ability)) {
                    abilities.add(ability);
                }
            }
        }
        // A symbol supplied by any slot can pay for a colored discount. Do this after assembly
        // so that slot order cannot matter. A missing color never consumes X or generic mana.
        for (ChampionBuild.Pick pick : build.picks().values()) {
            String discount = pick.form().discount();
            if (discount.isEmpty()) continue;
            int index = mana.indexOf(discount);
            if (index >= 0) mana.deleteCharAt(index);
        }
        List<String> lines = new ArrayList<>();
        lines.add("Name:" + build.name());
        List<String> cost = new ArrayList<>();
        if (generic > 0 || mana.length() == 0) {
            cost.add(Integer.toString(Math.max(0, generic)));
        }
        for (char symbol : orderedMana(mana).toCharArray()) {
            cost.add(String.valueOf(symbol));
        }
        lines.add("ManaCost:" + String.join(" ", cost));
        lines.add("Types:Creature " + String.join(" ", types));
        lines.add("PT:" + power + "/" + toughness);
        lines.add("K:DeckLimit:1:A deck can have only one Champion.");
        for (String ability : abilities) {
            if (ability.startsWith("@")) {
                ChampionPower.valueOf(ability.substring(1)).writeTo(lines);
            } else {
                String keyword = switch (ability) {
                    case "Islandwalk" -> "Landwalk:Island";
                    case "Forestwalk" -> "Landwalk:Forest";
                    default -> ability.replace("Ward ", "Ward:").replace("Fabricate ", "Fabricate:")
                            .replace("Toxic ", "Toxic:").replace("Annihilator ", "Annihilator:").replace("Modular ", "Modular:");
                };
                lines.add("K:" + keyword);
            }
        }
        lines.add("Oracle:" + abilityText(abilities).replace("\n", "\\n"));
        return lines;
    }

    /** Keep the mana symbols in the same order on the assembled card and on individual parts. */
    public static String orderedMana(CharSequence mana) {
        StringBuilder sorted = new StringBuilder(mana.length());
        for (char symbol : ChampionPart.COST_SYMBOLS.toCharArray()) {
            for (int i = 0; i < mana.length(); i++) {
                if (mana.charAt(i) == symbol) sorted.append(symbol);
            }
        }
        if (sorted.length() != mana.length()) throw new IllegalArgumentException("Unrecognized mana in " + mana);
        return sorted.toString();
    }

    private static boolean stacks(String ability) {
        if (ability.startsWith("@")) {
            return ChampionPower.valueOf(ability.substring(1)).stacks();
        }
        return "Prowess".equals(ability) || "Battle cry".equals(ability)
                || ability.startsWith("Ward ") || ability.startsWith("Toxic ");
    }

    /** Used both by the card and by the selected part's complete effect in the editor. */
    public static String abilityText(Iterable<String> abilities) {
        List<String> keywords = new ArrayList<>();
        List<String> sentences = new ArrayList<>();
        for (String ability : abilities) {
            if (ability.startsWith("@")) {
                sentences.add(ChampionPower.valueOf(ability.substring(1)).text);
            } else {
                String display = ability.startsWith("Ward ") ? "Ward {" + ability.substring(5) + "}" : ability;
                keywords.add(keywords.isEmpty() ? display : display.toLowerCase(Locale.ROOT));
            }
        }
        if (!keywords.isEmpty()) {
            sentences.add(0, String.join(", ", keywords));
        }
        return String.join("\n", sentences);
    }
}
