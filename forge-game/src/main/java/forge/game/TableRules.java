package forge.game;

import java.util.ArrayList;
import java.util.List;

/**
 * The house rules of Alex's Commander pod. Every rule is off unless asked for, and then holds for every AI player.
 *
 * @param mulligan        redraw seven cards for free until the hand has three lands, then keep it whatever else is in it
 * @param safeKnockouts   knock out a player with as few attackers as it takes, and not if a survivor could then kill the attacker;
 *                        the other attackers may go to the next opponent
 */
public record TableRules(boolean mulligan, boolean safeKnockouts) {
    public static final TableRules NONE = new TableRules(false, false);
    public static final TableRules ALL = new TableRules(true, true);

    public static final int LANDS_TO_KEEP = 3;

    /** "none", "all", or some of "mulligan,safe-knockouts". */
    public static TableRules parse(final String text) {
        if (text.equals("none")) {
            return NONE;
        }
        if (text.equals("all")) {
            return ALL;
        }
        boolean mulligan = false;
        boolean safe = false;
        for (final String rule : text.split(",")) {
            switch (rule) {
            case "mulligan" -> mulligan = true;
            case "safe-knockouts" -> safe = true;
            default -> throw new IllegalArgumentException("Unknown table rule " + rule);
            }
        }
        return new TableRules(mulligan, safe);
    }

    /** What {@link #parse} reads; the same rules always give the same text. */
    @Override
    public String toString() {
        final List<String> rules = new ArrayList<>();
        if (mulligan) {
            rules.add("mulligan");
        }
        if (safeKnockouts) {
            rules.add("safe-knockouts");
        }
        return rules.isEmpty() ? "none" : String.join(",", rules);
    }
}
