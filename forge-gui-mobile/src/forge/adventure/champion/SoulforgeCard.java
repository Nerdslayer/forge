package forge.adventure.champion;

import forge.card.CardEdition;
import forge.card.CardRarity;
import forge.card.CardRules;
import forge.item.PaperCard;

import java.util.List;

/** One virtual printing, scoped to an Adventure deck. Never register it in the shared card database. */
public abstract class SoulforgeCard extends PaperCard {
    private static final long serialVersionUID = 1L;
    public static final String IMAGE_PREFIX = "soulforge:";
    public static final String ART_ATLAS = "ui/champion-art.atlas";
    private final String art;
    private final String signature;

    SoulforgeCard(String art, List<String> script) {
        super(CardRules.fromScript(script), CardEdition.UNKNOWN_CODE, CardRarity.MythicRare, 1, false, "1", "Soulforge", null);
        this.art = art;
        signature = String.join("\n", script);
    }

    public String art() {
        return art;
    }

    @Override
    public boolean hasNoSellValue() {
        return true;
    }

    @Override
    public PaperCard getNoSellVersion() {
        return this;
    }

    @Override
    public String getImageKey(boolean altState) {
        return IMAGE_PREFIX + art;
    }

    public static boolean isPortrait(String key) {
        return key != null && key.startsWith(IMAGE_PREFIX);
    }

    @Override
    public String getCardImageKey() {
        return getImageKey(false);
    }

    @Override
    public boolean hasImage(boolean update) {
        return true;
    }

    // Forge caches the corresponding UI card by PaperCard. A rebuild must invalidate that lookup,
    // including when only a rule, the art, or the selected mastery changed.
    @Override
    public boolean equals(Object other) {
        return other instanceof SoulforgeCard c && art.equals(c.art) && signature.equals(c.signature);
    }

    @Override
    public int hashCode() {
        return 31 * art.hashCode() + signature.hashCode();
    }
}
