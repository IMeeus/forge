package forge.ai;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.GameType;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link ThanosBehavior}, by number, and those of {@link CardBehavior} for its cards. */
public class ThanosBehaviorTest extends PodAITest {
    private static final String LEADER = "Captain America, Team Leader";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private ThanosBehavior behavior;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new ThanosBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> fillLibrary(p, 40));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        phase(PhaseType.MAIN1);
    }

    private void phase(final PhaseType phase) {
        game.getPhaseHandler().devModeSet(phase, ai);
    }

    /** The end of the turn before ours. */
    private void endBeforeOurs() {
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, game.getNextPlayerAfter(first).equals(ai) ? first : second);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card commander(final ZoneType zone) {
        final Card c = addCardToZone(CardBehavior.THANOS, ai, zone);
        c.setSickness(false);
        c.setCommander(true);
        ai.addCommander(c);
        return c;
    }

    private SpellAbility of(final Card c) {
        final SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility spell(final String name) {
        return of(addCardToZone(name, ai, ZoneType.Hand));
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private void lands(final int each) {
        for (final String n : List.of("Plains", "Island", "Swamp", "Mountain", "Forest")) {
            addCards(n, each, ai);
        }
    }

    private String played() {
        game.getAction().checkStateEffects(true);
        final List<SpellAbility> chosen = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        return chosen == null || chosen.isEmpty() ? "" : chosen.get(0).getHostCard().getName() + (chosen.get(0).isPowerUp() ? "!" : "");
    }

    /** Five creatures, all with an even mana value. */
    private void theirBoard() {
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        creature("Hill Giant", second);
        creature("Hill Giant", second);
        creature("Grizzly Bears", first).setTapped(true);
    }

    private Card search(final String... basics) {
        final CardCollection options = new CardCollection();
        for (final String n : basics) {
            options.add(addCardToZone(n, ai, ZoneType.Library));
        }
        final SpellAbility wilds = addCard("Evolving Wilds", ai).getSpellAbilities().stream().filter(s -> s.getApi() == ApiType.ChangeZone).findFirst().orElseThrow();
        wilds.setActivatingPlayer(ai);
        return (Card) CardBehavior.choose(ai, wilds, options);
    }

    @Test
    public void rule1SearchesForTheColorWeLack() {
        commander(ZoneType.Command);
        addCards("Swamp", 1, ai);
        addCards("Plains", 1, ai);
        Assert.assertEquals(search("Island", "Plains", "Swamp", "Forest", "Mountain").getName(), "Mountain");
        Assert.assertNotEquals(search("Island", "Plains", "Swamp", "Forest", "Mountain").getName(), "Mountain", "that one is coming");
    }

    @Test
    public void rule1CountsLandsWithTwoColors() {
        commander(ZoneType.Command);
        addCard("Dragonskull Summit", ai);
        Assert.assertEquals(search("Swamp", "Plains", "Mountain").getName(), "Plains");
    }

    @Test
    public void theThrivingLandsGetTheColorWeLack() {
        commander(ZoneType.Command);
        addCards("Swamp", 1, ai);
        addCards("Plains", 1, ai);
        final SpellAbility sa = new SpellAbility.EmptySa(addCard("Thriving Grove", ai), ai);
        Assert.assertEquals(CardBehavior.color(ai, sa, List.of("white", "blue", "black", "red")), "red");
        addCards("Mountain", 1, ai);
        spell("Fact or Fiction");
        spell("Stock Up");
        addCards("Plains", 1, ai);
        addCards("Swamp", 1, ai);
        addCards("Mountain", 1, ai);
        Assert.assertEquals(CardBehavior.color(ai, sa, List.of("white", "blue", "black", "red")), "blue");
        Assert.assertNull(CardBehavior.color(ai, new SpellAbility.EmptySa(addCard("Chromatic Lantern", ai), ai), List.of("white", "blue")));
    }

    @Test
    public void rule2ThanosFirstWhileHeIsCheap() {
        final SpellAbility thanos = of(commander(ZoneType.Command));
        lands(1);
        spell("Gwenom, Remorseless");
        Assert.assertEquals(played(), CardBehavior.THANOS);
        ai.incCommanderCast(thanos.getHostCard());
        Assert.assertTrue(behavior.priority(ai, thanos) < 0, "he costs 5");
        Assert.assertEquals(behavior.judge(ai, thanos), Advice.HOLD);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, thanos), Advice.PLAY);
        phase(PhaseType.COMBAT_BEGIN);
        Assert.assertEquals(behavior.judge(ai, thanos), Advice.HOLD);
    }

    @Test
    public void rule3ThanosWithHisAbility() {
        final SpellAbility thanos = of(commander(ZoneType.Command));
        theirBoard();
        ai.incCommanderCast(thanos.getHostCard());
        lands(2);
        Assert.assertTrue(behavior.priority(ai, thanos) < 0, "nothing makes colorless mana");
        addCard("Talisman of Progress", ai);
        addCard("Talisman of Conviction", ai);
        Assert.assertTrue(behavior.priority(ai, thanos) > 100);
    }

    @Test
    public void rule4TheWipeGoesFirst() {
        final Card thanos = commander(ZoneType.Battlefield);
        lands(2);
        addCard("Sol Ring", ai);
        spell("Gwenom, Remorseless");
        spell("Arcane Signet");
        Assert.assertEquals(played(), "Arcane Signet", "nothing to destroy");
        theirBoard();
        Assert.assertEquals(played(), CardBehavior.THANOS + "!");
        thanos.setTapped(true);
        Assert.assertEquals(played(), CardBehavior.THANOS + "!");
    }

    @Test
    public void rule4HourOfRevelationBeforeRocks() {
        lands(3);
        spell("Timeless Lotus");
        spell("Hour of Revelation");
        Assert.assertEquals(played(), "Timeless Lotus");
        theirBoard();
        Assert.assertEquals(played(), "Hour of Revelation");
    }

    @Test
    public void rule5KangWithHisExtraTurn() {
        lands(1);
        final SpellAbility kang = spell("Kang the Conqueror");
        spell("Gwenom, Remorseless");
        Assert.assertEquals(behavior.priority(ai, kang), 0);
        lands(1);
        addCards("Island", 1, ai);
        Assert.assertEquals(played(), "Kang the Conqueror");
        creature("Kang the Conqueror", ai);
        Assert.assertEquals(played(), "Kang the Conqueror!");
    }

    @Test
    public void rule6HeroesBeforeCombatWithTheCaptain() {
        final SpellAbility widow = spell("Black Widow, Agile Avenger");
        Assert.assertEquals(behavior.judge(ai, widow), Advice.NONE);
        creature(LEADER, ai);
        Assert.assertEquals(behavior.judge(ai, widow), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, spell("Ramos, Dragon Engine")), Advice.NONE, "not a Hero");
        Assert.assertEquals(behavior.judge(ai, spell(LEADER)), Advice.NONE, "legendary");
    }

    @Test
    public void rule6TheCaptainLeadsTheOthers() {
        final SpellAbility leader = spell(LEADER);
        lands(1);
        spell("Black Widow, Agile Avenger");
        Assert.assertEquals(behavior.priority(ai, leader), 0, "no mana for both");
        lands(1);
        Assert.assertEquals(behavior.priority(ai, leader), 50);
        Assert.assertEquals(behavior.judge(ai, leader), Advice.PLAY);
    }

    @Test
    public void rule6ASpellForTheHumanTorch() {
        final SpellAbility stock = spell("Stock Up");
        Assert.assertEquals(behavior.judge(ai, stock), Advice.NONE);
        creature("Human Torch", ai);
        Assert.assertEquals(behavior.judge(ai, stock), Advice.PLAY);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, stock), Advice.NONE);
    }

    @Test
    public void rule7DrawAtTheEndOfTheirTurn() {
        final SpellAbility fact = spell("Fact or Fiction");
        lands(1);
        Assert.assertEquals(behavior.judge(ai, fact), Advice.PLAY, "we need lands");
        addCardToZone("Swamp", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, fact), Advice.HOLD);
        endBeforeOurs();
        Assert.assertEquals(behavior.judge(ai, fact), Advice.PLAY);
    }

    @Test
    public void rule8AttacksWithWhatSurvives() {
        final Card thor = creature("Thor, God of Thunder", ai);
        Assert.assertEquals(behavior.attacks(ai, thor, first, new Combat(ai)), Boolean.TRUE);
        creature("Serra Angel", second);
        ai.setLife(9, null);
        Assert.assertNull(behavior.attacks(ai, thor, first, new Combat(ai)), "needed against the Angel");
        addCard("Cosmic Cube", ai);
        Assert.assertEquals(behavior.attacks(ai, thor, first, new Combat(ai)), Boolean.TRUE, "4 of our 9 life for a free spell");
    }

    @Test
    public void rule8EverybodyAttacksWithTrueConviction() {
        final Card man = creature("Absorbing Man and Titania", ai);
        for (int i = 0; i < 3; i++) {
            creature("Hill Giant", first);
        }
        Assert.assertNull(behavior.attacks(ai, man, first, new Combat(ai)), "three of them kill them");
        addCard("True Conviction", ai);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(behavior.attacks(ai, man, first, new Combat(ai)), Boolean.TRUE);
    }

    @Test
    public void rule8LifelinkCounts() {
        final Card gwenom = creature("Gwenom, Remorseless", ai);
        creature("Craw Wurm", second);
        ai.setLife(12, null);
        Assert.assertEquals(behavior.attacks(ai, gwenom, first, new Combat(ai)), Boolean.TRUE);
        ai.setLife(6, null);
        Assert.assertNull(behavior.attacks(ai, gwenom, first, new Combat(ai)), "we would die");
    }

    @Test
    public void rule9WhoIsAttackedFirst() {
        final Card thor = creature("Thor, God of Thunder", ai);
        first.setLife(10000, null);
        creature("Craw Wurm", first).setTapped(true);
        Assert.assertEquals(behavior.defender(ai), second);
        Assert.assertEquals(behavior.attacks(ai, thor, first, new Combat(ai)), Boolean.FALSE);
        first.setLife(5, null);
        Assert.assertEquals(behavior.defender(ai), first, "a knockout");
    }

    @Test
    public void rule10TonyStaysHome() {
        final Card tony = creature("Tony Stark", ai);
        Assert.assertEquals(behavior.attacks(ai, tony, first, new Combat(ai)), Boolean.FALSE);
        Assert.assertEquals(CardBehavior.judge(ai, ability(tony, ApiType.Dig)), Advice.HOLD);
        endBeforeOurs();
        Assert.assertEquals(CardBehavior.judge(ai, ability(tony, ApiType.Dig)), Advice.PLAY);
    }

    @Test
    public void rule10TheKingOnlyAttacksWhenHeSurvives() {
        final Card king = creature("Black Panther, Wakandan King", ai);
        Assert.assertEquals(behavior.attacks(ai, king, first, new Combat(ai)), Boolean.TRUE, "nobody can block");
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.attacks(ai, king, first, new Combat(ai)), Boolean.FALSE);
    }

    // The cards

    @Test
    public void cosmicCubeAfterACreature() {
        lands(1);
        final SpellAbility cube = spell("Cosmic Cube");
        Assert.assertEquals(CardBehavior.judge(ai, cube), Advice.NONE);
        spell("Gwenom, Remorseless");
        Assert.assertEquals(CardBehavior.judge(ai, cube), Advice.HOLD);
        creature("Thor, God of Thunder", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cube), Advice.NONE);
    }

    @Test
    public void theDeckGoesBeforeTheCards() {
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.PLAY;
            }
        });
        Assert.assertEquals(CardBehavior.judge(ai, spell("True Conviction")), Advice.PLAY);
    }

    @Test
    public void thanosChoosesTheBetterHalf() {
        final Card thanos = commander(ZoneType.Battlefield);
        final SpellAbility snap = ability(thanos, ApiType.PutCounter);
        Assert.assertEquals(CardBehavior.judge(ai, snap), Advice.HOLD);
        theirBoard();
        Assert.assertEquals(CardBehavior.judge(ai, snap), Advice.PLAY);
        Assert.assertFalse(((PlayerControllerAi) ai.getController()).getAi().chooseEvenOdd(snap.getSubAbility()), "even");
        for (int i = 0; i < 9; i++) {
            creature("Quicksilver, Speedster", second);
        }
        Assert.assertTrue(((PlayerControllerAi) ai.getController()).getAi().chooseEvenOdd(snap.getSubAbility()), "odd");
    }

    @Test
    public void thanosReallyDestroysThem() {
        final SpellAbility snap = ability(commander(ZoneType.Battlefield), ApiType.PutCounter);
        theirBoard();
        snap.resolve();
        for (SpellAbility part = snap.getSubAbility(); part != null; part = part.getSubAbility()) {
            part.resolve();
        }
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(countCardsWithName(game, "Craw Wurm") + countCardsWithName(game, "Hill Giant") + countCardsWithName(game, "Grizzly Bears"), 0);
        Assert.assertEquals(countCardsWithName(game, CardBehavior.THANOS), 1);
    }

    @Test
    public void pantherDrawsACard() {
        final Card panther = creature("Black Panther, Wakandan King", ai);
        final SpellAbility mine = ability(panther, ApiType.TargetOnly);
        endBeforeOurs();
        Assert.assertEquals(CardBehavior.judge(ai, mine), Advice.HOLD, "no counters");
        final Card land = addCard("Forest", ai);
        land.setCounters(CounterEnumType.P1P1, 2);
        final Card thor = creature("Thor, God of Thunder", ai);
        Assert.assertEquals(CardBehavior.judge(ai, mine), Advice.PLAY);
        Assert.assertEquals(mine.getTargetCard(), land);
        Assert.assertEquals(mine.getSubAbility().getTargetCard(), thor);
        phase(PhaseType.MAIN1);
        Assert.assertEquals(CardBehavior.judge(ai, mine), Advice.HOLD);
    }

    @Test
    public void austereCommandMayTakeTheirArtifacts() {
        final SpellAbility command = spell(CardBehavior.AUSTERE);
        Assert.assertEquals(CardBehavior.judge(ai, command), Advice.HOLD);
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
            addCard("Mind Stone", second);
        }
        Assert.assertEquals(CardBehavior.judge(ai, command), Advice.PLAY);
        final List<String> valid = command.getChosenList().stream().map(m -> m.getParam("ValidCards")).toList();
        Assert.assertTrue(valid.contains("Artifact") && valid.contains("Creature.cmcGE4"), valid.toString());
        Assert.assertFalse(CardBehavior.allowsForFree(ai, command.getHostCard()));
    }

    @Test
    public void afterCombatWithoutATarget() {
        for (final String n : List.of("Thor, God of Thunder", "Carnage, Crimson Chaos")) {
            phase(PhaseType.MAIN1);
            Assert.assertEquals(CardBehavior.judge(ai, spell(n)), Advice.NONE);
            phase(PhaseType.MAIN2);
            Assert.assertEquals(CardBehavior.judge(ai, spell(n)), Advice.PLAY);
        }
    }

    @Test
    public void trueConvictionNeedsCreatures() {
        creature("Thor, God of Thunder", ai);
        Assert.assertEquals(CardBehavior.judge(ai, spell("True Conviction")), Advice.HOLD);
        creature("Power Pack", ai);
        Assert.assertEquals(CardBehavior.judge(ai, spell("True Conviction")), Advice.PLAY);
    }

    @Test
    public void wondrousRevivalForTheBestThree() {
        final SpellAbility revival = spell("Wondrous Revival");
        addCardToZone("Tony Stark", ai, ZoneType.Graveyard);
        Assert.assertEquals(CardBehavior.judge(ai, revival), Advice.HOLD);
        for (final String n : List.of("Thor, God of Thunder", "Power Pack", "Storm, Windrider")) {
            addCardToZone(n, ai, ZoneType.Graveyard);
        }
        Assert.assertEquals(CardBehavior.judge(ai, revival), Advice.PLAY);
        Assert.assertEquals(revival.getTargets().getTargetCards().stream().map(Card::getName).sorted().toList(), List.of("Power Pack", "Storm, Windrider", "Thor, God of Thunder"));
    }

    @Test
    public void stargazeKeepsLife() {
        lands(2);
        ai.setLife(14, null);
        final SpellAbility gaze = spell("Stargaze");
        Assert.assertEquals(CardBehavior.judge(ai, gaze), Advice.HOLD);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, gaze), Advice.PLAY);
        Assert.assertEquals(gaze.getXManaCostPaid(), Integer.valueOf(4));
        ai.setLife(12, null);
        Assert.assertEquals(CardBehavior.judge(ai, gaze), Advice.HOLD);
    }

    @Test
    public void sensationalSpiderManDrawsCards() {
        final Card spider = creature("Sensational Spider-Man", ai);
        final Card stunned = creature("Craw Wurm", first);
        SpellAbility remove = spider.getTriggers().get(0).ensureAbility();
        while (remove.getApi() != ApiType.RemoveCounter) {
            remove = remove.getSubAbility();
        }
        Assert.assertEquals(CardBehavior.choose(ai, remove, List.of(stunned)), stunned);
    }

    @Test
    public void neverCrashed() {
        commander(ZoneType.Command);
        lands(3);
        theirBoard();
        for (final String n : List.of("Cosmic Cube", "Human Torch", LEADER, "Tony Stark", "Black Panther, Wakandan King", "Power Pack")) {
            creature(n, ai);
        }
        for (final String n : List.of("Spark Double", "Genesis Ultimatum", "Together as One", "Infinite Guideline Station", "Strength of Will", "Improvisation Capstone")) {
            spell(n);
        }
        game.getAction().checkStateEffects(true);
        ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, new Combat(ai));
        Assert.assertEquals(behavior.getFailures(), 0);
        Assert.assertEquals(((LobbyPlayerAi) ai.getLobbyPlayer()).getCardBehavior().getFailures(), 0);
    }

    private void library(final int size) {
        while (ai.getCardsIn(ZoneType.Library).size() > size) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
    }

    @Test
    public void rule7KeepsTheLibrary() {
        endBeforeOurs();
        final SpellAbility fact = spell("Fact or Fiction");
        Assert.assertEquals(behavior.judge(ai, fact), Advice.PLAY);
        library(14);
        Assert.assertEquals(behavior.judge(ai, fact), Advice.HOLD);
    }

    @Test
    public void rule9NeverAttacksWhoCantLose() {
        final Card thor = creature("Thor, God of Thunder", ai);
        first.setLife(-200, null);
        addCard("Darksteel Angel", first).setTapped(true);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(behavior.defender(ai), second);
        Assert.assertNotEquals(behavior.attacks(ai, thor, first, new Combat(ai)), Boolean.TRUE);
        Assert.assertEquals(behavior.attacks(ai, thor, second, new Combat(ai)), Boolean.TRUE);
    }

    @Test
    public void rule11DoctorOctopusMayNotEmptyTheLibrary() {
        final String octopus = "Doctor Octopus, Master Planner";
        final SpellAbility cast = spell(octopus);
        final SpellAbility hour = spell("Hour of Revelation");
        Assert.assertNotEquals(behavior.judge(ai, cast), Advice.HOLD);
        library(19);
        Assert.assertEquals(behavior.judge(ai, cast), Advice.HOLD);
        library(15);
        Assert.assertNotEquals(CardBehavior.judge(ai, hour), Advice.PLAY, "he isn't there");
        creature(octopus, ai);
        Assert.assertEquals(CardBehavior.judge(ai, hour), Advice.PLAY);
        phase(PhaseType.COMBAT_BEGIN);
        Assert.assertNotEquals(CardBehavior.judge(ai, hour), Advice.PLAY);
    }

    @Test
    public void spiderMan2099HitsWhatMatters() {
        final Card spider = creature("Spider-Man 2099", ai);
        final SpellAbility hit = spider.getTriggers().stream().map(t -> t.ensureAbility()).filter(a -> a.getApi() == ApiType.DealDamage).findFirst().orElseThrow();
        hit.setActivatingPlayer(ai);
        creature("Craw Wurm", first);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, hit), Advice.PLAY);
        Assert.assertEquals(hit.getTargets().getFirstTargetedPlayer(), first, "the biggest threat");
        final Card weakCommander = creature("Grizzly Bears", second);
        weakCommander.setCommander(true);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, hit), Advice.PLAY);
        Assert.assertEquals(hit.getTargetCard(), weakCommander);
        second.setLife(2, null);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, hit), Advice.PLAY);
        Assert.assertEquals(hit.getTargets().getFirstTargetedPlayer(), second);
    }

    @Test
    public void strengthOfWillSavesAnAttacker() {
        final SpellAbility will = spell("Strength of Will");
        final Card thor = creature("Thor, God of Thunder", ai);
        final Card wurm = creature("Craw Wurm", first);
        Assert.assertEquals(CardBehavior.judge(ai, will), Advice.HOLD, "nothing dies");
        phase(PhaseType.COMBAT_DECLARE_BLOCKERS);
        final Combat combat = new Combat(ai);
        combat.addAttacker(thor, first);
        game.getPhaseHandler().setCombat(combat);
        Assert.assertEquals(CardBehavior.judge(ai, will), Advice.HOLD, "not blocked");
        combat.addBlocker(thor, wurm);
        combat.setBlocked(thor, true);
        Assert.assertEquals(CardBehavior.judge(ai, will), Advice.PLAY);
        Assert.assertEquals(will.getTargetCard(), thor);
    }

    @Test
    public void strengthOfWillAnswersAWipe() {
        final SpellAbility will = spell("Strength of Will");
        final Card thor = creature("Thor, God of Thunder", ai);
        creature("Grizzly Bears", ai);
        final SpellAbility wrath = addCardToZone("Wrath of God", first, ZoneType.Hand).getFirstSpellAbility();
        wrath.setActivatingPlayer(first);
        game.getStack().addAndUnfreeze(wrath);
        Assert.assertEquals(CardBehavior.judge(ai, will), Advice.PLAY);
        Assert.assertEquals(will.getTargetCard(), thor);
    }
}
