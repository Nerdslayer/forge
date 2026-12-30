package forge.adventure.champion;

import java.util.ArrayList;
import java.util.List;

import static forge.adventure.champion.InvocationModifier.Sealed;

/** Compile a single virtual printing. Only the workshop shows the Magnitude calculation. */
public final class InvocationCard extends SoulforgeCard {
    private static final long serialVersionUID = 1L;
    public static final String ART_PREFIX = "Invocation-";
    private final String primaryRules;
    private final String catalystRules;

    InvocationCard(InvocationBuild build) {
        this(build, build.effect(), InvocationCatalyst.of(build));
    }

    private InvocationCard(InvocationBuild build, InvocationEffect effect, InvocationCatalyst catalyst) {
        super(ART_PREFIX + build.core().name(), compile(build, effect, catalyst));
        primaryRules = (build.has(Sealed) ? SEALED + " " : "") + effect.description().replace("CARDNAME", build.name());
        catalystRules = catalyst.rules();
    }

    public String coreDescription() {
        return catalystRules.isEmpty() ? primaryRules : catalystRules + "\n" + primaryRules;
    }

    /** The Catalyst detail row already displays the complete casting instruction. */
    public String effectDescription() {
        return primaryRules;
    }

    public String catalystRules() {
        return catalystRules;
    }

    private static final String SEALED = "This spell can't be countered.";

    private static String prefix(InvocationBuild build, InvocationCatalyst catalyst) {
        return (catalyst.rules().isEmpty() ? "" : catalyst.rules() + "\n") + (build.has(Sealed) ? SEALED + " " : "");
    }

    private static List<String> compile(InvocationBuild build, InvocationEffect effect, InvocationCatalyst catalyst) {
        List<String> lines = new ArrayList<>();
        lines.add("Name:" + build.name());
        lines.add("ManaCost:" + build.scriptCost(build.instant()));
        lines.add("Types:" + (build.instant() ? "Instant" : "Sorcery"));
        lines.add("K:DeckLimit:1:A deck can have only one Invocation.");
        if (build.has(Sealed)) {
            lines.add("R:Event$ Counter | ValidCard$ Card.Self | ValidSA$ Spell | Layer$ CantHappen | Description$ " + SEALED);
        }
        var steps = effect.steps();
        // No spell ability for an empty workshop preview. ChampionProgress prevents equipping it.
        if (steps.isEmpty()) {
            lines.add("Oracle:No effect. Increase Magnitude or add a Flourish.");
            return lines;
        }
        lines.addAll(catalyst.script());
        for (int i = 0; i < steps.size(); i++) {
            String prefix = i == 0 ? "A:SP$ " : "SVar:Step" + i + ":DB$ ";
            String next = i + 1 < steps.size() ? " | SubAbility$ Step" + (i + 1) : "";
            String cost = i == 0 ? catalyst.payment(build) : "";
            lines.add(prefix + steps.get(i) + cost + next + (i == 0 ? " | SpellDescription$ " + effect.text() : ""));
        }
        lines.addAll(effect.support());
        lines.add("Oracle:" + prefix(build, catalyst).replace("\n", "\\n") + effect.text().replace("CARDNAME", build.name()));
        return lines;
    }
}
