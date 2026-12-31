package forge.ai;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import forge.game.GameEntity;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CardCollectionView;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/*
 * King T'Challa, who becomes Black Panther
 *
 * One attacker who can't be hurt: Black Panther strikes twice and takes no damage. With equipment he knocks players out in a
 * few hits. The Allies are the backup, and join when it is safe.
 *
 * To change how the deck plays, change these rules first, then the code and its tests. Whatever is not here, the card and
 * table behavior decide, and after that Forge.
 *
 * T'CHALLA
 *
 * "T'Challa" is the creature in play, on either side of the card.
 *
 * 1. Equipment goes on T'Challa, also what attaches itself when it enters, and stays there. Before combat and before our
 *    creatures when he can attack this turn, otherwise after combat. On another creature only when he is not in play, and not with the
 *    mana for a creature that we can cast; then Forge decides. While the King can become Black Panther this turn, equipment doesn't take that mana.
 * 2. The King becomes Black Panther before combat, before we spend mana on anything else but a board wipe that is worth it.
 * 3. Black Panther attacks every turn he can, also when Forge or the table behavior keep-defence would keep him home. Not when
 *    an opponent could then kill us next turn, and could not with him at home, unless he knocks a player out.
 * 5. Cast T'Challa in our main phase before any other spell but a mana rock, also again after he has died: as Black Panther when we have the
 *    mana for that, otherwise as the King. A mana rock that would take his mana waits.
 * 6. Equipment is the last thing to discard: first a land with six in play, a mana rock with six sources of mana, and what costs at least three
 *    more than we have; then what costs least.
 *
 * THE ALLIES
 *
 * 4. An Ally attacks a player only when it survives however they block. A knockout is up to the table behavior.
 */

/** King T'Challa. The numbers are those of the rules above. */
final class BlackPantherBehavior extends DeckBehavior {
    private static final String KING = "King T'Challa";
    private static final String PANTHER = "Black Panther, Hope Enduring";
    private static final int COST_OF_CHANGING = 6;
    private static final int CHANGE_PRIORITY = 40;
    private static final int EQUIP_PRIORITY = 30;
    private static final int PANTHER_PRIORITY = 46;
    private static final int KING_PRIORITY = 45;
    /** After him. */
    private static final int LATE_ROCK_PRIORITY = 44;
    private static final int ENOUGH = 6;
    private static final int SOON = 2;

    private static boolean isTChalla(final Card c) {
        return c.getName().equals(KING) || c.getName().equals(PANTHER);
    }

    private static Card tChalla(final Player ai) {
        return ai.getCreaturesInPlay().stream().filter(BlackPantherBehavior::isTChalla).findFirst().orElse(null);
    }

    private static boolean isChange(final SpellAbility sa) {
        return sa.isActivatedAbility() && sa.getApi() == ApiType.SetState && sa.getHostCard().getName().equals(KING);
    }

    private static boolean canAttack(final Player ai, final Card c) {
        return CombatUtil.canAttack(c) && ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(c, o));
    }

    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        if (isChange(sa)) { // rule 2
            return isOwnMain(ai) && (ai.getGame().getPhaseHandler().is(PhaseType.MAIN2) || canAttack(ai, sa.getHostCard())) ? Advice.PLAY : Advice.NONE;
        }
        if (sa.isSpell() && isTChalla(sa.getHostCard()) && isOwnMain(ai)) { // rule 5
            return Advice.PLAY;
        }
        return sa.isEquip() ? judgeEquip(ai, sa) : Advice.NONE;
    }

    /** Whether this casts him on his other side; the card itself may still show the King. */
    private static boolean isPantherSide(final SpellAbility sa) {
        return sa.getHostCard().getName().equals(PANTHER) || sa.getCardState() != null && sa.getCardState().getName().equals(PANTHER);
    }

    /** Rule 6. */
    @Override
    protected Card discard(final Player ai, final CardCollectionView options, final SpellAbility sa) {
        final List<Card> able = CardLists.filter(options, c -> !c.isEquipment() && !c.isCommander());
        final int mana = CardBehavior.manaSources(ai);
        final Predicate<Card> isRock = TableSpellBehavior::isManaRock;
        final Card useless = able.stream().filter(c -> c.isLand() && ai.getLandsInPlay().size() >= ENOUGH).findFirst()
                .or(() -> able.stream().filter(c -> isRock.test(c) && mana >= ENOUGH).findFirst())
                .or(() -> able.stream().filter(c -> c.getCMC() > mana + SOON).max(Comparator.comparingInt(c -> c.getCMC()))).orElse(null);
        return useless != null ? useless : able.stream().filter(c -> !c.isLand()).min(Comparator.<Card>comparingInt(c -> c.getCMC()).thenComparingInt(Card::getId)).orElse(null);
    }

    /** Rule 1. */
    private static Advice judgeEquip(final Player ai, final SpellAbility sa) {
        final Card tChalla = tChalla(ai);
        if (tChalla == null) {
            return isOwnMain(ai) && takesManaOfCreature(ai, sa) ? Advice.HOLD : Advice.NONE;
        }
        if (!isOwnMain(ai) || tChalla.equals(sa.getHostCard().getEquipping()) || !sa.canTarget(tChalla)
                || !ai.getGame().getPhaseHandler().is(PhaseType.MAIN2) && !canAttack(ai, tChalla) || takesManaForChanging(ai, sa, tChalla)) {
            return Advice.HOLD;
        }
        // the dearer way to equip, such as {7} for Blackblade Reforged
        return sa.getHostCard().getSpellAbilities().stream().anyMatch(s -> s.isEquip() && cost(s) < cost(sa) && canCarryFor(ai, s, tChalla))
                ? Advice.HOLD : playOn(sa, tChalla);
    }

    private static boolean takesManaOfCreature(final Player ai, final SpellAbility sa) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return ai.getCardsIn(ZoneType.Hand).anyMatch(c -> {
            if (!c.isCreature() || c.getCMC() > mana || mana - cost(sa) >= c.getCMC()) {
                return false;
            }
            final SpellAbility spell = c.getFirstSpellAbility();
            spell.setActivatingPlayer(ai);
            return ComputerUtilMana.canPayManaCost(spell, ai, 0, false);
        });
    }

    private static boolean canCarryFor(final Player ai, final SpellAbility equip, final Card c) {
        equip.setActivatingPlayer(ai);
        return equip.canTarget(c);
    }

    private static boolean takesManaForChanging(final Player ai, final SpellAbility sa, final Card tChalla) {
        final int mana = ComputerUtilMana.getAvailableManaEstimate(ai);
        return tChalla.getName().equals(KING) && mana >= COST_OF_CHANGING && mana - cost(sa) < COST_OF_CHANGING;
    }

    @Override
    protected int priority(final Player ai, final SpellAbility sa) {
        if (!isOwnMain(ai)) {
            return 0;
        }
        if (sa.isSpell() && isTChalla(sa.getHostCard())) {
            return isPantherSide(sa) ? PANTHER_PRIORITY : KING_PRIORITY;
        }
        if (rockDelaysCommander(ai, sa)) {
            return LATE_ROCK_PRIORITY;
        }
        return isChange(sa) ? CHANGE_PRIORITY : sa.isEquip() && tChalla(ai) != null ? EQUIP_PRIORITY : 0;
    }

    /** Rule 1. */
    @Override
    protected Advice aimTrigger(final Player ai, final SpellAbility sa) {
        final Card tChalla = sa.getApi() == ApiType.Attach && sa.getHostCard().isEquipment() && sa.usesTargeting() ? tChalla(ai) : null;
        return tChalla != null && sa.canTarget(tChalla) ? playOn(sa, tChalla) : Advice.NONE;
    }

    @Override
    protected Boolean attacks(final Player ai, final Card attacker, final GameEntity defender, final Combat combat) {
        if (!attacker.getController().equals(ai) || !(defender instanceof Player player)) {
            return null;
        }
        if (attacker.getName().equals(PANTHER)) { // rule 3
            return !TableAttackBehavior.finishes(attacker, player) && leavesUsDead(ai, attacker, combat) ? null : Boolean.TRUE;
        }
        return attacker.getType().hasSubtype("Ally") && !TableAttackBehavior.survives(ai, attacker, player)
                && !TableAttackBehavior.finishes(attacker, player) ? Boolean.FALSE : null; // rule 4
    }

    /** Rule 3. */
    @Override
    protected boolean leavesHome(final Player ai, final Card attacker, final Combat combat) {
        return attacker.getName().equals(PANTHER) && attacker.getController().equals(ai) && (!leavesUsDead(ai, attacker, combat)
                || ai.getOpponents().stream().anyMatch(o -> CombatUtil.canAttack(attacker, o) && TableAttackBehavior.finishes(attacker, o)));
    }

    private static boolean leavesUsDead(final Player ai, final Card attacker, final Combat combat) {
        final CardCollection away = new CardCollection(attacker);
        if (combat != null) {
            away.addAll(combat.getAttackers());
        }
        away.removeIf(c -> c.hasKeyword(Keyword.VIGILANCE));
        return TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), away) && !TableAttackBehavior.diesNextTurn(ai, ai.getOpponents(), null);
    }
}
