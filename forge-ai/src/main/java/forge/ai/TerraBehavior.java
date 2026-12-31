package forge.ai;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.card.CardUtil;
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
 * Terra, Herald of Hope
 *
 * Connect with Terra every turn: she mills two cards, flies, and for {2} brings a creature with power 3 or less back from
 * the graveyard. What we discard and mill also puts big creatures in the graveyard for the reanimation spells. The big
 * creatures and a wide board finish the game.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * CASTING TERRA
 *
 * 1. Cast her as soon as there is mana, before other spells, also after she has died. A mana rock goes first when there is
 *    mana for both. From 9 mana on, a strong creature or a reanimation spell that we can cast goes first. Key to the City
 *    does not draw a card with mana she needs, counting on a land.
 *
 * CONNECTING
 *
 * She connects when she can attack an opponent who has no untapped creature with flying or reach, or when she is already
 * attacking a player and is not blocked.
 *
 * 2. As long as she connects, spells that do nothing for this combat wait until after it: she mills two cards first. Not
 *    waiting: lands, mana rocks, removal, creatures with haste, Swiftfoot Boots, Coral Sword, Key to the City, Gogo, Umaro, Flayer of
 *    the Hatebound and Celes. Those leave {2} for her, unless they cost more than twice the mana value of the best creature she
 *    can return. Without one yet, removal and mana rocks may use everything, and for the rest we count on one of mana value
 *    2. A mana rock counts as giving back one mana. When attacking costs mana, what she has to pay for that is kept as well, and no
 *    other creature attacks with her {2}.
 * 3. Pay {2} only when there is something to return, and not when we would rather cast a permanent that costs more than
 *    twice as much with that mana. What counts is what it costs us now: Cyan gets cheaper with creatures in our graveyard. Mana that Forge
 *    keeps for a spell after combat goes to her.
 * 4. Key to the City goes on Terra, when there is something worth discarding (rule 8). Rogue's Passage goes on her only when
 *    she can't connect without it. Without her attacking, they are for a creature with 5 or more power.
 * 5. Swiftfoot Boots go on Terra. A creature with 5 or more power that was cast this turn borrows them before combat, and
 *    she gets them back afterwards.
 * 6. Gogo copies the best creature with which both survive their attack, because both have to attack. A copy has no counters or
 *    equipment of the original, only the size printed on it. Gogo attacks a player where it survives. Terra only when she
 *    connects as well; Gogo as Terra doesn't fly. Without such a creature Gogo stays Gogo.
 *
 * ATTACKING
 *
 * 11. Terra attacks when nobody can block her, also when the table behavior keep-defence or Forge would keep her home: she only stays
 *     if the swing back would otherwise cost more than half of our life, and she makes that less. Key to the City and
 *     Rogue's Passage are not used on her when she stays.
 *
 * WHAT SHE RETURNS
 *
 * 7. The creature that is worth most when it enters: Palace Jailer and Meteor Golem by what they remove, Siegfried by the
 *    creatures in our graveyard, General Leo by what he brings along. Never Anger (card behavior).
 *
 * THE GRAVEYARD
 *
 * 8. Discard in this order: a strong creature with 4 or more power that we can't cast next turn, when we can reanimate it and
 *    have nothing strong in the graveyard; a creature with power 3 or less and mana value 4 or more, when Terra is in play
 *    and has nothing to return; Anger, also before we have a Mountain; a land, with six in play, or with four in play and another one in
 *    hand. Then Forge's choice.
 * 9. Cycle Angel of the Ruins and Ruin Grinder only with four lands or less and none in hand.
 * 10. Phoenix Down is not for what Terra can return this turn.
 *
 * NOT BUILT
 *
 * Playing around Umaro's random discard, and rules for Strago and Relm, Edgar, Banon and Kefka: Forge plays those.
 */

/** Terra, Herald of Hope. The numbers are those of the rules above. */
final class TerraBehavior extends DeckBehavior {
    private static final String TERRA = "Terra, Herald of Hope";
    private static final String GOGO = "Gogo, Mysterious Mime";
    private static final String KEY = "Key to the City";
    private static final String BOOTS = "Swiftfoot Boots";
    private static final Set<String> HELPS_COMBAT = Set.of(BOOTS, KEY, GOGO, "Coral Sword", "Umaro, Raging Yeti", "Flayer of the Hatebound", "Celes, Rune Knight");
    private static final Set<String> REANIMATION = Set.of("Reanimate", "Stitch Together", "Priest of Fell Rites", "Rejoin the Fight");
    private static final int BLOCKERS_TO_EXPECT = 3;
    private static final int TRIGGER_COST = 2;
    private static final int MOST_POWER = 3;
    private static final int BIG_POWER = 5;
    private static final int EXPENSIVE_TERRA = 9;
    private static final int HOPED_FOR = 2;
    /** She stays home rather than lose more than one in this many parts of our life. */
    private static final int SHARE_AT_RISK = 2;
    private static final int EXPENSIVE = 4;
    private static final int ENOUGH_LANDS = 6;
    private static final int FEW_LANDS = 4;
    /** About what Forge gives for +1/+1. */
    private static final int COUNTER_VALUE = 25;

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        if (!sa.isSpell() && !sa.isActivatedAbility() || sa.isManaAbility() || sa.isLandAbility() || sa.getPayCosts() == null) {
            return Advice.NONE;
        }
        final String name = sa.getHostCard().getName();
        if (sa.isSpell() && name.equals(TERRA)) { // rule 1
            return !isOwnMain(ai) ? Advice.HOLD : somethingBetterThanTerra(ai) ? Advice.NONE : Advice.PLAY;
        }
        if (sa.isActivatedAbility()) {
            if (sa.isCycling()) { // rule 9
                return ai.getLandsInPlay().size() > FEW_LANDS || ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand) || !isOwnMain(ai)
                        || takesHerMana(ai, sa) ? Advice.HOLD : Advice.PLAY;
            }
            if (sa.isEquip() && name.equals(BOOTS)) {
                return judgeBoots(ai, sa);
            }
            if (name.equals(KEY) || name.equals("Rogue's Passage")) {
                return judgeUnblockable(ai, sa);
            }
        }
        if (takesHerMana(ai, sa) || sa.isSpell() && waits(ai, sa)) { // rule 2
            return Advice.HOLD;
        }
        if (name.equals("Phoenix Down") && sa.isActivatedAbility()) { // rule 10
            final Card best = CardBehavior.bestForPhoenixDown(ai);
            return best != null && best.getNetPower() <= MOST_POWER && isBeforeDamage(ai) && canConnect(ai) ? Advice.HOLD : Advice.NONE;
        }
        return Advice.NONE;
    }

    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        if (sa.isSpell() && sa.getHostCard().getName().equals(TERRA)) {
            return somethingBetterThanTerra(ai) ? 0 : 90;
        }
        return rockDelaysCommander(ai, sa) ? 85 : 0;
    }

    /** Rule 1. */
    private static boolean somethingBetterThanTerra(final Player ai) {
        if (costOfCommander(ai) < EXPENSIVE_TERRA) {
            return false;
        }
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final boolean canReturn = !CardBehavior.strongOnes(ai).isEmpty();
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> !c.isLand() && c.getCMC() <= mana
                && (CardBehavior.isStrong(c) || canReturn && REANIMATION.contains(c.getName())));
    }

    private static boolean isBeforeDamage(final Player ai) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return ph.isPlayerTurn(ai) && !ph.getPhase().isAfter(PhaseType.COMBAT_DAMAGE);
    }

    /** Rule 2: leaves less than {2} for Terra. */
    private static boolean takesHerMana(final Player ai, final SpellAbility sa) {
        final int cost = cost(sa);
        final int best = isManaRock(sa) || isRemoval(sa) ? bestToReturn(ai) : Math.max(bestToReturn(ai), HOPED_FOR);
        if (cost == 0 || !isBeforeDamage(ai) || 2 * best < cost || !canConnect(ai)) {
            return false;
        }
        final Card host = sa.getHostCard();
        final int ownMana = sa.isActivatedAbility() && sa.getPayCosts().hasTapCost() && !host.getManaAbilities().isEmpty() ? 1 : 0;
        return ComputerUtilMana.getAvailableManaEstimate(ai) - ownMana - cost + (isManaRock(sa) ? 1 : 0) < TRIGGER_COST + herTax(ai);
    }

    /** What it costs her to attack where she connects; nothing once she attacks. */
    private static int herTax(final Player ai) {
        final Combat combat = ai.getGame().getCombat();
        return combat != null && !combat.getAttackers().isEmpty() ? 0 : terras(ai).stream().flatMapToInt(t -> ai.getOpponents().stream()
                .filter(o -> CombatUtil.canAttack(t, o) && !canBlockFlyer(o)).mapToInt(o -> TableAttackBehavior.attackTax(t, o))).min().orElse(0);
    }

    /** Rule 2: this creature would attack with the {2} for Terra, who attacks as well. */
    private static boolean attacksWithHerMana(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        final int tax = TableAttackBehavior.attackTax(attacker, defender);
        if (tax == 0 || attacker.getName().equals(TERRA) || bestToReturn(ai) == 0 || combat == null || terras(ai).stream().noneMatch(combat::isAttacking)) {
            return false;
        }
        final int taxes = combat.getAttackers().stream().mapToInt(c -> TableAttackBehavior.attackTax(c, combat.getDefenderByAttacker(c))).sum();
        return ComputerUtilMana.getAvailableManaEstimate(ai) - taxes - tax < TRIGGER_COST;
    }

    /** Rule 2: does nothing for this combat. */
    private static boolean waits(final Player ai, final SpellAbility sa) {
        final Card host = sa.getHostCard();
        return isBeforeDamage(ai) && !isManaRock(sa) && !isRemoval(sa) && !HELPS_COMBAT.contains(host.getName())
                && !(host.isCreature() && arrivesWithHaste(ai, host)) && canConnect(ai);
    }

    private static boolean arrivesWithHaste(final Player ai, final Card c) {
        return c.hasKeyword(Keyword.HASTE) || CardBehavior.hasMountain(ai)
                && ai.getCardsIn(ZoneType.Graveyard).anyMatch(g -> g.getName().equals("Anger"));
    }

    private static boolean isRemoval(final SpellAbility sa) {
        for (SpellAbility s = sa; s != null; s = s.getSubAbility()) {
            if (s.getApi() == ApiType.Destroy || s.getApi() == ApiType.DestroyAll || s.getApi() == ApiType.SacrificeAll || s.getApi() == ApiType.Sacrifice
                    || (s.getApi() == ApiType.ChangeZone || s.getApi() == ApiType.ChangeZoneAll) && "Battlefield".equals(s.getParam("Origin"))) {
                return !sa.getHostCard().isPermanent();
            }
        }
        return false;
    }

    /** The highest mana value among the creatures Terra can return; 0 without one. */
    private static int bestToReturn(final Player ai) {
        return ai.getCardsIn(ZoneType.Graveyard).stream().filter(TerraBehavior::canReturn).mapToInt(Card::getCMC).max().orElse(0);
    }

    private static boolean canReturn(final Card c) {
        return c.isCreature() && c.getNetPower() <= MOST_POWER && !CardBehavior.isBetterDead(c);
    }

    private static List<Card> terras(final Player ai) {
        return CardLists.filter(ai.getCreaturesInPlay(), c -> c.getName().equals(TERRA));
    }

    private static boolean canConnect(final Player ai) {
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && !combat.getAttackers().isEmpty()) {
            return terras(ai).stream().anyMatch(t -> combat.isAttacking(t) && combat.getDefenderByAttacker(t) instanceof Player
                    && !combat.isBlocked(t));
        }
        return terras(ai).stream().anyMatch(t -> connects(ai, t));
    }

    private static boolean connects(final Player ai, final Card terra) {
        return ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(terra, o) && !canBlockFlyer(o));
    }

    /** Terra only gets flying when combat begins, so she can't be asked who blocks her before that. */
    private static boolean canBlockFlyer(final Player defender) {
        return defender.getCreaturesInPlay().stream()
                .anyMatch(b -> CombatUtil.canBlock(b) && (b.hasKeyword(Keyword.FLYING) || b.hasKeyword(Keyword.REACH)));
    }

    private static boolean canAttackSomeone(final Player ai, final Card c) {
        return ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(c, o));
    }

    private static boolean isManaRock(final SpellAbility sa) {
        return sa.isSpell() && TableSpellBehavior.isManaRock(sa.getHostCard());
    }

    /** Rule 4. */
    private static Advice judgeUnblockable(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai) || !ai.getGame().getPhaseHandler().is(PhaseType.MAIN1)) {
            return Advice.HOLD;
        }
        final boolean isKey = sa.getHostCard().getName().equals(KEY);
        if (isKey && wantsToDiscard(ai, ai.getCardsIn(ZoneType.Hand), null) == null) {
            return Advice.HOLD;
        }
        final Card terra = terras(ai).stream().filter(t -> canAttackSomeone(ai, t) && sa.canTarget(t)
                && !TableAttackBehavior.isNeededAtHome(ai, t, null, SHARE_AT_RISK)).findFirst().orElse(null);
        if (terra != null) {
            return isKey || !canConnect(ai) ? playOn(sa, terra) : Advice.HOLD;
        }
        return playOn(sa, hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), c -> c.getNetCombatDamage() >= BIG_POWER
                && sa.canTarget(c) && canAttackSomeone(ai, c))));
    }

    /** Rule 5. */
    private static Advice judgeBoots(final Player ai, final SpellAbility sa) {
        final Card wearer = sa.getHostCard().getEquipping();
        final Card terra = terras(ai).stream().filter(t -> t.equals(wearer) || sa.canTarget(t)).findFirst().orElse(null);
        if (!isOwnMain(ai) || terra == null) {
            return Advice.NONE;
        }
        if (ai.getGame().getPhaseHandler().is(PhaseType.MAIN1) && (!terra.isSick() || terra.equals(wearer))) {
            final Card big = hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), c -> c.isSick() && c.getNetCombatDamage() >= BIG_POWER
                    && !c.equals(wearer) && sa.canTarget(c)));
            if (big != null && !takesHerMana(ai, sa)) {
                return playOn(sa, big);
            }
        }
        return terra.equals(wearer) || takesHerMana(ai, sa) || isBorrowed(ai, wearer) ? Advice.HOLD : playOn(sa, terra);
    }

    /** Until combat is over. */
    private static boolean isBorrowed(final Player ai, final Card wearer) {
        return wearer != null && wearer.getNetCombatDamage() >= BIG_POWER && wearer.isInPlay() && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1);
    }

    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (name.equals(KEY) && sa.getApi() == ApiType.Draw) { // rule 1
            final int mana = ComputerUtilMana.getAvailableManaEstimate(ai) + 1;
            return isCommanderWaiting(ai) && mana >= costOfCommander(ai) && mana - cost(sa) < costOfCommander(ai)
                    ? Advice.HOLD : Advice.NONE;
        }
        if (name.equals(GOGO) && sa.getApi() == ApiType.Clone) {
            return aimGogo(ai, sa);
        }
        if (!name.equals(TERRA) && !name.equals(GOGO)) {
            return Advice.NONE;
        }
        if (sa.getApi() == ApiType.ImmediateTrigger) { // before paying
            final Card best = bestOnArrival(ai, ai.getCardsIn(ZoneType.Graveyard));
            if (best == null || ratherCasts(ai, best)) {
                return Advice.HOLD;
            }
            // Forge sets mana apart before combat for a spell after it
            AiCardMemory.clearMemorySet(ai, AiCardMemory.MemorySet.HELD_MANA_SOURCES_FOR_MAIN2);
            return Advice.NONE;
        }
        return sa.getApi() == ApiType.ChangeZone && sa.usesTargeting() ? playOn(sa, bestOnArrival(ai, CardUtil.getValidCardsToTarget(sa))) : Advice.NONE;
    }

    /** Rule 11. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (attacker.getController().equals(ai) && attacksWithHerMana(ai, attacker, defender, combat)) {
            return false;
        }
        if (defender instanceof Player player && attacker.getController().equals(ai) && attacker.getName().equals(GOGO) && attacker.isCloned()) { // rule 6
            return !gogoSurvives(attacker, attacker, player) && ai.getOpponents().stream().anyMatch(o -> !o.equals(player) && CombatUtil.canAttack(attacker, o)
                    && gogoSurvives(attacker, attacker, o)) ? Boolean.FALSE : null;
        }
        if (!(defender instanceof Player player) || !attacker.getController().equals(ai) || !attacker.getName().equals(TERRA)
                || !TableAttackBehavior.blockersAgainst(attacker, player).isEmpty()) {
            return null;
        }
        return TableAttackBehavior.isNeededAtHome(ai, attacker, combat, SHARE_AT_RISK) ? null : Boolean.TRUE;
    }

    /** Rule 11. */
    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getName().equals(TERRA) && attacker.getController().equals(ai)
                && !TableAttackBehavior.isNeededAtHome(ai, attacker, combat, SHARE_AT_RISK);
    }

    /** With the land we can still play. */
    private static int manaThisTurn(final Player ai) {
        return ComputerUtilMana.getAvailableManaEstimate(ai) + (ai.getCardsIn(ZoneType.Hand).anyMatch(Card::isLand) ? 1 : 0);
    }

    /** Rule 3. */
    private static boolean ratherCasts(final Player ai, final Card best) {
        final int mana = manaThisTurn(ai);
        return ai.getCardsIn(ZoneType.Hand).stream().filter(c -> !c.isLand() && c.isPermanent()).mapToInt(c -> costNow(ai, c))
                .anyMatch(cost -> cost > 2 * best.getCMC() && cost <= mana && cost > mana - TRIGGER_COST);
    }

    private static int costNow(final Player ai, final Card c) {
        final SpellAbility sa = c.getFirstSpellAbility();
        if (sa == null) {
            return c.getCMC();
        }
        sa.setActivatingPlayer(ai);
        return ComputerUtilMana.calculateManaCost(sa.getPayCosts(), sa, ai, true, 0, false).getConvertedManaCost();
    }

    /** Rule 6. */
    private static Advice aimGogo(final Player ai, final SpellAbility sa) {
        return playOn(sa, CardUtil.getValidCardsToTarget(sa).stream().filter(c -> c.isCreature() && isSafeToCopy(ai, c))
                .filter(c -> ai.getOpponents().stream().anyMatch(o -> gogoSurvives(sa.getHostCard(), c, o)))
                .max(Comparator.<Card>comparingInt(c -> c.getName().equals(TERRA) ? Integer.MAX_VALUE : ComputerUtilCard.evaluateCreature(c))
                        .thenComparingInt(c -> -c.getId())).orElse(null));
    }

    private static boolean isSafeToCopy(final Player ai, final Card c) {
        if (c.isTapped() || c.getNetCombatDamage() <= 0 || TableAttackBehavior.isNeededAtHome(ai, c, null)) {
            return false;
        }
        final boolean bothSurvive = ai.getOpponents().stream().anyMatch(o -> TableAttackBehavior.survives(ai, c, groundBlockers(c, o)));
        return bothSurvive && (!c.getName().equals(TERRA) || ai.getOpponents().stream().anyMatch(o -> !canBlockFlyer(o)));
    }

    /** As a copy of this card, however this player blocks. */
    private static boolean gogoSurvives(final Card gogo, final Card original, final Player defender) {
        final List<Card> blockers = groundBlockers(original, defender);
        final int toughness = original.getCurrentState().getBaseToughness() + gogo.getCounters(CounterEnumType.P1P1);
        final List<Integer> damage = blockers.stream().map(Card::getNetCombatDamage).sorted(Comparator.reverseOrder()).limit(BLOCKERS_TO_EXPECT).collect(Collectors.toList());
        return original.hasKeyword(Keyword.INDESTRUCTIBLE) || blockers.stream().noneMatch(b -> b.hasKeyword(Keyword.DEATHTOUCH))
                && damage.stream().mapToInt(Integer::intValue).sum() < toughness;
    }

    /** Who could block Gogo as a copy of this. */
    private static List<Card> groundBlockers(final Card c, final Player defender) {
        return c.getName().equals(TERRA) ? CardLists.filter(defender.getCreaturesInPlay(), CombatUtil::canBlock) : TableAttackBehavior.blockersAgainst(c, defender);
    }

    /** Rule 7. */
    private static Card bestOnArrival(final Player ai, final Iterable<Card> cards) {
        Card best = null;
        int most = 0;
        for (final Card c : cards) {
            final int value = canReturn(c) ? valueForUs(ai, c) : 0;
            if (value > most) {
                best = c;
                most = value;
            }
        }
        return best;
    }

    private static int valueForUs(final Player ai, final Card c) {
        final int extra = switch (c.getName()) {
        case "Palace Jailer" -> opposingCreatures(ai).stream().filter(o -> !o.hasKeyword(Keyword.HEXPROOF) && !o.hasKeyword(Keyword.SHROUD))
                .mapToInt(ComputerUtilCard::evaluateCreature).max().orElse(0);
        case "Meteor Golem" -> ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(o -> !o.isLand() && o.canBeDestroyed()
                && !o.hasKeyword(Keyword.HEXPROOF) && !o.hasKeyword(Keyword.SHROUD)).mapToInt(TableSpellBehavior::strength).max().orElse(0);
        case "Siegfried, Famed Swordsman" -> 2 * COUNTER_VALUE * (CardLists.count(ai.getCardsIn(ZoneType.Graveyard), Card::isCreature) - 1);
        case "General Leo Cristophe" -> COUNTER_VALUE * (ai.getCreaturesInPlay().size() + 1) + ai.getCardsIn(ZoneType.Graveyard).stream()
                .filter(o -> o.isCreature() && !o.equals(c) && o.getCMC() <= 3 && !CardBehavior.isBetterDead(o))
                .mapToInt(CardBehavior::valueOnArrival).max().orElse(0);
        default -> 0;
        };
        return CardBehavior.valueOnArrival(c) + extra;
    }

    @Override
    protected Card discard(final Player ai, final CardCollectionView options, final SpellAbility sa) {
        return wantsToDiscard(ai, options, sa == null ? null : sa.getHostCard());
    }

    /** Rule 8; null for nothing special. */
    private static Card wantsToDiscard(final Player ai, final CardCollectionView hand, final Card except) {
        final List<Card> cards = CardLists.filter(hand, c -> !c.equals(except) && !c.isCommander());
        final List<Card> creatures = CardLists.filter(cards, Card::isCreature);
        final int lands = ai.getLandsInPlay().size();
        if (canReanimate(ai) && CardBehavior.strongOnes(ai).isEmpty()) {
            final Card big = creatures.stream().filter(c -> CardBehavior.isStrong(c) && c.getNetPower() > MOST_POWER
                    && c.getCMC() > CardBehavior.manaSources(ai) + 1).max(Comparator.comparingInt(CardBehavior::valueOnArrival)).orElse(null);
            if (big != null) {
                return big;
            }
        }
        if (!terras(ai).isEmpty() && bestToReturn(ai) == 0) {
            final Card small = creatures.stream().filter(c -> c.getNetPower() <= MOST_POWER && c.getCMC() >= EXPENSIVE)
                    .max(Comparator.comparingInt(c -> valueForUs(ai, c))).orElse(null);
            if (small != null) {
                return small;
            }
        }
        final List<Card> landsInHand = CardLists.filter(cards, Card::isLand);
        return creatures.stream().filter(c -> c.getName().equals("Anger")).findFirst()
                .orElseGet(() -> lands >= ENOUGH_LANDS || lands >= FEW_LANDS && landsInHand.size() > 1
                        ? landsInHand.stream().max(Comparator.comparing(Card::isBasicLand).thenComparingInt(c -> -c.getId())).orElse(null) : null);
    }

    private static boolean canReanimate(final Player ai) {
        return ai.getCardsIn(List.of(ZoneType.Hand, ZoneType.Battlefield)).anyMatch(c -> REANIMATION.contains(c.getName()));
    }
}
