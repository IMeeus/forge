package forge.ai;

import java.util.List;
import java.util.Map;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.TableRules;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

/** The pod's table rules on small boards: "opponent" (0) is low on life, "ally" (2) is the other opponent. */
public class PodAttackRulesTest extends AITest {
    private static final TableRules SAFE = TableRules.parse("safe-knockouts");
    private static final TableRules EARLY = TableRules.parse("no-early-knockouts");

    private Game game;
    private Player ai;
    private Player weak;
    private Player other;

    private void table(final TableRules rules, final int aiLife, final int weakLife, final int aiBears, final int otherBears) {
        game = initAndCreateThreePlayerGame();
        game.getRules().setTableRules(rules);
        weak = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        other = game.getPlayers().get(2);
        ai.setLife(aiLife, null);
        weak.setLife(weakLife, null);
        bears(ai, aiBears);
        bears(other, otherBears);
    }

    private void bears(final Player p, final int count) {
        for (final Card c : addCards("Runeclaw Bear", count, p)) {
            c.setSickness(false);
        }
    }

    private List<Card> attackersOfWeak() {
        final Combat combat = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, combat);
        return combat.getAttackersOf(weak);
    }

    @Test
    public void plainForgeSendsEveryoneForAKnockout() {
        table(TableRules.NONE, 20, 4, 4, 0);
        Assert.assertEquals(attackersOfWeak().size(), 4);
    }

    @Test
    public void safeKnockoutUsesAsFewAsNeeded() {
        table(SAFE, 20, 4, 4, 0);
        Assert.assertEquals(attackersOfWeak().size(), 2);
    }

    @Test
    public void noKnockoutThatLetsAnotherPlayerKillYou() {
        table(TableRules.NONE, 2, 3, 2, 2);
        Assert.assertEquals(attackersOfWeak().size(), 2, "without the rule");
        table(SAFE, 2, 3, 2, 2);
        Assert.assertTrue(attackersOfWeak().size() < 2, "with the rule");
    }

    @Test
    public void knockoutWhenLostAnyway() {
        table(SAFE, 2, 2, 1, 2);
        fillLibrary(weak, 5);
        addCards("Forest", 60, weak); // a bigger threat than the player about to kill
        Assert.assertEquals(attackersOfWeak().size(), 1);
    }

    @Test
    public void noKnockoutBeforeTurnEight() {
        table(EARLY, 20, 4, 4, 0);
        Assert.assertTrue(attackersOfWeak().size() < 2);
    }

    @Test
    public void earlyKnockoutThatWinsIsFine() {
        table(EARLY, 20, 4, 4, 0);
        other.loseConditionMet(forge.game.player.GameLossReason.Conceded, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(ai.getOpponents().size(), 1);
        Assert.assertEquals(attackersOfWeak().size(), 4);
    }

    @Test
    public void targetIsAnOutstandingThreatOrElseTheMostLife() {
        table(TableRules.NONE, 20, 10, 0, 0);
        Assert.assertEquals(PodAttackRules.chooseTarget(Map.of(weak, 150, other, 100), 1.5), weak);
        Assert.assertEquals(PodAttackRules.chooseTarget(Map.of(weak, 149, other, 100), 1.5), other);
        Assert.assertEquals(PodAttackRules.chooseTarget(Map.of(weak, 100, other, 20), 1.5), weak);
    }

    @Test
    public void handsAreKeptFromThreeLands() {
        for (final int lands : new int[] {0, 2, 3, 7}) {
            table(TableRules.parse("mulligan"), 20, 20, 0, 0);
            for (int i = 0; i < 7; i++) {
                addCardToZone(i < lands ? "Forest" : "Runeclaw Bear", ai, ZoneType.Hand);
                addCardToZone("Forest", ai, ZoneType.Library);
            }
            Assert.assertEquals(ai.getController().mulliganKeepHand(weak, 0), lands >= 3, lands + " lands");
        }
    }
}
