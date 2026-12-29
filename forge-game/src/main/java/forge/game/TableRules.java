package forge.game;

import java.util.ArrayList;
import java.util.List;

/**
 * The house rules of Alex's Commander pod. Every rule is off unless asked for, and then holds for every AI player.
 *
 * @param mulligan        redraw seven cards for free until the hand has three lands, then keep it whatever else is in it
 * @param noKnockoutBefore nobody is knocked out by an attack before the attacker's turn of this number, unless that wins
 *                        the game; 0 = off
 * @param threatMargin    attack the biggest threat only if it scores this many times the next one, otherwise whoever has
 *                        the most life of those within that range; 0 = off
 * @param safeKnockouts   knock out a player with as few attackers as it takes, and not if the attacker would then die
 */
public record TableRules(boolean mulligan, int noKnockoutBefore, double threatMargin, boolean safeKnockouts) {
    public static final TableRules NONE = new TableRules(false, 0, 0, false);
    public static final TableRules ALL = new TableRules(true, 8, 1.5, true);

    public static final int LANDS_TO_KEEP = 3;

    /** "none", "all", or some of "mulligan,no-early-knockouts[:turn],attack-target[:margin],safe-knockouts". */
    public static TableRules parse(final String text) {
        if (text.equals("none")) {
            return NONE;
        }
        if (text.equals("all")) {
            return ALL;
        }
        boolean mulligan = false;
        int turn = 0;
        double margin = 0;
        boolean safe = false;
        for (final String rule : text.split(",")) {
            final String[] f = rule.split(":", 2);
            final boolean hasValue = f.length == 2;
            switch (f[0]) {
            case "no-early-knockouts" -> turn = hasValue ? Integer.parseInt(f[1]) : ALL.noKnockoutBefore;
            case "attack-target" -> margin = hasValue ? Double.parseDouble(f[1]) : ALL.threatMargin;
            case "mulligan" -> mulligan = true;
            case "safe-knockouts" -> safe = true;
            default -> throw new IllegalArgumentException("Unknown table rule " + rule);
            }
            if (hasValue && (f[0].equals("mulligan") || f[0].equals("safe-knockouts"))) {
                throw new IllegalArgumentException(f[0] + " has no setting: " + rule);
            }
        }
        if (turn < 0 || margin != 0 && !(margin >= 1)) {
            throw new IllegalArgumentException("The turn can't be negative and the margin must be at least 1: " + text);
        }
        return new TableRules(mulligan, turn, margin, safe);
    }

    /** What {@link #parse} reads; the same rules always give the same text. */
    @Override
    public String toString() {
        final List<String> rules = new ArrayList<>();
        if (mulligan) {
            rules.add("mulligan");
        }
        if (noKnockoutBefore > 0) {
            rules.add("no-early-knockouts:" + noKnockoutBefore);
        }
        if (threatMargin > 0) {
            rules.add("attack-target:" + threatMargin);
        }
        if (safeKnockouts) {
            rules.add("safe-knockouts");
        }
        return rules.isEmpty() ? "none" : String.join(",", rules);
    }
}
