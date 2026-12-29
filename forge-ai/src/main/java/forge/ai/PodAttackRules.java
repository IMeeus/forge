package forge.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import forge.game.TableRules;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.keyword.Keyword;
import forge.game.player.Player;

/** How the AI attacks under the pod's {@link TableRules}; {@link AiAttackController} asks here. */
final class PodAttackRules {
    private PodAttackRules() {
    }

    static TableRules rules(final Player ai) {
        return ai.getGame().getRules().getTableRules();
    }

    /** Leaves out attackers, the weakest first and those with vigilance last, as long as the rest still kills. */
    static List<Card> fewestNeeded(final List<Card> attackers, final Predicate<List<Card>> kills) {
        final List<Card> order = new ArrayList<>(attackers);
        CardLists.sortByPowerAsc(order);
        order.sort((a, b) -> Boolean.compare(a.hasKeyword(Keyword.VIGILANCE), b.hasKeyword(Keyword.VIGILANCE)));
        List<Card> needed = new ArrayList<>(attackers);
        for (final Card c : order) {
            final List<Card> without = new ArrayList<>(needed);
            without.remove(c);
            if (kills.test(new ArrayList<>(without))) {
                needed = without;
            }
        }
        return needed;
    }

    /**
     * Whether to knock out target with these attackers: not if one of the players left could then kill the attacker next
     * turn, except when the attacker would die next turn even with everyone at home.
     */
    static boolean isWorthTheRisk(final Player ai, final Player target, final List<Card> attackers) {
        final CardCollection tapped = new CardCollection();
        for (final Card c : attackers) {
            if (!c.hasKeyword(Keyword.VIGILANCE)) {
                tapped.add(c);
            }
        }
        final List<Player> left = new ArrayList<>(ai.getOpponents());
        left.remove(target);
        return !diesNextTurn(ai, left, tapped) || diesNextTurn(ai, ai.getOpponents(), null);
    }

    /** Whether any of these players could kill the AI on their own; they are not expected to work together. */
    private static boolean diesNextTurn(final Player ai, final List<Player> attackers, final CardCollection cantBlock) {
        return ComputerUtil.predictNextCombatsRemainingLife(ai, true, false, 0, cantBlock, attackers) == Integer.MIN_VALUE;
    }
}
