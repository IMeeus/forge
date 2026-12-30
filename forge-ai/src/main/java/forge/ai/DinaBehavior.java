package forge.ai;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Dina, Essence Brewer
 *
 * Make small creatures and feed them to Dina: a card every turn, and life and +1/+1 counters for the creatures that win the
 * game. Jumbo Cactuar is the big finish: Dina turns its 10,000 power into life and counters.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * ORDER OF PLAY
 *
 * 1. Up to four lands, ramp goes first (Planar Engineering up to five). With more lands, ramp spells come after everything
 *    else in our second main phase. Then Dina for 3 mana. For 5 mana she comes after a card of rule 2. When she costs
 *    more, she waits for our second main phase and comes after the other spells. Toxic Deluge, Culling Ritual and
 *    Final Act go before all of these.
 * 2. Without anything in play that keeps making small creatures, a card that does goes before other creatures. Smothering
 *    Abomination waits for one of those, or for two small creatures: it eats a creature every turn. Viscera Seer is cast in
 *    our second main phase. So is Ribtruss Roaster when nothing better is left to cast, also with nothing to devour: Dina
 *    can still give it counters.
 *
 * SMALL CREATURES
 *
 * 3. These we sacrifice freely: tokens with 2 power or less, Nested Shambler and Simulacrum Shaper. First what comes back by
 *    itself: the Snake of Ophiomancer, a Pest with Pest Rescuer or Beledros Witherbloom, a Saproling with Tendershoot Dryad,
 *    a Worm with Creakwood Liege. With two or more of those, also when they have grown. Not when we would die next turn
 *    without it as a blocker.
 * 4. As long as Dina can still draw a card this turn (she does once every turn, also in the turns of the opponents), or
 *    Smothering Abomination is in play, sacrifice one of them at the end of the turn. Viscera Seer, Woe Strider, Umbral
 *    Collar Zealot, Yahenni and High Market do it for free. Grim Backwoods and Erebos do it at the end of the turn before
 *    ours, with the mana that is left. No longer with 10 cards or fewer in the library.
 * 5. Otherwise those cards sacrifice only a creature that is about to die anyway, when Dina draws a card for it. Erebos also
 *    when his -2/-1 kills a creature that matters (table behavior save-removal), and Yahenni to save itself.
 *
 * DINA'S ABILITY
 *
 * 6. She stays home: attacking would tap her. Only to knock a player out does she attack. Hermit Druid never attacks.
 *    Tendershoot Dryad, Creakwood Liege, Pest Rescuer and Ophiomancer attack only when they survive it, or to knock a player
 *    out.
 * 7. She sacrifices the small creature with the most power at the end of the turn before ours. In our own second main phase
 *    if Defiling Daemogoth, Witch of the Moors or Eccentric Pestfinder wants us to gain life this turn, or if a Mutant can
 *    die (rule 10). With six mana or more we keep {2} for this when there is a small creature with power and nothing that
 *    sacrifices for free, except to cast a card of rule 2 or one with mana value 5 or more.
 * 8. In response, when a creature with power is about to die without killing anything, she takes that one, the biggest. And
 *    any creature but herself when we would die in this combat without the life.
 * 9. The counters go where they do most: Ribtruss Roaster, then Gyre Sage as long as we have fewer than eight lands, Jenova,
 *    and then creatures that fly, trample or have menace. During combat to an attacker that is not blocked, if that
 *    knocks a player out.
 *
 * JENOVA
 *
 * 10. With Dina or another way to sacrifice in play, Jenova's counters go to the best small creature, and it is sacrificed
 *     in our second main phase: that draws cards equal to its power. Otherwise to the best attacker. Never sacrifice a
 *     Mutant that would draw so many cards that fewer than 10 are left in the library.
 *
 * JUMBO CACTUAR
 *
 * 11. It attacks an opponent who has nothing to block it with, if there is one. Otherwise it attacks when it survives the
 *     blockers, and always when Dina can use her ability. Before that attack we keep {2} for her.
 * 12. When it is blocked, Dina sacrifices it after blocks, and the counters go to an attacker that gets through. When it is
 *     not, she sacrifices it after combat. Those counters never go to Ribtruss Roaster or Nested Shambler, and
 *     Tend the Pests never takes a creature with more than 20 power: thousands of tokens would stop the game.
 *
 * OTHER CARDS
 *
 * 13. Searching for a creature: Jumbo Cactuar when Dina is in play and it can be cast soon; then something that keeps making
 *     small creatures, when we have none; then Forge's choice. Eldritch Evolution puts it into play at once, so there mana
 *     doesn't count. It sacrifices the least valuable creature with mana value 3 or more, never Dina, Jenova or one with counters.
 *     Dina's Guidance is cast in our second main phase or at the end of the turn before ours: before other spells when it
 *     finds one of these, otherwise after them.
 * 14. Tend the Pests waits for a creature with 3 or more power that is about to die.
 * 15. When creatures that die drain the opponents (Bastion of Remembrance, Poison-Tip Archer, South Wind Avatar), and enough
 *     of them can be sacrificed for free to knock out a player, do that.
 *     Bastion of Remembrance is cast before combat, so that it also drains for what dies there. Exsanguinate, the spell of
 *     Stensian Sanguinist, goes before other spells when it knocks a player out.
 * 16. Erebos costs 2 life a card: only with more than 10 life, more than 10 cards in the library, and when we don't die next
 *     turn for want of that life.
 */

/** Dina, Essence Brewer. The numbers are those of the rules above. */
final class DinaBehavior extends DeckBehavior {
    private static final String DINA = "Dina, Essence Brewer";
    private static final String CACTUAR = "Jumbo Cactuar";
    private static final String JENOVA = "Jenova, Ancient Calamity";
    private static final String EREBOS = "Erebos, Bleak-Hearted";
    private static final String ROASTER = "Ribtruss Roaster";
    private static final String SHAMBLER = "Nested Shambler";
    private static final String YAHENNI = "Yahenni, Undying Partisan";
    private static final String BACKWOODS = "Grim Backwoods";
    private static final String GUIDANCE = "Dina's Guidance";
    private static final String PLANAR = "Planar Engineering";
    private static final String BASTION = "Bastion of Remembrance";
    private static final String ABOMINATION = "Smothering Abomination";
    private static final Set<String> WIPES = Set.of("Toxic Deluge", "Culling Ritual", "Final Act");
    private static final Set<String> FREE_OUTLETS = Set.of("Viscera Seer", "Woe Strider", "Umbral Collar Zealot", YAHENNI, "High Market");
    private static final Set<String> RAMP = Set.of("Cultivate", "Cycle of Renewal", "Restorative Technique", "Simulacrum Shaper", "Gyre Sage",
            PLANAR);
    private static final Set<String> RAMP_SPELLS = Set.of("Cultivate", "Cycle of Renewal", "Restorative Technique", PLANAR);
    /** The best first. */
    private static final List<String> MAKERS = List.of("Beledros Witherbloom", "Tendershoot Dryad", "Creakwood Liege", "Pest Rescuer", "Ophiomancer");
    private static final Set<String> STAY_HOME = Set.of("Tendershoot Dryad", "Creakwood Liege", "Pest Rescuer", "Ophiomancer");
    private static final Set<String> LIKES_TO_DIE = Set.of(SHAMBLER, "Simulacrum Shaper");
    private static final Set<String> WANTS_LIFE_GAIN = Set.of("Defiling Daemogoth", "Witch of the Moors", "Eccentric Pestfinder");
    private static final int FEW_LANDS = 4;
    private static final int ENOUGH_LANDS = 8;
    private static final int CHEAP_DINA = 5;
    private static final int FIRST_DINA = 3;
    private static final int MANA_TO_KEEP_SOME = 6;
    private static final int EXPENSIVE = 5;
    private static final int SMALL_POWER = 2;
    private static final int ABILITY_COST = 2;
    private static final int HUGE = 20;
    private static final int LIBRARY_TO_KEEP = 10;
    private static final int LIFE_FOR_EREBOS = 10;
    private static final int EREBOS_COSTS = 2;
    /** On top of X. */
    private static final int EXSANGUINATE_COSTS = 2;
    private static final int PESTS_WORTH_A_CARD = 3;
    private static final int UPGRADE_FROM = 3;
    private static final int WORTH_UPGRADING = 40;
    private static final int RITUAL = 4;

    // Spells and abilities

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isManaAbility() || sa.isLandAbility()) {
            return Advice.NONE;
        }
        if (!sa.isSpell()) {
            return sa.isActivatedAbility() && sa.getPayCosts() != null ? judgeAbility(ai, sa, name) : Advice.NONE;
        }
        if (spendsCactuarMana(ai, sa) || spendsDinaMana(ai, sa)) { // rules 11 and 7
            return Advice.HOLD;
        }
        if (RAMP_SPELLS.contains(name) && !isEarlyRamp(ai, name) && !ai.getGame().getPhaseHandler().is(PhaseType.MAIN2, ai)) {
            return Advice.HOLD; // rule 1
        }
        return switch (name) {
        case "Viscera Seer" -> ai.getGame().getPhaseHandler().is(PhaseType.MAIN2, ai) && isOwnMain(ai) ? Advice.PLAY : Advice.HOLD; // rule 2
        case ROASTER -> ai.getGame().getPhaseHandler().is(PhaseType.MAIN2, ai) && isOwnMain(ai) ? Advice.PLAY : Advice.NONE; // rule 2
        case BASTION -> isOwnMain(ai) ? Advice.PLAY : Advice.HOLD; // rule 15
        case ABOMINATION -> has(ai, Set.copyOf(MAKERS)) || CardLists.count(ai.getCreaturesInPlay(), c -> isSmall(ai, c)) >= 2
                ? Advice.NONE : Advice.HOLD; // rule 2
        case DINA -> isOwnMain(ai) && !dinaWaits(ai) ? Advice.PLAY : Advice.HOLD; // rule 1
        case GUIDANCE -> ai.getGame().getPhaseHandler().is(PhaseType.MAIN2, ai) && ai.getGame().getStack().isEmpty() || isEndBeforeOurs(ai)
                ? Advice.PLAY : Advice.HOLD; // rule 13
        case "Eldritch Evolution" -> isOwnMain(ai) && toUpgrade(ai, sa) != null ? Advice.PLAY : Advice.HOLD;
        case "Tend the Pests" -> forPests(ai, sa) != null ? Advice.PLAY : Advice.HOLD; // rule 14
        default -> Advice.NONE;
        };
    }

    private static boolean isEarlyRamp(final Player ai, final String name) {
        return ai.getLandsInPlay().size() <= (name.equals(PLANAR) ? FEW_LANDS + 1 : FEW_LANDS);
    }

    /** Rule 1: in our first main phase, other spells may need the mana more. */
    private static boolean dinaWaits(final Player ai) {
        final int cost = costOfCommander(ai);
        if (cost <= FIRST_DINA || !ai.getGame().getPhaseHandler().is(PhaseType.MAIN1)) {
            return false;
        }
        return cost > CHEAP_DINA || !has(ai, Set.copyOf(MAKERS)) && ai.getCardsIn(ZoneType.Hand).anyMatch(c -> MAKERS.contains(c.getName())
                && c.getCMC() <= ComputerUtilMana.getAvailableManaEstimate(ai));
    }

    /** Rule 7: with this spell, Dina could not use her ability before our next turn. */
    private static boolean spendsDinaMana(final Player ai, final SpellAbility sa) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return isOwnMain(ai) && dinaIsReady(ai) && CardBehavior.manaSources(ai) >= MANA_TO_KEEP_SOME && cost(sa) > 0 && mana - cost(sa) < ABILITY_COST
                && !MAKERS.contains(sa.getHostCard().getName()) && sa.getHostCard().getCMC() < EXPENSIVE
                && !WIPES.contains(sa.getHostCard().getName()) && !hasFreeOutlet(ai) && canDraw(ai)
                && ai.getCreaturesInPlay().anyMatch(c -> isSmall(ai, c) && c.getNetPower() > 0);
    }

    private static boolean hasFreeOutlet(final Player ai) {
        return ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> FREE_OUTLETS.contains(c.getName()));
    }

    private static Advice judgeAbility(final Player ai, final SpellAbility sa, final String name) {
        if (name.equals(DINA)) {
            return judgeDina(ai, sa);
        }
        if (FREE_OUTLETS.contains(name) || name.equals(BACKWOODS)) {
            return forOutlet(ai, sa) != null ? Advice.PLAY : Advice.HOLD;
        }
        if (name.equals(EREBOS) && sa.usesTargeting()) {
            return judgeErebos(ai, sa);
        }
        return Advice.NONE;
    }

    /** Rules 7 to 9 and 12. */
    private static Advice judgeDina(final Player ai, final SpellAbility sa) {
        final Card victim = forDina(ai, sa);
        final SpellAbility counters = sa.getSubAbility();
        if (victim == null || counters == null) {
            return Advice.HOLD;
        }
        final Card target = forCounters(ai, counters, victim);
        return target == null ? Advice.HOLD : aimSub(counters, target);
    }

    private static Advice aimSub(final SpellAbility sub, final Card target) {
        sub.resetTargets();
        sub.getTargets().add(target);
        return Advice.PLAY;
    }

    /** What Dina sacrifices now; null: nothing. */
    private static Card forDina(final Player ai, final SpellAbility sa) {
        final List<Card> able = able(ai, sa);
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final Combat combat = ai.getGame().getCombat();
        final Card huge = able.stream().filter(c -> c.getNetPower() > HUGE).max(BY_POWER).orElse(null);
        if (huge != null && (ph.is(PhaseType.COMBAT_DECLARE_BLOCKERS, ai) && combat != null && combat.isAttacking(huge) && combat.isBlocked(huge)
                || ph.is(PhaseType.MAIN2, ai) && huge.getName().equals(CACTUAR))) {
            return huge; // rule 12
        }
        final Card dying = able.stream().filter(c -> c.getNetPower() > 0 && isDying(ai, c)).max(BY_POWER).orElse(null);
        if (dying != null) {
            return dying;
        }
        if (combat != null && ph.is(PhaseType.COMBAT_DECLARE_BLOCKERS) && !ph.isPlayerTurn(ai) && !combat.getAttackersOf(ai).isEmpty()) {
            final int left = ComputerUtilCombat.lifeThatWouldRemain(ai, combat);
            return left > 0 ? null : able.stream().filter(c -> left + c.getNetPower() > 0).min(BY_VALUE).orElse(null);
        }
        final boolean now = ph.is(PhaseType.MAIN2, ai) && ai.getGame().getStack().isEmpty()
                && (ai.getLifeGainedThisTurn() == 0 && has(ai, WANTS_LIFE_GAIN) || able.stream().anyMatch(c -> drawsForJenova(ai, c) && isSmall(ai, c)));
        if (!now && !isEndBeforeOurs(ai)) {
            return null;
        }
        return small(ai, able).stream().filter(c -> c.getNetPower() > 0 || canDraw(ai)).max(Comparator.<Card>comparingInt(c -> drawsForJenova(ai, c) ? 1 : 0)
                .thenComparing(BY_POWER)).orElse(null);
    }

    /** What a card that sacrifices for next to nothing takes now; null: nothing. Rules 4, 5, 10 and 15. */
    private static Card forOutlet(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final List<Card> able = able(ai, sa);
        if (FREE_OUTLETS.contains(sa.getHostCard().getName()) && !sa.getPayCosts().hasTapCost() && drainKills(ai, able)) {
            return able.stream().min(BY_VALUE).orElse(null);
        }
        final List<Card> small = small(ai, able);
        final Card mutant = ph.is(PhaseType.MAIN2, ai) && ai.getGame().getStack().isEmpty()
                ? small.stream().filter(c -> drawsForJenova(ai, c)).max(BY_POWER).orElse(null) : null;
        if (mutant != null) {
            return mutant;
        }
        if (sa.getHostCard().getName().equals(YAHENNI) && !ai.getGame().getStack().isEmpty() && isDying(ai, sa.getHostCard())
                && !sa.getHostCard().hasKeyword(Keyword.INDESTRUCTIBLE)) {
            return small.stream().min(BY_VALUE).orElse(null);
        }
        if (!canDraw(ai)) {
            return null;
        }
        final Card dying = able.stream().filter(c -> isDying(ai, c)).min(BY_VALUE).orElse(null);
        if (dying != null) {
            return dying;
        }
        final boolean now = cost(sa) == 0 ? ph.is(PhaseType.END_OF_TURN) && ai.getGame().getStack().isEmpty() : isEndBeforeOurs(ai);
        return now ? small.stream().min(Comparator.<Card>comparingInt(c -> comesBack(ai, c) ? 0 : 1).thenComparing(BY_VALUE)).orElse(null) : null;
    }

    /** Rules 4 and 5. */
    private static Advice judgeErebos(final Player ai, final SpellAbility sa) {
        if (small(ai, able(ai, sa)).isEmpty() || !ai.getGame().getStack().isEmpty()) {
            return Advice.HOLD;
        }
        final Card killed = opposingCreatures(ai).stream().filter(c -> sa.canTarget(c) && c.getNetToughness() == 1
                && TableSpellBehavior.matters(ai, c)).max(BY_VALUE).orElse(null);
        if (killed != null) {
            return playOn(sa, killed);
        }
        if (!canDraw(ai) || !isEndBeforeOurs(ai)) {
            return Advice.HOLD;
        }
        return playOn(sa, opposingCreatures(ai).stream().filter(sa::canTarget)
                .max(Comparator.<Card>comparingInt(c -> c.getNetToughness() == 1 ? 1 : 0).thenComparing(BY_VALUE)).orElse(null));
    }

    @Override
    protected Card sacrifice(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        return switch (name) {
        case DINA -> forDina(ai, sa);
        case EREBOS -> small(ai, able(ai, sa)).stream().min(BY_VALUE).orElse(null);
        case "Eldritch Evolution" -> toUpgrade(ai, sa);
        case "Tend the Pests" -> forPests(ai, sa);
        default -> FREE_OUTLETS.contains(name) || name.equals(BACKWOODS) ? forOutlet(ai, sa) : null;
        };
    }

    // What to sacrifice

    private static final Comparator<Card> BY_POWER = Comparator.comparingInt(Card::getNetPower).thenComparingInt(c -> -c.getId());
    private static final Comparator<Card> BY_VALUE = Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(Card::getId);

    /** Everything this can sacrifice without harming us: not Dina, and no Mutant that would empty the library. */
    private static List<Card> able(final Player ai, final SpellAbility sa) {
        return CardLists.filter(ai.getCreaturesInPlay(), c -> !c.equals(sa.getHostCard()) && !c.isCommander() && !c.isLand() && c.canBeSacrificedBy(sa, false)
                && !(drawsForJenova(ai, c) && ai.getCardsIn(ZoneType.Library).size() - c.getNetPower() < LIBRARY_TO_KEEP));
    }

    /** Rule 3. */
    private static boolean isSmall(final Player ai, final Card c) {
        return !c.isCommander() && !c.isLand() && (c.isToken() && c.getNetPower() <= SMALL_POWER
                || c.isToken() && drawsForJenova(ai, c) || comesBack(ai, c) && ai.getCreaturesInPlay().anyMatch(o -> !o.equals(c) && comesBack(ai, o))
                || LIKES_TO_DIE.contains(c.getName()) && c.getCounters(CounterEnumType.P1P1) == 0);
    }

    private static List<Card> small(final Player ai, final List<Card> able) {
        final List<Card> small = CardLists.filter(able, c -> isSmall(ai, c));
        if (small.isEmpty() || !TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), new forge.game.card.CardCollection(small.get(0)))
                || TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null)) {
            return small;
        }
        return List.of();
    }

    private static boolean comesBack(final Player ai, final Card c) {
        return c.isToken() && (c.getType().hasCreatureType("Snake") && has(ai, Set.of("Ophiomancer"))
                || c.getType().hasCreatureType("Pest") && has(ai, Set.of("Pest Rescuer", "Beledros Witherbloom"))
                || c.getType().hasCreatureType("Saproling") && has(ai, Set.of("Tendershoot Dryad"))
                || c.getType().hasCreatureType("Worm") && has(ai, Set.of("Creakwood Liege")));
    }

    private static boolean drawsForJenova(final Player ai, final Card c) {
        return c.getType().hasCreatureType("Mutant") && ai.getGame().getPhaseHandler().isPlayerTurn(ai) && has(ai, Set.of(JENOVA))
                && !c.getName().equals(JENOVA);
    }

    /** Dina has not drawn yet this turn, or Smothering Abomination draws every time; and there are cards to draw. */
    private static boolean canDraw(final Player ai) {
        return ai.getCardsIn(ZoneType.Library).size() > LIBRARY_TO_KEEP && ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(ABOMINATION) || c.getName().equals(DINA)
                && c.getTriggers().stream().anyMatch(t -> t.hasParam("ActivationLimit") && t.getActivationsThisTurn() == 0));
    }

    private static boolean has(final Player ai, final Set<String> names) {
        return ai.getCreaturesInPlay().anyMatch(c -> names.contains(c.getName()));
    }

    private static boolean isEndBeforeOurs(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.is(PhaseType.END_OF_TURN) && ph.isPlayerNextTurn(ai) && !ph.isPlayerTurn(ai) && ai.getGame().getStack().isEmpty();
    }

    /** Something on the stack kills it, or this combat does without it killing anything. */
    static boolean isDying(final Player ai, final Card c) {
        if (!ai.getGame().getStack().isEmpty()) {
            return ComputerUtil.predictThreatenedObjects(ai, null).contains(c);
        }
        final Combat combat = ai.getGame().getCombat();
        if (combat == null || !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS)) {
            return false;
        }
        if (combat.isAttacking(c)) {
            return combat.isBlocked(c) && ComputerUtilCombat.attackerWouldBeDestroyed(ai, c, combat)
                    && combat.getBlockers(c).stream().noneMatch(b -> ComputerUtilCombat.blockerWouldBeDestroyed(ai, b, combat));
        }
        return combat.isBlocking(c) && ComputerUtilCombat.blockerWouldBeDestroyed(ai, c, combat)
                && combat.getAttackersBlockedBy(c).stream().noneMatch(a -> ComputerUtilCombat.attackerWouldBeDestroyed(ai, a, combat));
    }

    /** Rule 15. */
    private static boolean drainKills(final Player ai, final List<Card> able) {
        final int bastions = CardLists.count(ai.getCardsIn(ZoneType.Battlefield), c -> c.getName().equals(BASTION));
        final int archers = CardLists.count(ai.getCreaturesInPlay(), c -> c.getName().equals("Poison-Tip Archer"));
        final int avatars = CardLists.count(ai.getCreaturesInPlay(), c -> c.getName().equals("South Wind Avatar"));
        final int each = bastions + archers + avatars * (1 + bastions);
        return ai.getGame().getStack().isEmpty() && each > 0 && each * CardLists.count(able, c -> isSmall(ai, c)) >= leastLife(ai);
    }

    /** Of the opponents who can lose life. */
    private static int leastLife(final Player ai) {
        return ai.getOpponents().stream().filter(Player::canLoseLife).mapToInt(Player::getLife).min().orElse(Integer.MAX_VALUE);
    }

    // Where the counters go

    /** Rules 9 and 12. */
    private static Card forCounters(final Player ai, final SpellAbility counters, final Card victim) {
        final int x = victim.getNetPower();
        final List<Card> able = CardLists.filter(ai.getCreaturesInPlay(), c -> !c.equals(victim) && counters.canTarget(c));
        final List<Card> living = CardLists.filter(able, c -> !isDying(ai, c));
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS, ai)) {
            final Card winner = living.stream().filter(c -> combat.isAttacking(c) && combat.getDefenderPlayerByAttacker(c) != null
                    && (combat.isUnblocked(c) || x > HUGE && c.hasKeyword(Keyword.TRAMPLE))
                    && ComputerUtilCombat.damageIfUnblocked(c, combat.getDefenderPlayerByAttacker(c), combat, false) + x
                            >= combat.getDefenderPlayerByAttacker(c).getLife()).max(BY_VALUE).orElse(null);
            if (winner != null) {
                return winner;
            }
        }
        return (living.isEmpty() ? able : living).stream().filter(c -> x <= HUGE || !c.getName().equals(ROASTER) && !c.getName().equals(SHAMBLER))
                .max(Comparator.<Card>comparingInt(c -> worthOfCounters(ai, c)).thenComparing(BY_VALUE)).orElse(null);
    }

    private static int worthOfCounters(final Player ai, final Card c) {
        final int score = switch (c.getName()) {
        case ROASTER -> 100;
        case "Gyre Sage" -> ai.getLandsInPlay().size() < ENOUGH_LANDS ? 90 : 0;
        case JENOVA -> 80;
        case CACTUAR -> -10;
        default -> 0;
        };
        return score + (c.hasKeyword(Keyword.FLYING) ? 50 : 0) + (c.hasKeyword(Keyword.TRAMPLE) ? 40 : 0) + (c.hasKeyword(Keyword.MENACE) ? 30 : 0)
                + (c.hasKeyword(Keyword.LIFELINK) ? 10 : 0) + 2 * Math.min(HUGE, c.getNetPower())
                - (c.isCommander() ? 60 : 0) - (c.isToken() ? 20 : 0) - (c.isLand() ? 100 : 0);
    }

    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (name.equals(EREBOS) && sa.getApi() == ApiType.Draw) { // rule 16
            return ai.getLife() > LIFE_FOR_EREBOS && ai.getCardsIn(ZoneType.Library).size() > LIBRARY_TO_KEEP
                    && TableAttackBehavior.lifeLostNextTurn(ai, null) < ai.getLife() - EREBOS_COSTS ? Advice.NONE : Advice.HOLD;
        }
        if (!name.equals(JENOVA) || sa.getApi() != ApiType.PutCounter) {
            return Advice.NONE;
        }
        final List<Card> able = CardLists.filter(ai.getCreaturesInPlay(), sa::canTarget); // rule 10
        final boolean canSacrifice = ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> !c.isSick() && !c.isTapped() && c.getName().equals(DINA)
                && ComputerUtilMana.getAvailableManaEstimate(ai) >= ABILITY_COST || FREE_OUTLETS.contains(c.getName()));
        final Card small = !canSacrifice ? null : able.stream().filter(c -> c.isToken() && isSmall(ai, c)).max(BY_POWER).orElse(null);
        final Card best = small != null ? small : able.stream().filter(c -> !c.getName().equals(CACTUAR) && !c.getName().equals(DINA))
                .max(Comparator.<Card>comparingInt(c -> worthOfCounters(ai, c)).thenComparing(BY_VALUE)).orElse(null);
        return best == null ? Advice.NONE : playOn(sa, best);
    }

    // Other cards

    /** Rule 13: what Eldritch Evolution sacrifices; null when it brings nothing better. */
    private static Card toUpgrade(final Player ai, final SpellAbility sa) {
        return able(ai, sa).stream().filter(c -> !c.isToken() && c.getCMC() >= UPGRADE_FROM && c.getCounters(CounterEnumType.P1P1) == 0
                && !c.getName().equals(CACTUAR) && !c.getName().equals(JENOVA)).sorted(BY_VALUE).filter(c -> {
                    final List<Card> found = CardLists.filter(ai.getCardsIn(ZoneType.Library), o -> o.isCreature() && o.getCMC() <= c.getCMC() + 2);
                    return wanted(ai, found, false) != null || found.stream().anyMatch(o -> ComputerUtilCard.evaluateCreature(o)
                            >= ComputerUtilCard.evaluateCreature(c) + WORTH_UPGRADING);
                }).findFirst().orElse(null);
    }

    /** Rule 14. */
    private static Card forPests(final Player ai, final SpellAbility sa) {
        return able(ai, sa).stream().filter(c -> c.getNetPower() >= PESTS_WORTH_A_CARD && c.getNetPower() <= HUGE && isDying(ai, c)).max(BY_POWER).orElse(null);
    }

    /** Rule 13; null: no opinion. */
    private static Card wanted(final Player ai, final Collection<Card> options, final boolean mustBeCast) {
        final int mana = CardBehavior.manaSources(ai) + 1;
        final Set<String> have = ai.getCardsIn(List.of(ZoneType.Battlefield, ZoneType.Hand)).stream().map(Card::getName).collect(Collectors.toSet());
        if (have.contains(DINA) && !have.contains(CACTUAR)) {
            final Card cactuar = options.stream().filter(c -> c.getName().equals(CACTUAR) && (!mustBeCast || c.getCMC() <= mana)).findFirst().orElse(null);
            if (cactuar != null) {
                return cactuar;
            }
        }
        if (MAKERS.stream().anyMatch(have::contains)) {
            return null;
        }
        return options.stream().filter(c -> MAKERS.contains(c.getName()) && (!mustBeCast || c.getCMC() <= mana))
                .min(Comparator.comparingInt(c -> MAKERS.indexOf(c.getName()))).orElse(null);
    }

    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        final boolean evolution = sa.getHostCard().getName().equals("Eldritch Evolution");
        if (!evolution && !sa.getHostCard().getName().equals(GUIDANCE)) {
            return null;
        }
        return wanted(ai, options.stream().filter(Card.class::isInstance).map(Card.class::cast).collect(Collectors.toList()), !evolution);
    }

    // The order of play

    /** Rules 1, 2 and 13. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (!sa.isSpell()) {
            return name.equals(DINA) ? 90 : FREE_OUTLETS.contains(name) ? 85 : 0;
        }
        if (!isOwnMain(ai)) {
            return 0;
        }
        if (ai.getManaPool().totalMana() >= RITUAL && sa.getHostCard().getCMC() > RITUAL) {
            return 95 + sa.getHostCard().getCMC(); // what Culling the Weak was cast for
        }
        if (WIPES.contains(name)) {
            return 80;
        }
        if (name.equals(DINA)) {
            final int cost = costOfCommander(ai);
            return cost <= FIRST_DINA ? 60 : cost <= CHEAP_DINA ? 45 : -10;
        }
        if (name.equals(GUIDANCE)) {
            return wanted(ai, CardLists.filter(ai.getCardsIn(ZoneType.Library), Card::isCreature), true) != null ? 40 : -5;
        }
        if (name.equals("Exsanguinate") && ComputerUtilMana.getAvailableManaEstimate(ai) - EXSANGUINATE_COSTS >= leastLife(ai)) {
            return 75; // rule 15
        }
        if (RAMP.contains(name) && isEarlyRamp(ai, name)) {
            return 70;
        }
        if (RAMP_SPELLS.contains(name)) {
            return -8;
        }
        if (name.equals(ROASTER)) {
            return -7;
        }
        return MAKERS.contains(name) && !has(ai, Set.copyOf(MAKERS)) ? 50 : 0;
    }

    // Attacking

    /** Dina can use her ability in this turn's combat. */
    private static boolean dinaIsReady(final Player ai) {
        return ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(DINA) && !c.isTapped() && !c.isSick())
                && ComputerUtilMana.getAvailableManaEstimate(ai) >= ABILITY_COST;
    }

    /** Rule 11: with this spell, Dina could not use her ability on an attacking Jumbo Cactuar. */
    private static boolean spendsCactuarMana(final Player ai, final SpellAbility sa) {
        return ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai) && dinaIsReady(ai)
                && ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(CACTUAR) && CombatUtil.canAttack(c))
                && ComputerUtilMana.getAvailableManaEstimate(ai) - cost(sa) < ABILITY_COST;
    }

    /** Rule 11: of those who can't block Jumbo Cactuar, the one with the most life. */
    @Override
    protected Player defender(final Player ai) {
        return ai.getCreaturesInPlay().stream().filter(c -> c.getName().equals(CACTUAR) && CombatUtil.canAttack(c)).findFirst()
                .flatMap(c -> ai.getOpponents().stream().filter(p -> CombatUtil.canAttack(c, p) && TableAttackBehavior.blockersAgainst(c, p).isEmpty())
                        .max(Comparator.comparingInt(Player::getLife))).orElse(null);
    }

    /** Rules 6 and 11. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (attacker.getName().equals(DINA)) {
            return defender instanceof Player p && TableAttackBehavior.finishes(attacker, p);
        }
        if (STAY_HOME.contains(attacker.getName()) && !(defender instanceof Player p
                && (TableAttackBehavior.finishes(attacker, p) || TableAttackBehavior.survives(ai, attacker, p)))) {
            return false;
        }
        if (!attacker.getName().equals(CACTUAR)) {
            return attacker.getName().equals("Hermit Druid") ? Boolean.FALSE : null;
        }
        return defender instanceof Player p && (dinaIsReady(ai) || TableAttackBehavior.survives(ai, attacker, p));
    }

    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getName().equals(CACTUAR);
    }
}
