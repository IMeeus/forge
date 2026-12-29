package forge.ai;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import forge.game.GameEntity;
import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.combat.Combat;
import forge.game.phase.PhaseHandler;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.util.AITimeoutTracker;

/**
 * How one deck is meant to be played; written from its page in alex-pod/strats. Forge asks the strat first, then the
 * {@link forge.game.TableRules}, and decides itself wherever those have no opinion, so a strat only holds what is special
 * about its deck. One strat object serves one player in one game.
 */
public abstract class DeckStrat {
    /** What a strat says about a spell or ability that Forge considers. */
    protected enum Advice {
        /** Play it, with the targets the strat has set. */
        PLAY,
        /** Not now. */
        HOLD,
        /** Let Forge decide. */
        NONE
    }

    /** All decks that have a strat. */
    private static final Map<String, Supplier<DeckStrat>> STRATS = Map.of("cloud", CloudStrat::new, "nelly-borca", NellyStrat::new,
            "terra", TerraStrat::new, "teval", TevalStrat::new);

    /** Where a mana rock comes when the strat doesn't say. */
    private static final int MANA_ROCK_PRIORITY = 100;

    private int failures;

    public static boolean exists(final String deck) {
        return STRATS.containsKey(deck);
    }

    public static DeckStrat create(final String deck) {
        return STRATS.get(deck).get();
    }

    static DeckStrat of(final Player p) {
        return p.getLobbyPlayer() instanceof LobbyPlayerAi ai ? ai.getDeckStrat() : null;
    }

    /** How often this strat crashed and Forge decided instead. */
    public int getFailures() {
        return failures;
    }

    /** Asks a player's strat; the fallback when there is no strat, or when it crashes. */
    static <T> T ask(final Player p, final Function<DeckStrat, T> question, final T fallback) {
        final DeckStrat strat = of(p);
        if (strat == null) {
            return fallback;
        }
        try {
            return question.apply(strat);
        } catch (final AITimeoutTracker.Expired e) {
            throw e;
        } catch (final RuntimeException e) {
            if (strat.failures++ == 0) {
                System.err.println("Strat of " + p + " crashed");
                e.printStackTrace();
            }
            return fallback;
        }
    }

    // What a strat can decide. These are the defaults: no opinion.

    protected Advice judge(final Player ai, final SpellAbility sa) {
        return Advice.NONE;
    }

    /** Higher is considered first; Forge's own order holds between equals. */
    protected int priority(final Player ai, final SpellAbility sa) {
        return 0;
    }

    /** A triggered ability of ours: PLAY after setting its targets, HOLD to do without it if that is allowed. */
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        return Advice.NONE;
    }

    /** Whether a creature attacks this defender; null: no opinion. */
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        return null;
    }

    /** Whether a creature takes part in an attack that knocks this player out; null: no opinion. */
    protected Boolean joinsKnockout(final Player ai, final Card attacker, final Player defender) {
        return null;
    }

    /** Picks a card or player while an effect resolves; null: no opinion. */
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        return null;
    }

    /** Picks what to sacrifice as a cost; null: no opinion. */
    protected Card sacrifice(final Player ai, final SpellAbility sa) {
        return null;
    }

    /** The graveyard in the order in which delve exiles it; null: no opinion. */
    protected List<Card> delveOrder(final Player ai, final List<Card> graveyard) {
        return null;
    }

    // Shared building blocks.

    /** One of our main phases, with nothing waiting to resolve. */
    protected static boolean isOwnMain(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.isPlayerTurn(ai) && ph.getPhase().isMain() && ai.getGame().getStack().isEmpty();
    }

    protected static int worth(final Collection<Card> cards) {
        return cards.stream().filter(Card::isCreature).mapToInt(ComputerUtilCard::evaluateCreature).sum();
    }

    static void sortByPriority(final Player ai, final List<SpellAbility> all) {
        // sort() keeps the order of what is equal, so the strat goes before the table rule
        all.sort(Comparator.comparing(sa -> !TableCardRules.isManaRockNow(ai, sa)));
        if (of(ai) != null) {
            all.sort(Comparator.comparingInt(sa -> {
                final int priority = ask(ai, strat -> strat.priority(ai, sa), 0);
                return priority == 0 && TableCardRules.isManaRockNow(ai, sa) ? -MANA_ROCK_PRIORITY : -priority;
            }));
        }
    }

    protected static Advice playOn(final SpellAbility sa, final Card target) {
        if (target == null) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        sa.getTargets().add(target);
        return Advice.PLAY;
    }

    protected static List<Card> opposingCreatures(final Player ai) {
        return CardLists.filter(ai.getOpponents().getCardsIn(ZoneType.Battlefield), CardPredicates.CREATURES);
    }

    /** The one with the most combat damage, and among equals the best one. */
    protected static Card hardestHitter(final Collection<Card> creatures) {
        return creatures.stream().max(Comparator.comparingInt(Card::getNetCombatDamage)
                .thenComparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    protected static boolean canAttackAnotherThan(final Player ai, final Card c) {
        return ai.getOpponents().stream().anyMatch(o -> !o.equals(c.getController()) && ComputerUtilCombat.canAttackNextTurn(c, o));
    }

    protected static boolean castThisTurn(final Player ai, final Collection<String> names) {
        return ai.getGame().getStack().getSpellsCastThisTurn().stream()
                .anyMatch(sa -> ai.equals(sa.getActivatingPlayer()) && names.contains(sa.getHostCard().getName()));
    }
}
