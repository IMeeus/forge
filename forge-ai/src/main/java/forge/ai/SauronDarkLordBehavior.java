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
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * Sauron, the Dark Lord
 *
 * Every spell of an opponent makes our Army bigger. When the Army hits a player the Ring tempts us, and with Sauron in play we
 * may then trade our hand for four new cards. So: cast Sauron, hit someone with the Army every turn, and use the cards. The big
 * creatures and what comes back from the graveyards finish the game.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * CASTING
 *
 * 1. Sauron goes before other spells and before combat, as soon as there is mana, also after he has died. A mana rock goes first
 *    when there is mana for both, and so does a good board wipe. From 12 mana on he comes last.
 * 2. When the Army is going to attack with Sauron in play, creatures, artifacts and enchantments are cast before combat: what is
 *    left in our hand may be discarded. Cards that draw wait until after it, for the same reason.
 * 3. In the Darkness Bind Them and Fiery Inscription go right after him: they let the Ring tempt us. What we can also pay for goes
 *    before them.
 *    Anger is cast last: we want it in the graveyard.
 *
 * THE RING
 *
 * 4. Trade our hand for four cards when at most three cards in it are of use soon, and ten cards stay in the library. Of use are
 *    spells that cost at most two mana more than we have, and lands up to the seventh.
 * 5. The Army bears the Ring. Without an Army, Forge chooses who attacks best.
 *
 * ATTACKING
 *
 * 6. With Sauron in play the Army attacks when it survives or can't be blocked, unless that costs us half of our life. It attacks
 *    players, never planeswalkers.
 * 7. Who is attacked first: a player we can knock out, one that can't block the Army, one whose commander has dealt us 7 or more
 *    damage, the biggest threat.
 * 8. When everyone can block the Army, Corsairs of Umbar or The Black Gate makes it unblockable, before we cast other spells.
 *    For other creatures Corsairs of Umbar only gets the mana that is left.
 * 9. Other creatures with 5 or more power attack when they survive it and are not needed at home (table behavior keep-defence).
 *
 * OTHER CARDS
 *
 * 10. What to discard first: Anger; a land, with seven or more in play; a big creature, when a card in our hand brings it back.
 * 11. Gandalf comes at the end of the turn before ours, unless Forge needs him earlier.
 * 12. With Chainer, Nightmare Adept, what his ability needs goes before other spells. With mana for its ability, Monstrosity
 *     of the Lake goes right after Sauron, and so does Dream Harvest.
 */

/** Sauron, the Dark Lord. The numbers are those of the rules above. */
final class SauronDarkLordBehavior extends DeckBehavior {
    private static final String SAURON = "Sauron, the Dark Lord";
    private static final String CORSAIRS = "Corsairs of Umbar";
    private static final String GATE = "The Black Gate";
    private static final String GANDALF = "Gandalf, Friend of the Shire";
    private static final Set<String> TEMPTS = Set.of("In the Darkness Bind Them", "Fiery Inscription");
    private static final Set<String> BRINGS_BACK = Set.of("Reanimate", "Extract from Darkness", "Living Death", "Rakdos Joins Up", "Too Greedily, Too Deep");
    /** These wait for their own moment. */
    private static final Set<String> OWN_MOMENT = Set.of(GANDALF, "Hostage Taker", "Stingcaster Mage", "Monstrosity of the Lake", "Rakdos, Lord of Riots");
    private static final int EXPENSIVE_SAURON = 12;
    private static final int MOST_TO_THROW_AWAY = 3;
    private static final int LIBRARY_TO_KEEP = 10;
    private static final int NEW_CARDS = 4;
    private static final int ENOUGH_LANDS = 7;
    private static final int SOON = 2;
    /** The Army stays home rather than lose more than one in this many parts of our life. */
    private static final int SHARE_AT_RISK = 2;
    private static final int BIG_POWER = 5;
    private static final int COMMANDER_DAMAGE_TO_FEAR = 7;

    private static boolean hasSauron(final Player ai) {
        return ai.getCreaturesInPlay().anyMatch(c -> c.getName().equals(SAURON));
    }

    /** Our biggest Army; null without one. */
    private static Card army(final Player ai) {
        return ai.getCreaturesInPlay().stream().filter(SauronDarkLordBehavior::isArmy)
                .max(Comparator.<Card>comparingInt(Card::getNetPower).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    private static boolean isArmy(final Card c) {
        return c.getType().hasSubtype("Army");
    }

    private static boolean isMain(final Player ai, final PhaseType phase) {
        return isOwnMain(ai) && ai.getGame().getPhaseHandler().is(phase);
    }

    // Casting

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        final String name = sa.getHostCard().getName();
        if (sa.isActivatedAbility() && !sa.isManaAbility()) {
            return name.equals(CORSAIRS) && sa.getApi() == ApiType.Effect || name.equals(GATE) && sa.getApi() == ApiType.ChoosePlayer
                    ? helpArmy(ai, sa, name.equals(GATE)) : Advice.NONE;
        }
        if (!sa.isSpell()) {
            return Advice.NONE;
        }
        if (name.equals(SAURON)) { // rule 1
            return isOwnMain(ai) && !hasSauron(ai) ? Advice.PLAY : Advice.HOLD;
        }
        if (name.equals(GANDALF)) { // rule 11
            final PhaseHandler ph = ai.getGame().getPhaseHandler();
            return ph.is(PhaseType.END_OF_TURN) && !ph.isPlayerTurn(ai) && ph.isPlayerNextTurn(ai) && ai.getGame().getStack().isEmpty()
                    ? Advice.PLAY : isOwnMain(ai) ? Advice.HOLD : Advice.NONE;
        }
        return isCastBeforeAttack(ai, sa) ? Advice.PLAY : Advice.NONE;
    }

    /** Rules 2 and 3. */
    private static boolean isCastBeforeAttack(final Player ai, final SpellAbility sa) {
        final Card card = sa.getHostCard();
        if (!isMain(ai, PhaseType.MAIN1) || !hasSauron(ai) || !card.isPermanent() || OWN_MOMENT.contains(card.getName())
                || card.getType().isLegendary() && ai.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(card.getName()))
                || CardBehavior.judgeCard(ai, sa) != Advice.NONE) {
            return false;
        }
        return TEMPTS.contains(card.getName()) || !sa.usesTargeting() && !card.isPlaneswalker() && attacksSoon(ai);
    }

    private static boolean attacksSoon(final Player ai) {
        final Card army = army(ai);
        return army != null && hasSauron(ai) && ai.getOpponents().anyMatch(o -> CombatUtil.canAttack(army, o) && wantsToHit(ai, army, o, null));
    }

    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return 0;
        }
        final String name = sa.getHostCard().getName();
        if (sa.isActivatedAbility() && !sa.isManaAbility()) {
            return name.equals("Chainer, Nightmare Adept") ? 86 : !name.equals(CORSAIRS) && !name.equals(GATE) || sa.isManaAbility() ? 0
                    : needsHelp(ai) ? 75 : -5; // rule 8
        }
        if (!sa.isSpell()) {
            return 0;
        }
        if (name.equals(SAURON)) {
            return costOfCommander(ai) >= EXPENSIVE_SAURON ? -1 : 90;
        }
        if (rockDelaysCommander(ai, sa)) {
            return 85;
        }
        if (sa.getHostCard().isInZone(ZoneType.Graveyard) && sa.getHostCard().isCreature()) { // rule 12
            return 86;
        }
        if (name.equals("Dream Harvest") && isMain(ai, PhaseType.MAIN1)) { // rule 12
            return 88;
        }
        if (name.equals("Monstrosity of the Lake") && CardBehavior.judgeCard(ai, sa) == Advice.PLAY) { // rule 12
            return 87;
        }
        if (name.equals("Anger")) { // rule 3
            return -5;
        }
        if (hasSauron(ai) && isMain(ai, PhaseType.MAIN1)) {
            if (TEMPTS.contains(name)) {
                return 70;
            }
            if (isCastBeforeAttack(ai, sa) && fitsBeforeTempting(ai, sa)) {
                return 72;
            }
        }
        return isCommanderWaiting(ai) && Boolean.TRUE.equals(TableSpellBehavior.judgeWipe(ai, sa)) ? 92 : 0;
    }

    /** Rule 3. */
    private static boolean fitsBeforeTempting(final Player ai, final SpellAbility sa) {
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - cost(sa);
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> TEMPTS.contains(c.getName()) && c.getCMC() <= left);
    }

    // The Ring

    /** Rule 4. */
    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        if (!sa.getHostCard().getName().equals(SAURON) || sa.getApi() != ApiType.Draw) {
            return Advice.NONE;
        }
        return ai.getCardsIn(ZoneType.Library).size() >= LIBRARY_TO_KEEP + NEW_CARDS && useful(ai) <= MOST_TO_THROW_AWAY ? Advice.PLAY : Advice.HOLD;
    }

    private static int useful(final Player ai) {
        final int lands = ai.getLandsInPlay().size();
        final int mana = CardBehavior.manaSources(ai) + SOON;
        final CardCollectionView hand = ai.getCardsIn(ZoneType.Hand);
        return CardLists.count(hand, c -> !c.isLand() && c.getCMC() <= mana)
                + Math.min(CardLists.count(hand, Card::isLand), Math.max(0, ENOUGH_LANDS - lands));
    }

    @Override
    protected GameEntity choose(final Player ai, final SpellAbility sa, final Collection<? extends GameEntity> options) {
        if (sa.getApi() == ApiType.RingTemptsYou) { // rule 5
            final Card army = army(ai);
            return army != null && options.contains(army) ? army : null;
        }
        if (sa.getApi() == ApiType.ChoosePlayer && sa.getHostCard().getName().equals(GATE)) { // rule 8
            final Card army = army(ai);
            return options.stream().filter(Player.class::isInstance).map(Player.class::cast).filter(p -> p.isOpponentOf(ai) && army != null && staysSafe(ai, army, null))
                    .max(Comparator.comparingInt(p -> ComputerUtil.evaluateBoardPosition(ai, p))).orElse(null);
        }
        return null;
    }

    /** Rule 10. */
    @Override
    protected Card discard(final Player ai, final CardCollectionView options, final SpellAbility sa) {
        final Card anger = options.stream().filter(c -> c.getName().equals("Anger")).findFirst().orElse(null);
        if (anger != null) {
            return anger;
        }
        final Card land = ai.getLandsInPlay().size() < ENOUGH_LANDS ? null : options.stream().filter(Card::isLand)
                .max(Comparator.comparing(Card::isBasicLand).thenComparingInt(c -> -c.getId())).orElse(null);
        if (land != null) {
            return land;
        }
        return !ai.getCardsIn(ZoneType.Hand).anyMatch(c -> BRINGS_BACK.contains(c.getName())) ? null : options.stream().filter(CardBehavior::isStrong)
                .max(Comparator.<Card>comparingInt(CardBehavior::valueOnArrival).thenComparingInt(c -> -c.getId())).orElse(null);
    }

    // Attacking

    private static boolean staysSafe(final Player ai, final Card army, final Combat combat) {
        return !TableAttackBehavior.isNeededAtHome(ai, army, combat, SHARE_AT_RISK);
    }

    /** Damage gets through to this player, whatever they do. */
    private static boolean connects(final Card army, final Player defender) {
        final List<Card> blockers = TableAttackBehavior.blockersAgainst(army, defender);
        return blockers.isEmpty() || army.hasKeyword(Keyword.TRAMPLE)
                && blockers.stream().mapToInt(b -> ComputerUtilCombat.getDamageToKill(b, false)).sum() < army.getNetCombatDamage();
    }

    /** Rule 6. */
    private static boolean wantsToHit(final Player ai, final Card army, final Player defender, final Combat combat) {
        return army.getNetCombatDamage() > 0 && (connects(army, defender) || TableAttackBehavior.survives(ai, army, defender)) && staysSafe(ai, army, combat);
    }

    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getController().equals(ai)) {
            return null;
        }
        final boolean hungry = isArmy(attacker) && hasSauron(ai);
        if (!(defender instanceof Player player)) {
            return hungry ? Boolean.FALSE : null;
        }
        if (hungry) {
            return wantsToHit(ai, attacker, player, combat) ? Boolean.TRUE : null;
        }
        return attacker.getNetCombatDamage() >= BIG_POWER && TableAttackBehavior.survives(ai, attacker, player)
                && !TableAttackBehavior.isNeededAtHome(ai, attacker, combat) ? Boolean.TRUE : null; // rule 9
    }

    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getController().equals(ai) && isArmy(attacker) && hasSauron(ai)
                && ai.getOpponents().anyMatch(o -> wantsToHit(ai, attacker, o, combat));
    }

    /** Rule 7. */
    @Override
    protected Player defender(final Player ai) {
        final Card army = army(ai);
        if (army == null || !hasSauron(ai) || !CombatUtil.canAttack(army)) {
            return null;
        }
        return ai.getOpponents().stream().filter(o -> CombatUtil.canAttack(army, o) && wantsToHit(ai, army, o, null))
                .max(Comparator.<Player>comparingInt(o -> canKnockOut(ai, o) ? 1 : 0).thenComparingInt(o -> connects(army, o) ? 1 : 0)
                        .thenComparingInt(o -> hurtBy(ai, o) >= COMMANDER_DAMAGE_TO_FEAR ? 1 : 0)
                        .thenComparingInt(o -> ComputerUtil.evaluateBoardPosition(ai, o))).orElse(null);
    }

    /** When every creature that can block stops one of our hardest hitters. */
    private static boolean canKnockOut(final Player ai, final Player defender) {
        final long blockers = defender.getCreaturesInPlay().stream().filter(CombatUtil::canBlock).count();
        return ai.getCreaturesInPlay().stream().filter(c -> CombatUtil.canAttack(c, defender)).map(Card::getNetCombatDamage)
                .sorted(Comparator.reverseOrder()).skip(blockers).mapToInt(Integer::intValue).sum() >= defender.getLife();
    }

    private static int hurtBy(final Player ai, final Player opponent) {
        return opponent.getCommanders().stream().mapToInt(ai::getCommanderDamage).max().orElse(0);
    }

    /** Rule 8: the Army could attack, but everyone can block it. */
    private static boolean needsHelp(final Player ai) {
        final Card army = army(ai);
        return army != null && hasSauron(ai) && isMain(ai, PhaseType.MAIN1) && CombatUtil.canAttack(army) && staysSafe(ai, army, null)
                && ai.getOpponents().stream().noneMatch(o -> CombatUtil.canAttack(army, o) && connects(army, o));
    }

    /** Rule 8. */
    private static Advice helpArmy(final Player ai, final SpellAbility sa, final boolean gate) {
        final Card army = army(ai);
        if (!hasSauron(ai) || army == null) {
            return Advice.NONE;
        }
        if (!needsHelp(ai)) {
            return gate ? Advice.HOLD : Advice.NONE;
        }
        final int most = ai.getGame().getPlayers().stream().mapToInt(Player::getLife).max().orElse(0);
        if (gate && ai.getOpponents().stream().noneMatch(o -> o.getLife() == most)) {
            return Advice.HOLD;
        }
        for (SpellAbility part = sa; part != null; part = part.getSubAbility()) {
            if (part.usesTargeting()) {
                return part.canTarget(army) ? playOn(part, army) : Advice.HOLD;
            }
        }
        return Advice.HOLD;
    }
}
