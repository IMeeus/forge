package forge.ai;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import forge.game.ability.AbilityUtils;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardLists;
import forge.game.card.CardPlayOption;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.cost.CostSacrifice;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** How the AI uses board wipes and removal under the {@link TableBehavior}. */
public final class TableSpellBehavior {
    /** Of the strongest creatures on the table, how many are worth a removal spell, and how good they have to be. */
    private static final int STRONGEST = 3;
    private static final int STRONG_CREATURE = 250;
    private static final int STRONG_MANA_VALUE = 3;
    private static final int FULL_HAND = 7;

    private TableSpellBehavior() {
    }

    /** The rule board-wipes: whether to cast this; null when the rule is off or this is not a plain board wipe. */
    public static Boolean judgeWipe(final Player ai, final SpellAbility sa) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.BOARD_WIPES) || !isWipe(sa)) {
            return null;
        }
        final List<Card> lost = lostTo(ai, sa);
        return isGoodTrade(ai, lost) || savesUs(ai, lost);
    }

    /** A wipe that names other cards or players, such as "each creature that player controls", is left to Forge. */
    private static boolean isWipe(final SpellAbility sa) {
        final String valid = sa.getParamOrDefault("ValidCards", "");
        if (!valid.startsWith("Creature") || valid.contains(",") || valid.contains("Remembered") || valid.contains("Triggered")
                || valid.contains("Targeted") || sa.usesTargeting() || sa.hasParam("ValidPlayers") || sa.costHasManaX()) {
            return false;
        }
        return sa.getApi() == ApiType.DestroyAll || sa.getApi() == ApiType.DamageAll
                || sa.getApi() == ApiType.PumpAll && amount(sa, "NumDef") < 0;
    }

    private static int amount(final SpellAbility sa, final String param) {
        return AbilityUtils.calculateAmount(sa.getHostCard(), sa.getParamOrDefault(param, "0"), sa);
    }

    /** Everyone's creatures that this wipe really removes. */
    static List<Card> lostTo(final Player ai, final SpellAbility sa) {
        final Card source = sa.getHostCard();
        return CardLists.filter(CardLists.getValidCards(ai.getGame().getCardsIn(ZoneType.Battlefield), sa.getParam("ValidCards"), ai, source, sa),
                c -> c.isCreature() && switch (sa.getApi()) {
                    case DestroyAll -> !c.hasKeyword(Keyword.INDESTRUCTIBLE) && c.getCounters(CounterEnumType.SHIELD) == 0;
                    case DamageAll -> !c.hasKeyword(Keyword.INDESTRUCTIBLE)
                            && ComputerUtilCombat.predictDamageTo(c, amount(sa, "NumDmg"), source, false) >= ComputerUtilCombat.getDamageToKill(c, false);
                    default -> c.getNetToughness() <= -amount(sa, "NumDef")
                            || !c.hasKeyword(Keyword.INDESTRUCTIBLE) && ComputerUtilCombat.getDamageToKill(c, false) <= -amount(sa, "NumDef");
                });
    }

    /** The opponents together lose at least three creatures, and at least twice as much as we do. */
    static boolean isGoodTrade(final Player ai, final List<Card> lost) {
        final List<Card> theirs = CardLists.filter(lost, c -> c.getController().isOpponentOf(ai));
        final List<Card> ours = CardLists.filter(lost, c -> c.getController().equals(ai));
        return theirs.size() >= 3 && DeckBehavior.worth(theirs) >= 2 * DeckBehavior.worth(ours);
    }

    /** We would die in this combat or the next one, and not without the creatures that are lost. */
    static boolean savesUs(final Player ai, final List<Card> lost) {
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && !combat.getAttackersOf(ai).isEmpty()) {
            return ComputerUtilCombat.lifeInSeriousDanger(ai, combat)
                    && power(CardLists.filter(combat.getAttackersOf(ai), c -> !lost.contains(c) && !combat.isBlocked(c))) < ai.getLife();
        }
        // the prediction comes last: on a large board it takes seconds
        return ai.getOpponents().stream().allMatch(o -> power(CardLists.filter(o.getCreaturesInPlay(), c -> !lost.contains(c)
                        && ComputerUtilCombat.canAttackNextTurn(c, ai))) < ai.getLife())
                && TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null);
    }

    private static int power(final List<Card> creatures) {
        return creatures.stream().mapToInt(Card::getNetCombatDamage).sum();
    }

    /**
     * The rule own-upkeep: this costs mana and can wait for our main phase. Not waiting: counterspells, and anything while
     * something of ours is under threat. Triggers are not asked: they can't wait.
     */
    static boolean waitsForMain(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        return TableBehavior.has(ai, TableBehavior.Rule.OWN_UPKEEP) && ph.isPlayerTurn(ai) && ph.getPhase().isBefore(PhaseType.MAIN1)
                && (ai.getGame().getStack().isEmpty() || sa.getApi() != ApiType.Counter && ComputerUtil.predictThreatenedObjects(ai, sa).isEmpty())
                && (sa.isSpell() || sa.isActivatedAbility()) && !sa.isManaAbility()
                && !sa.hasParam("ActivationPhases") && DeckBehavior.cost(sa) > 0;
    }

    /**
     * The rule expiring-first: an effect such as that of Light Up the Stage lets us play this card from exile, but not after
     * this turn.
     */
    static boolean expiresNow(final Player ai, final Card c) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.EXPIRING_FIRST) || !c.isInZone(ZoneType.Exile) || !ai.getGame().getPhaseHandler().isPlayerTurn(ai)) {
            return false;
        }
        final List<CardPlayOption> options = c.mayPlay(ai);
        return !options.isEmpty() && options.stream().map(CardPlayOption::getHost).allMatch(effect -> {
            final SpellAbility source = effect.getEffectSourceAbility();
            return source != null && switch (source.getParamOrDefault("Duration", "")) {
            case "" -> true;
            case "UntilTheEndOfYourNextTurn" -> c.getTurnInZone() < ai.getGame().getPhaseHandler().getTurn();
            default -> false;
            };
        });
    }

    /** Of the lands we can play now, only those that we can't play later, if there are any. */
    static CardCollection expiringFirst(final Player ai, final CardCollection lands) {
        final CardCollection expiring = lands == null ? new CardCollection() : CardLists.filter(lands, c -> expiresNow(ai, c));
        return expiring.isEmpty() ? lands : expiring;
    }

    static boolean isManaRockNow(final Player ai, final SpellAbility sa) {
        return TableBehavior.has(ai, TableBehavior.Rule.MANA_ROCKS) && sa.isSpell() && ai.getGame().getPhaseHandler().is(PhaseType.MAIN1, ai)
                && ai.getGame().getStack().isEmpty() && isManaRock(sa.getHostCard());
    }

    /** An artifact that keeps making mana; not a creature, nor one that is used up by it. */
    static boolean isManaRock(final Card c) {
        return c.isArtifact() && !c.isCreature() && !c.isLand() && c.getManaAbilities().stream()
                .anyMatch(m -> m.getPayCosts() != null && m.getPayCosts().hasTapCost() && !m.getPayCosts().hasSpecificCostType(CostSacrifice.class));
    }

    /**
     * The rule save-removal, asked after Forge has chosen a target: false to keep the spell. Moves it to a better target
     * if there is one.
     */
    static boolean removalIsWorthIt(final Player ai, final SpellAbility sa) {
        if (!TableBehavior.has(ai, TableBehavior.Rule.SAVE_REMOVAL) || !isRemoval(sa)) {
            return true;
        }
        final Card target = sa.getTargetCard();
        if (target == null || !target.getController().isOpponentOf(ai) || ai.getCardsIn(ZoneType.Hand).size() >= FULL_HAND
                || matters(ai, target)) {
            return true;
        }
        final Card better = mostImportant(ai, sa);
        if (better == null) {
            return false;
        }
        sa.resetTargets();
        sa.getTargets().add(better);
        return true;
    }

    private static boolean isRemoval(final SpellAbility sa) {
        return sa.isSpell() && !sa.getHostCard().isPermanent() && sa.usesTargeting() && sa.getMaxTargets() == 1
                && (sa.getApi() == ApiType.Destroy || sa.getApi() == ApiType.ChangeZone && "Battlefield".equals(sa.getParam("Origin")));
    }

    /** What this can target and is worth removing, from the player who is the biggest threat; null without any. */
    static Card mostImportant(final Player ai, final SpellAbility sa) {
        return ai.getOpponents().getCardsIn(ZoneType.Battlefield).stream().filter(c -> sa.canTarget(c) && matters(ai, c))
                .max(Comparator.<Card>comparingInt(c -> ComputerUtil.evaluateBoardPosition(ai, c.getController()))
                        .thenComparingInt(TableSpellBehavior::strength).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    static boolean matters(final Player ai, final Card c) {
        return c.isCommander() || isStrong(ai, c) || c.isCreature() && (isDeadly(ai, c) || killsOurCommander(ai, c) || isLastBlocker(ai, c));
    }

    static int strength(final Card c) {
        return c.isCreature() ? ComputerUtilCard.evaluateCreature(c) : 100 + 40 * c.getCMC();
    }

    private static boolean isStrong(final Player ai, final Card c) {
        if (!c.isCreature()) {
            return c.isPlaneswalker() || !c.isLand() && c.getCMC() >= STRONG_MANA_VALUE && c.getManaAbilities().isEmpty();
        }
        return strength(c) >= STRONG_CREATURE && DeckBehavior.opposingCreatures(ai).stream().filter(o -> strength(o) > strength(c)).count() < STRONGEST;
    }

    /** Its controller kills us with it, in this combat or on their next turn, and not without it. */
    private static boolean isDeadly(final Player ai, final Card c) {
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && combat.isAttacking(c, ai)) {
            return ComputerUtilCombat.lifeInSeriousDanger(ai, combat);
        }
        final List<Card> others = CardLists.filter(c.getController().getCreaturesInPlay(), o -> !o.equals(c) && ComputerUtilCombat.canAttackNextTurn(o, ai));
        return power(others) < ai.getLife() && TableAttackBehavior.diesNextTurn(ai, List.of(c.getController()), null);
    }

    private static boolean killsOurCommander(final Player ai, final Card c) {
        final Combat combat = ai.getGame().getCombat();
        if (combat == null || !ai.getGame().getPhaseHandler().is(PhaseType.COMBAT_DECLARE_BLOCKERS)) {
            return false;
        }
        final Set<Card> commanders = ai.getCreaturesInPlay().stream().filter(Card::isCommander).collect(Collectors.toSet());
        return commanders.stream().anyMatch(own -> combat.isAttacking(own) && combat.getBlockers(own).contains(c)
                && ComputerUtilCombat.attackerWouldBeDestroyed(ai, own, combat)
                || combat.isAttacking(c) && combat.getBlockers(c).contains(own) && ComputerUtilCombat.blockerWouldBeDestroyed(ai, own, combat));
    }

    /** The only creature between our attackers and knocking its controller out this turn. */
    private static boolean isLastBlocker(final Player ai, final Card c) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final Player owner = c.getController();
        if (!ph.isPlayerTurn(ai) || !ph.getPhase().isBefore(PhaseType.COMBAT_DECLARE_ATTACKERS)) {
            return false;
        }
        final List<Card> blockers = CardLists.filter(owner.getCreaturesInPlay(), forge.game.combat.CombatUtil::canBlock);
        return blockers.size() == 1 && blockers.contains(c) && ai.getCreaturesInPlay().stream()
                .filter(a -> forge.game.combat.CombatUtil.canAttack(a, owner))
                .mapToInt(a -> ComputerUtilCombat.damageIfUnblocked(a, owner, null, false)).sum() >= owner.getLife();
    }
}
