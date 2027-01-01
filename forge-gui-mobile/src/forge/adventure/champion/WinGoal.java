package forge.adventure.champion;

import java.util.Map;

/** One rank. Both conditions, when present, must be met in the same winning game. */
public record WinGoal(Condition first, Condition second, int wins, int shards) {
    public record Condition(Feat feat, int minimum) {
        public Condition {
            if (feat == null || minimum < 1) throw new IllegalArgumentException("Invalid game condition");
        }

        private static Condition parse(String value) {
            int colon = value.indexOf(':');
            return colon < 0 ? new Condition(Feat.valueOf(value), 1)
                    : new Condition(Feat.valueOf(value.substring(0, colon)), Integer.parseInt(value.substring(colon + 1)));
        }

        private boolean met(Map<Feat, Integer> results) {
            return results.getOrDefault(feat, 0) >= minimum;
        }

        public String description() {
            return feat.describe(minimum);
        }
    }

    public WinGoal {
        if (first == null || wins < 1 || shards < 0 || second != null && first.feat == second.feat) {
            throw new IllegalArgumentException("Invalid Soulforge objective");
        }
    }

    /** FEAT[:minimum][+FEAT[:minimum]]. */
    static WinGoal goal(String rule, int wins, int shards) {
        int plus = rule.indexOf('+');
        return new WinGoal(Condition.parse(plus < 0 ? rule : rule.substring(0, plus)),
                plus < 0 ? null : Condition.parse(rule.substring(plus + 1)), wins, shards);
    }

    public boolean met(Map<Feat, Integer> results) {
        return first.met(results) && (second == null || second.met(results));
    }

    public String conditions() {
        return first.description() + (second == null ? "" : " and " + second.description());
    }

    public String description() {
        return "Win " + wins + " games where you " + conditions();
    }
}
