package forge.ai;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import forge.ai.DeckBehavior.Advice;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.combat.CombatUtil;
import forge.game.cost.CostPart;
import forge.game.cost.CostPutCounter;
import forge.game.cost.CostRemoveCounter;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/**
 * Part of {@link CardBehavior}, where the rules are written: planeswalkers, and the cards that trade a creature for whatever our
 * library has.
 */
final class PlaneswalkerCards {
    static final String JACE = "Jace, Multiverse Architect";
    static final String JACE_TOKEN = "Jace Token";
    static final String UNRELENTING = "Ajani Unrelenting";
    static final String TEFERI = "Teferi, Temporal Archmage";
    static final String WANDERER = "The Eternal Wanderer";
    static final String ECHO = "Identity Echo";
    static final String STAFF = "Proteus Staff";
    private static final String ANGEL = "Darksteel Angel";
    private static final String DEATHBRINGER = "Way of the Deathbringer";
    private static final String CREATURES = "Creature";
    private static final String CREATURES_AND_WALKERS = "Creature,Planeswalker";

    /** How much better the creature we may expect has to be than the one we give up. */
    private static final int WORTH_THE_TRADE = 100;
    /** The same for all our creatures at once. */
    private static final int WORTH_THE_SWAP = 300;
    /** From what Forge gives a 5/5 for five mana. */
    private static final int STRONG_CREATURE = 250;
    /** Up to what Forge gives a 2/2 token. */
    private static final int SMALL_TOKEN = 130;
    private static final int BIG_TOKEN = 180;
    private static final int LIBRARY_TO_KEEP = 10;
    private static final int LANDS_TO_UNTAP = 3;
    private static final int MOST_TO_UNTAP = 4;
    private static final int TEAM = 4;
    private static final int LIFE_FOR_VRASKA = 5;
    private static final int POISON = 9;
    private static final int LIFE_FOR_ANGEL = 10;
    private static final int LARGE_HAND = 4;
    private static final int COSTS_MUCH = 4;
    private static final int ECHO_COSTS = 4;
    private static final int STAFF_COSTS = 3;
    private static final int TYPHOON_COSTS = 6;

    private PlaneswalkerCards() {
    }

    // Trading a creature for what the library has

    /** What we may expect to find: the average of these cards in our library; 0 without any. */
    private static int expected(final Player ai, final String types) {
        final List<Card> found = CardLists.filter(ai.getCardsIn(ZoneType.Library), c -> c.isCreature() || types.equals(CREATURES_AND_WALKERS) && c.isPlaneswalker());
        return found.isEmpty() ? 0 : found.stream().mapToInt(c -> c.isCreature() ? CardBehavior.valueOnArrival(c) : TableSpellBehavior.strength(c)).sum() / found.size();
    }

    private static int worthNow(final Card c) {
        if (c.isCreature()) {
            return ComputerUtilCard.evaluateCreature(c);
        }
        // a planeswalker that is nearly spent
        return SMALL_TOKEN + (c.isToken() ? 5 : 20) * c.getCurrentLoyalty();
    }

    /** The least of our creatures, or of our planeswalkers that are nearly spent, when the library has something much better; null without one. */
    static Card toTrade(final Player ai, final SpellAbility sa, final boolean walkers) {
        final Card host = sa.getHostCard();
        return cheapest(ai, walkers, c -> !c.equals(host) && sa.canTarget(c));
    }

    /** The same before we have the card that trades it. */
    static boolean hasToTrade(final Player ai, final boolean walkers) {
        return cheapest(ai, walkers, c -> true) != null;
    }

    private static Card cheapest(final Player ai, final boolean walkers, final Predicate<Card> allowed) {
        final int most = expected(ai, walkers ? CREATURES_AND_WALKERS : CREATURES) - WORTH_THE_TRADE;
        return ai.getCardsIn(ZoneType.Battlefield).stream().filter(c -> !c.isLand() && !c.isCommander() && !keepsUsAlive(ai, c) && allowed.test(c)
                && (c.isCreature() || walkers && c.isPlaneswalker() && isSpent(c)) && worthNow(c) <= most)
                .min(Comparator.comparingInt(PlaneswalkerCards::worthNow).thenComparingInt(Card::getId)).orElse(null);
    }

    /** We can't lose while she is in play. */
    private static boolean keepsUsAlive(final Player ai, final Card c) {
        return c.getName().equals(ANGEL) && ai.getLife() <= LIFE_FOR_ANGEL;
    }

    private static boolean isSpent(final Card walker) {
        return walker.getName().equals(JACE_TOKEN) ? walker.getCurrentLoyalty() < 3 : walker.getCurrentLoyalty() == 1 && walker.getPlaneswalkerAbilityActivated() > 0;
    }

    /** All our creatures for as many from our library. */
    static boolean swapIsGood(final Player ai) {
        return gainOfSwap(ai) >= WORTH_THE_SWAP;
    }

    /** What we may expect to win with that; 0 when we have fewer than two creatures. */
    static int gainOfSwap(final Player ai) {
        final CardCollection ours = ai.getCreaturesInPlay();
        final int find = CardLists.count(ai.getCardsIn(ZoneType.Library), Card::isCreature);
        return ours.size() < 2 || ours.stream().anyMatch(c -> keepsUsAlive(ai, c)) || ours.stream().anyMatch(Card::isLand) ? 0 : Math.min(find, ours.size()) * expected(ai, CREATURES) - DeckBehavior.worth(ours);
    }

    /** An opponent's board wipe is about to resolve. */
    private static boolean isWipeComing(final Player ai) {
        if (ai.getGame().getStack().isEmpty()) {
            return false;
        }
        final SpellAbility top = ai.getGame().getStack().peekAbility();
        for (SpellAbility part = top; part != null; part = part.getSubAbility()) {
            if (part.getActivatingPlayer() != null && part.getActivatingPlayer().isOpponentOf(ai) && CardBehavior.WIPES.contains(part.getApi())) {
                return true;
            }
        }
        return false;
    }

    /** Creatures come at the next end step, so the turn before ours is best: they can attack at once. */
    static Advice judgeDestiny(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final boolean before = ph.is(PhaseType.MAIN2) && !ph.isPlayerTurn(ai) && ph.isPlayerNextTurn(ai) && ai.getGame().getStack().isEmpty();
        return swapIsGood(ai) && before || isWipeComing(ai) && !ai.getCreaturesInPlay().isEmpty()
                && ai.getCardsIn(ZoneType.Library).anyMatch(Card::isCreature) ? Advice.PLAY : Advice.HOLD;
    }

    private static boolean isInHand(final Player ai, final String... names) {
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> List.of(names).contains(c.getName()));
    }

    /** We have a card that swaps all our creatures, and too few of them. */
    private static boolean wantsTokens(final Player ai) {
        return isInHand(ai, "Mass Polymorph", "Synthetic Destiny") || !hasToTrade(ai, false)
                && (isInHand(ai, "Polymorph") || ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> List.of(JACE, ECHO, STAFF).contains(c.getName())));
    }

    /** Spells that make X tokens, and with X = 5 destroy everything else. */
    static Advice judgeTokensAndWipe(final Player ai, final SpellAbility sa) {
        final int x = ComputerUtilCost.setMaxXValue(sa, ai, false);
        if (!DeckBehavior.isOwnMain(ai) || x < 2) {
            return Advice.HOLD;
        }
        if (isWipe(ai, sa)) {
            if (TableSpellBehavior.waitsForKnockout(ai)) {
                return Advice.HOLD;
            }
            sa.setXManaCostPaid(x);
            return Advice.PLAY;
        }
        if (x >= 3 && wantsTokens(ai)) {
            sa.setXManaCostPaid(Math.min(x, 4));
            return Advice.PLAY;
        }
        return Advice.HOLD;
    }

    /** It is worth destroying everything else with one of those. */
    static boolean isWipe(final Player ai, final SpellAbility sa) {
        final List<Card> lost = CardLists.filter(ai.getGame().getCardsIn(ZoneType.Battlefield), c -> c.isCreature() && !c.hasKeyword(Keyword.INDESTRUCTIBLE));
        return ComputerUtilCost.setMaxXValue(sa, ai, false) >= 5 && (TableSpellBehavior.isGoodTrade(ai, lost) || TableSpellBehavior.savesUs(ai, lost));
    }

    static Advice judgeWastes(final Player ai, final SpellAbility sa) {
        final int x = ComputerUtilCost.setMaxXValue(sa, ai, false);
        return CardBehavior.isEndBeforeOurs(ai) && x >= (wantsTokens(ai) ? 2 : 4) ? withX(sa, x) : Advice.HOLD;
    }

    static Advice judgeCrescendo(final Player ai, final SpellAbility sa) {
        final int x = Math.max(0, ComputerUtilCost.setMaxXValue(sa, ai, false));
        if (isWipeComing(ai) && DeckBehavior.worth(ai.getCreaturesInPlay()) >= STRONG_CREATURE) {
            return withX(sa, x);
        }
        return CardBehavior.isEndBeforeOurs(ai) && x >= (wantsTokens(ai) ? 2 : 4) ? withX(sa, x) : Advice.HOLD;
    }

    static Advice judgeFront(final Player ai, final SpellAbility sa) {
        final int x = ComputerUtilCost.setMaxXValue(sa, ai, false);
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final boolean better = ai.getCardsIn(ZoneType.Hand).anyMatch(c -> c.isPermanent() && !c.isLand() && c.getCMC() >= COSTS_MUCH && c.getCMC() <= mana);
        return !better && CardBehavior.isMain(ai, PhaseType.MAIN1) && x >= 1 && (x + ai.getCreaturesInPlay().size() >= TEAM + 1 || x >= 2 && wantsTokens(ai)) ? withX(sa, x) : Advice.HOLD;
    }

    /** Make a Shark at the end of the turn before ours when we can't cast it soon. */
    static Advice cycleTyphoon(final Player ai, final SpellAbility sa) {
        final int x = ComputerUtilCost.setMaxXValue(sa, ai, false);
        return CardBehavior.isEndBeforeOurs(ai) && x >= 3 && CardBehavior.manaSources(ai) < TYPHOON_COSTS
                ? withX(sa, x) : Advice.HOLD;
    }

    private static Advice withX(final SpellAbility sa, final int x) {
        sa.setXManaCostPaid(x);
        return Advice.PLAY;
    }

    /** From our graveyard, for at least two good permanents. */
    static Advice judgeLightRealms(final Player ai) {
        final List<Card> back = CardLists.filter(ai.getCardsIn(ZoneType.Graveyard), c -> c.isPermanent() && !c.isLand());
        return DeckBehavior.isOwnMain(ai) && back.stream().mapToInt(c -> c.isPlaneswalker() ? TableSpellBehavior.strength(c)
                : CardBehavior.value(List.of(c))).sum() >= 2 * STRONG_CREATURE ? Advice.PLAY : Advice.HOLD;
    }

    /** After we used our planeswalkers: they get a counter and nobody can attack them until our next turn. */
    static Advice judgeRipples(final Player ai) {
        return ai.getGame().getPhaseHandler().is(PhaseType.END_OF_TURN, ai) && ai.getGame().getStack().isEmpty() && ai.getPlaneswalkersInPlay().size() >= 2
                ? Advice.PLAY : Advice.HOLD;
    }

    // Loyalty abilities

    /** The change in loyalty, the kind of ability, and its targets; targets null: it has none. */
    private record Plan(int loyalty, ApiType api, List<Card> targets) {
        Plan(final int loyalty, final ApiType api) {
            this(loyalty, api, null);
        }
    }

    static int loyalty(final SpellAbility sa) {
        for (final CostPart part : sa.getPayCosts().getCostParts()) {
            final Integer amount = part instanceof CostPutCounter || part instanceof CostRemoveCounter ? part.convertAmount() : null;
            if (amount != null) {
                return part instanceof CostRemoveCounter ? -amount : amount;
            }
        }
        return 0;
    }

    static Advice judge(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final boolean now = DeckBehavior.isOwnMain(ai) || !ph.isPlayerTurn(ai) && ph.is(PhaseType.END_OF_TURN) && ai.getGame().getStack().isEmpty();
        if (!isKnown(sa.getHostCard())) {
            return Advice.NONE;
        }
        final Plan plan = now ? plan(ai, sa.getHostCard(), sa) : null;
        if (plan == null || plan.loyalty != loyalty(sa) || plan.api != sa.getApi()) {
            return Advice.HOLD;
        }
        if (plan.targets != null) {
            sa.resetTargets();
            plan.targets.forEach(sa.getTargets()::add);
        }
        return Advice.PLAY;
    }

    static boolean isKnown(final Card walker) {
        return switch (walker.getName()) {
        case JACE, JACE_TOKEN, "Ajani Steadfast", UNRELENTING, "Chandra, Torch of Defiance", "Elspeth, Sun's Champion", "Garruk, Veiled Butcher",
                "Kasmina, Enigmatic Mentor", TEFERI, WANDERER, "Vraska, Betrayal's Sting" -> true;
        default -> false;
        };
    }

    /** At least two creatures of the opponents, worth twice what we lose. */
    static boolean isWorthALot(final Player ai, final List<Card> lost) {
        final List<Card> theirs = CardLists.filter(lost, c -> c.getController().isOpponentOf(ai));
        return theirs.size() >= 2 && DeckBehavior.worth(theirs) >= 2 * (DeckBehavior.worth(lost) - DeckBehavior.worth(theirs));
    }

    private static SpellAbility ability(final Card walker, final ApiType api) {
        final SpellAbility sa = walker.getSpellAbilities().stream().filter(s -> s.isPwAbility() && s.getApi() == api).findFirst().orElse(null);
        if (sa != null) {
            sa.setActivatingPlayer(walker.getController());
        }
        return sa;
    }

    /** What this wipe takes is worth it. */
    private static boolean wipes(final Player ai, final Card walker, final ApiType api) {
        final SpellAbility sa = ability(walker, api);
        final List<Card> lost = sa == null ? List.of() : TableSpellBehavior.lostTo(ai, sa);
        return !lost.isEmpty() && (isWorthALot(ai, lost) || TableSpellBehavior.savesUs(ai, lost));
    }

    private static Card theirBest(final Player ai, final Predicate<Card> allowed) {
        return DeckBehavior.opposingCreatures(ai).stream().filter(c -> allowed.test(c) && TableSpellBehavior.matters(ai, c))
                .max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    /** What the best ability of this planeswalker is now. */
    private static Plan plan(final Player ai, final Card walker, final SpellAbility sa) {
        final int loyalty = walker.getCurrentLoyalty();
        final int creatures = ai.getCreaturesInPlay().size();
        switch (walker.getName()) {
        case JACE: {
            final SpellAbility trade = ability(walker, ApiType.ChangeZone);
            final Card least = trade == null || loyalty < 3 ? null : toTrade(ai, trade, true);
            // his last loyalty only for the first strong creature
            if (least != null && (loyalty > 3 || !ai.getCreaturesInPlay().anyMatch(c -> ComputerUtilCard.evaluateCreature(c) >= STRONG_CREATURE))) {
                return new Plan(-3, ApiType.ChangeZone, List.of(least));
            }
            return ai.getCardsIn(ZoneType.Library).size() > LIBRARY_TO_KEEP ? new Plan(1, ApiType.Draw) : null;
        }
        case JACE_TOKEN:
            return planToken(ai, walker, loyalty);
        case "Ajani Steadfast": {
            if (loyalty >= 7) {
                return new Plan(-7, ApiType.Effect);
            }
            final int walkers = ai.getPlaneswalkersInPlay().size() - 1;
            if (loyalty >= 3 && creatures + walkers >= TEAM) {
                return new Plan(-2, ApiType.PutCounterAll);
            }
            final Card hitter = CardBehavior.isMain(ai, PhaseType.MAIN2) ? null
                    : DeckBehavior.hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), c -> CombatUtil.canAttack(c)));
            return new Plan(1, ApiType.Pump, hitter == null ? List.of() : List.of(hitter));
        }
        case UNRELENTING:
            if (loyalty >= 3 && wipes(ai, walker, ApiType.DamageAll)) {
                return new Plan(-3, ApiType.DamageAll);
            }
            // he makes one more creature first
            return loyalty >= 2 && ai.getCardsIn(ZoneType.Hand).size() < LARGE_HAND && creatures + 1 >= ai.getCardsIn(ZoneType.Hand).size() + 3 && ai.getCardsIn(ZoneType.Library).size() - creatures > LIBRARY_TO_KEEP
                    ? new Plan(-2, ApiType.Discard) : new Plan(1, ApiType.PumpAll);
        case "Chandra, Torch of Defiance": {
            if (loyalty >= 7) {
                return new Plan(-7, ApiType.Effect);
            }
            final SpellAbility burn = ability(walker, ApiType.DealDamage);
            final Card victim = burn == null || loyalty < 3 ? null : theirBest(ai, c -> burn.canTarget(c)
                    && !c.hasKeyword(Keyword.INDESTRUCTIBLE)
                    && ComputerUtilCombat.predictDamageTo(c, 4, walker, false) >= ComputerUtilCombat.getDamageToKill(c, false));
            if (victim != null) {
                return new Plan(-3, ApiType.DealDamage, List.of(victim));
            }
            return new Plan(1, unlocks(ai, 2) ? ApiType.Mana : ApiType.Dig);
        }
        case "Elspeth, Sun's Champion":
            if (loyalty >= 3 && wipes(ai, walker, ApiType.DestroyAll)) {
                return new Plan(-3, ApiType.DestroyAll);
            }
            return loyalty >= 7 && creatures >= TEAM ? new Plan(-7, ApiType.Effect) : new Plan(1, ApiType.Token);
        case "Garruk, Veiled Butcher": {
            final boolean ours = ai.getCreaturesInPlay().anyMatch(c -> ComputerUtilCard.evaluateCreature(c) <= SMALL_TOKEN);
            final int theirs = (int) ai.getOpponents().stream().filter(o -> !o.getCreaturesInPlay().isEmpty()).count();
            if (loyalty >= 2 && theirs > 0 && (ours || creatures == 0) && theirs >= Math.min(2, ai.getOpponents().size())) {
                return new Plan(-2, ApiType.Sacrifice);
            }
            if (loyalty >= 4 && ai.getOpponents().stream().filter(o -> o.getCardsIn(ZoneType.Hand).size() >= 2).count() >= Math.min(2, ai.getOpponents().size())) {
                return new Plan(-3, ApiType.Discard);
            }
            final SpellAbility weaken = ability(walker, ApiType.Pump);
            final Card target = weaken == null ? null : DeckBehavior.hardestHitter(CardLists.filter(DeckBehavior.opposingCreatures(ai), weaken::canTarget));
            return new Plan(2, ApiType.Pump, target == null ? List.of() : List.of(target));
        }
        case "Kasmina, Enigmatic Mentor":
            return loyalty >= 2 && ai.getCardsIn(ZoneType.Library).size() > LIBRARY_TO_KEEP ? new Plan(-2, ApiType.Token) : null;
        case TEFERI: {
            if (loyalty >= 10) {
                return new Plan(-10, ApiType.Effect);
            }
            final List<Card> tapped = tappedMana(ai);
            if (loyalty >= 2 && tapped.size() >= LANDS_TO_UNTAP && unlocks(ai, tapped.size())) {
                return new Plan(-1, ApiType.Untap, tapped);
            }
            return CardBehavior.isMain(ai, PhaseType.MAIN1) ? null : new Plan(1, ApiType.Dig);
        }
        case WANDERER: {
            if (loyalty >= 4 && (isWorthALot(ai, lostToWanderer(ai)) || TableSpellBehavior.savesUs(ai, lostToWanderer(ai)))) {
                return new Plan(-4, ApiType.RepeatEach);
            }
            final SpellAbility exile = ability(walker, ApiType.ChangeZone);
            final Card token = exile == null ? null : theirBestToken(ai, exile);
            return token == null ? new Plan(0, ApiType.Token) : new Plan(1, ApiType.ChangeZone, List.of(token));
        }
        case "Vraska, Betrayal's Sting": {
            if (loyalty >= POISON) {
                return poison(ai, sa);
            }
            final SpellAbility treasure = ability(walker, ApiType.Animate);
            final Card target = treasure == null || loyalty < 3 ? null : theirBest(ai, treasure::canTarget);
            return target != null ? new Plan(-2, ApiType.Animate, List.of(target)) : ai.getLife() > LIFE_FOR_VRASKA ? new Plan(0, ApiType.Draw) : null;
        }
        default:
            return null;
        }
    }

    private static Plan planToken(final Player ai, final Card walker, final int loyalty) {
        if (loyalty >= 2 && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(DEATHBRINGER)) && toBeast(ai) != null
                && !ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> List.of(JACE, ECHO, STAFF).contains(c.getName()))) {
            return new Plan(-2, ApiType.Token);
        }
        if (loyalty >= 3 && ai.getCardsIn(ZoneType.Library).size() > LIBRARY_TO_KEEP) {
            return new Plan(-3, ApiType.Draw);
        }
        if (ability(walker, ApiType.Mana) != null) {
            return new Plan(1, ApiType.Mana);
        }
        return loyalty >= 2 || !ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> List.of(JACE, ECHO).contains(c.getName())) ? new Plan(-1, ApiType.Surveil) : null;
    }

    /** The small token that becomes a 4/4 Beast. */
    static Card toBeast(final Player ai) {
        return ai.getCreaturesInPlay().stream().filter(c -> ComputerUtilCard.evaluateCreature(c) <= SMALL_TOKEN && !c.isCommander() && !c.isLand())
                .min(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(Card::getId)).orElse(null);
    }

    private static Plan poison(final Player ai, final SpellAbility sa) {
        if (sa.getApi() == ApiType.Poison) {
            final Player worst = ai.getOpponents().stream().filter(o -> sa.canTarget(o) && o.getPoisonCounters() < POISON)
                    .max(Comparator.comparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
            sa.resetTargets();
            if (worst != null) {
                sa.getTargets().add(worst);
            }
            return worst == null ? new Plan(0, ApiType.Draw) : new Plan(-POISON, ApiType.Poison);
        }
        return ai.getOpponents().stream().allMatch(o -> o.getPoisonCounters() >= POISON) ? new Plan(0, ApiType.Draw) : new Plan(-POISON, ApiType.Poison);
    }

    /** Every player keeps one creature, and we choose which: the worst of theirs and the best of ours. */
    static List<Card> lostToWanderer(final Player ai) {
        final List<Card> lost = new ArrayList<>();
        for (final Player p : ai.getGame().getPlayers()) {
            final List<Card> all = new ArrayList<>(p.getCreaturesInPlay());
            final Card kept = keptByWanderer(ai, all);
            all.remove(kept);
            lost.addAll(all);
        }
        return lost;
    }

    static Card keptByWanderer(final Player ai, final List<Card> creatures) {
        if (creatures.isEmpty()) {
            return null;
        }
        final Card angel = creatures.stream().filter(c -> c.getController().equals(ai) && keepsUsAlive(ai, c)).findFirst().orElse(null);
        if (angel != null) {
            return angel;
        }
        final Comparator<Card> value = Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId());
        return creatures.stream().max(creatures.get(0).getController().isOpponentOf(ai) ? value.reversed() : value).orElse(null);
    }

    /** A token that is exiled doesn't come back. */
    private static Card theirBestToken(final Player ai, final SpellAbility exile) {
        return DeckBehavior.opposingCreatures(ai).stream().filter(c -> c.isToken() && exile.canTarget(c) && ComputerUtilCard.evaluateCreature(c) >= BIG_TOKEN)
                .max(Comparator.<Card>comparingInt(ComputerUtilCard::evaluateCreature).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    /** The tapped lands and mana rocks that make most, up to four. */
    private static List<Card> tappedMana(final Player ai) {
        return ai.getCardsIn(ZoneType.Battlefield).stream().filter(c -> c.isTapped() && !c.isCreature() && !c.getManaAbilities().isEmpty())
                .sorted(Comparator.<Card>comparingInt(c -> c.getName().equals("Sol Ring") ? 0 : c.isLand() ? 1 : 2).thenComparingInt(Card::getId)).limit(MOST_TO_UNTAP).collect(Collectors.toList());
    }

    /** With this much more mana we can do something that we can't do now. */
    static boolean unlocks(final Player ai, final int more) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final Predicate<Integer> opens = cost -> cost > mana && cost <= mana + more;
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> !c.isLand() && c.isPermanent() && c.getManaCost().countX() == 0 && opens.test(c.getCMC()))
                || hasToTrade(ai, true) && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(ECHO)) && opens.test(ECHO_COSTS)
                || hasToTrade(ai, false) && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(STAFF) && c.isUntapped()) && opens.test(STAFF_COSTS);
    }
}
