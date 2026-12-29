package forge.ai;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules of alex-pod/strats/teval.md, by number. */
public class TevalStratTest extends AITest {
    private static final String TEVAL = "Teval, the Balanced Scale";
    private static final String JARAD = "Jarad, Golgari Lich Lord";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private TevalStrat strat;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        strat = new TevalStrat();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckStrat(strat);
        game.getPlayers().forEach(p -> fillLibrary(p, 30));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private void inGraveyard(final Player p, final String... names) {
        for (final String n : names) {
            addCardToZone(n, p, ZoneType.Graveyard);
        }
    }

    private DeckStrat.Advice judge(final String card) {
        final SpellAbility sa = addCardToZone(card, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return strat.judge(ai, sa);
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rules1And2TevalFirstAndNothingInUpkeep() {
        Assert.assertEquals(judge(TEVAL), DeckStrat.Advice.PLAY);
        Assert.assertEquals(judge("Putrefy"), DeckStrat.Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, ai);
        Assert.assertEquals(judge("Putrefy"), DeckStrat.Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, first);
        Assert.assertEquals(judge("Putrefy"), DeckStrat.Advice.NONE);
    }

    @Test
    public void rule3HedronCrabMillsUs() {
        final SpellAbility sa = creature("Hedron Crab", ai).getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(strat.aimTrigger(ai, sa), DeckStrat.Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedPlayer(), ai);
    }

    @Test
    public void rule4TevalAttacksWhereNothingKillsIt() {
        final Card teval = creature(TEVAL, ai);
        creature("Colossal Dreadmaw", first);
        creature("Shivan Dragon", second);
        Assert.assertEquals(strat.attacks(ai, teval, first, new Combat(ai)), Boolean.TRUE, "no flyers");
        Assert.assertEquals(strat.attacks(ai, teval, second, new Combat(ai)), Boolean.FALSE, "a 5/5 flyer");
        ai.setLife(10, null);
        Assert.assertNull(strat.attacks(ai, teval, first, new Combat(ai)));
    }

    @Test
    public void rule5DelveKeepsWhatWeNeed() {
        inGraveyard(ai, "Avenger of Zendikar", "Forest", "Swamp", "Island", "Reassembling Skeleton", "Sakura-Tribe Elder", "Putrefy");
        final CardCollection grave = new CardCollection(ai.getCardsIn(ZoneType.Graveyard));
        final List<String> exiled = ((PlayerControllerAi) ai.getController()).getAi().chooseCardsToDelve(3, grave).stream().map(Card::getName).toList();
        Assert.assertEquals(exiled, List.of("Putrefy", "Island", "Sakura-Tribe Elder"));
        Assert.assertEquals(grave.size(), 4);
        Assert.assertEquals(strat.delveOrder(ai, grave).get(3).getName(), "Avenger of Zendikar");
    }

    @Test
    public void rule6JaradStaysInTheGraveyardWithFewLands() {
        final SpellAbility back = ability(addCardToZone(JARAD, ai, ZoneType.Graveyard), ApiType.ChangeZone);
        addCards("Swamp", 4, ai);
        addCards("Forest", 3, ai);
        Assert.assertEquals(strat.judge(ai, back), DeckStrat.Advice.HOLD);
        addCard("Forest", ai);
        Assert.assertEquals(strat.judge(ai, back), DeckStrat.Advice.NONE);
    }

    @Test
    public void rule7VictimizeDoesNotTakeTeval() {
        creature(TEVAL, ai);
        Assert.assertEquals(judge("Victimize"), DeckStrat.Advice.HOLD);
        creature("Stitcher's Supplier", ai);
        Assert.assertEquals(judge("Victimize"), DeckStrat.Advice.NONE);
    }

    @Test
    public void rule8LivingDeathOnlyWhenItFavoursUs() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        creature("Hill Giant", first);
        Assert.assertEquals(judge("Living Death"), DeckStrat.Advice.PLAY);
        inGraveyard(second, "Shivan Dragon", "Craw Wurm", "Serra Angel");
        Assert.assertEquals(judge("Living Death"), DeckStrat.Advice.HOLD, "an opponent gets more");
    }

    @Test
    public void rule8LivingDeathCountsWhatWeLose() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        creature("Craw Wurm", first);
        creature(TEVAL, ai);
        creature("Colossal Dreadmaw", ai);
        Assert.assertEquals(judge("Living Death"), DeckStrat.Advice.HOLD);
    }

    @Test
    public void rule9NecromanticSelectionHitsTheOpponentsHarder() {
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        Assert.assertEquals(judge("Necromantic Selection"), DeckStrat.Advice.HOLD, "two creatures");
        creature("Craw Wurm", second);
        Assert.assertEquals(judge("Necromantic Selection"), DeckStrat.Advice.PLAY);
        creature(TEVAL, ai);
        creature("Shivan Dragon", ai);
        Assert.assertEquals(judge("Necromantic Selection"), DeckStrat.Advice.HOLD, "we lose too much");
    }

    @Test
    public void rule10BigCreaturesWaitForFullGraveyards() {
        for (int i = 0; i < 5; i++) {
            Assert.assertEquals(judge("Consuming Aberration"), DeckStrat.Advice.HOLD);
            inGraveyard(first, "Forest");
        }
        Assert.assertEquals(judge("Consuming Aberration"), DeckStrat.Advice.NONE);
        Assert.assertEquals(judge("Lord of Extinction"), DeckStrat.Advice.HOLD);
        inGraveyard(ai, "Forest", "Forest", "Forest", "Forest", "Forest");
        Assert.assertEquals(judge("Lord of Extinction"), DeckStrat.Advice.HOLD, "no way to bring him back");
        final Card victimize = addCardToZone("Victimize", ai, ZoneType.Hand);
        Assert.assertEquals(judge("Lord of Extinction"), DeckStrat.Advice.NONE);
        ai.getZone(ZoneType.Hand).remove(victimize);
        Assert.assertEquals(judge("Lord of Extinction"), DeckStrat.Advice.HOLD);
        creature(JARAD, ai);
        Assert.assertEquals(judge("Lord of Extinction"), DeckStrat.Advice.NONE);
    }

    @Test
    public void rule13JaradKills() {
        final SpellAbility fling = ability(creature(JARAD, ai), ApiType.LoseLife);
        creature("Craw Wurm", ai);
        creature("Colossal Dreadmaw", ai);
        creature("Runeclaw Bear", ai);
        creature(TEVAL, ai);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.HOLD);
        second.setLife(6, null);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.PLAY);
        Assert.assertEquals(strat.sacrifice(ai, fling).getName(), "Craw Wurm");
        second.setLife(4, null);
        Assert.assertNotEquals(strat.sacrifice(ai, fling).getName(), TEVAL);
    }

    @Test
    public void rule13JaradThrowsAGiantForHalfOfEveryLife() {
        final SpellAbility fling = ability(creature(JARAD, ai), ApiType.LoseLife);
        final Card lord = creature("Lord of Extinction", ai);
        first.setLife(30, null);
        second.setLife(20, null);
        for (int i = 0; i < 14; i++) {
            inGraveyard(first, "Forest");
        }
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(lord.getNetPower(), 14);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.HOLD);
        inGraveyard(first, "Forest");
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.PLAY);
        Assert.assertEquals(strat.sacrifice(ai, fling), lord);
    }

    @Test
    public void rule13JaradThrowsAGiantThatIsAboutToBeRemoved() {
        final SpellAbility fling = ability(creature(JARAD, ai), ApiType.LoseLife);
        final Card lord = creature("Lord of Extinction", ai);
        first.setLife(40, null);
        second.setLife(40, null);
        for (int i = 0; i < 12; i++) {
            inGraveyard(first, "Forest");
        }
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.HOLD);
        final SpellAbility murder = addCardToZone("Murder", first, ZoneType.Hand).getFirstSpellAbility();
        murder.setActivatingPlayer(first);
        murder.getTargets().add(lord);
        game.getStack().addAndUnfreeze(murder);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.PLAY);
    }

    @Test
    public void rule13TheWholeComboIsPaidAndHitsEveryone() {
        final Card jarad = creature(JARAD, ai);
        final Card lord = creature("Lord of Extinction", ai);
        addCards("Swamp", 2, ai);
        addCards("Forest", 2, ai);
        for (int i = 0; i < 25; i++) {
            inGraveyard(second, "Forest");
        }
        first.setLife(40, null);
        second.setLife(40, null);
        game.getAction().checkStateEffects(true);
        final List<SpellAbility> chosen = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        Assert.assertEquals(chosen.get(0).getHostCard(), jarad);
        Assert.assertTrue(ComputerUtil.handlePlayingSpellAbility(ai, chosen.get(0), null));
        game.getStack().resolveStack();
        Assert.assertTrue(lord.getGame().getCardsIn(ZoneType.Graveyard).stream().anyMatch(c -> c.getName().equals("Lord of Extinction")));
        Assert.assertEquals(first.getLife(), 15);
        Assert.assertEquals(second.getLife(), 15);
    }

    @Test
    public void rule11GetsTheMissingHalfBack() {
        final Card witness = creature("Timeless Witness", ai);
        final SpellAbility sa = witness.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        inGraveyard(ai, "Lord of Extinction", "Avenger of Zendikar");
        Assert.assertEquals(strat.aimTrigger(ai, sa), DeckStrat.Advice.NONE);
        creature(JARAD, ai);
        Assert.assertEquals(strat.aimTrigger(ai, sa), DeckStrat.Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedCard().getName(), "Lord of Extinction");
    }

    @Test
    public void rule11VictimizeReturnsThePair() {
        creature("Stitcher's Supplier", ai);
        inGraveyard(ai, "Lord of Extinction", "Avenger of Zendikar", JARAD);
        final SpellAbility sa = addCardToZone("Victimize", ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(strat.judge(ai, sa), DeckStrat.Advice.PLAY);
        final List<String> targets = sa.getSubAbility().getTargets().getTargetCards().stream().map(Card::getName).sorted().toList();
        Assert.assertEquals(targets, List.of(JARAD, "Lord of Extinction"));
    }

    @Test
    public void rule14DigSpellsArePlayedUntilTheLibraryIsSmall() {
        for (final String card : List.of("Grisly Salvage", "Forbidden Alchemy", "Stitcher's Supplier")) {
            Assert.assertEquals(judge(card), DeckStrat.Advice.PLAY, card);
        }
        for (final Card c : ai.getCardsIn(ZoneType.Library).subList(0, 15)) {
            ai.getZone(ZoneType.Library).remove(c);
        }
        Assert.assertEquals(judge("Grisly Salvage"), DeckStrat.Advice.NONE);
    }

    @Test
    public void rule15SkullProphetMillsBeforeOurTurn() {
        final SpellAbility mill = ability(creature("Skull Prophet", ai), ApiType.Mill);
        Assert.assertEquals(strat.judge(ai, mill), DeckStrat.Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, first);
        Assert.assertEquals(strat.judge(ai, mill), DeckStrat.Advice.PLAY);
    }

    @Test
    public void rule16TakesTheMissingHalf() {
        final SpellAbility salvage = addCardToZone("Grisly Salvage", ai, ZoneType.Hand).getFirstSpellAbility();
        salvage.setActivatingPlayer(ai);
        inGraveyard(ai, "Avenger of Zendikar", JARAD, "Lord of Extinction");
        final CardCollection found = new CardCollection(ai.getCardsIn(ZoneType.Graveyard));
        Assert.assertNull(strat.choose(ai, salvage, found), "lands come first");
        addCards("Forest", 4, ai);
        Assert.assertNotNull(strat.choose(ai, salvage, found));
        final Card lord = addCardToZone("Lord of Extinction", ai, ZoneType.Hand);
        Assert.assertEquals(((Card) strat.choose(ai, salvage, found)).getName(), JARAD);
        ai.getZone(ZoneType.Hand).remove(lord);
        creature(JARAD, ai);
        Assert.assertEquals(((Card) strat.choose(ai, salvage, found)).getName(), "Lord of Extinction");
    }

    @Test
    public void rule17FetchesTheMissingHalf() {
        creature(JARAD, ai);
        inGraveyard(ai, "Lord of Extinction", "Avenger of Zendikar");
        final SpellAbility back = ability(addCard("Phyrexian Reclamation", ai), ApiType.ChangeZone);
        Assert.assertEquals(strat.judge(ai, back), DeckStrat.Advice.PLAY);
        Assert.assertEquals(back.getTargets().getFirstTargetedCard().getName(), "Lord of Extinction");
        final SpellAbility channel = ability(addCardToZone("Shigeki, Jukai Visionary", ai, ZoneType.Hand), ApiType.ChangeZone);
        Assert.assertEquals(strat.judge(ai, channel), DeckStrat.Advice.PLAY);
        Assert.assertEquals(channel.getXManaCostPaid(), Integer.valueOf(1));
        final SpellAbility conduit = ability(addCard("Conduit of Worlds", ai), ApiType.Play);
        Assert.assertEquals(strat.judge(ai, conduit), DeckStrat.Advice.NONE, "five mana needed");
        addCards("Forest", 5, ai);
        Assert.assertEquals(strat.judge(ai, conduit), DeckStrat.Advice.PLAY);
    }

    @Test
    public void rule13MultaniIsAGiantToo() {
        final SpellAbility fling = ability(creature(JARAD, ai), ApiType.LoseLife);
        final Card multani = creature("Multani, Yavimaya's Avatar", ai);
        addCards("Forest", 10, ai);
        first.setLife(20, null);
        second.setLife(20, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(strat.judge(ai, fling), DeckStrat.Advice.PLAY);
        Assert.assertEquals(strat.sacrifice(ai, fling), multani);
    }
}
