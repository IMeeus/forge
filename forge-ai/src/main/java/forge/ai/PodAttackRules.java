package forge.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import forge.game.TableRules;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.util.Aggregates;

/** How the AI attacks under the pod's {@link TableRules}; {@link AiAttackController} asks here. */
final class PodAttackRules {
    private PodAttackRules() {
    }

    static TableRules rules(final Player ai) {
        return ai.getGame().getRules().getTableRules();
    }

    /** The biggest threat if it stands out, otherwise the most life among the players it does not stand out from. */
    static Player chooseTarget(final Map<Player, Integer> threatScores, final double margin) {
        final int highest = Collections.max(threatScores.values());
        final List<Player> close = new ArrayList<>();
        for (final Map.Entry<Player, Integer> e : threatScores.entrySet()) {
            if (e.getValue() == highest || e.getValue() * margin > highest) {
                close.add(e.getKey());
            }
        }
        final int mostLife = close.stream().mapToInt(Player::getLife).max().orElseThrow();
        close.removeIf(p -> p.getLife() < mostLife);
        return Aggregates.random(close);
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
