package forge.ai;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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

/*
 * Nelly Borca, Impulsive Accuser
 *
 * Make the others fight each other, draw cards from it, and strike when one opponent is left.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the
 * table behavior decide, and after that Forge.
 *
 * GOADING
 *
 * 1. While two or more opponents are left, effects that goad or tie down a creature go on an opponent's creature,
 *    never on our own: Martial Impetus, Shiny Impetus, Redemption Arc, Vow of Duty, Vow of Lightning, Bloodthirsty
 *    Blade, Spectacular Showdown, Hot Pursuit. Pick the creature that hits hardest and can attack someone else.
 * 2. Cast Nelly first, before combat, then goad effects, then everything else.
 * 3. Disrupt Decorum: when the opponents together have at least two creatures and 5 power.
 * 4. Spectacular Showdown for its overload cost: when the opponents together have at least four creatures.
 * 5. With one opponent left a goaded creature attacks us. Then keep Disrupt Decorum, Spectacular Showdown, Fast Forward and
 *    Immortal Obligation in hand. The Vows and Redemption Arc still go on the opponent's best creature. Martial Impetus goes
 *    on a creature of ours that survives attacking them every turn, or stays in hand; Bloodthirsty Blade stays where it is.
 *
 * NELLY'S ATTACK
 *
 * 6. Nelly attacks when she survives it, counting that she takes the best blocker out by suspecting it. Otherwise
 *    she stays home.
 * 7. She suspects the strongest creature that could block her if that blocker could hurt her. Otherwise the
 *    hardest hitter of all opponents that is not suspected yet. One of our own only when the opponents have no
 *    creatures at all, and then the least valuable one. When our attack knocks a player out with one blocker less, she
 *    suspects the best of those blockers.
 *
 * TRICKS
 *
 * 8. Keep Deflecting Palm, Comeuppance, Take the Bait, Selfless Squire and Gideon's Sacrifice for an opponent's
 *    attack on us, and use one per combat:
 *    - always when the attack would kill us, or leave us 5 life or less;
 *    - Comeuppance also when it kills an unblocked attacker with 5 or more power;
 *    - Take the Bait also when at least two creatures attack for 6 or more, while two or more opponents are left;
 *    - Deflecting Palm also against 5 or more damage from one creature, or when it kills the attacking player.
 *      Outside combat only against a spell or ability that deals us 5 or more, or would kill us;
 *    - Selfless Squire also against 6 or more damage.
 * 9. Gideon's Sacrifice goes on Brash Taunter or Boros Reckoner if we have one, and is then also worth it against
 *    5 or more damage.
 * 10. Ancient Stone Idol: only during an opponent's combat, when attackers make it cheap.
 * 11. With six or more mana, keep enough open for the cheapest trick in hand, except to cast Nelly, goad
 *     effects, or a board wipe that is worth it. On the turns of the others nothing else takes the mana for that trick.
 *     A goad effect that stays on a creature waits when such a wipe can be cast this turn. With less mana too, when we could die next
 *     turn. Gideon's Sacrifice doesn't count without a creature of ours, and with none in play a creature goes first.
 *
 * OTHER CARDS
 *
 * 12. Duelist's Heritage: on our own turn for our hardest hitter; on another turn for the hardest hitter that
 *     attacks someone else, never for one that attacks us.
 * 13. Rogue's Passage: keep it for the finish, when one opponent is left or our strongest creature kills with it.
 * 14. Other creatures attack only when they are not needed as blockers. This is Forge's careful way of attacking,
 *     from the "politics" style.
 * 15. Ghostly Prison, Windborn Muse and Rite of the Raging Storm make attacking us unattractive: before combat, after Nelly and
 *     the goad effects, and before everything else.
 */

/** Nelly Borca, Impulsive Accuser. The numbers are those of the rules above. */
final class NellyBehavior extends DeckBehavior {
    private static final String NELLY = "Nelly Borca, Impulsive Accuser";
    /** Cards that go on a creature to goad it, or to keep it from attacking us. */
    private static final Set<String> GOAD_ONE = Set.of("Martial Impetus", "Shiny Impetus", "Redemption Arc", "Vow of Duty",
            "Vow of Lightning", "Bloodthirsty Blade", "Spectacular Showdown");
    private static final Set<String> ALWAYS_ON_OPPONENTS = Set.of("Vow of Duty", "Vow of Lightning", "Redemption Arc");
    private static final Set<String> USELESS_AGAINST_ONE = Set.of("Disrupt Decorum", "Spectacular Showdown", "Fast Forward", "Immortal Obligation");
    private static final Set<String> TRICKS = Set.of("Deflecting Palm", "Comeuppance", "Take the Bait", "Selfless Squire",
            "Gideon's Sacrifice");
    private static final Set<String> LIKES_DAMAGE = Set.of("Brash Taunter", "Boros Reckoner");
    private static final Set<String> KEEPS_THEM_AWAY = Set.of("Ghostly Prison", "Windborn Muse", "Rite of the Raging Storm");
    private static final int MANA_TO_HOLD_TRICKS = 6;
    private static final int LOW_LIFE = 5;

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        final boolean oneLeft = ai.getOpponents().size() < 2;
        if (sa.isSpell() && name.equals(NELLY)) { // rule 2
            return isOwnMain(ai) ? Advice.PLAY : Advice.NONE;
        }
        if (sa.isSpell() && KEEPS_THEM_AWAY.contains(name)) { // rule 15
            return isOwnMain(ai) ? Advice.PLAY : Advice.HOLD;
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
        if (GOAD_ONE.contains(name) && !name.equals("Shiny Impetus") && (sa.isSpell() && !sa.getHostCard().isEquipment() || sa.getApi() == ApiType.Attach)) {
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
        final Card host = sa.getHostCard();
        if (oneLeft && !ALWAYS_ON_OPPONENTS.contains(name)) { // rule 5
            final Player last = ai.getOpponents().getFirst();
            return host.isEquipment() || !isOwnMain(ai) ? Advice.HOLD : playOn(sa, hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), c -> sa.canTarget(c)
                    && c.getNetCombatDamage() > 0 && TableAttackBehavior.survives(ai, c, last))));
        }
        if (!host.isEquipment() && TableSpellBehavior.wipeIsComing(ai)) { // rule 11
            return Advice.HOLD;
        }
        if (host.isAttachedToEntity() && host.getEntityAttachedTo() instanceof Card now && now.getController().isOpponentOf(ai)) {
            return Advice.HOLD; // the Blade is where it should be
        }
        return playOn(sa, CardBehavior.bestToGoad(ai, sa, oneLeft));
    }

    /** Rule 2. */
    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isSpell() && name.equals(NELLY)) {
            return 3;
        }
        return isGoadEffect(name) && ai.getOpponents().size() > 1 ? 2 : sa.isSpell() && KEEPS_THEM_AWAY.contains(name) ? 1 : 0;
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
                final List<Card> blockers = TableAttackBehavior.blockersAgainst(nelly, combat.getDefenderPlayerByAttacker(nelly));
                if (!TableAttackBehavior.survives(ai, nelly, blockers) || opensTheWay(ai, combat, combat.getDefenderPlayerByAttacker(nelly))) {
                    target = hardestHitter(CardLists.filter(blockers, sa::canTarget));
                }
            }
            if (target == null) {
                target = CardBehavior.bestToGoad(ai, sa, ai.getOpponents().size() < 2);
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

    /** Rule 7: this attack knocks the player out when one creature less can block. */
    private static boolean opensTheWay(final Player ai, final Combat combat, final Player defender) {
        final int blockers = CardLists.count(defender.getCreaturesInPlay(), CombatUtil::canBlock);
        final List<Integer> hits = combat.getAttackersOf(defender).stream().map(DeckBehavior::damage).sorted(Comparator.reverseOrder()).collect(Collectors.toList());
        return blockers > 0 && hits.stream().skip(blockers).mapToInt(i -> i).sum() < CardBehavior.lifeToTake(ai, defender)
                && hits.stream().skip(blockers - 1).mapToInt(i -> i).sum() >= CardBehavior.lifeToTake(ai, defender);
    }

    /** Rule 6. */
    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getName().equals(NELLY) || !(defender instanceof Player player)) {
            return null;
        }
        final List<Card> blockers = new ArrayList<>(TableAttackBehavior.blockersAgainst(attacker, player));
        if (TableAttackBehavior.survives(ai, attacker, blockers)) {
            return true;
        }
        blockers.remove(hardestHitter(blockers));
        return TableAttackBehavior.survives(ai, attacker, blockers);
    }

    /** Rule 7. */
    @Override
    protected int blockersTakenOut(final Player ai, final Player defender, final Collection<Card> attackers) {
        return attackers.stream().anyMatch(c -> c.getName().equals(NELLY) && CombatUtil.canAttack(c, defender)
                && Boolean.TRUE.equals(attacks(ai, c, defender, null))) ? 1 : 0;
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
        final boolean lethal = ComputerUtilCombat.lifeInSeriousDanger(ai, combat) || ComputerUtilCombat.lifeThatWouldRemain(ai, combat) <= LOW_LIFE;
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
        final boolean ourTurn = ai.getGame().getPhaseHandler().isPlayerTurn(ai);
        if (sa.isManaAbility() || sa.isLandAbility() || !sa.isSpell() && !sa.isActivatedAbility() || sa.getPayCosts() == null
                || sa.getHostCard().getName().equals(NELLY) || isGoadEffect(sa.getHostCard().getName())) {
            return Advice.NONE;
        }
        final boolean alone = ai.getCreaturesInPlay().isEmpty();
        final int trick = cheapestTrick(ai.getCardsIn(ZoneType.Hand), alone);
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        final int cost = sa.getPayCosts().getTotalMana().getCMC();
        if (trick == 0 || cost == 0 || mana < trick || mana - cost >= trick) {
            return Advice.NONE;
        }
        // the prediction comes last: on a large board it takes seconds
        final boolean inDanger = ourTurn && (alone || mana < MANA_TO_HOLD_TRICKS) && TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null);
        if (ourTurn && !inDanger && (mana < MANA_TO_HOLD_TRICKS || alone && sa.isSpell() && sa.getHostCard().isCreature())) {
            return Advice.NONE;
        }
        return sa.isSpell() && Boolean.TRUE.equals(TableSpellBehavior.judgeWipe(ai, sa)) ? Advice.NONE : Advice.HOLD;
    }

    private static int cheapestTrick(final CardCollectionView hand, final boolean alone) {
        return hand.stream().filter(c -> TRICKS.contains(c.getName()) && !(alone && c.getName().equals("Gideon's Sacrifice"))).mapToInt(Card::getCMC).min().orElse(0);
    }

    private static boolean canFinishUnblocked(final Player ai) {
        final Card biggest = hardestHitter(CardLists.filter(ai.getCreaturesInPlay(), CombatUtil::canAttack));
        return biggest != null && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(biggest, o)
                && ComputerUtilCombat.damageIfUnblocked(biggest, o, null, false) >= o.getLife());
    }
}
