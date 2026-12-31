package forge.ai;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

/** The table behavior on small boards: "opponent" (0) is low on life, "ally" (2) is the other opponent. */
public class TableAttackBehaviorTest extends PodAITest {
    private static final TableBehavior SAFE = TableBehavior.parse("safe-knockouts");

    private Game game;
    private Player ai;
    private Player weak;
    private Player other;

    private void table(final TableBehavior rules, final int aiLife, final int weakLife, final int aiBears, final int otherBears) {
        game = initAndCreateThreePlayerGame();
        game.getPlayers().forEach(p -> ((LobbyPlayerAi) p.getLobbyPlayer()).setTableBehavior(rules));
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

    private Combat attack() {
        final Combat combat = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, combat);
        return combat;
    }

    private List<Card> attackersOfWeak() {
        return attack().getAttackersOf(weak);
    }

    /** Tapped creatures can't block this attack, but can strike back next turn. */
    private void tapCreatures(final Player p) {
        for (final Card c : p.getCreaturesInPlay()) {
            c.setTapped(true);
        }
    }

    @Test
    public void plainForgeSendsEveryoneForAKnockout() {
        table(TableBehavior.NONE, 20, 4, 4, 0);
        Assert.assertEquals(attackersOfWeak().size(), 4);
    }

    @Test
    public void safeKnockoutUsesAsFewAsNeeded() {
        table(SAFE, 20, 4, 4, 0);
        Assert.assertEquals(attackersOfWeak().size(), 2);
    }

    @Test
    public void spareAttackersGoToTheNextOpponent() {
        table(SAFE, 20, 4, 4, 0);
        final Combat combat = attack();
        Assert.assertEquals(combat.getAttackersOf(weak).size(), 2);
        Assert.assertEquals(combat.getAttackersOf(other).size(), 2);
    }

    @Test
    public void spareAttackersNeededAsBlockersStayHome() {
        table(SAFE, 2, 4, 5, 2);
        tapCreatures(other);
        final Combat combat = attack();
        Assert.assertEquals(combat.getAttackersOf(weak).size(), 2);
        Assert.assertEquals(combat.getAttackersOf(other).size(), 1, "two have to stop the two bears");
    }

    @Test
    public void creaturesOfTheKnockedOutPlayerNeedNoBlockers() {
        table(SAFE, 2, 4, 4, 0);
        bears(weak, 2);
        tapCreatures(weak);
        final Combat combat = attack();
        Assert.assertEquals(combat.getAttackersOf(weak).size(), 2);
        Assert.assertEquals(combat.getAttackersOf(other).size(), 2);
    }

    @Test
    public void oneAttackCanKnockOutEveryone() {
        table(SAFE, 2, 4, 4, 2);
        other.setLife(4, null);
        tapCreatures(other);
        final Combat combat = attack();
        Assert.assertEquals(combat.getAttackersOf(weak).size(), 2);
        Assert.assertEquals(combat.getAttackersOf(other).size(), 2);
    }

    @Test
    public void noKnockoutThatLetsAnotherPlayerKillYou() {
        table(TableBehavior.NONE, 2, 3, 2, 2);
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
    public void handsAreKeptFromThreeLands() {
        for (final int lands : new int[] {0, 2, 3, 7}) {
            table(TableBehavior.parse("mulligan"), 20, 20, 0, 0);
            for (int i = 0; i < 7; i++) {
                addCardToZone(i < lands ? "Forest" : "Runeclaw Bear", ai, ZoneType.Hand);
                addCardToZone("Forest", ai, ZoneType.Library);
            }
            Assert.assertEquals(ai.getController().mulliganKeepHand(weak, 0), lands >= 3, lands + " lands");
        }
    }

    @Test
    public void whoCantLoseIsLeftAlone() {
        for (final boolean on : new boolean[] {true, false}) {
            table(on ? TableBehavior.parse("skip-unbeatable") : TableBehavior.NONE, 40, -30, 4, 0);
            other.setLife(6, null);
            addCard("Darksteel Angel", weak).setTapped(true);
            game.getAction().checkStateEffects(true);
            final AiAttackController attack = new AiAttackController(ai);
            final boolean attacks = attack.shouldAttack(ai.getCreaturesInPlay().get(0), List.of(), new Combat(ai), weak);
            Assert.assertEquals(TableAttackBehavior.isUnbeatable(ai, weak), on);
            if (on) {
                Assert.assertFalse(attacks);
                final Combat combat = attack();
                Assert.assertEquals(combat.getAttackersOf(weak).size(), 0);
                Assert.assertTrue(combat.getAttackersOf(other).size() >= 3, "enough to knock out the other player");
            }
        }
    }

    @Test
    public void whoWeCannotPayToAttackIsPassedOver() {
        table(TableBehavior.parse("attack-tax"), 40, 5, 4, 0);
        addCard("Ghostly Prison", weak);
        Assert.assertEquals(TableAttackBehavior.affordable(ai, weak), other);
        Assert.assertEquals(TableAttackBehavior.affordable(ai, other), other);
        addCards("Plains", 2, ai);
        Assert.assertEquals(TableAttackBehavior.affordable(ai, weak), weak, "enough for one creature");
        ai.getLandsInPlay().forEach(l -> l.setTapped(true));
        addCard("Ghostly Prison", other);
        Assert.assertEquals(TableAttackBehavior.affordable(ai, weak), weak, "nobody else");
        table(TableBehavior.NONE, 40, 5, 4, 0);
        addCard("Ghostly Prison", weak);
        Assert.assertEquals(TableAttackBehavior.affordable(ai, weak), weak, "rule off");
    }

    @Test
    public void whoCantLoseIsAttackedWhenNobodyElseIsLeft() {
        table(TableBehavior.parse("skip-unbeatable"), 40, 5, 4, 0);
        addCard("Darksteel Angel", weak);
        addCard("Darksteel Angel", other);
        game.getAction().checkStateEffects(true);
        Assert.assertFalse(TableAttackBehavior.isUnbeatable(ai, weak));
        Assert.assertEquals(TableAttackBehavior.beatable(ai, weak), weak);
        Assert.assertFalse(DeckBehavior.breaksThrough(ai, weak), "no knockout");
    }

    @Test
    public void whoWeCanKnockOutIsAttacked() {
        table(SAFE, 40, 6, 4, 0);
        game.getPhaseHandler().devModeSet(forge.game.phase.PhaseType.COMBAT_DECLARE_ATTACKERS, ai);
        addCard("Darksteel Colossus", other);
        addCard("Darksteel Colossus", other).setTapped(true);
        ai.setLife(200, null);
        Assert.assertEquals(TableAttackBehavior.knockout(ai), weak);
        Assert.assertEquals(attackersOfWeak().size(), 3, "6 damage");
        ai.setLife(10, null);
        Assert.assertEquals(TableAttackBehavior.knockout(ai), weak, "we would die at home too");
        weak.setLife(9, null);
        Assert.assertNull(TableAttackBehavior.knockout(ai));
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setTableBehavior(TableBehavior.NONE);
        weak.setLife(6, null);
        Assert.assertNull(TableAttackBehavior.knockout(ai), "rule off");
    }

    @Test
    public void blockersOnlyStopWhatTheyCanBlock() {
        table(SAFE, 40, 4, 1, 0);
        addCard("Hill Giant", weak);
        Assert.assertFalse(DeckBehavior.breaksThrough(ai, weak));
        addCard("Serra Angel", ai).setSickness(false);
        Assert.assertTrue(DeckBehavior.breaksThrough(ai, weak), "nobody blocks a flyer");
    }


    @Test
    public void whatHasToAttackJoinsTheKnockout() {
        for (final boolean on : new boolean[] {true, false}) {
            table(on ? TableBehavior.parse("safe-knockouts,forced-attackers") : TableBehavior.parse("safe-knockouts"), 40, 4, 4, 0);
            final Card goaded = addCard("Hill Giant", ai);
            goaded.setSickness(false);
            goaded.addGoad(game.getNextTimestamp(), weak);
            final Combat combat = attack();
            Assert.assertTrue(combat.isAttacking(goaded, other), "it has to attack somebody else");
            Assert.assertEquals(combat.getAttackersOf(weak).size(), on ? 2 : 0, "Forge drops the attack");
        }
    }

    @Test
    public void aDeckKeepsItsAttackOnTopOfForcedAttackers() {
        table(TableBehavior.parse("safe-knockouts,forced-attackers"), 40, 4, 4, 0);
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(new DeckBehavior() {
            @Override
            protected Boolean joinsKnockout(final Player p, final Card attacker, final Player defender) {
                return false;
            }

            @Override
            protected Boolean attacks(final Player p, final Card attacker, final forge.game.GameEntity defender, final Combat combat) {
                return false;
            }
        });
        final Card goaded = addCard("Hill Giant", ai);
        goaded.setSickness(false);
        goaded.addGoad(game.getNextTimestamp(), weak);
        final Combat combat = attack();
        Assert.assertEquals(combat.getAttackers().size(), 1, "only what has to");
    }
}
