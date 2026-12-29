package forge.adventure.champion;

/** Permanent IDs for the optional parts saved with each deck. */
public enum InvocationModifier implements InvocationPart {
    Split(Slot.Shape, "web", 1, -1, 0, Feat.MULTI_TARGET, 10),
    Amplify(Slot.Catalyst, "bolt", 1, 1, 2, Feat.LARGE_SPELL, 15),
    Glimpse(Slot.Flourish, "eye", 0, -1, 0, Feat.SCRY, 15);

    public enum Slot { Shape, Catalyst, Flourish }

    public final Slot slot;
    public final String icon;
    final int generic;
    private final int base, mastered, goal;
    private final Feat feat;

    InvocationModifier(Slot slot, String icon, int generic, int base, int mastered, Feat feat, int goal) {
        this.slot = slot;
        this.icon = icon;
        this.generic = generic;
        this.base = base;
        this.mastered = mastered;
        this.feat = feat;
        this.goal = goal;
    }

    @Override public Feat objective() { return feat; }
    @Override public int goal() { return goal; }

    @Override public char color() { return 'C'; }
    @Override public String icon() { return icon; }

    public boolean supports(InvocationCore core) {
        return this != Split || core.splittable;
    }

    public int adjustment(boolean mastery) {
        return mastery ? mastered : base;
    }

    public String description(boolean mastery) {
        int change = adjustment(mastery);
        String cost = generic > 0 ? "+{" + generic + "}. " : "";
        String magnitude = change == 0 ? "" : (change > 0 ? "+" : "") + change + " Magnitude.";
        return (cost + magnitude + switch (this) {
            case Split -> " Target up to two creatures instead of one.";
            case Amplify -> "";
            case Glimpse -> " Scry 1.";
        }).trim();
    }
}
