package forge.ai.ability;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.google.common.collect.Lists;

import forge.ai.ComputerUtilCard;
import forge.ai.ComputerUtilCombat;
import forge.game.card.Card;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;

/** The Ring-bearer: the creature that is most likely to attack and hits hardest. */
public class RingTemptsYouAi extends AlwaysPlayAi {
    @Override
    protected Card chooseSingleCard(final Player ai, final SpellAbility sa, final Iterable<Card> options, final boolean isOptional,
            final Player targetedPlayer, final Map<String, Object> params) {
        final List<Card> creatures = Lists.newArrayList(options);
        return creatures.stream().max(Comparator.<Card>comparingInt(c -> ai.getOpponents().anyMatch(o -> ComputerUtilCombat.canAttackNextTurn(c, o)) ? 1 : 0)
                .thenComparingInt(Card::getNetCombatDamage).thenComparingInt(ComputerUtilCard::evaluateCreature)
                .thenComparingInt(c -> -c.getId())).orElse(null);
    }
}
