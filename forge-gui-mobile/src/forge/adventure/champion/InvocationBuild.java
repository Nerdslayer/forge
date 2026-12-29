package forge.adventure.champion;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** A deck owns one Invocation. Its display name follows the Core until the player renames it. */
public record InvocationBuild(InvocationCore core, boolean instant, boolean mastered, String customName,
                              Map<InvocationModifier, Boolean> modifiers) {
    public InvocationBuild {
        Objects.requireNonNull(core);
        // A speed-locked Core also normalizes a saved deck or a switch from another Core.
        if (!core.supports(instant)) instant = !instant;
        if (customName != null && !ChampionBuild.validName(customName)) {
            throw new IllegalArgumentException("Invalid Invocation name");
        }
        modifiers = Map.copyOf(modifiers);
        if (modifiers.keySet().stream().anyMatch(m -> !m.supports(core))
                || modifiers.keySet().stream().map(m -> m.slot).distinct().count() != modifiers.size()) {
            throw new IllegalArgumentException("Incompatible Invocation parts");
        }
    }

    public InvocationBuild(InvocationCore core, boolean instant, boolean mastered, String customName) {
        this(core, instant, mastered, customName, Map.of());
    }

    public static InvocationBuild starter() {
        return new InvocationBuild(InvocationCore.Healing, false, false, null);
    }

    public String name() {
        return customName == null ? "Invocation of " + core.label() : customName;
    }

    public InvocationBuild renamed(String value) {
        return new InvocationBuild(core, instant, mastered, value.trim(), modifiers);
    }

    public InvocationBuild withSpeed(boolean fast) {
        return new InvocationBuild(core, fast, mastered, customName, modifiers);
    }

    private EnumMap<InvocationModifier, Boolean> copyModifiers() {
        var copy = new EnumMap<InvocationModifier, Boolean>(InvocationModifier.class);
        copy.putAll(modifiers);
        return copy;
    }

    public InvocationBuild withCore(InvocationCore next, boolean rank) {
        var copy = copyModifiers();
        copy.keySet().removeIf(part -> !part.supports(next));
        return new InvocationBuild(next, instant, rank, customName, copy);
    }

    public InvocationBuild with(InvocationModifier part, boolean rank) {
        var copy = copyModifiers();
        copy.keySet().removeIf(old -> old.slot == part.slot);
        copy.put(part, rank);
        return new InvocationBuild(core, instant, mastered, customName, copy);
    }

    public InvocationBuild without(InvocationModifier part) {
        var copy = copyModifiers();
        copy.remove(part);
        return new InvocationBuild(core, instant, mastered, customName, copy);
    }

    public boolean has(InvocationModifier part) {
        return modifiers.containsKey(part);
    }

    public boolean usesMastery(InvocationPart part) {
        return part == core ? mastered : Boolean.TRUE.equals(modifiers.get(part));
    }

    public int magnitude() {
        int value = core.magnitude(mastered);
        for (var entry : modifiers.entrySet()) value += entry.getKey().adjustment(entry.getValue());
        return value;
    }

    String scriptCost(boolean fast) {
        String cost = core.cost(fast, mastered);
        if (cost == null) throw new IllegalArgumentException("Unsupported speed for " + core);
        int pos = 0;
        while (pos < cost.length() && Character.isDigit(cost.charAt(pos))) pos++;
        int generic = pos == 0 ? 0 : Integer.parseInt(cost.substring(0, pos));
        for (var modifier : modifiers.keySet()) generic += modifier.generic;
        StringBuilder mana = new StringBuilder();
        if (generic > 0) mana.append(generic);
        for (; pos < cost.length(); pos++) {
            if (mana.length() > 0) mana.append(' ');
            mana.append(cost.charAt(pos));
        }
        return mana.toString();
    }

    public String cost(boolean fast) {
        return core.supports(fast) ? "{" + scriptCost(fast).replace(" ", "}{") + "}" : "";
    }

    public InvocationCard card() {
        return new InvocationCard(this);
    }
}
