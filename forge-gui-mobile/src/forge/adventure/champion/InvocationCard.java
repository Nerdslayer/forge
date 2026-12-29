package forge.adventure.champion;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.champion.InvocationModifier.Glimpse;
import static forge.adventure.champion.InvocationModifier.Split;

/** Compile the printed rule and the Forge ability together. Magnitude is a workshop value. */
public final class InvocationCard extends SoulforgeCard {
    private static final long serialVersionUID = 1L;
    public static final String ART_PREFIX = "Invocation-";

    private final String coreDescription;

    InvocationCard(InvocationBuild build) {
        this(build, effect(build.core(), build.magnitude(), build.has(Split)));
    }

    private InvocationCard(InvocationBuild build, Effect effect) {
        super(ART_PREFIX + build.core(), compile(build, effect));
        coreDescription = effect.description.replace("CARDNAME", build.name()) + (build.has(Glimpse) ? " Scry 1." : "");
    }

    /** The workshop explains the calculation. The card and spell use only its result. */
    public String coreDescription() {
        return coreDescription;
    }

    // TODO: Extend the chain for additional Flourishes and alternate casting methods from Echo.
    private static List<String> compile(InvocationBuild build, Effect effect) {
        List<String> lines = new ArrayList<>();
        lines.add("Name:" + build.name());
        lines.add("ManaCost:" + build.scriptCost(build.instant()));
        lines.add("Types:" + (build.instant() ? "Instant" : "Sorcery"));
        lines.add("K:DeckLimit:1:A deck can have only one Invocation.");

        List<String> abilities = new ArrayList<>();
        List<String> rules = new ArrayList<>();
        // A zero pump should neither require targets nor trigger abilities for targeting them.
        if (build.core() != InvocationCore.Growth || build.magnitude() > 0) {
            abilities.add(effect.script);
            if (effect.followUp != null) abilities.add(effect.followUp);
            rules.add(effect.text);
        }
        if (build.has(Glimpse)) {
            abilities.add("Scry | Defined$ You | ScryNum$ 1");
            rules.add("Scry 1.");
        }

        // Chain in resolution order. A Flourish happens once, after all targets and life changes.
        String text = String.join(" ", rules);
        for (int i = 0; i < abilities.size(); i++) {
            String prefix = i == 0 ? "A:SP$ " : "SVar:Step" + i + ":DB$ ";
            String next = i + 1 < abilities.size() ? " | SubAbility$ Step" + (i + 1) : "";
            lines.add(prefix + abilities.get(i) + next + (i == 0 ? " | SpellDescription$ " + text : ""));
        }
        lines.add("Oracle:" + text.replace("CARDNAME", build.name()));
        return lines;
    }

    record Effect(String script, String text, String description, String followUp) {}

    private static Effect scaled(String script, String rule, String formula, Object value) {
        return new Effect(script, rule.formatted(value), rule.formatted(formula + " (" + value + ")"), null);
    }

    static Effect effect(InvocationCore core, int magnitude) {
        return effect(core, magnitude, false);
    }

    private static Effect effect(InvocationCore core, int magnitude, boolean split) {
        // Only explicit life adjustments may reverse. A weakened pump never becomes removal.
        int m = Math.max(0, magnitude);
        String targets = "Pump | ValidTgts$ Creature" + (split
                ? " | TargetMin$ 0 | TargetMax$ 2 | TgtPrompt$ Select up to two target creatures" : "");
        String pump = (split ? "Up to two target creatures each get" : "Target creature gets") + " %s until end of turn.";
        return switch (core) {
            case Healing -> magnitude < 0
                    ? scaled("LoseLife | Defined$ You | LifeAmount$ " + -2 * magnitude, "You lose %s life.", "-2M", -2 * magnitude)
                    : scaled("GainLife | LifeAmount$ " + 2 * m, "You gain %s life.", "2M", 2 * m);
            case Dampen -> scaled(targets + " | IsCurse$ True | NumAtt$ -" + m,
                    pump, "-M/-0", "-" + m + "/-0");
            case Dread -> discard(magnitude);
            case Ember -> scaled("DealDamage | ValidTgts$ Opponent | NumDmg$ " + m,
                    "CARDNAME deals %s damage to target opponent.", "M", m);
            case Growth -> scaled(targets + " | NumAtt$ +" + m + " | NumDef$ +" + m,
                    pump, "+M/+M", "+" + m + "/+" + m);
        };
    }

    private static Effect discard(int magnitude) {
        String script = "Discard | ValidTgts$ Opponent | NumCards$ 1 | Mode$ TgtChoose";
        String text = "Target opponent discards a card";
        boolean gain = magnitude < 0;
        int amount = Math.abs(magnitude);
        Effect result = scaled(script, text + (gain ? " and gains %s life." : " and loses %s life."),
                gain ? "-M" : "M", amount);
        // Base Dread still shows which part scales, even though no life changes on the card.
        if (amount == 0) return new Effect(script, text + ".", result.description, null);
        return new Effect(script, result.text, result.description,
                (gain ? "GainLife" : "LoseLife") + " | Defined$ Targeted | LifeAmount$ " + amount);
    }
}
