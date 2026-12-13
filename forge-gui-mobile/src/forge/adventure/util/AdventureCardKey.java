package forge.adventure.util;

import forge.item.IPaperCard;
import forge.item.PaperCard;

import java.util.Objects;

/** The identity shared by different printings in the Adventure editor. */
public record AdventureCardKey(String name, String functionalVariant) {
    public static AdventureCardKey of(PaperCard card) {
        return new AdventureCardKey(card.getName(),
                Objects.requireNonNullElse(card.getFunctionalVariant(), IPaperCard.NO_FUNCTIONAL_VARIANT));
    }
}
