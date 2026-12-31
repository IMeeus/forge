package forge.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import forge.game.GameEntity;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.cost.Cost;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.replacement.ReplacementEffect;
import forge.game.zone.ZoneType;

/** How the AI attacks under the {@link TableBehavior}; {@link AiAttackController} asks here. */
final class TableAttackBehavior {
    private static final int BLOCKERS_TO_EXPECT = 3;
    private static final int COMMANDER_DAMAGE = 21;

    private TableAttackBehavior() {
    }

    /** The rule skip-unbeatable: this player can't lose the game, and another opponent can. */
    static boolean isUnbeatable(final Player ai, final Player opponent) {
        return TableBehavior.has(ai, TableBehavior.Rule.SKIP_UNBEATABLE) && opponent.cantLoseForZeroOrLessLife()
                && ai.getOpponents().stream().anyMatch(o -> !o.cantLoseForZeroOrLessLife());
    }

    /** This player, or the biggest threat of those who can lose when the rule skip-unbeatable leaves this one out. */
    static Player beatable(final Player ai, final Player opponent) {
        return opponent == null || !isUnbeatable(ai, opponent) ? opponent : ai.getOpponents().stream().filter(o -> !o.cantLoseForZeroOrLessLife())
                .max(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(opponent);
    }

    /** This player, or with the rule attack-tax the biggest threat among the others when no creature of ours can pay to attack this one. */
    static Player affordable(final Player ai, final Player opponent) {
        if (opponent == null || !TableBehavior.has(ai, TableBehavior.Rule.ATTACK_TAX) || canPayToAttack(ai, opponent)
                && (CardBehavior.priceOfAttacking(ai, opponent) == 0 || opponent.equals(knockout(ai)))) {
            return opponent;
        }
        return ai.getOpponents().stream().filter(o -> !isUnbeatable(ai, o) && canPayToAttack(ai, o) && CardBehavior.priceOfAttacking(ai, o) == 0)
                .max(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(opponent);
    }

    /**
     * The rule safe-knockouts: the opponent whom our creatures can knock out this turn without one of the others killing us next turn, the
     * biggest threat of them; null without any, or when it is too late for it.
     */
    static Player knockout(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!TableBehavior.has(ai, TableBehavior.Rule.SAFE_KNOCKOUTS) || !ph.isPlayerTurn(ai) || ph.getPhase().isAfter(PhaseType.COMBAT_DECLARE_ATTACKERS)) {
            return null;
        }
        // asked for every attack that Forge thinks about, and on a large board one answer takes a second
        final int board = boardOf(ai, ph);
        final Knockout known = KNOCKOUTS.get(ai);
        if (known != null && known.board == board) {
            return known.victim;
        }
        final Player victim = ai.getOpponents().stream().filter(o -> canKnockOut(ai, o)).max(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
        KNOCKOUTS.put(ai, new Knockout(board, victim));
        return victim;
    }

    private record Knockout(int board, Player victim) { }

    private static final Map<Player, Knockout> KNOCKOUTS = Collections.synchronizedMap(new WeakHashMap<>());

    /** Changes with everything that decides who can be knocked out. */
    private static int boardOf(final Player ai, final PhaseHandler ph) {
        int hash = 31 * ph.getTurn() + ph.getPhase().ordinal();
        for (final Player p : ai.getGame().getPlayers()) {
            hash = 31 * hash + 1009 * p.getId() + p.getLife();
            for (final Card c : p.getCardsIn(ZoneType.Battlefield)) {
                hash = 31 * hash + c.getId();
                hash = 31 * hash + (c.isTapped() ? 1 : 0) + (c.isCreature() ? 2 + 4 * (c.isSick() ? 1 : 0) + 8 * c.getNetPower() + 1024 * c.getNetToughness() : 0);
            }
            hash = 31 * hash + p.getCardsIn(ZoneType.Command).size();
        }
        return hash;
    }

    private static boolean canKnockOut(final Player ai, final Player opponent) {
        final List<Card> needed = DeckBehavior.hittersNeeded(ai, opponent, ai.getCreaturesInPlay(), null);
        if (needed.isEmpty() || needed.stream().mapToInt(c -> attackTax(c, opponent)).sum() > ComputerUtilMana.getAvailableManaEstimate(ai)) {
            return false;
        }
        final List<Player> survivors = new ArrayList<>(ai.getOpponents());
        survivors.remove(opponent);
        return survivors.isEmpty() || isWorthTheRisk(ai, survivors, needed);
    }

    /** These attackers knock the player out because the deck's attack takes a blocker away, which Forge doesn't know. */
    static boolean deckKnocksOut(final Player ai, final Player opponent, final List<Card> attackers) {
        return TableBehavior.has(ai, TableBehavior.Rule.SAFE_KNOCKOUTS) && DeckBehavior.ask(ai, d -> d.blockersTakenOut(ai, opponent, attackers), 0) > 0
                && DeckBehavior.breaksThrough(ai, opponent, attackers, null);
    }

    private static boolean canPayToAttack(final Player ai, final Player opponent) {
        final List<Integer> taxes = ai.getCreaturesInPlay().stream().filter(c -> CombatUtil.canAttack(c, opponent)).map(c -> attackTax(c, opponent)).collect(Collectors.toList());
        return !taxes.isEmpty() && (taxes.contains(0) || Collections.min(taxes) <= ComputerUtilMana.getAvailableManaEstimate(ai));
    }

    static int attackTax(final Card attacker, final GameEntity defender) {
        final Cost tax = CombatUtil.getAttackCost(attacker.getGame(), attacker, defender);
        return (tax == null ? 0 : tax.getTotalMana().getCMC()) + CardBehavior.priceOfAttacking(attacker.getController(), defender);
    }

    /** The rule forced-attackers: puts what has to attack into an attack that isn't allowed without it. */
    static void addForced(final Player ai, final Combat combat) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.FORCED_ATTACKERS) || CombatUtil.validateAttackers(combat)) {
            return;
        }
        final Map<Card, GameEntity> forced = combat.getAttackConstraints().getLegalAttackers().getLeft();
        // first those that are missing, then those that attack someone they shouldn't
        for (final boolean move : new boolean[] {false, true}) {
            for (final Map.Entry<Card, GameEntity> e : forced.entrySet()) {
                final Card c = e.getKey();
                if (!c.getController().equals(ai) || combat.isAttacking(c) && (!move || e.getValue().equals(combat.getDefenderByAttacker(c)))) {
                    continue;
                }
                if (combat.isAttacking(c)) {
                    combat.removeFromCombat(c);
                }
                combat.addAttacker(c, e.getValue());
            }
            if (CombatUtil.validateAttackers(combat)) {
                return;
            }
        }
    }

    /** The untapped creatures of this player that can block the attacker. */
    static List<Card> blockersAgainst(final Card attacker, final Player defender) {
        return CardLists.filter(defender.getCreaturesInPlay(), b -> CombatUtil.canBlock(b) && CombatUtil.canBlock(attacker, b));
    }

    /** Whether the attacker lives whichever creatures this player blocks with, up to three. */
    static boolean survives(final Player ai, final Card attacker, final Player defender) {
        return survives(ai, attacker, blockersAgainst(attacker, defender));
    }

    static boolean survives(final Player ai, final Card attacker, final List<Card> blockers) {
        if (blockers.isEmpty() || !CombatUtil.canBeBlocked(attacker, blockers, null)) {
            return true;
        }
        if (blockers.stream().anyMatch(b -> ComputerUtilCombat.canDestroyAttacker(ai, attacker, b, null, false))) {
            return false;
        }
        final int together = blockers.stream().map(Card::getNetCombatDamage).sorted(Comparator.reverseOrder()).limit(BLOCKERS_TO_EXPECT)
                .mapToInt(Integer::intValue).sum();
        return blockers.size() == 1 || attacker.hasKeyword(Keyword.INDESTRUCTIBLE)
                || together < ComputerUtilCombat.getDamageToKill(attacker, false);
    }

    /** Whether this attacker on its own knocks the player out, however they block: by damage or by commander damage. */
    static boolean finishes(final Card attacker, final Player defender) {
        final List<Card> blockers = blockersAgainst(attacker, defender);
        int damage = ComputerUtilCombat.damageIfUnblocked(attacker, defender, null, false);
        if (!blockers.isEmpty() && CombatUtil.canBeBlocked(attacker, blockers, null)) {
            if (!attacker.hasKeyword(Keyword.TRAMPLE)) {
                return false;
            }
            damage -= blockers.stream().mapToInt(b -> ComputerUtilCombat.getDamageToKill(b, false)).sum();
        }
        return damage > 0 && (damage >= defender.getLife() && !defender.cantLoseForZeroOrLessLife()
                || attacker.isCommander() && defender.getCommanderDamage(attacker) + damage >= COMMANDER_DAMAGE);
    }

    /** The rule commander-safety. A commander that wants to die needs a behavior that says so; no deck has one so far. */
    static boolean keepsCommanderHome(final Player ai, final Card attacker, final Player defender) {
        return TableBehavior.has(ai, TableBehavior.Rule.COMMANDER_SAFETY) && attacker.isCommander()
                && !survives(ai, attacker, defender) && !finishes(attacker, defender);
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
     * Whether to knock out a player with these attackers: not if one of the survivors could then kill the attacker next
     * turn, except when the attacker would die next turn even with everyone at home.
     */
    static boolean isWorthTheRisk(final Player ai, final List<Player> survivors, final List<Card> attackers) {
        final CardCollection tapped = new CardCollection();
        for (final Card c : attackers) {
            if (!c.hasKeyword(Keyword.VIGILANCE)) {
                tapped.add(c);
            }
        }
        return !diesNextTurn(ai, survivors, tapped) || diesNextTurn(ai, ai.getOpponents(), null);
    }

    /**
     * Asks about a later turn without the effects that end with this one, such as "prevent all damage that would be dealt
     * to you this turn". Forge's prediction counts those, and then sees no danger at all.
     */
    private static <T> T afterThisTurn(final Player ai, final Supplier<T> question) {
        final List<ReplacementEffect> passing = new ArrayList<>();
        if (ai.getGame().getPhaseHandler().isPlayerTurn(ai)) {
            for (final Card c : ai.getGame().getCardsIn(ZoneType.Command)) {
                if (c.getEffectSourceAbility() != null && !c.getEffectSourceAbility().hasParam("Duration")) {
                    c.getReplacementEffects().stream().filter(r -> !r.isSuppressed()).forEach(passing::add);
                }
            }
        }
        passing.forEach(r -> r.setSuppressed(true));
        try {
            return question.get();
        } finally {
            passing.forEach(r -> r.setSuppressed(false));
        }
    }

    /** The life the hardest attack by one opponent would cost before our next turn, when these creatures can't block; all of it when we die. */
    static int lifeLostNextTurn(final Player ai, final CardCollection cantBlock) {
        final int left = afterThisTurn(ai, () -> ComputerUtil.predictNextCombatsRemainingLife(ai, true, true, 0, cantBlock, ai.getOpponents()));
        return left == Integer.MIN_VALUE ? ai.getLife() : Math.max(0, ai.getLife() - left);
    }

    /**
     * The rule keep-defence: with this creature and those already attacking away, the swing back would cost more than a
     * third of our life, and less with this creature at home.
     */
    static boolean isNeededAtHome(final Player ai, final Card c, final Combat combat) {
        return isNeededAtHome(ai, c, combat, 3);
    }

    /** The same with another share of our life: 2 for a half. */
    static boolean isNeededAtHome(final Player ai, final Card c, final Combat combat, final int share) {
        if (c.hasKeyword(Keyword.VIGILANCE)) {
            return false;
        }
        final CardCollection away = new CardCollection();
        if (combat != null) {
            away.addAll(CardLists.filter(combat.getAttackers(), a -> !a.equals(c) && a.getController().equals(ai) && !a.hasKeyword(Keyword.VIGILANCE)));
        }
        final CardCollection awayToo = new CardCollection(away);
        awayToo.add(c);
        final int lost = lifeLostNextTurn(ai, awayToo);
        return share * lost > ai.getLife() && lifeLostNextTurn(ai, away) < lost;
    }

    /** Whether any of these players could kill the AI on their own; they are not expected to work together. */
    static boolean diesNextTurn(final Player ai, final List<Player> attackers, final CardCollection cantBlock) {
        return afterThisTurn(ai, () -> ComputerUtil.predictNextCombatsRemainingLife(ai, true, false, 0, cantBlock, attackers)) == Integer.MIN_VALUE;
    }
}
