package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.card.CardPredicates;
import forge.game.combat.Combat;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Teval, the Balanced Scale
 *
 * Fill the graveyard, attack with Teval to get lands back, and make a Zombie every time cards leave the graveyard.
 * Finish with something huge.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the
 * table behavior decide, and after that Forge.
 *
 * ORDER OF PLAY
 *
 * 1. Cast Teval as soon as possible, before combat and before anything else, so that everything that leaves the
 *    graveyard afterwards makes a Zombie.
 * 2. Spend no mana in our own upkeep and draw step. See the new card first.
 * 3. Hedron Crab mills ourselves, as long as our library has at least 25 cards.
 *
 * TEVAL'S ATTACK
 *
 * 4. Teval attacks when the defender has no blockers that kill it, and stays home otherwise. With 10 life or less,
 *    Forge weighs whether Teval is needed as a blocker.
 *
 * THE GRAVEYARD
 *
 * 5. When a spell with delve exiles cards, take them in this order: used-up spells and artifacts; lands, except
 *    the last two; small creatures; then the last two lands and cards that can be used from the graveyard (Life
 *    from the Loam, Drownyard Temple, Reassembling Skeleton, Gravecrawler, Woe Strider, Wonder, cards with
 *    flashback); good creatures; Jarad and the giants last.
 * 6. Getting Jarad back costs a Swamp and a Forest: only with eight or more lands.
 * 7. Victimize never sacrifices Teval: keep it until we have another creature.
 *
 * BIG SPELLS
 *
 * 8. Living Death: only when we gain clearly from it (a good flyer's worth or more), gain more than every
 *    opponent, and have the best board afterwards. Our Zombies and Teval count as lost.
 * 9. Necromantic Selection goes by the table behavior board-wipes.
 * 10. Lord of Extinction: from ten cards in all graveyards together, and only with Jarad in play or a way to bring
 *     him back when he dies: Meren, Memorial to Folly, Phyrexian Reclamation, Nyx Weaver, Conduit of Worlds or
 *     Kotis in play or in hand, or Victimize, Timeless Witness, Shigeki, Living Death or Afterlife from the Loam
 *     in hand. Otherwise he stays in hand. We do not plan for exile. Consuming Aberration: from five cards in the
 *     opponents' graveyards.
 *
 * THE COMBO: JARAD WITH A GIANT
 *
 * Jarad sacrifices a giant (Lord of Extinction, Consuming Aberration or Multani), and every opponent loses life
 * equal to its power.
 *
 * 11. Work towards it: with one half in play or in hand, get the other half back from the graveyard before
 *     anything else (Meren, Timeless Witness, Memorial to Folly). With both halves in the graveyard, Victimize
 *     returns the pair. With one half in play, cast the other first.
 * 12. With a giant in play, Jarad may come back for a Swamp and a Forest from six lands on.
 * 13. Jarad sacrifices a creature when:
 *     - it kills at least one opponent. He takes the smallest creature that is big enough, and Teval only if
 *       nothing else will do;
 *     - or a giant takes at least half the life of every opponent;
 *     - or a giant with 10 or more power is about to be removed.
 *
 * DIGGING
 *
 * The deck has no tutors, so it finds the combo by turning over as many cards as it can. All of this stops when
 * our library is down to 15 cards.
 *
 * 14. Cast Grisly Salvage, Grapple with the Past, Forbidden Alchemy, Satyr Wayfinder, Stitcher's Supplier and
 *     Welcome the Dead in our own main phase as soon as there is mana for them, after Teval and the combo.
 * 15. Use Skull Prophet, Shigeki and Tasigur to turn over cards at the end of the turn before ours, with the mana
 *     that is left.
 * 16. When such a card lets us keep one: take the half of the combo we miss, or either half if we have none and at
 *     least four lands.
 * 17. Phyrexian Reclamation, Nyx Weaver, Shigeki's channel and Conduit of Worlds fetch the missing half too.
 *     Conduit only when we can pay for the card.
 */

/** Teval, the Balanced Scale. The numbers are those of the rules above. */
final class TevalBehavior extends DeckBehavior {
    private static final String TEVAL = "Teval, the Balanced Scale";
    private static final String JARAD = "Jarad, Golgari Lich Lord";
    private static final Set<String> USEFUL_IN_GRAVEYARD = Set.of("Life from the Loam", "Drownyard Temple",
            "Reassembling Skeleton", "Gravecrawler", "Woe Strider", "Wonder");
    private static final Set<String> GIANTS = Set.of("Lord of Extinction", "Consuming Aberration", "Multani, Yavimaya's Avatar");
    private static final Set<String> BRINGS_BACK = Set.of("Meren of Clan Nel Toth", "Memorial to Folly", "Phyrexian Reclamation",
            "Nyx Weaver", "Conduit of Worlds", "Kotis, Sibsig Champion");
    private static final Set<String> BRINGS_BACK_FROM_HAND = Set.of("Victimize", "Timeless Witness", "Shigeki, Jukai Visionary",
            "Living Death", "Afterlife from the Loam");
    private static final Set<String> DIG_SPELLS = Set.of("Grisly Salvage", "Grapple with the Past", "Forbidden Alchemy",
            "Satyr Wayfinder", "Stitcher's Supplier", "Welcome the Dead");
    private static final Set<String> DIG_ABILITIES = Set.of("Skull Prophet", "Shigeki, Jukai Visionary", "Tasigur, the Golden Fang");
    private static final Set<String> FETCHERS = Set.of("Memorial to Folly", "Phyrexian Reclamation", "Nyx Weaver",
            "Shigeki, Jukai Visionary", "Conduit of Worlds");
    private static final int LIBRARY_TO_KEEP = 15;
    /** About what Forge gives a 4/4 flyer. */
    private static final int GOOD_CREATURE = 320;
    private static final int SMALL_CREATURE = 200;

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (ph.isPlayerTurn(ai) && ph.getPhase().isBefore(PhaseType.MAIN1) && ai.getGame().getStack().isEmpty()
                && !sa.isManaAbility() && sa.getPayCosts() != null && sa.getPayCosts().getTotalMana().getCMC() > 0) { // rule 2
            return Advice.HOLD;
        }
        final String name = sa.getHostCard().getName();
        if (!sa.isSpell()) {
            return name.equals(JARAD) ? judgeJarad(ai, sa) : judgeAbility(ai, sa, name);
        }
        return switch (name) {
        case TEVAL -> isOwnMain(ai) ? Advice.PLAY : Advice.NONE; // rule 1
        case "Victimize" -> judgeVictimize(ai, sa);
        case "Living Death" -> isOwnMain(ai) && livingDeathIsGood(ai) ? Advice.PLAY : Advice.HOLD;
        case "Lord of Extinction" -> ai.getGame().getCardsIn(ZoneType.Graveyard).size() >= 10 && lordIsWorthTheRisk(ai) ? Advice.NONE : Advice.HOLD; // rule 10
        case "Consuming Aberration" -> ai.getOpponents().getCardsIn(ZoneType.Graveyard).size() >= 5 ? Advice.NONE : Advice.HOLD;
        default -> DIG_SPELLS.contains(name) && isOwnMain(ai) && canDig(ai) ? Advice.PLAY : Advice.NONE; // rule 14
        };
    }

    /** Rule 10. */
    private static boolean lordIsWorthTheRisk(final Player ai) {
        return best(ai.getCreaturesInPlay(), Set.of(JARAD)) != null
                || ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> BRINGS_BACK.contains(c.getName()))
                || ai.getCardsIn(ZoneType.Hand).anyMatch(c -> BRINGS_BACK.contains(c.getName()) || BRINGS_BACK_FROM_HAND.contains(c.getName()));
    }

    private static boolean isTeval(final Card c) {
        return c.getName().equals(TEVAL);
    }

    /** Rule 8. */
    private static boolean livingDeathIsGood(final Player ai) {
        final int after = worth(ai.getCardsIn(ZoneType.Graveyard));
        final int gain = after - worth(ai.getCreaturesInPlay());
        return gain >= GOOD_CREATURE && ai.getOpponents().stream().allMatch(o -> {
            final int theirs = worth(o.getCardsIn(ZoneType.Graveyard));
            return after > theirs && gain > theirs - worth(o.getCreaturesInPlay());
        });
    }

    private static boolean canDig(final Player ai) {
        return ai.getCardsIn(ZoneType.Library).size() > LIBRARY_TO_KEEP;
    }

    /** Rules 11, 15 and 17. */
    private static Advice judgeAbility(final Player ai, final SpellAbility sa, final String name) {
        if (FETCHERS.contains(name) && sa.usesTargeting() && ai.getGame().getStack().isEmpty()) {
            final Card half = missingHalf(ai, sa);
            if (half != null && (!name.equals("Conduit of Worlds") || ComputerUtilMana.getAvailableManaEstimate(ai) >= half.getCMC())) {
                if (sa.costHasManaX()) {
                    sa.setXManaCostPaid(1);
                }
                return playOn(sa, half);
            }
        }
        if (DIG_ABILITIES.contains(name) && (sa.getApi() == ApiType.Mill || sa.getApi() == ApiType.Dig)) {
            final PhaseHandler ph = ai.getGame().getPhaseHandler();
            return ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(ai) && canDig(ai) ? Advice.PLAY : Advice.HOLD;
        }
        return Advice.NONE;
    }

    /** Rule 16. */
    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (!DIG_SPELLS.contains(sa.getHostCard().getName()) || sa.getApi() == ApiType.Discard) {
            return null;
        }
        final Collection<Card> have = inPlayOrHand(ai);
        final List<Card> cards = options.stream().filter(Card.class::isInstance).map(Card.class::cast).collect(Collectors.toList());
        final boolean jarad = best(have, Set.of(JARAD)) != null;
        final boolean giant = best(have, GIANTS) != null;
        if (jarad && giant || !jarad && !giant && ai.getLandsInPlay().size() < 4) {
            return null;
        }
        final Card aGiant = jarad || !giant ? best(cards, GIANTS) : null;
        return aGiant != null || jarad ? aGiant : best(cards, Set.of(JARAD));
    }

    private static Collection<Card> inPlayOrHand(final Player ai) {
        final Collection<Card> have = new ArrayList<>(ai.getCreaturesInPlay());
        have.addAll(ai.getCardsIn(ZoneType.Hand));
        return have;
    }

    /** Rules 7 and 11. */
    private static Advice judgeVictimize(final Player ai, final SpellAbility sa) {
        if (ai.getCreaturesInPlay().stream().allMatch(TevalBehavior::isTeval)) {
            return Advice.HOLD;
        }
        final SpellAbility back = sa.getSubAbility();
        final List<Card> graveyard = CardLists.filter(ai.getCardsIn(ZoneType.Graveyard), back::canTarget);
        final Card jarad = best(graveyard, Set.of(JARAD));
        final Card giant = best(graveyard, GIANTS);
        if (!isOwnMain(ai) || jarad == null || giant == null) {
            return Advice.NONE;
        }
        back.resetTargets();
        back.getTargets().add(jarad);
        back.getTargets().add(giant);
        return Advice.PLAY;
    }

    private static Card best(final Collection<Card> cards, final Set<String> names) {
        return hardestHitter(cards.stream().filter(c -> names.contains(c.getName())).collect(Collectors.toList()));
    }

    /** The half of the combo that is in our graveyard while we have the other half; null if there is none. */
    private static Card missingHalf(final Player ai, final SpellAbility sa) {
        final Collection<Card> have = inPlayOrHand(ai);
        final List<Card> graveyard = CardLists.filter(ai.getCardsIn(ZoneType.Graveyard), sa::canTarget);
        final boolean jarad = best(have, Set.of(JARAD)) != null;
        final boolean giant = best(have, GIANTS) != null;
        return jarad == giant ? null : best(graveyard, jarad ? GIANTS : Set.of(JARAD));
    }

    /** Rules 6, 12 and 13. */
    private static Advice judgeJarad(final Player ai, final SpellAbility sa) {
        if (sa.getApi() == ApiType.LoseLife) {
            return toSacrifice(ai, sa) != null ? Advice.PLAY : Advice.HOLD;
        }
        final int lands = best(ai.getCreaturesInPlay(), GIANTS) != null ? 6 : 8;
        return sa.getApi() == ApiType.ChangeZone && ai.getLandsInPlay().size() < lands ? Advice.HOLD : Advice.NONE;
    }

    private static Card toSacrifice(final Player ai, final SpellAbility sa) {
        final List<Integer> lives = ai.getOpponents().stream().filter(Player::canLoseLife).map(Player::getLife).sorted().collect(Collectors.toList());
        if (lives.isEmpty()) {
            return null;
        }
        final List<Card> able = CardLists.filter(ai.getCreaturesInPlay(), c -> !c.equals(sa.getHostCard()) && c.canBeSacrificedBy(sa, false));
        final Card killer = able.stream().filter(c -> c.getNetPower() >= lives.get(0))
                .min(Comparator.comparing(TevalBehavior::isTeval).thenComparingInt(ComputerUtilCard::evaluateCreature)
                        .thenComparingInt(Card::getId)).orElse(null);
        final Card giant = best(able, GIANTS);
        if (killer != null || giant == null) {
            return killer;
        }
        final boolean hugeHit = 2 * giant.getNetPower() >= lives.get(lives.size() - 1);
        final boolean lastChance = giant.getNetPower() >= 10 && !ai.getGame().getStack().isEmpty()
                && ComputerUtil.predictThreatenedObjects(ai, null).contains(giant);
        return hugeHit || lastChance ? giant : null;
    }

    @Override
    protected Card sacrifice(final Player ai, final SpellAbility sa) {
        return sa.getHostCard().getName().equals(JARAD) && sa.getApi() == ApiType.LoseLife ? toSacrifice(ai, sa) : null;
    }

    /** Rules 1 and 11; Jarad's sacrifice comes before everything. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (!sa.isSpell()) {
            return name.equals(JARAD) && sa.getApi() == ApiType.LoseLife ? 3 : 0;
        }
        if (name.equals(JARAD) && best(ai.getCreaturesInPlay(), GIANTS) != null
                || GIANTS.contains(name) && best(ai.getCreaturesInPlay(), Set.of(JARAD)) != null) {
            return 2;
        }
        return name.equals(TEVAL) || name.equals("Victimize") && judgeVictimize(ai, sa) == Advice.PLAY ? 1 : 0;
    }

    /** Rules 3 and 11. */
    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        if (sa.usesTargeting() && Set.of("Meren of Clan Nel Toth", "Timeless Witness").contains(sa.getHostCard().getName())) {
            final Card half = missingHalf(ai, sa);
            return half == null ? Advice.NONE : playOn(sa, half);
        }
        if (!sa.getHostCard().getName().equals("Hedron Crab") || !sa.usesTargeting() || !sa.canTarget(ai)
                || ai.getCardsIn(ZoneType.Library).size() < 25) {
            return Advice.NONE;
        }
        sa.resetTargets();
        sa.getTargets().add(ai);
        return Advice.PLAY;
    }

    /** Rule 4. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!isTeval(attacker) || !(defender instanceof Player player) || ai.getLife() <= 10) {
            return null;
        }
        return TableAttackBehavior.survives(ai, attacker, TableAttackBehavior.blockersAgainst(attacker, player));
    }

    /** Rule 5. */
    @Override
    protected List<Card> delveOrder(final Player ai, final List<Card> graveyard) {
        final Collection<Card> lands = CardLists.filter(graveyard, CardPredicates.LANDS);
        final List<Card> lastLands = lands.stream().filter(c -> !USEFUL_IN_GRAVEYARD.contains(c.getName())).limit(2).collect(Collectors.toList());
        final List<Card> order = new ArrayList<>(graveyard);
        order.sort(Comparator.<Card>comparingInt(c -> keepRank(c, lastLands))
                .thenComparingInt(c -> c.isCreature() ? ComputerUtilCard.evaluateCreature(c) : 0));
        return order;
    }

    private static int keepRank(final Card c, final List<Card> lastLands) {
        if (c.getName().equals(JARAD) || GIANTS.contains(c.getName())) {
            return 5;
        }
        if (USEFUL_IN_GRAVEYARD.contains(c.getName()) || c.hasKeyword(Keyword.FLASHBACK) || lastLands.contains(c)) {
            return 3;
        }
        if (c.isCreature()) {
            return ComputerUtilCard.evaluateCreature(c) < SMALL_CREATURE ? 2 : 4;
        }
        return c.isLand() ? 1 : 0;
    }
}
