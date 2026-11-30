package forge.ai.effect;

import java.util.Collections;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import forge.util.AITimeoutTracker;

/** Selects among concrete actions without replacing a caller's safe fallback. */
public final class ActionValueSelector {
    private ActionValueSelector() {
    }

    /** One candidate's shared action breakdown, retained for callers that need diagnostics. */
    public record CandidateEvaluation<T>(T candidate, CardValueBreakdown value) {
    }

    /** Result of attempting to value and select a list of concrete candidates. */
    public record Selection<T>(T selected, List<T> orderedCandidates,
            List<CandidateEvaluation<T>> evaluations, boolean valuationUsed, String reason) {
        public Selection {
            orderedCandidates = orderedCandidates == null ? List.of() : List.copyOf(orderedCandidates);
            evaluations = evaluations == null ? List.of() : List.copyOf(evaluations);
            reason = reason == null ? "" : reason;
        }
    }

    /**
     * Values every candidate and selects the highest net value when all candidates are complete.
     * A candidate that is unavailable, unsupported, incomplete, or not admitted by the caller
     * causes the original ordering to be returned. Stable sorting preserves the caller's order
     * for equal values.
     */
    public static <T> Selection<T> selectBest(final List<T> candidates,
            final ValuationContext context, final Predicate<T> supportedCandidate,
            final Function<T, ValuationAction> actionFactory) {
        if (candidates == null || candidates.isEmpty()) {
            return fallback(candidates, "No action candidates were supplied.");
        }
        if (context == null || supportedCandidate == null || actionFactory == null) {
            return fallback(candidates, "Action valuation is not configured.");
        }

        final Map<T, CardValueBreakdown> values = new IdentityHashMap<>();
        for (final T candidate : candidates) {
            AITimeoutTracker.check();
            final CardValueBreakdown value;
            try {
                final boolean supported = supportedCandidate.test(candidate);
                AITimeoutTracker.check();
                if (!supported) {
                    return fallback(candidates, "At least one action is outside the supported slice.");
                }
                final ValuationAction action = actionFactory.apply(candidate);
                AITimeoutTracker.check();
                value = UnifiedActionValueEvaluator.evaluate(action, context);
            } catch (final AITimeoutTracker.Expired | LiveGameRestorationException abort) {
                throw abort;
            } catch (final RuntimeException unsupported) {
                AITimeoutTracker.check();
                return fallback(candidates, "At least one action could not be evaluated safely.");
            }
            AITimeoutTracker.check();
            if (!value.isComplete()) {
                return fallback(candidates, "At least one action is not completely understood.");
            }
            values.put(candidate, value);
        }

        final List<CandidateEvaluation<T>> evaluations = candidates.stream()
                .map(candidate -> new CandidateEvaluation<>(candidate, values.get(candidate)))
                .collect(Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList));
        final List<T> ordered = new ArrayList<>(candidates);
        ordered.sort(Comparator.comparingInt(
                (T candidate) -> values.get(candidate).netValue()).reversed());
        return new Selection<>(ordered.get(0), ordered, evaluations, true,
                "All action candidates were complete.");
    }

    private static <T> Selection<T> fallback(final List<T> candidates, final String reason) {
        final List<T> original = candidates == null ? List.of() : new ArrayList<>(candidates);
        return new Selection<>(original.isEmpty() ? null : original.get(0), original, List.of(), false,
                reason);
    }
}
