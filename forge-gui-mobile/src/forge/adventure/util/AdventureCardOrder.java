package forge.adventure.util;

import forge.item.PaperCard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Function;

public final class AdventureCardOrder {
    private AdventureCardOrder() {
    }

    private record Bucket(Object boundary, AdventureCardKey card) {
    }

    private static final Comparator<PaperCard> PRINTING_ORDER =
            Comparator.comparing(PaperCard::getName)
                    .thenComparing(card -> AdventureCardKey.of(card).functionalVariant())
                    .thenComparing(PaperCard::getEdition)
                    .thenComparing(PaperCard::getCollectorNumberSortingKey)
                    .thenComparing(PaperCard::getCollectorNumber)
                    .thenComparingInt(PaperCard::getArtIndex)
                    .thenComparing(PaperCard::isFoil)
                    .thenComparingInt(card -> card.getMarkedColors() == null ? -1 : card.getMarkedColors().getColor())
                    .thenComparing(PaperCard::hasNoSellValue)
                    .thenComparing(PaperCard::getAdventureOriginalRarity, Comparator.nullsFirst(Comparator.naturalOrder()));

    public static List<Entry<PaperCard, Integer>> group(
            List<Entry<PaperCard, Integer>> sorted,
            Comparator<Entry<PaperCard, Integer>> sort,
            Function<Entry<PaperCard, Integer>, Object> boundary) {
        List<Entry<PaperCard, Integer>> entries = new ArrayList<>(sorted);
        Comparator<Entry<PaperCard, Integer>> tieBreaker = Entry.comparingByKey(PRINTING_ORDER);
        for (int start = 0; start < entries.size();) {
            int end = start + 1;
            while (end < entries.size() && sort.compare(entries.get(start), entries.get(end)) == 0) {
                end++;
            }
            if (end > start + 1) {
                entries.subList(start, end).sort(tieBreaker);
            }
            start = end;
        }

        Map<Bucket, List<Entry<PaperCard, Integer>>> buckets = new LinkedHashMap<>();
        for (Entry<PaperCard, Integer> entry : entries) {
            Bucket key = new Bucket(boundary.apply(entry), AdventureCardKey.of(entry.getKey()));
            buckets.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
        }
        List<Entry<PaperCard, Integer>> result = new ArrayList<>(entries.size());
        buckets.values().forEach(result::addAll);
        return result;
    }
}
