package forge.adventure.champion;

/** Starter Cores and modifiers begin on their mastery goal. Other parts first require an unlock. */
public sealed interface InvocationPart extends SoulforgePart permits InvocationCore, InvocationModifier {
    int MASTERY_PRICE = 5;

    Feat objective();
    int goal();
    int depth();

    /** Expected Adventure progression, accounting for prerequisites and the objective itself. */
    String stage();

    @Override default String key() { return (this instanceof InvocationCore ? "core:" : "modifier:") + name(); }
    @Override default Feat feat() { return objective(); }
    @Override default int target() { return 0; }
    @Override default int price() { return 0; }
    @Override default Feat masteryFeat() { return objective(); }
    @Override default int masteryTarget() { return goal(); }
    @Override default int masteryPrice() { return MASTERY_PRICE; }
}
