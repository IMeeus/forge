package forge.ai;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Jace, Multiverse Architect
 *
 * The deck has only fifteen creatures, and nearly all of them are huge. Everything else that makes a creature makes a small token. So
 * a token is worth little by itself, but Jace, Proteus Staff, Identity Echo, Polymorph, Mass Polymorph and Synthetic Destiny turn it into
 * whatever the library has: a giant, or for Jace and Identity Echo also a planeswalker. Many planeswalkers make those tokens, draw
 * cards or wipe the board meanwhile. So: mana rocks first, then Jace, make tokens, trade them for giants, and attack with the giants.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. What each planeswalker and each card that
 * trades creatures does best is in the card behavior; whatever is not there either, the table behavior and Forge decide.
 *
 * MANA
 *
 * 1. A basic land that we search for makes the color that we lack most: what Jace needs counts most, then our hand, then our library.
 *
 * CASTING
 *
 * 2. Jace comes in the first main phase, before other spells, also after he has died. A mana rock goes first when there is mana for both.
 *    From 9 mana on he comes last, after combat.
 * 3. Planeswalkers come before combat, so that they act before we attack. A creature with mana value 7 or more goes first when it costs at
 *    least 2 more and there is no mana for both; not when this planeswalker makes the token that Jace then trades. Ajani Steadfast
 *    waits for a creature or another planeswalker.
 * 4. In our first main phase: board wipes; what makes more of every other spell (Whirlwind of Thought, Shark Typhoon); mana rocks;
 *    Return to the Light Realms; what the planeswalkers do that makes tokens; Ajani Unrelenting, who makes a token for every loyalty
 *    ability; what the other planeswalkers do; Jace; the cards that trade creatures; other planeswalkers.
 *    Jace waits with his ability while we have nothing to trade but can still make a token this turn, also with
 *    Martial Coup or White Sun's Twilight. For him we also make the token now with Kher Keep, or else Secure the Wastes or Grand
 *    Crescendo, which otherwise wait for the end of the turn before ours. Martial Coup and White Sun's
 *    Twilight that only make tokens come after the other planeswalkers.
 * 5. With Ajani Unrelenting ready to give haste, our creatures come before combat, and he goes after them.
 * 6. Mass Polymorph goes first, right after the tokens of this turn, when none of our creatures is big enough to attack.
 *    With Synthetic Destiny in hand, no such big creature, and creatures that are worth much less than what it finds, we keep its
 *    mana for the turn before ours; only board wipes and Mass Polymorph go before that.
 * 7. A land becomes a creature only when that leaves the mana for every permanent in our hand that we can cast.
 *
 * THE LIBRARY
 *
 * 8. The giants are worth most in the library. When Jace, Brainstorm or Brainsurge puts cards back, a giant that we can't cast yet goes
 *    back, and lands that we don't need. When something can trade a creature in the same turn, Brainstorm and Brainsurge come right
 *    before it, and the best giant goes on top: that is then what we find.
 *    We discard in the same order: lands that we don't need, then the most expensive creature that we can't cast.
 * 9. We don't draw our whole library. With 15 cards or less in it and Whirlwind of Thought in play we cast only creatures, board wipes
 *    and cards that trade creatures. Memnarch, the Warden, who draws a card for each artifact when he attacks, stays home when that would
 *    leave less than 5 cards, also when we go for a knockout. When he is goaded he has to attack, so while he is in play we already stop
 *    at 15 cards more than we have artifacts.
 *
 * ATTACKING
 *
 * 10. A creature with 4 or more power attacks when it survives any block and isn't needed at home. Tokens with 1 power stay home while we
 *    have something to trade them with. Niv-Mizzet, Ghost Counsel stays home: he draws a card every turn.
 * 11. Who is attacked first: a player we can knock out, otherwise the biggest threat among those we can attack safely.
 */

/** Jace, Multiverse Architect. The numbers are those of the rules above. */
final class JaceBehavior extends DeckBehavior {
    private static final String JACE = PlaneswalkerCards.JACE;
    private static final String MEMNARCH = "Memnarch, the Warden";
    private static final String NIV = "Niv-Mizzet, Ghost Counsel";
    private static final Set<String> DIGS = Set.of("Brainstorm", "Brainsurge");
    private static final Set<String> TOKEN_MAKERS = Set.of("Elspeth, Sun's Champion", "Kasmina, Enigmatic Mentor", PlaneswalkerCards.WANDERER, PlaneswalkerCards.UNRELENTING);
    private static final Set<String> WIPES = Set.of("Ruinous Ultimatum", "Martial Coup", "White Sun's Twilight");
    private static final String WHIRLWIND = "Whirlwind of Thought";
    private static final Set<String> TRADES = Set.of("Polymorph", "Mass Polymorph", "Synthetic Destiny");
    private static final Set<String> TOKEN_SPELLS = Set.of("Martial Coup", "White Sun's Twilight");
    private static final Set<String> INSTANT_TOKENS = Set.of("Secure the Wastes", "Grand Crescendo");
    private static final String KHER_KEEP = "Kher Keep";
    private static final int EXPENSIVE_JACE = 9;
    private static final int GIANT = 7;
    private static final int GIANT_COSTS_MORE = 2;
    private static final int GIANT_POWER = 4;
    private static final int ENOUGH_LANDS = 7;
    private static final int SOON = 2;
    private static final int SMALL_LIBRARY = 15;
    private static final int CARDS_TO_KEEP = 5;
    private static final int MANA_FOR_TOKENS = 5;
    private static final int DESTINY_COSTS = 6;
    private static final int WORTH_WAITING_FOR = 600;

    /** The creature that goes on top of our library while Brainstorm resolves. */
    private Card onTop;

    private static boolean has(final Player ai, final String name) {
        return ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(name));
    }

    private static boolean isMain1(final Player ai) {
        return CardBehavior.isMain(ai, PhaseType.MAIN1);
    }

    private static int mana(final Player ai) {
        return ComputerUtilMana.getAvailableManaEstimate(ai);
    }

    private static boolean isReady(final Card walker) {
        return walker.isPlaneswalker() && walker.getPlaneswalkerAbilityActivated() == 0;
    }

    /** Rule 8: something can trade a creature this turn, and this much mana is spent on something else first. */
    private static boolean canTrade(final Player ai, final int spent) {
        final int left = mana(ai) - spent;
        return PlaneswalkerCards.hasToTrade(ai, false) && (ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> switch (c.getName()) {
        case JACE -> isReady(c) && c.getCurrentLoyalty() > 3;
        case PlaneswalkerCards.STAFF -> c.isUntapped() && left >= 3;
        case PlaneswalkerCards.ECHO -> left >= 4;
        default -> false;
        }) || ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.getName().equals("Polymorph")) && left >= 4
                || isCommanderWaiting(ai) && left >= costOfCommander(ai));
    }

    private static List<Card> giantsToPutBack(final Player ai, final Collection<Card> hand) {
        return CardLists.filter(hand, c -> c.isCreature() && c.getCMC() > CardBehavior.manaSources(ai) + SOON);
    }

    /** Rules 1 and 8. */
    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (sa.getApi() != ApiType.ChangeZone || !"Hand".equals(sa.getParam("Origin")) || !"Library".equals(sa.getParam("Destination"))
                || !options.stream().allMatch(o -> o instanceof Card c && c.getOwner().equals(ai))) {
            return basicWeLack(ai, sa, options);
        }
        final List<Card> hand = options.stream().map(Card.class::cast).collect(Collectors.toList());
        final Comparator<Card> best = Comparator.comparingInt(CardBehavior::valueOnArrival).thenComparingInt(c -> -c.getId());
        if (DIGS.contains(sa.getHostCard().getName())) {
            final boolean chosen = onTop != null && onTop.isInZone(ZoneType.Hand) && !hand.contains(onTop);
            final Card giant = chosen || !canTrade(ai, 0) ? null : hand.stream().filter(c -> c.isCreature() && c.getCMC() > mana(ai)).max(best).orElse(null);
            onTop = chosen ? null : giant;
            if (giant != null) {
                return giant;
            }
        }
        return leastNeeded(ai, hand);
    }

    /** Rule 8: a land that we don't need, or else a giant that we can't cast yet; null without either. */
    private static Card leastNeeded(final Player ai, final List<Card> hand) {
        final List<Card> lands = CardLists.filter(hand, Card::isLand);
        if (lands.size() > Math.max(1, ENOUGH_LANDS - ai.getLandsInPlay().size())) {
            return lands.get(lands.size() - 1);
        }
        return giantsToPutBack(ai, hand).stream().max(Comparator.<Card>comparingInt(Card::getCMC).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    @Override
    protected Card discard(final Player ai, final CardCollectionView options, final SpellAbility sa) {
        return leastNeeded(ai, CardLists.filter(options, c -> c.getOwner().equals(ai)));
    }

    // Casting

    private static boolean isWalkerSpell(final SpellAbility sa) {
        return sa.isSpell() && sa.getHostCard().isPlaneswalker() && !sa.getHostCard().isInPlay();
    }

    /** Rule 3: a giant in our hand that this planeswalker would keep us from casting. */
    private static boolean giantGoesFirst(final Player ai, final Card walker, final int cost) {
        if (TOKEN_MAKERS.contains(walker.getName()) && jaceWaits(ai)) {
            return false;
        }
        final int mana = mana(ai);
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature() && c.getCMC() >= Math.max(GIANT, cost + GIANT_COSTS_MORE) && c.getCMC() <= mana && c.getCMC() + cost > mana);
    }

    /** Rule 3: Ajani Steadfast has nobody to help. */
    private static boolean isEarly(final Player ai, final String name) {
        return name.equals("Ajani Steadfast") && ai.getCreaturesInPlay().isEmpty() && ai.getPlaneswalkersInPlay().isEmpty();
    }

    /** Rule 4: Jace can trade a creature and stay in play, but there is none. */
    private static boolean jaceWaits(final Player ai) {
        return !PlaneswalkerCards.hasToTrade(ai, true) && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(JACE) && isReady(c) && c.getCurrentLoyalty() > 3);
    }

    /** Rule 4: this spell or land makes the token that Jace waits for. */
    private static boolean makesTokenForJace(final Player ai, final SpellAbility sa) {
        if (!isMain1(ai) || !jaceWaits(ai)) {
            return false;
        }
        if (sa.isSpell() && INSTANT_TOKENS.contains(sa.getHostCard().getName())) {
            final int x = ComputerUtilCost.setMaxXValue(sa, ai, false);
            if (x < 1) {
                return false;
            }
            sa.setXManaCostPaid(x);
            return true;
        }
        return sa.getHostCard().getName().equals(KHER_KEEP) && sa.getApi() == ApiType.Token;
    }

    /** Rule 4: a planeswalker in our hand, or one that hasn't acted, still makes a token this turn. */
    private static boolean tokenIsComing(final Player ai) {
        final boolean canMakeArmy = mana(ai) >= MANA_FOR_TOKENS;
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> canMakeArmy && TOKEN_SPELLS.contains(c.getName()) || INSTANT_TOKENS.contains(c.getName()) && c.getCMC() < mana(ai)
                || TOKEN_MAKERS.contains(c.getName()) && !has(ai, c.getName()) && c.getCMC() <= mana(ai))
                || ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> TOKEN_MAKERS.contains(c.getName()) && isReady(c)
                && !(c.getName().equals("Kasmina, Enigmatic Mentor") && c.getCurrentLoyalty() < 2));
    }

    /** Rule 5. */
    private static boolean hasteIsComing(final Player ai) {
        return isMain1(ai) && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(PlaneswalkerCards.UNRELENTING) && isReady(c));
    }

    private static boolean canCastCreature(final Player ai) {
        final int mana = mana(ai);
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature() && c.getCMC() <= mana);
    }

    /** Rule 6: before everything else, because nothing of ours attacks anyway. */
    private static boolean isMassPolymorphNow(final Player ai) {
        return isMain1(ai) && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.getName().equals("Mass Polymorph") && c.getCMC() <= mana(ai)) && PlaneswalkerCards.swapIsGood(ai)
                && !hasGiantReady(ai);
    }

    private static boolean hasGiantReady(final Player ai) {
        return ai.getCreaturesInPlay().stream().anyMatch(c -> c.getNetPower() >= GIANT_POWER && CombatUtil.canAttack(c));
    }

    /** Rule 6: this would take the mana of Synthetic Destiny. */
    private static boolean takesDestiny(final Player ai, final SpellAbility sa) {
        final int cost = cost(sa);
        final int mana = mana(ai);
        final String name = sa.getHostCard().getName();
        return cost > 0 && isOwnMain(ai) && mana >= DESTINY_COSTS && mana - cost < DESTINY_COSTS && !WIPES.contains(name) && !name.equals("Mass Polymorph")
                && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.getName().equals("Synthetic Destiny")) && !isMassPolymorphNow(ai)
                && ai.getCreaturesInPlay().stream().noneMatch(c -> c.getNetPower() >= GIANT_POWER) && PlaneswalkerCards.gainOfSwap(ai) >= WORTH_WAITING_FOR;
    }

    /** Rule 9: a card from Whirlwind of Thought that we can't afford. */
    private static boolean drawsTooMuch(final Player ai, final SpellAbility sa) {
        final Card card = sa.getHostCard();
        return sa.isSpell() && !card.isCreature() && has(ai, WHIRLWIND) && !WIPES.contains(card.getName()) && !TRADES.contains(card.getName())
                && ai.getCardsIn(ZoneType.Library).size() <= SMALL_LIBRARY + (has(ai, MEMNARCH) ? artifacts(ai) : 0);
    }

    private static boolean emptiesLibrary(final Player ai, final Card attacker) {
        return attacker.getName().equals(MEMNARCH) && ai.getCardsIn(ZoneType.Library).size() - artifacts(ai) < CARDS_TO_KEEP;
    }

    private static int artifacts(final Player ai) {
        return CardLists.count(ai.getCardsIn(ZoneType.Battlefield), Card::isArtifact);
    }

    /** Rule 7. */
    private static boolean landTakesTooMuch(final Player ai, final SpellAbility sa) {
        final int mana = mana(ai);
        final int left = mana - cost(sa) - 1;
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isPermanent() && !c.isLand() && c.getCMC() <= mana && c.getCMC() > left)
                || isCommanderWaiting(ai) && costOfCommander(ai) <= mana && costOfCommander(ai) > left;
    }

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final Card card = sa.getHostCard();
        final String name = card.getName();
        if (sa.isPwAbility()) {
            if (name.equals(JACE) && isMain1(ai) && jaceWaits(ai) && tokenIsComing(ai)) { // rule 4
                return Advice.HOLD;
            }
            return Advice.NONE;
        }
        if (drawsTooMuch(ai, sa)) { // rule 9
            return Advice.HOLD;
        }
        if (makesTokenForJace(ai, sa)) { // rule 4
            return Advice.PLAY;
        }
        if (takesDestiny(ai, sa)) { // rule 6
            return Advice.HOLD;
        }
        if (!sa.isSpell()) {
            return card.isLand() && sa.getApi() == ApiType.Animate && landTakesTooMuch(ai, sa) ? Advice.HOLD : Advice.NONE; // rule 7
        }
        if (name.equals("Mass Polymorph") && isMassPolymorphNow(ai)) { // rule 6
            return Advice.PLAY;
        }
        if (card.isCommander() && name.equals(JACE)) { // rule 2
            return isMain1(ai) && costOfCommander(ai) < EXPENSIVE_JACE || CardBehavior.isMain(ai, PhaseType.MAIN2) ? Advice.PLAY : Advice.HOLD;
        }
        if (isWalkerSpell(sa)) { // rule 3
            return !isMain1(ai) || has(ai, name) || giantGoesFirst(ai, card, cost(sa)) || isEarly(ai, name) ? Advice.NONE : Advice.PLAY;
        }
        if (DIGS.contains(name) && isMain1(ai) && canTrade(ai, cost(sa))
                && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isCreature() && c.getCMC() > mana(ai))) { // rule 8
            return Advice.PLAY;
        }
        if (name.equals(WHIRLWIND) && isMain1(ai)) { // rule 4
            return Advice.PLAY;
        }
        return card.isCreature() && hasteIsComing(ai) && card.getNetPower() >= GIANT_POWER && !(card.getType().isLegendary() && has(ai, name))
                && CardBehavior.judgeCard(ai, sa) == Advice.NONE ? Advice.PLAY : Advice.NONE; // rule 5
    }

    /** Rule 4. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return 0;
        }
        final Card card = sa.getHostCard();
        final String name = card.getName();
        if (sa.isPwAbility()) {
            return priorityOfLoyalty(ai, sa, name);
        }
        if (makesTokenForJace(ai, sa)) {
            return name.equals(KHER_KEEP) ? 83 : 48;
        }
        if (!sa.isSpell()) {
            return name.equals(PlaneswalkerCards.STAFF) || name.equals(PlaneswalkerCards.ECHO) ? 66 : 0;
        }
        if (card.isCommander() && name.equals(JACE)) {
            return costOfCommander(ai) < EXPENSIVE_JACE ? 74 : -1;
        }
        if (rockDelaysCommander(ai, sa) && costOfCommander(ai) < EXPENSIVE_JACE) {
            return 72;
        }
        return switch (name) {
        case "Ruinous Ultimatum" -> 110;
        case "Martial Coup", "White Sun's Twilight" -> PlaneswalkerCards.isWipe(ai, sa) ? 110 : 45;
        case WHIRLWIND, "Shark Typhoon" -> 101;
        case "Return to the Light Realms" -> 90;
        case PlaneswalkerCards.UNRELENTING -> 84;
        case "Brainstorm", "Brainsurge" -> isMain1(ai) ? 70 : 0;
        case "Polymorph" -> 64;
        case "Mass Polymorph" -> isMassPolymorphNow(ai) ? 120 : 62;
        case PlaneswalkerCards.STAFF, PlaneswalkerCards.ECHO -> 60;
        default -> isWalkerSpell(sa) && isMain1(ai) ? 50 : 0;
        };
    }

    private static int priorityOfLoyalty(final Player ai, final SpellAbility sa, final String name) {
        final int loyalty = PlaneswalkerCards.loyalty(sa);
        final ApiType api = sa.getApi();
        if (loyalty < 0 && (api == ApiType.DamageAll || api == ApiType.DestroyAll || api == ApiType.RepeatEach)) {
            return 108;
        }
        return switch (name) {
        case JACE -> loyalty < 0 ? 68 : 80;
        case PlaneswalkerCards.TEFERI -> 40;
        case PlaneswalkerCards.UNRELENTING -> canCastCreature(ai) ? -5 : 78;
        default -> api != ApiType.Token ? 82 : isMassPolymorphNow(ai) ? 121 : 86;
        };
    }

    // Attacking

    private static boolean wantsToAttack(final Player ai, final Card attacker, final Player defender, final Combat combat) {
        return !attacker.getName().equals(NIV) && !emptiesLibrary(ai, attacker) && attacker.getNetCombatDamage() >= GIANT_POWER && TableAttackBehavior.survives(ai, attacker, defender)
                && !TableAttackBehavior.isNeededAtHome(ai, attacker, combat);
    }

    /** Rule 10. */
    private static boolean isToTrade(final Player ai, final Card c) {
        return c.isToken() && c.getNetPower() <= 1 && (has(ai, JACE) || has(ai, PlaneswalkerCards.STAFF) || has(ai, PlaneswalkerCards.ECHO)
                || ai.getCardsIn(ZoneType.Hand).anyMatch(h -> TRADES.contains(h.getName())));
    }

    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getController().equals(ai)) {
            return null;
        }
        if (attacker.getName().equals(NIV) || emptiesLibrary(ai, attacker) || isToTrade(ai, attacker)) {
            return Boolean.FALSE;
        }
        return defender instanceof Player player && wantsToAttack(ai, attacker, player, combat) ? Boolean.TRUE : null;
    }

    /** Rule 9. */
    @Override
    protected Boolean joinsKnockout(final Player ai, final Card attacker, final Player defender) {
        return emptiesLibrary(ai, attacker) ? Boolean.FALSE : null;
    }

    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getController().equals(ai) && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(attacker, o) && wantsToAttack(ai, attacker, o, combat));
    }

    /** Rule 11. */
    @Override
    protected Player defender(final Player ai) {
        final Comparator<Player> threat = Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o));
        final Player dying = ai.getOpponents().stream().filter(o -> breaksThrough(ai, o)).max(threat).orElse(null);
        return dying != null ? dying : ai.getOpponents().stream().filter(o -> ai.getCreaturesInPlay().stream()
                .anyMatch(c -> CombatUtil.canAttack(c, o) && wantsToAttack(ai, c, o, null))).max(threat).orElse(null);
    }
}
