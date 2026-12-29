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

/** The rules at the top of {@link TevalBehavior}, by number. */
public class TevalBehaviorTest extends AITest {
    private static final String TEVAL = "Teval, the Balanced Scale";
    private static final String JARAD = "Jarad, Golgari Lich Lord";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private TevalBehavior behavior;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new TevalBehavior();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(behavior);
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

    private DeckBehavior.Advice judge(final String card) {
        final SpellAbility sa = addCardToZone(card, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return behavior.judge(ai, sa);
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rules1And2TevalFirstAndNothingInUpkeep() {
        Assert.assertEquals(judge(TEVAL), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(judge("Putrefy"), DeckBehavior.Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, ai);
        Assert.assertEquals(judge("Putrefy"), DeckBehavior.Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.UPKEEP, first);
        Assert.assertEquals(judge("Putrefy"), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rule3HedronCrabMillsUs() {
        final SpellAbility sa = creature("Hedron Crab", ai).getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedPlayer(), ai);
    }

    @Test
    public void rule4TevalAttacksWhereNothingKillsIt() {
        final Card teval = creature(TEVAL, ai);
        creature("Colossal Dreadmaw", first);
        creature("Shivan Dragon", second);
        Assert.assertEquals(behavior.attacks(ai, teval, first, new Combat(ai)), Boolean.TRUE, "no flyers");
        Assert.assertEquals(behavior.attacks(ai, teval, second, new Combat(ai)), Boolean.FALSE, "a 5/5 flyer");
        ai.setLife(10, null);
        Assert.assertNull(behavior.attacks(ai, teval, first, new Combat(ai)));
    }

    @Test
    public void rule5DelveKeepsWhatWeNeed() {
        inGraveyard(ai, "Avenger of Zendikar", "Forest", "Swamp", "Island", "Reassembling Skeleton", "Sakura-Tribe Elder", "Putrefy");
        final CardCollection grave = new CardCollection(ai.getCardsIn(ZoneType.Graveyard));
        final List<String> exiled = ((PlayerControllerAi) ai.getController()).getAi().chooseCardsToDelve(3, grave).stream().map(Card::getName).toList();
        Assert.assertEquals(exiled, List.of("Putrefy", "Island", "Sakura-Tribe Elder"));
        Assert.assertEquals(grave.size(), 4);
        Assert.assertEquals(behavior.delveOrder(ai, grave).get(3).getName(), "Avenger of Zendikar");
    }

    @Test
    public void rule6JaradStaysInTheGraveyardWithFewLands() {
        final SpellAbility back = ability(addCardToZone(JARAD, ai, ZoneType.Graveyard), ApiType.ChangeZone);
        addCards("Swamp", 4, ai);
        addCards("Forest", 3, ai);
        Assert.assertEquals(behavior.judge(ai, back), DeckBehavior.Advice.HOLD);
        addCard("Forest", ai);
        Assert.assertEquals(behavior.judge(ai, back), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rule7VictimizeDoesNotTakeTeval() {
        creature(TEVAL, ai);
        Assert.assertEquals(judge("Victimize"), DeckBehavior.Advice.HOLD);
        creature("Stitcher's Supplier", ai);
        Assert.assertEquals(judge("Victimize"), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rule8LivingDeathOnlyWhenItFavoursUs() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        creature("Hill Giant", first);
        Assert.assertEquals(judge("Living Death"), DeckBehavior.Advice.PLAY);
        inGraveyard(second, "Shivan Dragon", "Craw Wurm", "Serra Angel");
        Assert.assertEquals(judge("Living Death"), DeckBehavior.Advice.HOLD, "an opponent gets more");
    }

    @Test
    public void rule8LivingDeathCountsWhatWeLose() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        creature("Craw Wurm", first);
        creature(TEVAL, ai);
        creature("Colossal Dreadmaw", ai);
        Assert.assertEquals(judge("Living Death"), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule10BigCreaturesWaitForFullGraveyards() {
        for (int i = 0; i < 5; i++) {
            Assert.assertEquals(judge("Consuming Aberration"), DeckBehavior.Advice.HOLD);
            inGraveyard(first, "Forest");
        }
        Assert.assertEquals(judge("Consuming Aberration"), DeckBehavior.Advice.NONE);
        Assert.assertEquals(judge("Lord of Extinction"), DeckBehavior.Advice.HOLD);
        inGraveyard(ai, "Forest", "Forest", "Forest", "Forest", "Forest");
        Assert.assertEquals(judge("Lord of Extinction"), DeckBehavior.Advice.HOLD, "no way to bring him back");
        final Card victimize = addCardToZone("Victimize", ai, ZoneType.Hand);
        Assert.assertEquals(judge("Lord of Extinction"), DeckBehavior.Advice.NONE);
        ai.getZone(ZoneType.Hand).remove(victimize);
        Assert.assertEquals(judge("Lord of Extinction"), DeckBehavior.Advice.HOLD);
        creature(JARAD, ai);
        Assert.assertEquals(judge("Lord of Extinction"), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rule13JaradKills() {
        final SpellAbility fling = ability(creature(JARAD, ai), ApiType.LoseLife);
        creature("Craw Wurm", ai);
        creature("Colossal Dreadmaw", ai);
        creature("Runeclaw Bear", ai);
        creature(TEVAL, ai);
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.HOLD);
        second.setLife(6, null);
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, fling).getName(), "Craw Wurm");
        second.setLife(4, null);
        Assert.assertNotEquals(behavior.sacrifice(ai, fling).getName(), TEVAL);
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
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.HOLD);
        inGraveyard(first, "Forest");
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, fling), lord);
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
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.HOLD);
        final SpellAbility murder = addCardToZone("Murder", first, ZoneType.Hand).getFirstSpellAbility();
        murder.setActivatingPlayer(first);
        murder.getTargets().add(lord);
        game.getStack().addAndUnfreeze(murder);
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.PLAY);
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
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.NONE);
        creature(JARAD, ai);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedCard().getName(), "Lord of Extinction");
    }

    @Test
    public void rule11VictimizeReturnsThePair() {
        creature("Stitcher's Supplier", ai);
        inGraveyard(ai, "Lord of Extinction", "Avenger of Zendikar", JARAD);
        final SpellAbility sa = addCardToZone("Victimize", ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, sa), DeckBehavior.Advice.PLAY);
        final List<String> targets = sa.getSubAbility().getTargets().getTargetCards().stream().map(Card::getName).sorted().toList();
        Assert.assertEquals(targets, List.of(JARAD, "Lord of Extinction"));
    }

    @Test
    public void rule14DigSpellsArePlayedUntilTheLibraryIsSmall() {
        for (final String card : List.of("Grisly Salvage", "Forbidden Alchemy", "Stitcher's Supplier")) {
            Assert.assertEquals(judge(card), DeckBehavior.Advice.PLAY, card);
        }
        for (final Card c : ai.getCardsIn(ZoneType.Library).subList(0, 15)) {
            ai.getZone(ZoneType.Library).remove(c);
        }
        Assert.assertEquals(judge("Grisly Salvage"), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rule15SkullProphetMillsBeforeOurTurn() {
        final SpellAbility mill = ability(creature("Skull Prophet", ai), ApiType.Mill);
        Assert.assertEquals(behavior.judge(ai, mill), DeckBehavior.Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, first);
        Assert.assertEquals(behavior.judge(ai, mill), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void rule16TakesTheMissingHalf() {
        final SpellAbility salvage = addCardToZone("Grisly Salvage", ai, ZoneType.Hand).getFirstSpellAbility();
        salvage.setActivatingPlayer(ai);
        inGraveyard(ai, "Avenger of Zendikar", JARAD, "Lord of Extinction");
        final CardCollection found = new CardCollection(ai.getCardsIn(ZoneType.Graveyard));
        Assert.assertNull(behavior.choose(ai, salvage, found), "lands come first");
        addCards("Forest", 4, ai);
        Assert.assertNotNull(behavior.choose(ai, salvage, found));
        final Card lord = addCardToZone("Lord of Extinction", ai, ZoneType.Hand);
        Assert.assertEquals(((Card) behavior.choose(ai, salvage, found)).getName(), JARAD);
        ai.getZone(ZoneType.Hand).remove(lord);
        creature(JARAD, ai);
        Assert.assertEquals(((Card) behavior.choose(ai, salvage, found)).getName(), "Lord of Extinction");
    }

    @Test
    public void rule17FetchesTheMissingHalf() {
        creature(JARAD, ai);
        inGraveyard(ai, "Lord of Extinction", "Avenger of Zendikar");
        final SpellAbility back = ability(addCard("Phyrexian Reclamation", ai), ApiType.ChangeZone);
        Assert.assertEquals(behavior.judge(ai, back), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(back.getTargets().getFirstTargetedCard().getName(), "Lord of Extinction");
        final SpellAbility channel = ability(addCardToZone("Shigeki, Jukai Visionary", ai, ZoneType.Hand), ApiType.ChangeZone);
        Assert.assertEquals(behavior.judge(ai, channel), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(channel.getXManaCostPaid(), Integer.valueOf(1));
        final SpellAbility conduit = ability(addCard("Conduit of Worlds", ai), ApiType.Play);
        Assert.assertEquals(behavior.judge(ai, conduit), DeckBehavior.Advice.NONE, "five mana needed");
        addCards("Forest", 5, ai);
        Assert.assertEquals(behavior.judge(ai, conduit), DeckBehavior.Advice.PLAY);
    }

    @Test
    public void rule13MultaniIsAGiantToo() {
        final SpellAbility fling = ability(creature(JARAD, ai), ApiType.LoseLife);
        final Card multani = creature("Multani, Yavimaya's Avatar", ai);
        addCards("Forest", 10, ai);
        first.setLife(20, null);
        second.setLife(20, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(behavior.judge(ai, fling), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, fling), multani);
    }
}
