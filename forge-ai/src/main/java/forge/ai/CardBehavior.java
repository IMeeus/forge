package forge.ai;

import java.util.Collection;
import java.util.List;

import forge.ai.DeckBehavior.Advice;
import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.util.AITimeoutTracker;

/*
 * HOW ANYONE PLAYS THESE CARDS
 *
 * What makes sense with a card in whatever deck it is. What a deck wants from it belongs in its DeckBehavior, which is
 * asked first; what holds for all cards of a kind, such as board wipes, belongs in TableBehavior, which comes after this.
 *
 * Living Death: only when we gain clearly from it (a good flyer's worth or more), gain more than every opponent, and
 *     have the best creatures afterwards. What we have in play counts as lost.
 * Shiny Impetus: on an opponent's creature, the one that hits hardest and can attack someone else. With one opponent
 *     left Forge decides.
 */

/** The rules above; off unless asked for. One object serves one player in one game. */
public final class CardBehavior {
    private static final String LIVING_DEATH = "Living Death";
    private static final String SHINY_IMPETUS = "Shiny Impetus";
    /** About what Forge gives a 4/4 flyer. */
    private static final int GOOD_CREATURE = 320;

    private int failures;

    /** How often this crashed and Forge decided instead. */
    public int getFailures() {
        return failures;
    }

    // What the hooks ask: first the deck, then the card.

    static Advice judge(final Player ai, final SpellAbility sa) {
        final Advice deck = DeckBehavior.ask(ai, d -> d.judge(ai, sa), Advice.NONE);
        return deck != Advice.NONE ? deck : guarded(ai, () -> judgeCard(ai, sa));
    }

    private static Advice guarded(final Player ai, final java.util.function.Supplier<Advice> question) {
        final CardBehavior cards = ai.getLobbyPlayer() instanceof LobbyPlayerAi p ? p.getCardBehavior() : null;
        if (cards == null) {
            return Advice.NONE;
        }
        try {
            return question.get();
        } catch (final AITimeoutTracker.Expired e) {
            throw e;
        } catch (final RuntimeException e) {
            if (cards.failures++ == 0) {
                System.err.println("Card behavior of " + ai + " crashed");
                e.printStackTrace();
            }
            return Advice.NONE;
        }
    }

    // The cards

    static Advice judgeCard(final Player ai, final SpellAbility sa) {
        if (!sa.isSpell()) {
            return Advice.NONE;
        }
        return switch (sa.getHostCard().getName()) {
        case LIVING_DEATH -> DeckBehavior.isOwnMain(ai) && livingDeathIsGood(ai) ? Advice.PLAY : Advice.HOLD;
        case SHINY_IMPETUS -> ai.getOpponents().size() < 2 ? Advice.NONE : DeckBehavior.playOn(sa, bestToGoad(ai, sa, false));
        default -> Advice.NONE;
        };
    }

    private static boolean livingDeathIsGood(final Player ai) {
        final int after = DeckBehavior.worth(ai.getCardsIn(ZoneType.Graveyard));
        final int gain = after - DeckBehavior.worth(ai.getCreaturesInPlay());
        return gain >= GOOD_CREATURE && ai.getOpponents().stream().allMatch(o -> {
            final int theirs = DeckBehavior.worth(o.getCardsIn(ZoneType.Graveyard));
            return after > theirs && gain > theirs - DeckBehavior.worth(o.getCreaturesInPlay());
        });
    }

    /** The hardest hitter that can attack someone else, rather one that isn't goaded yet; null without any. */
    static Card bestToGoad(final Player ai, final SpellAbility sa, final boolean oneLeft) {
        final Collection<Card> able = CardLists.filter(DeckBehavior.opposingCreatures(ai), c -> sa.canTarget(c)
                && (oneLeft || c.getNetCombatDamage() > 0 && DeckBehavior.canAttackAnotherThan(ai, c)));
        final List<Card> fresh = CardLists.filter(able, c -> !c.isGoadedBy(ai) && !c.isSuspected());
        return DeckBehavior.hardestHitter(fresh.isEmpty() ? able : fresh);
    }
}
