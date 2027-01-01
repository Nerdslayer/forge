package forge.adventure.champion;

import java.util.List;

/**
 * Static changes to M and the printed cost live on the modifier. These instructions are the
 * part Forge evaluates during a duel, including a second cast at the assembled spell's cost.
 */
record InvocationCatalyst(String rules, String additionalCost, List<String> script) {
    private static final InvocationCatalyst NONE = new InvocationCatalyst("", "", List.of());

    static InvocationCatalyst of(InvocationBuild build) {
        var part = build.part(InvocationModifier.Slot.Catalyst);
        return part == null ? NONE : compile(part, build.usesMastery(part), build);
    }

    /** Part details also have to work when browsing the web without a compatible Core. */
    static String describe(InvocationModifier part, boolean mastered) {
        return switch (part) {
            case Condense -> "At least one mana remains.";
            case Choir -> "Convoke. Tap creatures to help pay for this spell.";
            case Ingenuity -> "Improvise. Tap artifacts to pay generic mana.";
            case BuriedFuel -> "Delve. Exile cards from your graveyard to pay generic mana.";
            case Stormcall -> "Storm. Copy this spell for each spell cast before it this turn by any player. You may choose new targets.";
            case Infiltration -> "Cipher. You may exile this card encoded on a creature you control. Whenever that creature deals combat damage to a player, its controller may cast a free copy.";
            case Afterglow -> "Rebound. Cast from hand to cast it again for free next upkeep.";
            case Refrain -> "Buyback {" + (mastered ? 3 : 5) + "}. Pay extra to return it to your hand as it resolves.";
            case MnemonicEcho, ChainReaction -> (part == InvocationModifier.MnemonicEcho
                    ? "Flashback. Recast once from your graveyard" : "Replicate. Buy copies as you cast")
                    + " for this spell's cost" + (mastered ? "." : " plus {2}.");
            case DeepRoots -> "Retrace. Cast from your graveyard by also discarding a land.";
            default -> compile(part, mastered, null).rules;
        };
    }

    private static InvocationCatalyst compile(InvocationModifier part, boolean mastered, InvocationBuild build) {
        int amount = mastered ? 2 : 1;
        return switch (part) {
            case Amplify, Condense, Streamline, Overcharge, DawnPrism, TidePrism, DuskPrism, FlamePrism, GrovePrism -> NONE;
            case Blessing -> conditional(amount, "you gained life this turn", "LifeYouGainedThisTurn", 1);
            case Flow -> conditional(amount, "you've drawn two or more cards this turn", "YouDrewThisTurn", 2);
            case DeathKnell -> conditional(amount, "a creature died this turn",
                    "ThisTurnEntered_Graveyard_from_Battlefield_Creature", 1);
            case Warpath -> conditional(amount, "you attacked this turn", "AttackersDeclared", 1);
            case Instinct -> reduction(amount, "you control a creature with power 4 or greater",
                    "IsPresent$ Creature.YouCtrl+powerGE4", "");
            case Canopy -> reduction(mastered ? 4 : 3, "you control six or more lands",
                    "IsPresent$ Land.YouCtrl | PresentCompare$ GE6", "");

            case VotiveRite -> payment("tap an untapped creature you control", "tapXType<1/Creature/creature>");
            case BloodInk -> payment("pay 4 life", "PayLife<4>");
            case Offering -> payment("sacrifice a creature", "Sac<1/Creature>");
            case Kindling -> payment("discard a card", "Discard<1/Card>");
            case Uproot -> payment("return a land you control to its owner's hand", "Return<1/Land>");

            case Choir -> keyword("Convoke");
            case Ingenuity -> keyword("Improvise");
            case BuriedFuel -> keyword("Delve");
            case Stormcall -> keyword("Storm");
            case Infiltration -> keyword("Cipher");
            case Contingency -> keyword("Cycling", mastered ? "1" : "2");
            case Afterglow -> keyword("Rebound");
            case Refrain -> keyword("Buyback", mastered ? "3" : "5");
            case DeepRoots -> keyword("Retrace");
            case MnemonicEcho, ChainReaction -> keyword(part == InvocationModifier.MnemonicEcho ? "Flashback" : "Replicate",
                    build.scriptCost(build.instant(), mastered ? 0 : 2));
            default -> throw new IllegalArgumentException("Not a Catalyst " + part);
        };
    }

    private static InvocationCatalyst keyword(String name) {
        return new InvocationCatalyst(name, "", List.of("K:" + name));
    }

    private static InvocationCatalyst keyword(String name, String mana) {
        return new InvocationCatalyst(name + " " + InvocationBuild.symbols(mana), "", List.of("K:" + name + ":" + mana));
    }

    private static InvocationCatalyst payment(String action, String cost) {
        return new InvocationCatalyst("As an additional cost to cast this spell, " + action + ".", cost, List.of());
    }

    String payment(InvocationBuild build) {
        if (additionalCost.isEmpty()) return "";
        return " | Cost$ " + build.scriptCost(build.instant()) + " " + additionalCost + " | CostDesc$ " + rules;
    }

    private static InvocationCatalyst conditional(int amount, String text, String count, int threshold) {
        // Some Cores already use X for their own resolution or targeting calculations.
        return reduction(amount, text, "CheckSVar$ CatalystCheck | SVarCompare$ GE" + threshold,
                "SVar:CatalystCheck:Count$" + count);
    }

    private static InvocationCatalyst reduction(int amount, String text, String condition, String variable) {
        String rule = "This spell costs {" + amount + "} less to cast if " + text + ".";
        String ability = "S:Mode$ ReduceCost | ValidCard$ Card.Self | Type$ Spell | Amount$ " + amount
                + " | EffectZone$ All | " + condition + " | Description$ " + rule;
        return new InvocationCatalyst(rule, "", variable.isEmpty() ? List.of(ability) : List.of(ability, variable));
    }
}
