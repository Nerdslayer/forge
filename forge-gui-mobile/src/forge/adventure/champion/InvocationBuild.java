package forge.adventure.champion;

import forge.card.ColorSet;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;

/** A deck owns one Invocation. Its display name follows the Core until the player renames it. */
public record InvocationBuild(InvocationCore core, boolean instant, boolean mastered, String customName,
                              Map<InvocationModifier, Boolean> modifiers) {
    public InvocationBuild {
        Objects.requireNonNull(core);
        // A speed-locked Core also normalizes a saved deck or a switch from another Core.
        if (!supports(core, modifiers, instant)) instant = !instant;
        if (customName != null && !ChampionBuild.validName(customName)) {
            throw new IllegalArgumentException("Invalid Invocation name");
        }
        modifiers = Map.copyOf(modifiers);
        if (!supports(core, modifiers, instant)) throw new IllegalArgumentException("Unsupported Invocation speed");
        var occupied = EnumSet.noneOf(InvocationModifier.Slot.class);
        for (var part : modifiers.keySet()) {
            if (!occupied.add(part.slot) || !fits(core, modifiers, part)) {
                throw new IllegalArgumentException("Incompatible Invocation part " + part);
            }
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
        copy.keySet().removeIf(part -> part.slot == InvocationModifier.Slot.Shape && !part.supports(next));
        return revised(next, rank, copy);
    }

    public InvocationBuild with(InvocationModifier part, boolean rank) {
        var copy = copyModifiers();
        copy.keySet().removeIf(old -> old.slot == part.slot);
        copy.put(part, rank);
        return part.slot == InvocationModifier.Slot.Catalyst
                ? new InvocationBuild(core, instant, mastered, customName, copy) : revised(core, mastered, copy);
    }

    public InvocationBuild without(InvocationModifier part) {
        var copy = copyModifiers();
        copy.remove(part);
        return revised(core, mastered, copy);
    }

    private InvocationBuild revised(InvocationCore next, boolean rank, EnumMap<InvocationModifier, Boolean> parts) {
        // A changed Core, Shape or Flourish may have supplied the last pip for a Prism.
        var catalyst = part(InvocationModifier.Slot.Catalyst);
        if (catalyst != null && !fits(next, parts, catalyst)) parts.remove(catalyst);
        return new InvocationBuild(next, instant, rank, customName, parts);
    }

    public boolean highlights(InvocationModifier part) {
        return part.slot == InvocationModifier.Slot.Flourish ? part.highlightedFor(core) : fits(part);
    }

    public boolean fits(InvocationModifier part) {
        return fits(core, modifiers, part);
    }

    private static boolean fits(InvocationCore core, Map<InvocationModifier, Boolean> parts, InvocationModifier part) {
        // Rebound recasts during upkeep, when no creature is attacking or blocking.
        if (part == InvocationModifier.Afterglow && parts.containsKey(InvocationModifier.BattleLine)) return false;
        if (part.supports(core)) return true;
        char symbol = part.discount();
        if (symbol == 0) return false;
        for (var other : parts.entrySet()) {
            if (other.getKey().slot != part.slot && other.getKey().colored(other.getValue()).indexOf(symbol) >= 0) return true;
        }
        return false;
    }

    public InvocationModifier part(InvocationModifier.Slot slot) {
        for (var part : modifiers.keySet()) if (part.slot == slot) return part;
        return null;
    }

    private static boolean supports(InvocationCore core, Map<InvocationModifier, Boolean> parts, boolean fast) {
        if (!core.supports(fast)) return false;
        for (var part : parts.keySet()) if (!part.supportsSpeed(fast)) return false;
        return true;
    }

    public boolean supports(boolean fast) {
        return supports(core, modifiers, fast);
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

    /** Show the terms in slot order, even when a selected part leaves Magnitude unchanged. */
    public String magnitudeCalculation() {
        var formula = new StringBuilder("M = ").append(core.magnitude(mastered));
        for (var slot : InvocationModifier.Slot.values()) {
            var part = part(slot);
            if (part == null) continue;
            int delta = part.adjustment(usesMastery(part));
            formula.append(delta < 0 ? " - " : " + ").append(Math.abs(delta));
        }
        return formula.append(" (").append(magnitude()).append(')').toString();
    }

    String scriptCost(boolean fast) {
        return scriptCost(fast, 0);
    }

    // Flashback and replicate add a surcharge to the final, already discounted mana cost.
    String scriptCost(boolean fast, int surcharge) {
        String cost = core.cost(fast, mastered);
        if (!supports(fast)) throw new IllegalArgumentException("Unsupported speed for " + core);
        int pos = 0;
        while (pos < cost.length() && Character.isDigit(cost.charAt(pos))) pos++;
        int generic = pos == 0 ? 0 : Integer.parseInt(cost.substring(0, pos));
        StringBuilder symbols = new StringBuilder(cost.substring(pos));
        for (var entry : modifiers.entrySet()) {
            generic += entry.getKey().generic(entry.getValue());
            symbols.append(entry.getKey().colored(entry.getValue()));
        }
        var catalyst = part(InvocationModifier.Slot.Catalyst);
        if (catalyst != null && catalyst.discount() != 0) {
            int index = symbols.indexOf(String.valueOf(catalyst.discount()));
            if (index >= 0) symbols.deleteCharAt(index);
        }
        // Condense is a midgame trade. It cannot turn a colorless cantrip into a free spell.
        int floor = symbols.isEmpty() && catalyst == InvocationModifier.Condense ? 1 : 0;
        generic = Math.max(floor, generic) + surcharge;
        if (symbols.isEmpty()) return Integer.toString(generic);

        // Use Forge's guild and shard order after all mana additions and substitutions.
        StringBuilder mana = new StringBuilder();
        if (generic > 0) mana.append(generic);
        char[] pips = symbols.toString().toCharArray();
        for (var color : ColorSet.fromNames(pips).getOrderedColors()) {
            for (char pip : pips) {
                if (pip != color.getShortName().charAt(0)) continue;
                if (mana.length() > 0) mana.append(' ');
                mana.append(pip);
            }
        }
        return mana.toString();
    }

    public String cost(boolean fast) {
        return supports(fast) ? symbols(scriptCost(fast)) : "";
    }

    static String symbols(String script) {
        return "{" + script.replace(" ", "}{") + "}";
    }

    InvocationEffect effect() {
        var shape = part(InvocationModifier.Slot.Shape);
        var effect = InvocationEffect.of(core(), magnitude(), shape, shape != null && usesMastery(shape));
        var flourish = part(InvocationModifier.Slot.Flourish);
        return flourish == null ? effect : effect.then(InvocationEffect.flourish(flourish, usesMastery(flourish)));
    }

    public boolean hasEffect() {
        return !effect().steps().isEmpty();
    }

    public InvocationCard card() {
        return new InvocationCard(this);
    }
}
