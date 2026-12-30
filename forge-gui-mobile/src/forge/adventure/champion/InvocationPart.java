package forge.adventure.champion;

/** Starter Cores and modifiers begin on their mastery goal. Other parts first require an unlock. */
public sealed interface InvocationPart extends SoulforgePart permits InvocationCore, InvocationModifier {
    int MASTERY_PRICE = 5;

    default int goal() { return masteryTarget(); }
    int depth();

    /** Expected Adventure progression, accounting for prerequisites and the objective itself. */
    String stage();

    @Override default String key() { return (this instanceof InvocationCore ? "core:" : "modifier:") + name(); }
}
