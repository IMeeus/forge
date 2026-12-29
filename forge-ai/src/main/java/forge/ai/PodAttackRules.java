package forge.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import forge.game.GameEntity;
import forge.game.TableRules;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.util.Aggregates;

/** How the AI attacks under the pod's {@link TableRules}; {@link AiAttackController} and {@link AiController} ask here. */
final class PodAttackRules {
    /** Tricks and triggers add damage after the attackers are chosen, so an early attack may only do 1/this of a kill. */
    private static final int EARLY_DAMAGE_FACTOR = 2;
    private static final int COMMANDER_DAMAGE_TO_LOSE = 21;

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

    static boolean isTooEarlyToKnockOut(final Player attacker) {
        return attacker.getOpponents().size() > 1 && attacker.getTurn() < rules(attacker).noKnockoutBefore();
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

    /** Takes attackers out of an early attack until it can't knock anyone out. Those forced to attack stay. */
    static void limitEarlyAttack(final Player attacker, final Combat combat) {
        if (!isTooEarlyToKnockOut(attacker)) {
            return;
        }
        for (final Player opponent : attacker.getOpponents()) {
            final List<Card> forced = new ArrayList<>();
            List<Card> hitting = attackersHitting(opponent, attacker, combat);
            while (couldKnockOut(opponent, hitting)) {
                final Card drop = nextToDrop(opponent, hitting, forced);
                if (drop == null) {
                    break;
                }
                final boolean valid = CombatUtil.validateAttackers(combat);
                final GameEntity defender = combat.getDefenderByAttacker(drop);
                combat.removeFromCombat(drop);
                if (valid && !CombatUtil.validateAttackers(combat)) {
                    combat.addAttacker(drop, defender);
                    forced.add(drop);
                }
                hitting = attackersHitting(opponent, attacker, combat);
            }
        }
    }

    private static List<Card> attackersHitting(final Player opponent, final Player attacker, final Combat combat) {
        final List<Card> hitting = new ArrayList<>();
        for (final Card c : CardLists.filterControlledBy(combat.getAttackers(), attacker)) {
            // Myriad makes copies that attack the other opponents.
            if (opponent.equals(combat.getDefenderByAttacker(c)) || c.hasKeyword(Keyword.MYRIAD)) {
                hitting.add(c);
            }
        }
        return hitting;
    }

    /** The weakest attacker that makes the difference, or else the strongest. */
    private static Card nextToDrop(final Player opponent, final List<Card> hitting, final List<Card> forced) {
        final List<Card> order = new ArrayList<>(hitting);
        order.removeAll(forced);
        CardLists.sortByPowerAsc(order);
        for (final Card c : order) {
            final List<Card> without = new ArrayList<>(hitting);
            without.remove(c);
            if (!couldKnockOut(opponent, without)) {
                return c;
            }
        }
        return order.isEmpty() ? null : order.get(order.size() - 1);
    }

    private static boolean couldKnockOut(final Player opponent, final List<Card> hitting) {
        if (hitting.isEmpty()) {
            return false;
        }
        if (ComputerUtilCombat.sumDamageIfUnblocked(hitting, opponent) * EARLY_DAMAGE_FACTOR >= opponent.getLife()) {
            return true;
        }
        final int poison = ComputerUtilCombat.sumPoisonIfUnblocked(hitting, opponent);
        if (poison > 0 && poison * EARLY_DAMAGE_FACTOR + opponent.getPoisonCounters() >= opponent.getGame().getRules().getPoisonCountersToLose()) {
            return true;
        }
        for (final Card c : hitting) {
            if (c.isCommander() && opponent.getCommanderDamage(c)
                    + ComputerUtilCombat.damageIfUnblocked(c, opponent, null, false) * EARLY_DAMAGE_FACTOR >= COMMANDER_DAMAGE_TO_LOSE) {
                return true;
            }
        }
        return false;
    }
}
