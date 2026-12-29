package forge.adventure.champion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Starter Cores and modifiers are free. Each mastery is earned once per character. */
public sealed interface InvocationPart permits InvocationCore, InvocationModifier {
    int MASTERY_PRICE = 5;
    List<InvocationPart> ALL = allParts();

    private static List<InvocationPart> allParts() {
        List<InvocationPart> parts = new ArrayList<>();
        Collections.addAll(parts, InvocationCore.values());
        Collections.addAll(parts, InvocationModifier.values());
        return List.copyOf(parts);
    }

    String name();
    Feat objective();
    int goal();
}
