package forge.ai;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.combat.Combat;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Sauron, Lord of the Rings
 *
 * Survive and make mana until Sauron can be cast, and get a big creature into the graveyard on the way. Every time he is
 * cast he is three threats at once: a 9/9, an Army of 5 and the best creature from the graveyard. Then knock the
 * opponents out one by one with the big creatures. Small creatures are mainly there to block.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * CASTING SAURON
 *
 * 1. Cast him as soon as there is mana, before combat and before other spells. Also after he has died, whatever the
 *    extra cost. A mana rock goes first when there is mana for both. Before our first main phase nothing else gets the
 *    mana he needs, such as cycling.
 * 2. With mana left over, a big creature in hand and none in the graveyard: first discard it to Faithless Looting,
 *    Thrill of Possibility or Moria Scavenger, then cast him the same turn. Big is mana value 6 or more.
 * 3. He returns the best creature. One that does something when it enters counts for more, and so does haste before
 *    combat.
 *
 * DISCARDING
 *
 * 4. In this order: the best big creature, as long as Sauron is still to be cast and nothing good is in the graveyard
 *    yet; a land, with seven or more in play; then Forge's choice.
 * 5. Faithless Looting and Thrill of Possibility are cast after combat when there is something rule 4 wants to discard.
 *
 * ATTACKING
 *
 * 6. Sauron and other creatures with 5 or more power attack when they survive it and are not needed at home (table
 *    behavior keep-defence).
 *
 * OTHER CARDS
 *
 * 7. Arcane Denial is for commanders, spells with mana value 5 or more, board wipes, spells aimed at our creatures with 5
 *    or more power, and tricks during our own combat. Not for a creature that is evoked.
 * 8. Shiny Impetus stays in hand when one opponent is left. With two left it waits until after combat, because we may
 *    knock one of them out.
 *
 * Not built: the ability of The Black Gate.
 */

/** Sauron, Lord of the Rings. The numbers are those of the rules above. */
final class SauronBehavior extends DeckBehavior {
    private static final String SAURON = "Sauron, Lord of the Rings";
    private static final String SCAVENGER = "Moria Scavenger";
    private static final Set<String> DISCARD_SPELLS = Set.of("Faithless Looting", "Thrill of Possibility");
    private static final Set<ApiType> WIPES = Set.of(ApiType.DestroyAll, ApiType.DamageAll, ApiType.SacrificeAll, ApiType.ChangeZoneAll);
    private static final int SAURON_COST = 8;
    private static final int BIG_MANA_VALUE = 6;
    private static final int BIG_POWER = 5;
    private static final int EXPENSIVE = 5;
    private static final int ENOUGH_LANDS = 7;
    private static final int HASTE_BONUS = 40;

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        if (takesHisMana(ai, sa)) {
            return Advice.HOLD;
        }
        final String name = sa.getHostCard().getName();
        if (name.equals(SCAVENGER) && sa.isActivatedAbility() && !sa.isManaAbility()) {
            return setsUpSauron(ai, sa) || isMain2(ai) && wantsToDiscard(ai, sa) != null ? Advice.PLAY : Advice.NONE;
        }
        if (!sa.isSpell()) {
            return Advice.NONE;
        }
        if (name.equals(SAURON)) { // rule 1
            return isOwnMain(ai) ? Advice.PLAY : Advice.HOLD;
        }
        if (DISCARD_SPELLS.contains(name)) { // rules 2 and 5
            return setsUpSauron(ai, sa) || isMain2(ai) && wantsToDiscard(ai, sa) != null ? Advice.PLAY : Advice.HOLD;
        }
        return switch (name) {
        case "Arcane Denial" -> judgeDenial(ai, sa);
        case "Shiny Impetus" -> judgeImpetus(ai); // rule 8
        default -> Advice.NONE;
        };
    }

    private static Advice judgeImpetus(final Player ai) {
        final int opponents = ai.getOpponents().size();
        return opponents < 2 || opponents == 2 && !isMain2(ai) ? Advice.HOLD : Advice.NONE;
    }

    /** Rule 1: in our upkeep or draw step, when he can be cast this turn and no longer after paying for this. */
    private static boolean takesHisMana(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (sa.isManaAbility() || !ph.isPlayerTurn(ai) || !ph.getPhase().isBefore(PhaseType.MAIN1) || cost(sa) == 0 || !isSauronWaiting(ai)) {
            return false;
        }
        final int land = ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand) ? 1 : 0;
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai) + land;
        return mana >= costOfSauron(ai) && mana - cost(sa) < costOfSauron(ai);
    }

    /** Rules 1 and 2. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isSpell() && name.equals(SAURON)) {
            return 90;
        }
        if ((DISCARD_SPELLS.contains(name) || name.equals(SCAVENGER) && sa.isActivatedAbility()) && setsUpSauron(ai, sa)) {
            return 95;
        }
        if (TableSpellBehavior.isManaRockNow(ai, sa) && isSauronWaiting(ai)) {
            final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
            return mana >= costOfSauron(ai) && mana - cost(sa) + manaAtOnce(sa.getHostCard()) < costOfSauron(ai) ? 85 : 0;
        }
        return 0;
    }

    /** What a rock gives back this turn. */
    private static int manaAtOnce(final Card rock) {
        return switch (rock.getName()) {
        case "Sol Ring", "Relic of Sauron" -> 2;
        case "Basalt Monolith" -> 3;
        case "Worn Powerstone", "Everflowing Chalice" -> 0;
        default -> 1;
        };
    }

    private static boolean isMain2(final Player ai) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(PhaseType.MAIN2);
    }

    private static boolean isSauronWaiting(final Player ai) {
        return ai.getCommanders().stream().anyMatch(c -> c.isInZone(ZoneType.Command) || c.isInZone(ZoneType.Hand));
    }

    private static int costOfSauron(final Player ai) {
        return SAURON_COST + ai.getCommanders().stream().mapToInt(c -> 2 * ai.getCommanderCast(c)).sum();
    }

    private static int cost(final SpellAbility sa) {
        return sa.getPayCosts() == null ? 0 : sa.getPayCosts().getTotalMana().getCMC();
    }

    /** Rule 2. */
    private static boolean setsUpSauron(final Player ai, final SpellAbility sa) {
        return isOwnMain(ai) && isSauronWaiting(ai) && ComputerUtilMana.getAvailableManaEstimate(ai) - cost(sa) >= costOfSauron(ai)
                && bigOneToDiscard(ai, ai.getCardsIn(ZoneType.Hand), sa) != null;
    }

    /** Rule 4: what we would like to see in the graveyard; null for nothing special. */
    private static Card wantsToDiscard(final Player ai, final SpellAbility sa) {
        return wantsToDiscard(ai, ai.getCardsIn(ZoneType.Hand), sa);
    }

    private static Card wantsToDiscard(final Player ai, final CardCollectionView hand, final SpellAbility sa) {
        final Card big = bigOneToDiscard(ai, hand, sa);
        if (big != null || ai.getLandsInPlay().size() < ENOUGH_LANDS) {
            return big;
        }
        return hand.stream().filter(Card::isLand).max(Comparator.comparing(Card::isBasicLand).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    private static Card bigOneToDiscard(final Player ai, final CardCollectionView hand, final SpellAbility sa) {
        if (!isSauronWaiting(ai) || ai.getCardsIn(ZoneType.Graveyard).stream().anyMatch(CardBehavior::isStrong)) {
            return null;
        }
        return hand.stream().filter(c -> c.isCreature() && c.getCMC() >= BIG_MANA_VALUE && CardBehavior.isStrong(c)
                && !c.isCommander() && (sa == null || !c.equals(sa.getHostCard()))).max(Comparator.comparingInt(CardBehavior::valueOnArrival)).orElse(null);
    }

    @Override
    protected Card discard(final Player ai, final CardCollectionView options, final SpellAbility sa) {
        return wantsToDiscard(ai, options, sa);
    }

    /** Rule 3. */
    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (!sa.getHostCard().getName().equals(SAURON) || sa.getApi() != ApiType.ChangeZone) {
            return null;
        }
        final boolean canAttack = ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai);
        return options.stream().filter(Card.class::isInstance).map(Card.class::cast).max(Comparator.<Card>comparingInt(
                c -> CardBehavior.valueOnArrival(c) + (canAttack && c.hasKeyword(forge.game.keyword.Keyword.HASTE) ? HASTE_BONUS : 0))
                .thenComparingInt(c -> -c.getId())).orElse(null);
    }

    /** Rule 6. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!(defender instanceof Player player) || !attacker.getController().equals(ai) || attacker.getNetCombatDamage() < BIG_POWER) {
            return null;
        }
        return TableAttackBehavior.survives(ai, attacker, player) && !TableAttackBehavior.isNeededAtHome(ai, attacker, combat) ? Boolean.TRUE : null;
    }

    /** Rule 7. */
    private static Advice judgeDenial(final Player ai, final SpellAbility sa) {
        if (ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        final SpellAbility top = ai.getGame().getStack().peekAbility();
        if (top == null || !top.isSpell() || !top.getActivatingPlayer().isOpponentOf(ai) || !isWorthCountering(ai, top)) {
            return Advice.HOLD;
        }
        sa.resetTargets();
        if (!sa.canTargetSpellAbility(top)) {
            return Advice.HOLD;
        }
        sa.getTargets().add(top);
        return Advice.PLAY;
    }

    private static boolean isWorthCountering(final Player ai, final SpellAbility spell) {
        final Card card = spell.getHostCard();
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (spell.isEvoke()) {
            return false;
        }
        if (card.isCommander() || card.getCMC() >= EXPENSIVE || ph.isPlayerTurn(ai) && ph.inCombat()) {
            return true;
        }
        for (SpellAbility s = spell; s != null; s = s.getSubAbility()) {
            if (WIPES.contains(s.getApi()) || s.usesTargeting() && isAimedAtOurBigOnes(ai, s)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAimedAtOurBigOnes(final Player ai, final SpellAbility s) {
        final List<Card> big = CardLists.filter(ai.getCreaturesInPlay(), CardPredicates.CREATURES.and(c -> c.getNetCombatDamage() >= BIG_POWER));
        return s.getTargets().getTargetCards().stream().anyMatch(big::contains);
    }
}
