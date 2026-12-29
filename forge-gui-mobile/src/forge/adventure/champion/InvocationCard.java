package forge.adventure.champion;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.champion.InvocationModifier.Glimpse;
import static forge.adventure.champion.InvocationModifier.Sealed;
import static forge.adventure.champion.InvocationModifier.Slot;

/** Compile a single virtual printing. Only the workshop shows the Magnitude calculation. */
public final class InvocationCard extends SoulforgeCard {
    private static final long serialVersionUID = 1L;
    public static final String ART_PREFIX = "Invocation-";
    private final String coreDescription;

    InvocationCard(InvocationBuild build) {
        this(build, evaluate(build));
    }

    private InvocationCard(InvocationBuild build, InvocationEffect effect) {
        super(ART_PREFIX + build.core().name(), compile(build, effect));
        coreDescription = prefix(build) + effect.description().replace("CARDNAME", build.name());
    }

    public String coreDescription() {
        return coreDescription;
    }

    private static InvocationEffect evaluate(InvocationBuild build) {
        var shape = build.part(Slot.Shape);
        var effect = InvocationEffect.of(build.core(), build.magnitude(), shape, shape != null && build.usesMastery(shape));
        // TODO: Append future Flourishes here, once per spell, never once per Split target.
        return build.has(Glimpse) ? effect.then("Scry | Defined$ You | ScryNum$ 1", "Scry 1.") : effect;
    }

    private static String prefix(InvocationBuild build) {
        return build.has(Sealed) ? "This spell can't be countered. " : "";
    }

    private static List<String> compile(InvocationBuild build, InvocationEffect effect) {
        List<String> lines = new ArrayList<>();
        lines.add("Name:" + build.name());
        lines.add("ManaCost:" + build.scriptCost(build.instant()));
        lines.add("Types:" + (build.instant() ? "Instant" : "Sorcery"));
        lines.add("K:DeckLimit:1:A deck can have only one Invocation.");
        if (build.has(Sealed)) {
            lines.add("R:Event$ Counter | ValidCard$ Card.Self | ValidSA$ Spell | Layer$ CantHappen | Description$ " + prefix(build).trim());
        }
        var steps = effect.steps();
        if (steps.isEmpty()) throw new IllegalArgumentException("Empty Invocation " + build);
        for (int i = 0; i < steps.size(); i++) {
            String prefix = i == 0 ? "A:SP$ " : "SVar:Step" + i + ":DB$ ";
            String next = i + 1 < steps.size() ? " | SubAbility$ Step" + (i + 1) : "";
            lines.add(prefix + steps.get(i) + next + (i == 0 ? " | SpellDescription$ " + effect.text() : ""));
        }
        lines.addAll(effect.support());
        lines.add("Oracle:" + prefix(build) + effect.text().replace("CARDNAME", build.name()));
        return lines;
    }
}
