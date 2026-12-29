package forge.adventure.champion;

import forge.card.MagicColor;

/** Starter spell effects. The enum names are also the persistent IDs of the Cores. */
public enum InvocationCore implements InvocationPart {
    Healing('W', "cross", 0, 2, 3, Feat.WHITE_MAGIC),
    Dampen('U', "wave", 0, 3, 5, Feat.BLUE_MAGIC),
    Dread('B', "skull", 2, 0, 2, Feat.BLACK_MAGIC),
    Ember('R', "flame", 1, 3, 4, Feat.RED_MAGIC),
    Growth('G', "leaf", 1, 2, 3, Feat.GREEN_MAGIC);

    public static final int MASTERY_GOAL = 15;
    public final char color;
    public final String icon;
    public final Feat feat;
    final byte colorMask;
    private final int instantPremium;
    private final int base, mastered;

    InvocationCore(char color, String icon, int instantPremium, int base, int mastered, Feat feat) {
        this.color = color;
        this.icon = icon;
        this.instantPremium = instantPremium;
        this.base = base;
        this.mastered = mastered;
        this.feat = feat;
        this.colorMask = MagicColor.fromName(color);
    }

    public int magnitude(boolean mastery) {
        return mastery ? mastered : base;
    }

    @Override public Feat objective() { return feat; }
    @Override public int goal() { return MASTERY_GOAL; }

    int generic(boolean instant) {
        return instant ? instantPremium : 0;
    }

    static InvocationCore saved(String key) {
        for (InvocationCore core : values()) {
            if (core.name().equals(key)) return core;
        }
        return null;
    }
}
