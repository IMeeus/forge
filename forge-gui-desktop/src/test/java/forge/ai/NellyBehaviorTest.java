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

/** The rules at the top of {@link NellyBehavior}, by number. */
public class NellyBehaviorTest extends PodAITest {
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private NellyBehavior behavior;

    private void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new NellyBehavior();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(behavior);
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setCardBehavior(new CardBehavior());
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

    private DeckBehavior.Advice judge(final String card) {
        return behavior.judge(ai, spell(card));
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
            Assert.assertEquals(CardBehavior.judge(ai, sa), DeckBehavior.Advice.PLAY, card);
            Assert.assertEquals(sa.getTargets().getFirstTargetedCard(), giant, card);
        }
    }

    @Test
    public void rule1NeverOnOurOwn() {
        table();
        creature("Serra Angel", ai);
        Assert.assertEquals(CardBehavior.judge(ai, spell("Shiny Impetus")), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule3DisruptDecorumNeedsCreaturesToGoad() {
        table();
        creature("Hill Giant", first);
        Assert.assertEquals(judge("Disrupt Decorum"), DeckBehavior.Advice.HOLD);
        creature("Hill Giant", second);
        Assert.assertEquals(judge("Disrupt Decorum"), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void rule5NoGoadingAgainstOneOpponent() {
        table();
        final Card giant = creature("Hill Giant", first);
        creature("Hill Giant", first);
        eliminate(second);
        Assert.assertEquals(judge("Disrupt Decorum"), DeckBehavior.Advice.HOLD);
        Assert.assertEquals(judge("Immortal Obligation"), DeckBehavior.Advice.HOLD);
        final SpellAbility vow = spell("Vow of Duty");
        Assert.assertEquals(behavior.judge(ai, vow), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(vow.getTargets().getFirstTargetedCard().getName(), giant.getName());
    }

    @Test
    public void rule6NellyAttacksWhereSheSurvives() {
        table();
        final Card nelly = creature("Nelly Borca, Impulsive Accuser", ai);
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.attacks(ai, nelly, first, new Combat(ai)), Boolean.TRUE, "one blocker, which she suspects");
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.attacks(ai, nelly, first, new Combat(ai)), Boolean.FALSE, "two blockers");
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
        Assert.assertEquals(behavior.judge(ai, nelly), DeckBehavior.Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, nelly) > behavior.priority(ai, spell("Shiny Impetus")));
    }

    @Test
    public void rule8PalmIsNotSpentOnASmallSpell() {
        table();
        for (final String burn : List.of("Shock", "Lava Axe")) {
            final SpellAbility sa = addCardToZone(burn, first, ZoneType.Hand).getFirstSpellAbility();
            sa.setActivatingPlayer(first);
            sa.getTargets().add(ai);
            game.getStack().addAndUnfreeze(sa);
            Assert.assertEquals(judge("Deflecting Palm"), burn.equals("Shock") ? DeckBehavior.Advice.HOLD : DeckBehavior.Advice.NONE, burn);
        }
    }

    @Test
    public void rule8TricksWaitForAnAttackOnUs() {
        for (final String card : List.of("Deflecting Palm", "Comeuppance", "Take the Bait", "Selfless Squire", "Gideon's Sacrifice")) {
            table();
            creature("Runeclaw Bear", ai);
            Assert.assertEquals(judge(card), DeckBehavior.Advice.HOLD, card + " on our own turn");
            attack(second, "Craw Wurm", "Craw Wurm");
            Assert.assertEquals(judge(card), DeckBehavior.Advice.HOLD, card + " when someone else is attacked");
            attack(ai, "Runeclaw Bear");
            Assert.assertEquals(judge(card), DeckBehavior.Advice.HOLD, card + " against a bear");
            ai.setLife(12, null);
            attack(ai, "Craw Wurm", "Craw Wurm");
            Assert.assertEquals(judge(card), DeckBehavior.Advice.PLAY, card + " when it would kill us");
        }
    }

    @Test
    public void rule9GideonsSacrificeOnBrashTaunter() {
        table();
        final Card taunter = creature("Brash Taunter", ai);
        creature("Serra Angel", ai);
        attack(ai, "Craw Wurm");
        final SpellAbility sa = spell("Gideon's Sacrifice");
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(behavior.choose(ai, sa, ai.getCreaturesInPlay()), taunter);
    }

    @Test
    public void rule11ManaStaysOpenForATrick() {
        table();
        addCards("Plains", 6, ai);
        creature("Runeclaw Bear", ai);
        Assert.assertEquals(judge("Serra Angel"), DeckBehavior.Advice.NONE, "no trick in hand");
        addCardToZone("Deflecting Palm", ai, ZoneType.Hand);
        Assert.assertEquals(judge("Serra Angel"), DeckBehavior.Advice.HOLD, "5 of 6 mana");
        Assert.assertEquals(judge("Wall of Omens"), DeckBehavior.Advice.NONE, "2 of 6 mana");
    }

    @Test
    public void rule12DuelistsHeritageNeverHelpsAnAttackOnUs() {
        table();
        final Card heritage = addCard("Duelist's Heritage", ai);
        final SpellAbility sa = heritage.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        attack(ai, "Craw Wurm");
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.HOLD);
        attack(second, "Craw Wurm");
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void aCrashIsCountedAndForgeDecides() {
        table();
        Assert.assertEquals(DeckBehavior.ask(ai, p -> { throw new IllegalStateException("test"); }, "Forge"), "Forge");
        Assert.assertEquals(behavior.getFailures(), 1);
    }

    @Test
    public void rule15ProtectionRightAfterNellyAndGoad() {
        table();
        addCards("Plains", 8, ai);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        for (final String name : List.of("Ghostly Prison", "Windborn Muse", "Rite of the Raging Storm")) {
            final SpellAbility sa = spell(name);
            Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY, name);
            Assert.assertTrue(behavior.priority(ai, sa) > behavior.priority(ai, spell("Sun Titan")), name);
            Assert.assertTrue(behavior.priority(ai, sa) < behavior.priority(ai, spell("Shiny Impetus")), name);
            Assert.assertTrue(((PlayerControllerAi) ai.getController()).getAi().canPlaySa(sa) == AiPlayDecision.WillPlay, name);
        }
    }

    @Test
    public void rule5ImpetusOnOneOfOursThatSurvives() {
        table();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        creature("Nelly Borca, Impulsive Accuser", ai);
        creature("Craw Wurm", first);
        eliminate(second);
        Assert.assertEquals(judge("Martial Impetus"), DeckBehavior.Advice.HOLD, "she would have to attack and die");
        final Card wurm = creature("Darksteel Colossus", ai);
        final SpellAbility sa = spell("Martial Impetus");
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), wurm);
    }

    @Test
    public void rule7NellyTakesABlockerOutForAKnockout() {
        table();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setTableBehavior(TableBehavior.ALL);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        second.setLife(40, null);
        creature("Nelly Borca, Impulsive Accuser", ai);
        final Card giant = creature("Hill Giant", ai);
        creature("Runeclaw Bear", first);
        first.setLife(4, null);
        Assert.assertTrue(DeckBehavior.breaksThrough(ai, first));
        Assert.assertEquals(TableAttackBehavior.knockout(ai), first);
        Assert.assertFalse(DeckBehavior.breaksThrough(ai, first, List.of(giant), null), "not without her");
        final Combat combat = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, combat);
        Assert.assertEquals(combat.getAttackersOf(first).size(), 2, "both attack");
        creature("Craw Wurm", second);
        game.getPhaseHandler().setCombat(combat);
        final SpellAbility suspect = combat.getAttackers().stream().filter(c -> c.getName().startsWith("Nelly")).findFirst().orElseThrow().getTriggers().stream()
                .map(t -> t.ensureAbility()).filter(s -> s.getApi() == forge.game.ability.ApiType.AlterAttribute).findFirst().orElseThrow();
        suspect.setActivatingPlayer(ai);
        behavior.aimTrigger(ai, suspect);
        Assert.assertEquals(suspect.getTargetCard().getName(), "Runeclaw Bear", "the blocker, not the hardest hitter");
    }

    @Test
    public void rule8ATrickAlsoWhenFewLifeIsLeft() {
        table();
        ai.setLife(10, null);
        attack(ai, "Hill Giant");
        Assert.assertEquals(judge("Comeuppance"), DeckBehavior.Advice.HOLD, "3 of 10");
        ai.setLife(8, null);
        Assert.assertEquals(judge("Comeuppance"), DeckBehavior.Advice.PLAY, "it leaves 5");
    }

    @Test
    public void rule11NothingElseTakesTheManaOnOtherTurns() {
        table();
        addCards("Plains", 5, ai);
        final SpellAbility castle = addCard("Castle Ardenvale", ai).getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && !s.isManaAbility())
                .findFirst().orElseThrow();
        castle.setActivatingPlayer(ai);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, first);
        Assert.assertEquals(behavior.judge(ai, castle), DeckBehavior.Advice.NONE);
        addCardToZone("Comeuppance", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, castle), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule11AWipeGoesFirst() {
        table();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setTableBehavior(TableBehavior.ALL);
        addCards("Plains", 7, ai);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        for (int i = 0; i < 3; i++) {
            creature("Serra Angel", first);
        }
        addCardToZone("Comeuppance", ai, ZoneType.Hand);
        Assert.assertEquals(judge("Martial Impetus"), DeckBehavior.Advice.PLAY);
        final SpellAbility wipe = spell("Day of Judgment");
        Assert.assertEquals(behavior.judge(ai, wipe), DeckBehavior.Advice.NONE, "the table behavior plays it");
        Assert.assertEquals(judge("Martial Impetus"), DeckBehavior.Advice.HOLD);
    }


    @Test
    public void rule5FastForwardWaitsWithOneOpponentLeft() {
        table();
        creature("Craw Wurm", second);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        Assert.assertEquals(judge("Fast Forward"), DeckBehavior.Advice.NONE);
        eliminate(first);
        Assert.assertEquals(judge("Fast Forward"), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule11ATrickWithoutACreature() {
        table();
        ai.setLife(40, null);
        addCards("Plains", 6, ai);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        final SpellAbility titan = spell("Sun Titan");
        addCardToZone("Gideon's Sacrifice", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, titan), DeckBehavior.Advice.NONE, "the Sacrifice needs a creature");
        addCardToZone("Comeuppance", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, titan), DeckBehavior.Advice.NONE, "the first creature");
        creature("Runeclaw Bear", ai);
        Assert.assertEquals(behavior.judge(ai, titan), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule11LessManaInDanger() {
        table();
        addCards("Plains", 5, ai);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        final SpellAbility angel = spell("Serra Angel");
        addCardToZone("Comeuppance", ai, ZoneType.Hand);
        ai.setLife(40, null);
        Assert.assertEquals(behavior.judge(ai, angel), DeckBehavior.Advice.NONE);
        creature("Craw Wurm", first);
        ai.setLife(6, null);
        Assert.assertEquals(behavior.judge(ai, angel), DeckBehavior.Advice.HOLD);
    }
}
