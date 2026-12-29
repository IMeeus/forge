package forge.ai;

import java.util.List;

import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.combat.Combat;
import forge.game.combat.CombatUtil;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseHandler;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** Terra, Herald of Hope. The numbers are those of the rules in alex-pod/strats/terra.md. */
final class TerraStrat extends DeckStrat {
    private static final String TERRA = "Terra, Herald of Hope";
    private static final int TRIGGER_COST = 2;
    private static final int MOST_POWER = 3;

    /** Rules 1 and 2. */
    @Override
    protected Advice judge(final Player ai, final SpellAbility sa) {
        if (!sa.isSpell() && !sa.isActivatedAbility() || sa.isManaAbility() || sa.isLandAbility() || sa.getPayCosts() == null) {
            return Advice.NONE;
        }
        final PhaseHandler ph = ai.getGame().getPhaseHandler();
        if (!ph.isPlayerTurn(ai) || ph.getPhase().isAfter(PhaseType.COMBAT_DAMAGE)) {
            return Advice.NONE;
        }
        final int cost = sa.getPayCosts().getTotalMana().getCMC();
        if (cost == 0 || 2 * bestToReturn(ai) < cost || !canConnect(ai)) {
            return Advice.NONE;
        }
        final int left = ComputerUtilMana.getAvailableManaEstimate(ai) - cost + (isManaRock(sa) ? 1 : 0);
        return left < TRIGGER_COST ? Advice.HOLD : Advice.NONE;
    }

    /** The highest mana value among the creatures Terra can return; 0 without one. */
    private static int bestToReturn(final Player ai) {
        return ai.getCardsIn(ZoneType.Graveyard).stream().filter(c -> c.isCreature() && c.getNetPower() <= MOST_POWER)
                .mapToInt(Card::getCMC).max().orElse(0);
    }

    private static boolean canConnect(final Player ai) {
        final List<Card> terras = CardLists.filter(ai.getCreaturesInPlay(), c -> c.getName().equals(TERRA));
        final Combat combat = ai.getGame().getCombat();
        if (combat != null && !combat.getAttackers().isEmpty()) {
            return terras.stream().anyMatch(t -> combat.isAttacking(t) && combat.getDefenderByAttacker(t) instanceof Player
                    && !combat.isBlocked(t));
        }
        return terras.stream().anyMatch(t -> ai.getOpponents().stream()
                .anyMatch(o -> CombatUtil.canAttack(t, o) && !canBlockFlyer(o)));
    }

    /** Terra only gets flying when combat begins, so she can't be asked who blocks her before that. */
    private static boolean canBlockFlyer(final Player defender) {
        return defender.getCreaturesInPlay().stream()
                .anyMatch(b -> CombatUtil.canBlock(b) && (b.hasKeyword(Keyword.FLYING) || b.hasKeyword(Keyword.REACH)));
    }

    private static boolean isManaRock(final SpellAbility sa) {
        final Card host = sa.getHostCard();
        return sa.isSpell() && host.isArtifact() && !host.isCreature() && !host.getManaAbilities().isEmpty();
    }
}
