package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import forge.game.GameEntity;
import forge.game.ability.AbilityUtils;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** Nelly Borca, Impulsive Accuser. The numbers are those of the rules in alex-pod/plans/nelly-borca.md. */
final class PodPlanNelly extends PodPlan {
    private static final String NELLY = "Nelly Borca, Impulsive Accuser";
    /** Cards that go on a creature to goad it, or to keep it from attacking us. */
    private static final Set<String> GOAD_ONE = Set.of("Martial Impetus", "Shiny Impetus", "Redemption Arc", "Vow of Duty",
            "Vow of Lightning", "Bloodthirsty Blade", "Spectacular Showdown");
    private static final Set<String> ALWAYS_ON_OPPONENTS = Set.of("Vow of Duty", "Vow of Lightning", "Redemption Arc");
    private static final Set<String> USELESS_AGAINST_ONE = Set.of("Disrupt Decorum", "Spectacular Showdown", "Immortal Obligation");
    private static final Set<String> TRICKS = Set.of("Deflecting Palm", "Comeuppance", "Take the Bait", "Selfless Squire",
            "Gideon's Sacrifice");
    private static final Set<String> LIKES_DAMAGE = Set.of("Brash Taunter", "Boros Reckoner");
    private static final int MANA_TO_HOLD_TRICKS = 6;

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        final boolean oneLeft = ai.getOpponents().size() < 2;
        if (sa.isSpell() && name.equals(NELLY)) { // rule 2
            final PhaseHandler ph = ai.getGame().getPhaseHandler();
            return ph.isPlayerTurn(ai) && ph.getPhase().isMain() && ai.getGame().getStack().isEmpty() ? Advice.PLAY : Advice.NONE;
        }
        if (sa.isSpell() && TRICKS.contains(name)) {
            return judgeTrick(ai, sa, name, oneLeft);
        }
        if (sa.isSpell() && name.equals("Ancient Stone Idol")) { // rule 10
            final PhaseHandler ph = ai.getGame().getPhaseHandler();
            return !ph.isPlayerTurn(ai) && ph.inCombat() && !ai.getGame().getCombat().getAttackers().isEmpty()
                    ? Advice.PLAY : Advice.HOLD;
        }
        if (oneLeft && sa.isSpell() && USELESS_AGAINST_ONE.contains(name)) { // rule 5
            return Advice.HOLD;
        }
        if (GOAD_ONE.contains(name) && (sa.isSpell() && !sa.getHostCard().isEquipment() || sa.getApi() == ApiType.Attach)) {
            return judgeGoad(ai, sa, name, oneLeft);
        }
        if (name.equals("Disrupt Decorum")) { // rule 3
            final List<Card> creatures = opposingCreatures(ai);
            return creatures.size() >= 2 && creatures.stream().mapToInt(Card::getNetCombatDamage).sum() >= 5
                    ? Advice.PLAY : Advice.HOLD;
        }
        if (name.equals("Rogue's Passage") && sa.usesTargeting()) { // rule 13
            return oneLeft || canFinishUnblocked(ai) ? Advice.NONE : Advice.HOLD;
        }
        return keepManaForTrick(ai, sa);
    }

    /** Rules 1, 4 and 5. */
    private static Advice judgeGoad(final Player ai, final SpellAbility sa, final String name, final boolean oneLeft) {
        if (!sa.usesTargeting()) {
            return opposingCreatures(ai).size() >= 4 ? Advice.PLAY : Advice.HOLD;
        }
        if (oneLeft && !ALWAYS_ON_OPPONENTS.contains(name)) {
            return Advice.NONE;
        }
        final Card host = sa.getHostCard();
        if (host.isAttachedToEntity() && host.getEntityAttachedTo() instanceof Card now && now.getController().isOpponentOf(ai)) {
            return Advice.HOLD; // the Blade is where it should be
        }
        return playOn(sa, bestToGoad(ai, sa, oneLeft));
    }

    private static Card bestToGoad(final Player ai, final SpellAbility sa, final boolean oneLeft) {
        final List<Card> able = CardLists.filter(opposingCreatures(ai), c -> sa.canTarget(c)
                && (oneLeft || c.getNetCombatDamage() > 0 && canAttackAnotherThan(ai, c)));
        final List<Card> fresh = CardLists.filter(able, c -> !c.isGoadedBy(ai) && !c.isSuspected());
        return hardestHitter(fresh.isEmpty() ? able : fresh);
    }

    /** Rule 2. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isSpell() && name.equals(NELLY)) {
            return 2;
        }
        return isGoadEffect(name) && ai.getOpponents().size() > 1 ? 1 : 0;
    }

    private static boolean isGoadEffect(final String name) {
        return GOAD_ONE.contains(name) || name.equals("Disrupt Decorum") || name.equals("Hot Pursuit");
    }

    /** Rules 7 and 12. */
    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        if (!sa.usesTargeting()) {
            return Advice.NONE;
        }
        final String name = sa.getHostCard().getName();
        final Combat combat = ai.getGame().getCombat();
        Card target = null;
        if (sa.getApi() == ApiType.AlterAttribute && (name.equals(NELLY) || name.equals("Hot Pursuit"))) {
            if (combat != null && combat.isAttacking(sa.getHostCard())) {
                final Card nelly = sa.getHostCard();
                final List<Card> blockers = blockersAgainst(nelly, combat.getDefenderPlayerByAttacker(nelly));
                if (!survives(ai, nelly, blockers)) {
                    target = hardestHitter(CardLists.filter(blockers, sa::canTarget));
                }
            }
            if (target == null) {
                target = bestToGoad(ai, sa, ai.getOpponents().size() < 2);
            }
            if (target == null) {
                target = hardestHitter(CardLists.filter(opposingCreatures(ai), sa::canTarget));
            }
            if (target == null) { // she has to suspect something: our least valuable creature
                target = ComputerUtilCard.getWorstCreatureAI(CardLists.filter(ai.getCreaturesInPlay(), sa::canTarget));
            }
        } else if (name.equals("Duelist's Heritage") && combat != null) {
            target = hardestHitter(CardLists.filter(combat.getAttackers(), c -> sa.canTarget(c)
                    && !ai.equals(combat.getDefenderPlayerByAttacker(c))));
            return playOn(sa, target);
        }
        return target == null ? Advice.NONE : playOn(sa, target);
    }

    private static List<Card> blockersAgainst(final Card attacker, final Player defender) {
        return CardLists.filter(defender.getCreaturesInPlay(), b -> CombatUtil.canBlock(b) && CombatUtil.canBlock(attacker, b));
    }

    /** Rule 6. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getName().equals(NELLY) || !(defender instanceof Player player)) {
            return null;
        }
        final List<Card> blockers = new ArrayList<>(blockersAgainst(attacker, player));
        if (survives(ai, attacker, blockers)) {
            return true;
        }
        blockers.remove(hardestHitter(blockers));
        return survives(ai, attacker, blockers);
    }

    /** Rules 8 and 9. */
    private static Advice judgeTrick(final Player ai, final SpellAbility sa, final String name, final boolean oneLeft) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        final Combat combat = ai.getGame().getCombat();
        if (!ai.getGame().getStack().isEmpty()) {
            // Forge judges whether the damage is aimed at us
            return name.equals("Deflecting Palm") && damageOnStack(ai) >= Math.min(5, ai.getLife()) ? Advice.NONE : Advice.HOLD;
        }
        if (ph.isPlayerTurn(ai) || combat == null || !ph.is(PhaseType.COMBAT_DECLARE_BLOCKERS) || castThisTurn(ai, TRICKS)) {
            return Advice.HOLD;
        }
        final List<Card> unblocked = CardLists.filter(combat.getAttackersOf(ai), combat::isUnblocked);
        final Card biggest = unblocked.stream().max(Comparator.comparingInt(c -> hit(c, ai, combat))).orElse(null);
        if (biggest == null) {
            return Advice.HOLD;
        }
        final int most = hit(biggest, ai, combat);
        final int total = unblocked.stream().mapToInt(c -> hit(c, ai, combat)).sum();
        final boolean lethal = ComputerUtilCombat.lifeInSeriousDanger(ai, combat);
        final boolean worthIt = switch (name) {
            case "Deflecting Palm" -> lethal && total - most < ai.getLife() || most >= 5
                    || most >= biggest.getController().getLife();
            case "Comeuppance" -> lethal || biggest.getNetPower() >= 5 && most >= ComputerUtilCombat.getDamageToKill(biggest, false)
                    && !biggest.hasKeyword(Keyword.INDESTRUCTIBLE);
            case "Take the Bait" -> lethal || !oneLeft && unblocked.size() >= 2 && total >= 6;
            case "Selfless Squire" -> lethal || total >= 6;
            default -> lethal && !ai.getCreaturesInPlay().isEmpty() || total >= 5 && likesDamage(ai.getCreaturesInPlay()) != null;
        };
        return worthIt ? Advice.PLAY : Advice.HOLD;
    }

    private static int damageOnStack(final Player ai) {
        final SpellAbility top = ai.getGame().getStack().peekAbility();
        return top.hasParam("NumDmg") ? AbilityUtils.calculateAmount(top.getHostCard(), top.getParam("NumDmg"), top) : 0;
    }

    private static int hit(final Card attacker, final Player ai, final Combat combat) {
        return ComputerUtilCombat.damageIfUnblocked(attacker, ai, combat, false);
    }

    private static Card likesDamage(final Collection<? extends GameEntity> cards) {
        return (Card) cards.stream().filter(c -> c instanceof Card card && LIKES_DAMAGE.contains(card.getName())).findFirst().orElse(null);
    }

    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        final String name = sa.getHostCard().getName();
        final Combat combat = ai.getGame().getCombat();
        if (name.equals("Gideon's Sacrifice")) { // rule 9
            return likesDamage(options);
        }
        if (name.equals("Deflecting Palm") && ai.getGame().getStack().isEmpty() && combat != null) {
            return options.stream().filter(c -> c instanceof Card card && combat.isAttacking(card, ai) && combat.isUnblocked(card))
                    .max(Comparator.comparingInt(c -> hit((Card) c, ai, combat))).orElse(null);
        }
        return null;
    }

    /** Rule 11. */
    private static Advice keepManaForTrick(final Player ai, final SpellAbility sa) {
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!ph.isPlayerTurn(ai) || sa.isManaAbility() || sa.isLandAbility() || sa.getPayCosts() == null
                || sa.getHostCard().getName().equals(NELLY) || isGoadEffect(sa.getHostCard().getName())) {
            return Advice.NONE;
        }
        final int trick = cheapestTrick(ai.getCardsIn(ZoneType.Hand));
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final int cost = sa.getPayCosts().getTotalMana().getCMC();
        return trick > 0 && cost > 0 && mana >= MANA_TO_HOLD_TRICKS && mana - cost < trick ? Advice.HOLD : Advice.NONE;
    }

    private static int cheapestTrick(final CardCollectionView hand) {
        return hand.stream().filter(c -> TRICKS.contains(c.getName())).mapToInt(Card::getCMC).min().orElse(0);
    }

    private static boolean canFinishUnblocked(final Player ai) {
        final Card biggest = hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), CombatUtil::canAttack));
        return biggest != null && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(biggest, o)
                && ComputerUtilCombat.damageIfUnblocked(biggest, o, null, false) >= o.getLife());
    }
}
