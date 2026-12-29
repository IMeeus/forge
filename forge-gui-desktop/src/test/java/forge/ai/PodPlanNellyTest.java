package forge.ai;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules of alex-pod/plans/nelly-borca.md, by number. */
public class PodPlanNellyTest extends AITest {
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private PodPlanNelly plan;

    private void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        plan = new PodPlanNelly();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setPodPlan(plan);
        for (final Player p : game.getPlayers()) {
            fillLibrary(p, 10);
        }
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private PodPlan.Advice judge(final String card) {
        return plan.judge(ai, spell(card));
    }

    private void eliminate(final Player p) {
        p.loseConditionMet(forge.game.player.GameLossReason.Conceded, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(ai.getOpponents().size(), 1);
    }

    /** These creatures of the first opponent attack us, or the other opponent. */
    private void attack(final Player defender, final String... names) {
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_BLOCKERS, first);
        final Combat combat = new Combat(first);
        for (final String n : names) {
            combat.addAttacker(creature(n, first), defender);
        }
        game.getPhaseHandler().setCombat(combat);
        combat.getAttackers().forEach(a -> combat.setBlocked(a, false));
    }

    @Test
    public void rule1GoadGoesOnTheHardestHitterOfTheOpponents() {
        table();
        creature("Serra Angel", ai);
        creature("Runeclaw Bear", first);
        final Card giant = creature("Hill Giant", second);
        for (final String card : List.of("Martial Impetus", "Shiny Impetus", "Vow of Duty", "Spectacular Showdown", "Redemption Arc")) {
            final SpellAbility sa = spell(card);
            Assert.assertEquals(plan.judge(ai, sa), PodPlan.Advice.PLAY, card);
            Assert.assertEquals(sa.getTargets().getFirstTargetedCard(), giant, card);
        }
    }

    @Test
    public void rule1NeverOnOurOwn() {
        table();
        creature("Serra Angel", ai);
        Assert.assertEquals(judge("Shiny Impetus"), PodPlan.Advice.HOLD);
    }

    @Test
    public void rule3DisruptDecorumNeedsCreaturesToGoad() {
        table();
        creature("Hill Giant", first);
        Assert.assertEquals(judge("Disrupt Decorum"), PodPlan.Advice.HOLD);
        creature("Hill Giant", second);
        Assert.assertEquals(judge("Disrupt Decorum"), PodPlan.Advice.PLAY);
    }

    @Test
    public void rule5NoGoadingAgainstOneOpponent() {
        table();
        final Card giant = creature("Hill Giant", first);
        creature("Hill Giant", first);
        eliminate(second);
        Assert.assertEquals(judge("Disrupt Decorum"), PodPlan.Advice.HOLD);
        Assert.assertEquals(judge("Immortal Obligation"), PodPlan.Advice.HOLD);
        final SpellAbility vow = spell("Vow of Duty");
        Assert.assertEquals(plan.judge(ai, vow), PodPlan.Advice.PLAY);
        Assert.assertEquals(vow.getTargets().getFirstTargetedCard().getName(), giant.getName());
    }

    @Test
    public void rule6NellyAttacksWhereSheSurvives() {
        table();
        final Card nelly = creature("Nelly Borca, Impulsive Accuser", ai);
        creature("Craw Wurm", first);
        Assert.assertEquals(plan.attacks(ai, nelly, first, new Combat(ai)), Boolean.TRUE, "one blocker, which she suspects");
        creature("Craw Wurm", first);
        Assert.assertEquals(plan.attacks(ai, nelly, first, new Combat(ai)), Boolean.FALSE, "two blockers");
    }

    private Card suspectedBy(final Card nelly) {
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, ai);
        final Combat combat = new Combat(ai);
        combat.addAttacker(nelly, first);
        game.getPhaseHandler().setCombat(combat);
        final SpellAbility sa = nelly.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        Assert.assertTrue(((PlayerControllerAi) ai.getController()).getAi().doTrigger(sa, true));
        return sa.getTargets().getFirstTargetedCard();
    }

    @Test
    public void rule7NellySuspectsADangerousBlocker() {
        table();
        final Card nelly = creature("Nelly Borca, Impulsive Accuser", ai);
        final Card wurm = creature("Craw Wurm", first);
        creature("Colossal Dreadmaw", second);
        creature("Shivan Dragon", second);
        Assert.assertEquals(suspectedBy(nelly), wurm);
    }

    @Test
    public void rule7OrElseTheHardestHitter() {
        table();
        final Card nelly = creature("Nelly Borca, Impulsive Accuser", ai);
        creature("Runeclaw Bear", first);
        final Card wurm = creature("Craw Wurm", second);
        Assert.assertEquals(suspectedBy(nelly), wurm);
    }

    @Test
    public void rule7OurLeastCreatureWhenOpponentsHaveNone() {
        table();
        final Card nelly = creature("Nelly Borca, Impulsive Accuser", ai);
        final Card bear = creature("Runeclaw Bear", ai);
        Assert.assertEquals(suspectedBy(nelly), bear);
    }

    @Test
    public void rule2NellyIsCastBeforeCombat() {
        table();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        final SpellAbility nelly = spell("Nelly Borca, Impulsive Accuser");
        Assert.assertEquals(plan.judge(ai, nelly), PodPlan.Advice.PLAY);
        Assert.assertTrue(plan.priority(ai, nelly) > plan.priority(ai, spell("Shiny Impetus")));
    }

    @Test
    public void rule8PalmIsNotSpentOnASmallSpell() {
        table();
        for (final String burn : List.of("Shock", "Lava Axe")) {
            final SpellAbility sa = addCardToZone(burn, first, ZoneType.Hand).getFirstSpellAbility();
            sa.setActivatingPlayer(first);
            sa.getTargets().add(ai);
            game.getStack().addAndUnfreeze(sa);
            Assert.assertEquals(judge("Deflecting Palm"), burn.equals("Shock") ? PodPlan.Advice.HOLD : PodPlan.Advice.NONE, burn);
        }
    }

    @Test
    public void rule8TricksWaitForAnAttackOnUs() {
        for (final String card : List.of("Deflecting Palm", "Comeuppance", "Take the Bait", "Selfless Squire", "Gideon's Sacrifice")) {
            table();
            creature("Runeclaw Bear", ai);
            Assert.assertEquals(judge(card), PodPlan.Advice.HOLD, card + " on our own turn");
            attack(second, "Craw Wurm", "Craw Wurm");
            Assert.assertEquals(judge(card), PodPlan.Advice.HOLD, card + " when someone else is attacked");
            attack(ai, "Runeclaw Bear");
            Assert.assertEquals(judge(card), PodPlan.Advice.HOLD, card + " against a bear");
            ai.setLife(12, null);
            attack(ai, "Craw Wurm", "Craw Wurm");
            Assert.assertEquals(judge(card), PodPlan.Advice.PLAY, card + " when it would kill us");
        }
    }

    @Test
    public void rule9GideonsSacrificeOnBrashTaunter() {
        table();
        final Card taunter = creature("Brash Taunter", ai);
        creature("Serra Angel", ai);
        attack(ai, "Craw Wurm");
        final SpellAbility sa = spell("Gideon's Sacrifice");
        Assert.assertEquals(plan.judge(ai, sa), PodPlan.Advice.PLAY);
        Assert.assertEquals(plan.choose(ai, sa, ai.getCreaturesInPlay()), taunter);
    }

    @Test
    public void rule11ManaStaysOpenForATrick() {
        table();
        addCards("Plains", 6, ai);
        Assert.assertEquals(judge("Serra Angel"), PodPlan.Advice.NONE, "no trick in hand");
        addCardToZone("Deflecting Palm", ai, ZoneType.Hand);
        Assert.assertEquals(judge("Serra Angel"), PodPlan.Advice.HOLD, "5 of 6 mana");
        Assert.assertEquals(judge("Wall of Omens"), PodPlan.Advice.NONE, "2 of 6 mana");
    }

    @Test
    public void rule12DuelistsHeritageNeverHelpsAnAttackOnUs() {
        table();
        final Card heritage = addCard("Duelist's Heritage", ai);
        final SpellAbility sa = heritage.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        attack(ai, "Craw Wurm");
        Assert.assertEquals(plan.aimTrigger(ai, sa), PodPlan.Advice.HOLD);
        attack(second, "Craw Wurm");
        Assert.assertEquals(plan.aimTrigger(ai, sa), PodPlan.Advice.PLAY);
    }

    @Test
    public void aCrashIsCountedAndForgeDecides() {
        table();
        Assert.assertEquals(PodPlan.ask(ai, p -> { throw new IllegalStateException("test"); }, "Forge"), "Forge");
        Assert.assertEquals(plan.getFailures(), 1);
    }
}
