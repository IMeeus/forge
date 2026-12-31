package forge.ai;

import java.util.Set;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.GameActionUtil;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link CardBehavior}, and that a deck goes before them. */
public class CardBehaviorTest extends PodAITest {
    private Game game;
    private Player ai;
    private Player first;
    private Player second;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        lobby().setCardBehavior(new CardBehavior());
        game.getPlayers().forEach(p -> fillLibrary(p, 30));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
    }

    private LobbyPlayerAi lobby() {
        return (LobbyPlayerAi) ai.getLobbyPlayer();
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

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private Advice judge(final String card) {
        return CardBehavior.judge(ai, spell(card));
    }

    @Test
    public void offUnlessAskedFor() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        lobby().setCardBehavior(null);
        Assert.assertEquals(judge("Living Death"), Advice.NONE);
    }

    @Test
    public void theDeckGoesFirst() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.HOLD;
            }
        });
        Assert.assertEquals(judge("Living Death"), Advice.HOLD);
        lobby().setDeckBehavior(new DeckBehavior() { });
        Assert.assertEquals(judge("Living Death"), Advice.PLAY, "a deck without an opinion");
    }

    private SpellAbility ability(final Card c, final java.util.function.Predicate<SpellAbility> which) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && !s.isManaAbility() && which.test(s)).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void celesDiscardsWhatWeCannotUse() {
        addCards("Mountain", 6, ai);
        final Card celes = creature("Celes, Rune Knight", ai);
        final SpellAbility sa = celes.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        final Card land = addCardToZone("Swamp", ai, ZoneType.Hand);
        final Card rise = addCardToZone("Rise of the Dark Realms", ai, ZoneType.Hand);
        addCardToZone("Mortify", ai, ZoneType.Hand);
        final forge.game.card.CardCollection hand = new forge.game.card.CardCollection(ai.getCardsIn(ZoneType.Hand));
        Assert.assertEquals(new java.util.HashSet<>(((PlayerControllerAi) ai.getController()).getAi().getCardsToDiscard(0, 3, hand, sa)), Set.of(land, rise));
        lobby().setCardBehavior(null);
        Assert.assertTrue(((PlayerControllerAi) ai.getController()).getAi().getCardsToDiscard(0, 3, hand, sa).isEmpty(), "Forge keeps everything");
    }

    @Test
    public void priestOnlyForAStrongCreature() {
        final Card priest = creature("Priest of Fell Rites", ai);
        final SpellAbility sa = ability(priest, s -> true);
        inGraveyard(ai, "Hill Giant");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        final Card dragon = addCardToZone("Shivan Dragon", ai, ZoneType.Graveyard);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), dragon);
        ai.setLife(7, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "it costs 3 life");
    }

    @Test
    public void stitchTogetherWaitsForThreshold() {
        inGraveyard(ai, "Shivan Dragon", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp");
        Assert.assertEquals(judge("Stitch Together"), Advice.HOLD);
        inGraveyard(ai, "Swamp");
        Assert.assertEquals(judge("Stitch Together"), Advice.PLAY);
    }

    @Test
    public void phoenixDownForADecentCreature() {
        addCards("Plains", 2, ai);
        final SpellAbility sa = ability(addCard("Phoenix Down", ai), s -> true);
        inGraveyard(ai, "Memnite", "Shivan Dragon");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        final Card celes = addCardToZone("Celes, Rune Knight", ai, ZoneType.Graveyard);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), celes);
    }

    @Test
    public void coinOfFateNeedsTwoStrongCreatures() {
        final SpellAbility sa = ability(addCard("Coin of Fate", ai), s -> true);
        inGraveyard(ai, "Shivan Dragon", "Memnite");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        inGraveyard(ai, "Avenger of Zendikar");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertTrue(CardBehavior.exile(ai, sa, 2).stream().noneMatch(c -> c.getName().equals("Memnite")));
    }

    @Test
    public void angerStaysInTheGraveyard() {
        final Card anger = addCardToZone("Anger", ai, ZoneType.Graveyard);
        Assert.assertEquals(CardBehavior.valueOnArrival(anger), 0);
        Assert.assertTrue(CardBehavior.valueOnArrival(addCardToZone("Anger", ai, ZoneType.Hand)) > 0);
    }

    @Test
    public void theTriadNeedsAFullGraveyard() {
        final Card triad = addCardToZone("The Warring Triad", ai, ZoneType.Graveyard);
        Assert.assertFalse(CardBehavior.isStrong(triad));
        inGraveyard(ai, "Swamp", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp");
        Assert.assertTrue(CardBehavior.isStrong(triad));
    }

    @Test
    public void rocksAreKeptUntilThereIsEnoughMana() {
        addCards("Swamp", 6, ai);
        final SpellAbility sphere = ability(addCard("Commander's Sphere", ai), s -> true);
        Assert.assertEquals(CardBehavior.judge(ai, sphere), Advice.HOLD);
        addCard("Swamp", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sphere), Advice.NONE);
    }

    @Test
    public void livingDeathOnlyWhenItFavoursUs() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        creature("Hill Giant", first);
        Assert.assertEquals(judge("Living Death"), Advice.PLAY);
        inGraveyard(second, "Shivan Dragon", "Craw Wurm", "Serra Angel");
        Assert.assertEquals(judge("Living Death"), Advice.HOLD, "an opponent gets more");
    }

    @Test
    public void livingDeathCountsWhatWeLose() {
        inGraveyard(ai, "Avenger of Zendikar", "Noxious Gearhulk");
        creature("Craw Wurm", first);
        creature("Teval, the Balanced Scale", ai);
        creature("Colossal Dreadmaw", ai);
        Assert.assertEquals(judge("Living Death"), Advice.HOLD);
    }

    @Test
    public void shinyImpetusGoesOnAnOpponent() {
        creature("Shivan Dragon", ai);
        Assert.assertEquals(judge("Shiny Impetus"), Advice.HOLD, "only our own creature");
        creature("Hill Giant", first);
        final Card wurm = creature("Craw Wurm", second);
        final SpellAbility sa = spell("Shiny Impetus");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), wurm);
    }

    @Test
    public void reanimateTakesTheBestCreatureWeCanAfford() {
        final SpellAbility sa = spell("Reanimate");
        inGraveyard(ai, "Runeclaw Bear");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "too small");
        inGraveyard(first, "Inferno Titan");
        inGraveyard(ai, "The Balrog of Moria");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard().getName(), "The Balrog of Moria");
        ai.setLife(16, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard().getName(), "Inferno Titan", "leaves 10 life");
        ai.setLife(15, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
    }

    @Test
    public void extractWaitsForAStrongCreature() {
        final SpellAbility sa = spell("Extract from Darkness");
        inGraveyard(ai, "Runeclaw Bear");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        inGraveyard(first, "Inferno Titan");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        final Card chosen = (Card) CardBehavior.choose(ai, sa.getSubAbility(), game.getCardsIn(ZoneType.Graveyard));
        Assert.assertEquals(chosen.getName(), "Inferno Titan");
    }

    @Test
    public void greedilyCountsWhatItsDamageKills() {
        final SpellAbility sa = spell("Too Greedily, Too Deep");
        inGraveyard(ai, "Bronze Guardian");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        inGraveyard(ai, "Inferno Titan");
        creature("Hill Giant", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard().getName(), "Inferno Titan");
        creature("Serra Angel", ai);
        creature("Serra Angel", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "it kills our own angels");
    }

    @Test
    public void subjugateForThreeCreatures() {
        creature("Runeclaw Bear", first);
        creature("Runeclaw Bear", second);
        creature("Craw Wurm", second);
        Assert.assertEquals(judge("Subjugate the Hobbits"), Advice.HOLD);
        creature("Runeclaw Bear", second);
        Assert.assertEquals(judge("Subjugate the Hobbits"), Advice.PLAY);
    }

    @Test
    public void knollspineSwapsASmallHand() {
        final Card dragon = creature("Knollspine Dragon", ai);
        final SpellAbility swap = dragon.getTriggers().get(0).ensureAbility();
        swap.setActivatingPlayer(ai);
        inHand(3);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, swap), Advice.HOLD, "no damage yet");
        first.receiveDamage(org.apache.commons.lang3.tuple.Pair.of(4, true));
        Assert.assertEquals(CardBehavior.aimTrigger(ai, swap), Advice.PLAY);
        Assert.assertEquals(swap.getSubAbility().getTargets().getFirstTargetedPlayer(), first);
        inHand(1);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, swap), Advice.HOLD, "four for four");
        Assert.assertEquals(judge("Knollspine Dragon"), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge("Knollspine Dragon"), Advice.PLAY);
    }

    private void inHand(final int cards) {
        for (int i = 0; i < cards; i++) {
            addCardToZone("Forest", ai, ZoneType.Hand);
        }
    }

    @Test
    public void summonsNeedsAnArmyOfThree() {
        addCards("Island", 2, ai);
        addCards("Mountain", 2, ai);
        final SpellAbility sa = spell("Summons of Saruman");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "X is 2");
        addCard("Mountain", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(3));
    }

    @Test
    public void summonsFlashbackLeavesWhatWeWantBack() {
        addCards("Island", 3, ai);
        addCards("Mountain", 3, ai);
        final Card summons = addCardToZone("Summons of Saruman", ai, ZoneType.Graveyard);
        inGraveyard(ai, "Inferno Titan", "Deep Analysis", "Forest", "Forest");
        final SpellAbility back = GameActionUtil.getAlternativeCosts(summons.getFirstSpellAbility(), ai, false).stream()
                .filter(SpellAbility::isFlashback).findFirst().orElseThrow();
        back.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, back), Advice.HOLD, "two lands to exile");
        inGraveyard(ai, "Forest");
        Assert.assertEquals(CardBehavior.judge(ai, back), Advice.PLAY);
        Assert.assertTrue(ComputerUtil.handlePlayingSpellAbility(ai, back, null));
        Assert.assertEquals(ai.getCardsIn(ZoneType.Exile).stream().filter(Card::isLand).count(), 3);
        Assert.assertTrue(ai.getCardsIn(ZoneType.Graveyard).anyMatch(c -> c.getName().equals("Inferno Titan")));
    }

    @Test
    public void forgeDoesNotAmassForNothing() {
        lobby().setCardBehavior(null);
        creature("Orcish Bowmasters", ai);
        final Card army = addToken("b_0_0_orc_army", ai);
        army.addCounterInternal(forge.game.card.CounterEnumType.P1P1, 2, ai, false, null, null);
        addCard("Island", ai);
        addCard("Mountain", ai);
        final SpellAbility sa = spell("Summons of Saruman");
        final AiController brain = ((PlayerControllerAi) ai.getController()).getAi();
        Assert.assertNotEquals(brain.canPlaySa(sa), AiPlayDecision.WillPlay);
        addCards("Mountain", 2, ai);
        Assert.assertEquals(brain.canPlaySa(sa), AiPlayDecision.WillPlay);
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(2));
    }

    private SpellAbility evoke(final String name) {
        final Card c = addCardToZone(name, ai, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        final SpellAbility sa = c.getSpellAbilities().stream().filter(SpellAbility::isEvoke)
                .findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private void phase(final PhaseType phase) {
        game.getPhaseHandler().devModeSet(phase, ai);
    }

    @Test
    public void hauntingVoyageForTwoGoodCreatures() {
        Assert.assertEquals(judge("Haunting Voyage"), Advice.HOLD, "an empty graveyard");
        inGraveyard(ai, "Lamentation", "Smokebraider");
        Assert.assertEquals(judge("Haunting Voyage"), Advice.HOLD, "one good one");
        inGraveyard(ai, "Shimmercreep");
        Assert.assertEquals(judge("Haunting Voyage"), Advice.PLAY);
    }

    @Test
    public void hauntingVoyageIsForetoldAfterCombat() {
        final Card c = addCardToZone("Haunting Voyage", ai, ZoneType.Hand);
        final SpellAbility sa = c.getAllPossibleAbilities(ai, false).stream().filter(SpellAbility::isForetelling).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void jubilationForAnAttack() {
        creature("Hill Giant", ai);
        Assert.assertEquals(judge("Jubilation"), Advice.HOLD);
        creature("Hill Giant", ai);
        Assert.assertEquals(judge("Jubilation"), Advice.PLAY);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(judge("Jubilation"), Advice.NONE, "as a creature");
    }

    @Test
    public void enduranceAndFuryAreNotForACard() {
        addCardToZone("Craw Wurm", ai, ZoneType.Hand);
        addCardToZone("Hill Giant", ai, ZoneType.Hand);
        final SpellAbility endurance = evoke("Endurance");
        final SpellAbility fury = evoke("Fury");
        Assert.assertEquals(CardBehavior.judge(ai, endurance), Advice.HOLD);
        Assert.assertEquals(CardBehavior.judge(ai, fury), Advice.HOLD);
        Assert.assertEquals(judge("Endurance"), Advice.NONE, "for mana");
        inGraveyard(first, "Shivan Dragon", "Inferno Titan", "Avenger of Zendikar");
        Assert.assertEquals(CardBehavior.judge(ai, endurance), Advice.NONE);
        Assert.assertEquals(CardBehavior.judge(ai, fury), Advice.HOLD);
        creature("Craw Wurm", first);
        ai.setLife(5, null);
        Assert.assertEquals(CardBehavior.judge(ai, fury), Advice.NONE, "we would die");
    }

    @Test
    public void wildspeakerDrawsFromFourPower() {
        phase(PhaseType.MAIN2);
        creature("Hill Giant", ai);
        Assert.assertEquals(judge("Return of the Wildspeaker"), Advice.HOLD);
        creature("Craw Wurm", ai);
        final SpellAbility sa = spell("Return of the Wildspeaker");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getSubAbility().getApi(), ApiType.Draw);
        for (int i = 0; i < 4; i++) {
            addCardToZone("Forest", ai, ZoneType.Hand);
        }
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "a full hand");
    }

    @Test
    public void wildspeakerKnocksOut() {
        final Card giant = creature("Hill Giant", ai);
        final SpellAbility sa = spell("Return of the Wildspeaker");
        phase(PhaseType.COMBAT_DECLARE_BLOCKERS);
        final Combat combat = new Combat(ai);
        combat.addAttacker(giant, first);
        combat.setBlocked(giant, false);
        game.getPhaseHandler().setCombat(combat);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        first.setLife(6, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getSubAbility().getApi(), ApiType.PumpAll);
    }

    private SpellAbility enters(final String name, final ApiType api) {
        final SpellAbility sa = creature(name, ai).getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == api)
                .findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void foundationBreakerSparesOurs() {
        addCard("Sol Ring", ai);
        final SpellAbility sa = enters("Foundation Breaker", ApiType.Destroy);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.HOLD);
        addCard("Sol Ring", first);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.NONE);
    }

    @Test
    public void impulsivityDoesNotWipeOurBoard() {
        creature("Craw Wurm", ai);
        creature("Hill Giant", first);
        final SpellAbility sa = enters("Impulsivity", ApiType.Play);
        inGraveyard(first, "Wrath of God", "Living Death", "Fireball");
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.HOLD);
        inGraveyard(first, "Rise of the Dark Realms", "Shivan Dragon");
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard().getName(), "Rise of the Dark Realms");
    }

    @Test
    public void ashlingEvokesWhatDoesSomething() {
        creature("Ashling, the Limitless", ai);
        Assert.assertEquals(CardBehavior.judge(ai, evoke("Lamentation")), Advice.PLAY);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, evoke("Lamentation")), Advice.HOLD, "the copy could not attack");
    }

    @Test
    public void theDeckOverrulesTheNewCardsToo() {
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return Advice.PLAY;
            }
        });
        for (final String n : new String[] {"Haunting Voyage", "Jubilation", "Return of the Wildspeaker"}) {
            Assert.assertEquals(judge(n), Advice.PLAY, n);
        }
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    /** The end of the turn before ours. */
    private void endBeforeOurs() {
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, first);
        Assert.assertTrue(game.getPhaseHandler().isPlayerNextTurn(ai));
    }

    @Test
    public void toxicDelugeWithTheSmallestX() {
        final SpellAbility sa = spell("Toxic Deluge");
        creature("Grizzly Bears", first);
        creature("Grizzly Bears", second);
        creature("Craw Wurm", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "two creatures");
        creature("Hill Giant", second);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(3));
        ai.setLife(12, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "keeps 10 life");
    }

    @Test
    public void cullingRitualWhenTheyLoseMore() {
        final SpellAbility sa = spell("Culling Ritual");
        addCard("Sol Ring", first);
        addCard("Sol Ring", second);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        creature("Grizzly Bears", second);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        addCard("Sol Ring", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
    }

    @Test
    public void hermitDruidFindsALand() {
        final SpellAbility sa = ability(creature("Hermit Druid", ai), ApiType.DigUntil);
        fillLibrary(ai, 10);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY, "no land in hand");
        addCardToZone("Forest", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        endBeforeOurs();
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        while (ai.getCardsIn(ZoneType.Library).size() > 30) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
    }

    @Test
    public void exsanguinateForEnough() {
        final SpellAbility sa = spell("Exsanguinate");
        addCards("Swamp", 6, ai);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "X is 4");
        first.setLife(4, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        first.setLife(40, null);
        addCard("Swamp", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        phase(PhaseType.MAIN1);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
    }

    @Test
    public void cullingTheWeakForSomethingBig() {
        final SpellAbility sa = spell("Culling the Weak");
        addCards("Swamp", 4, ai);
        addToken("bg_1_1_pest_lifegain", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        addCardToZone("Beledros Witherbloom", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "nothing makes green mana");
        addCards("Forest", 1, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void wightSacrificesOnlySmallCreatures() {
        final SpellAbility sa = ability(creature("Wight of the Reliquary", ai), ApiType.ChangeZone);
        creature("Craw Wurm", ai);
        endBeforeOurs();
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        final Card pest = addToken("bg_1_1_pest_lifegain", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(CardBehavior.sacrifice(ai, sa), pest);
    }

    @Test
    public void roasterDevoursSmallTokens() {
        final Card roaster = creature("Ribtruss Roaster", ai);
        final Card pest = addToken("bg_1_1_pest_lifegain", ai);
        creature("Craw Wurm", ai);
        final SpellAbility sa = roaster.getReplacementEffects().stream().map(r -> r.getOverridingAbility())
                .filter(s -> s != null && s.getApi() == ApiType.Sacrifice).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.sacrificeAnyNumber(ai, sa, ai.getCreaturesInPlay(), 10), new CardCollection(pest));
    }

    @Test
    public void beledrosPaysForSomethingBig() {
        final SpellAbility sa = ability(creature("Beledros Witherbloom", ai), ApiType.UntapAll);
        addCards("Swamp", 6, ai).forEach(l -> l.setTapped(true));
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        addCardToZone("Creakwood Liege", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "not expensive enough for 10 life");
        addCardToZone("Craw Wurm", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        ai.setLife(24, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
    }

    @Test
    public void sanguinistHelpsWhoGetsThrough() {
        final Card sanguinist = creature("Stensian Sanguinist", ai);
        final Card sengir = creature("Sengir, the Dark Baron", ai);
        creature("Grizzly Bears", first);
        final SpellAbility sa = sanguinist.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        final Combat combat = new Combat(ai);
        combat.addAttacker(sanguinist, first);
        combat.addAttacker(sengir, first);
        game.getPhaseHandler().setCombat(combat);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), sengir);
    }

    @Test
    public void deadlyBrewAndKyoshi() {
        Assert.assertEquals(judge("Deadly Brew"), Advice.NONE);
        Assert.assertEquals(judge("The Legend of Kyoshi"), Advice.HOLD);
        creature("Craw Wurm", ai);
        Assert.assertEquals(judge("Deadly Brew"), Advice.HOLD);
        Assert.assertEquals(judge("The Legend of Kyoshi"), Advice.NONE);
    }

    @Test
    public void theDeckOverrulesWhatIsSacrificed() {
        final SpellAbility sa = ability(creature("Wight of the Reliquary", ai), ApiType.ChangeZone);
        final Card wurm = creature("Craw Wurm", ai);
        addToken("bg_1_1_pest_lifegain", ai);
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Card sacrifice(final Player p, final SpellAbility s) {
                return wurm;
            }
        });
        Assert.assertEquals(CardBehavior.sacrifice(ai, sa), wurm);
    }

    @Test
    public void planarEngineeringNeedsBasicLands() {
        final SpellAbility sa = spell("Planar Engineering");
        while (!ai.getCardsIn(ZoneType.Library).isEmpty()) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        addCardToZone("Forest", ai, ZoneType.Library);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        for (int i = 0; i < 3; i++) {
            addCardToZone("Swamp", ai, ZoneType.Library);
        }
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void restorativeTechniqueNeedsNoCreature() {
        final SpellAbility sa = spell("Restorative Technique");
        addCardToZone("Forest", ai, ZoneType.Library);
        final SpellAbility counter = sa.getSubAbility().getSubAbility();
        creature("Grizzly Bears", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedPlayer(), ai);
        Assert.assertTrue(counter.getTargets().isEmpty());
        final Card ours = creature("Grizzly Bears", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(counter.getTargetCard(), ours);
    }

    @Test
    public void finalActChoosesWhatItNeeds() {
        final SpellAbility sa = spell("Final Act");
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "two creatures");
        addCard("Ajani Steadfast", first);
        addCard("Teferi, Temporal Archmage", second);
        creature("Craw Wurm", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY, "two planeswalkers");
        Assert.assertTrue(sa.getChosenList().stream().noneMatch(m -> "Creature".equals(m.getParam("ValidCards"))));
        creature("Craw Wurm", second);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getChosenList().size(), 3, "creatures, planeswalkers and graveyards");
    }

    /** A fix in Forge itself, not card behavior. */
    @Test
    public void jaceIsPaidOnlyToAttackHim() {
        final Card jace = addCard("Jace, Multiverse Architect", first);
        jace.setCounters(forge.game.card.CounterEnumType.LOYALTY, 4);
        final SpellAbility sa = jace.getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(first);
        addCards("Swamp", 5, ai);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_BEGIN, ai);
        game.getAction().checkStateEffects(true);
        final forge.game.cost.Cost cost = new forge.game.cost.Cost("2", false);
        final forge.util.collect.FCollection<Player> payers = new forge.util.collect.FCollection<>(ai);
        final SpellAbilityAi effect = SpellApiToAi.Converter.get(sa);
        Assert.assertFalse(effect.willPayUnlessCost(ai, sa, cost, false, payers), "nothing to attack with");
        creature("Craw Wurm", ai);
        Assert.assertTrue(effect.willPayUnlessCost(ai, sa, cost, false, payers), "the Wurm attacks Jace");
        creature("Colossal Dreadmaw", first);
        creature("Colossal Dreadmaw", first);
        Assert.assertFalse(effect.willPayUnlessCost(ai, sa, cost, false, payers), "nobody attacks");
    }

    @Test
    public void insurrection() {
        creature("Craw Wurm", ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        Assert.assertEquals(judge("Insurrection"), Advice.HOLD, "18 power");
        second.setLife(18, null);
        Assert.assertEquals(judge("Insurrection"), Advice.PLAY);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge("Insurrection"), Advice.HOLD, "combat is over");
    }

    @Test
    public void theRiseOfSozin() {
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        Assert.assertEquals(judge("The Rise of Sozin"), Advice.HOLD);
        creature("Craw Wurm", second);
        Assert.assertEquals(judge("The Rise of Sozin"), Advice.PLAY);
        creature("Craw Wurm", ai);
        creature("Craw Wurm", ai);
        Assert.assertEquals(judge("The Rise of Sozin"), Advice.HOLD);
    }

    @Test
    public void erebossIntervention() {
        final SpellAbility sa = spell("Erebos's Intervention");
        inGraveyard(first, "Craw Wurm");
        addCards("Swamp", 5, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "not for graveyards");
        final Card dragon = creature("Shivan Dragon", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "too large for X=4");
        addCards("Swamp", 1, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(5));
        Assert.assertEquals(sa.getChosenList().get(0).getTargetCard(), dragon);
    }

    @Test
    public void headlinerScarlett() {
        Assert.assertEquals(judge("Headliner Scarlett"), Advice.PLAY);
        final Card scarlett = creature("Headliner Scarlett", ai);
        final SpellAbility sa = scarlett.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.Effect).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedPlayer(), first);
        second.setLife(3, null);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargets().getFirstTargetedPlayer(), second);
    }

    @Test
    public void hasteBeforeCombat() {
        final SpellAbility sa = spell("Smellerbee, Rebel Fighter");
        addCards("Mountain", 5, ai);
        addCardToZone("Fire Sages", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "no mana for both");
        addCards("Mountain", 1, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.NONE);
        ai.getLandsInPlay().get(0).setTapped(true);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.NONE);
    }

    @Test
    public void expedite() {
        final SpellAbility sa = spell("Expedite");
        final Card wurm = creature("Craw Wurm", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "it can attack already");
        final Card late = addCard("Craw Wurm", ai);
        late.setSickness(true);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), late);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertNotEquals(wurm, late);
    }

    @Test
    public void theLastAgniKai() {
        final SpellAbility sa = spell("The Last Agni Kai");
        final Card wurm = creature("Craw Wurm", ai);
        final Card giant = creature("Shivan Dragon", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "both would die");
        final Card strong = creature("Colossal Dreadmaw", ai);
        strong.setDamage(0);
        strong.addCounterInternal(forge.game.card.CounterEnumType.P1P1, 1, ai, false, null, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), strong);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), giant);
        Assert.assertNotEquals(wurm, strong);
    }

    @Test
    public void chaliceNeedsACounter() {
        addCards("Swamp", 1, ai);
        Assert.assertEquals(judge("Everflowing Chalice"), Advice.HOLD);
        addCards("Swamp", 1, ai);
        Assert.assertEquals(judge("Everflowing Chalice"), Advice.PLAY);
        addCards("Swamp", 4, ai);
        Assert.assertEquals(judge("Everflowing Chalice"), Advice.HOLD, "other spells first");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge("Everflowing Chalice"), Advice.PLAY);
    }

    @Test
    public void whatCostsNothing() {
        creature("Craw Wurm", ai);
        final forge.game.spellability.Spell wrath = (forge.game.spellability.Spell) spell("Wrath of God");
        final AiController brains = ((PlayerControllerAi) ai.getController()).getAi();
        creature("Craw Wurm", first);
        Assert.assertEquals(brains.canPlayFromEffectAI(wrath, false, true), AiPlayDecision.AnotherTime);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        Assert.assertTrue(CardBehavior.allowsForFree(ai, wrath.getHostCard()));
        Assert.assertFalse(CardBehavior.allowsForFree(ai, spell("Fireball").getHostCard()));
        Assert.assertFalse(CardBehavior.allowsForFree(ai, spell("Living Death").getHostCard()));
        lobby().setCardBehavior(null);
        Assert.assertTrue(CardBehavior.allowsForFree(ai, spell("Living Death").getHostCard()), "Forge decides");
    }

    @Test
    public void leftoverManaForTheChalice() {
        final SpellAbility chalice = spell("Everflowing Chalice");
        Assert.assertFalse(CardBehavior.comesLast(ai, chalice));
        Assert.assertTrue(CardBehavior.comesLast(ai, spell("Borne Upon a Wind")));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertTrue(CardBehavior.comesLast(ai, chalice));
        final java.util.List<SpellAbility> all = new java.util.ArrayList<>(java.util.List.of(chalice, spell("Hill Giant")));
        DeckBehavior.sortByPriority(ai, all);
        Assert.assertEquals(all.get(1), chalice);
    }

    @Test
    public void decreeOfPain() {
        lobby().setTableBehavior(TableBehavior.ALL);
        final SpellAbility cycle = addCardToZone("Decree of Pain", ai, ZoneType.Hand).getSpellAbilities().stream().filter(SpellAbility::isCycling).findFirst().orElseThrow();
        cycle.setActivatingPlayer(ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        Assert.assertEquals(judge("Decree of Pain"), Advice.HOLD);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD);
        creature("Grizzly Bears", second);
        Assert.assertEquals(judge("Decree of Pain"), Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD, "one small one");
        creature("Grizzly Bears", second);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.PLAY);
        creature("Grizzly Bears", ai);
        creature("Grizzly Bears", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD, "ours die too");
    }

    @Test
    public void rakdosCharm() {
        final SpellAbility sa = spell("Rakdos Charm");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        addCard("Sol Ring", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "a mana rock");
        final Card altar = addCard("Gilded Lotus", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "a mana rock");
        final Card mirror = addCard("Akroma's Memorial", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), mirror);
        Assert.assertNotEquals(altar, mirror);
        creature("Grizzly Bears", second);
        creature("Grizzly Bears", second);
        second.setLife(2, null);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getSubAbility().getApi(), ApiType.RepeatEach, "it knocks a player out");
    }

    @Test
    public void rakdosJoinsUpForAStrongCreature() {
        inGraveyard(ai, "Hill Giant");
        Assert.assertEquals(judge("Rakdos Joins Up"), Advice.HOLD);
        inGraveyard(first, "Shivan Dragon");
        Assert.assertEquals(judge("Rakdos Joins Up"), Advice.HOLD, "not ours");
        final Card dragon = addCardToZone("Shivan Dragon", ai, ZoneType.Graveyard);
        Assert.assertEquals(judge("Rakdos Joins Up"), Advice.PLAY);
        final SpellAbility back = addCard("Rakdos Joins Up", ai).getTriggers().get(0).ensureAbility();
        back.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, back), Advice.PLAY);
        Assert.assertEquals(back.getTargetCard(), dragon);
    }

    @Test
    public void borneUponAWindForTheCard() {
        Assert.assertEquals(judge("Borne Upon a Wind"), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge("Borne Upon a Wind"), Advice.PLAY);
    }

    @Test
    public void grishnakhTakesSomething() {
        final String name = "Grishnákh, Brash Instigator";
        creature("Craw Wurm", first);
        Assert.assertEquals(judge(name), Advice.HOLD, "too strong for an Army of 2");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge(name), Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        creature("Grizzly Bears", first);
        Assert.assertEquals(judge(name), Advice.PLAY);
    }

    @Test
    public void monstrosityBeforeCombat() {
        final SpellAbility sa = spell("Monstrosity of the Lake");
        addCards("Island", 9, ai);
        creature("Craw Wurm", ai);
        final Card theirs = creature("Craw Wurm", first);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.NONE, "one mana short");
        addCard("Island", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        theirs.setTapped(true);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.NONE, "nothing to tap");
        theirs.setTapped(false);
        final Card kraken = game.getAction().moveToPlay(sa.getHostCard(), ai, null, null);
        game.getTriggerHandler().resetActiveTriggers();
        final SpellAbility tap = kraken.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.TapAll).findFirst().orElseThrow();
        tap.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, tap), Advice.PLAY);
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();
        while (!game.getStack().isEmpty()) {
            game.getStack().resolveStack();
        }
        Assert.assertTrue(theirs.isTapped(), "really paid");
        theirs.setTapped(false);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, tap), Advice.NONE);
    }

    @Test
    public void cyclingWhatIsTooExpensive() {
        final Card kraken = addCardToZone("Monstrosity of the Lake", ai, ZoneType.Hand);
        final Card balrog = addCardToZone("The Balrog of Moria", ai, ZoneType.Hand);
        final java.util.function.Function<Card, SpellAbility> cycling = c -> {
            final SpellAbility sa = c.getSpellAbilities().stream().filter(SpellAbility::isCycling).findFirst().orElseThrow();
            sa.setActivatingPlayer(ai);
            return sa;
        };
        addCards("Swamp", 4, ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycling.apply(kraken)), Advice.NONE);
        Assert.assertEquals(CardBehavior.judge(ai, cycling.apply(balrog)), Advice.NONE);
        addCard("Swamp", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycling.apply(balrog)), Advice.HOLD);
        Assert.assertEquals(CardBehavior.judge(ai, cycling.apply(kraken)), Advice.NONE);
        addCard("Swamp", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycling.apply(kraken)), Advice.HOLD);
    }

    /** Forge cycles whatever it can in a deck with a card like Living End. */
    @Test
    public void cyclingInADeckWithLivingEnd() {
        addCardToZone("Living End", ai, ZoneType.Library);
        for (int i = 0; i < 12; i++) {
            addCardToZone("Island", ai, ZoneType.Library);
        }
        addCardToZone("Monstrosity of the Lake", ai, ZoneType.Hand);
        addCards("Swamp", 6, ai);
        final AiController brains = ((PlayerControllerAi) ai.getController()).getAi();
        final java.util.function.BooleanSupplier cycles = () -> {
            final java.util.List<SpellAbility> chosen = brains.chooseSpellAbilityToPlay();
            return chosen != null && chosen.get(0).isCycling();
        };
        Assert.assertFalse(cycles.getAsBoolean());
        lobby().setCardBehavior(null);
        Assert.assertTrue(cycles.getAsBoolean(), "Forge");
    }

    @Test
    public void primordialsAfterCombat() {
        Assert.assertEquals(judge("Diluvian Primordial"), Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge("Sepulchral Primordial"), Advice.PLAY);
    }

    @Test
    public void dreamHarvestBeforeCombat() {
        Assert.assertEquals(judge("Dream Harvest"), Advice.PLAY);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(judge("Dream Harvest"), Advice.NONE);
    }

    @Test
    public void tappingEverythingOfTheOpponents() {
        final Card trigger = creature("Monstrosity of the Lake", ai);
        final SpellAbility tap = trigger.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.TapAll).findFirst().orElseThrow();
        tap.setActivatingPlayer(ai);
        addCards("Island", 5, ai);
        lobby().setCardBehavior(null);
        final AiController brains = ((PlayerControllerAi) ai.getController()).getAi();
        Assert.assertFalse(brains.doTrigger(tap, false), "nothing to tap");
        creature("Craw Wurm", first);
        Assert.assertTrue(brains.doTrigger(tap, false));
    }

    @Test
    public void chainerForAStrongCreature() {
        final SpellAbility sa = ability(creature("Chainer, Nightmare Adept", ai), s -> true);
        addCardToZone("Swamp", ai, ZoneType.Hand);
        addCards("Swamp", 6, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        final SpellAbility wurm = addCardToZone("Noxious Gearhulk", ai, ZoneType.Graveyard).getFirstSpellAbility();
        wurm.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, wurm), Advice.PLAY);
        ai.getLandsInPlay().get(0).setTapped(true);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "too little mana");
    }

    /** The deck goes first with these too. */
    @Test
    public void theDeckGoesFirstWithNewCards() {
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        second.setLife(5, null);
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player player, final SpellAbility sa) {
                return Advice.HOLD;
            }

            @Override
            protected Advice aimTrigger(final Player player, final SpellAbility sa) {
                return Advice.HOLD;
            }
        });
        for (final String card : new String[] {"Insurrection", "The Rise of Sozin", "Erebos's Intervention", "Headliner Scarlett", "Urabrask the Hidden", "The Last Agni Kai", "Expedite",
                "Everflowing Chalice", "Decree of Pain", "Rakdos Charm", "Rakdos Joins Up", "Borne Upon a Wind", "Arcane Denial", "Chainer, Nightmare Adept"}) {
            Assert.assertEquals(judge(card), Advice.HOLD, card);
        }
    }

    private SpellAbility chosen() {
        game.getAction().checkStateEffects(true);
        final java.util.List<SpellAbility> all = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        return all == null || all.isEmpty() ? null : all.get(0);
    }

    @Test
    public void carnariumComesAfterSpells() {
        addCards("Swamp", 4, ai);
        addCards("Mountain", 2, ai);
        final Card carnarium = addCardToZone("Rakdos Carnarium", ai, ZoneType.Hand);
        Assert.assertNull(chosen(), "after combat");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(chosen().getHostCard(), carnarium);
        addCardToZone("Warstorm Surge", ai, ZoneType.Hand);
        Assert.assertEquals(chosen().getHostCard().getName(), "Warstorm Surge");
    }

    @Test
    public void carnariumReturnsATappedLand() {
        final Card carnarium = addCard("Rakdos Carnarium", ai);
        carnarium.setTapped(true);
        addCards("Swamp", 2, ai);
        final Card tapped = addCard("Mountain", ai);
        tapped.setTapped(true);
        final SpellAbility back = carnarium.getTriggers().get(0).ensureAbility();
        back.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.choose(ai, back, ai.getLandsInPlay()), tapped);
    }

    @Test
    public void archfiendDoublesWhatAnAttackCosts() {
        creature("Archfiend of Despair", first);
        final Combat combat = new Combat(first);
        combat.addAttacker(creature("Craw Wurm", first), ai);
        Assert.assertEquals(ComputerUtilCombat.lifeThatWouldRemain(ai, combat), 28);
        lobby().setCardBehavior(null);
        Assert.assertEquals(ComputerUtilCombat.lifeThatWouldRemain(ai, combat), 34);
    }

    @Test
    public void archfiendAttacksWhoItKnocksOut() {
        final Card archfiend = creature("Archfiend of Despair", ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        second.setLife(12, null);
        second.setLifeLostThisTurn(0);
        Assert.assertEquals(CardBehavior.lifeToTake(ai, second), 6);
        Assert.assertEquals(CardBehavior.defender(ai), second);
        final Combat combat = new Combat(ai);
        new AiAttackController(ai).declareAttackers(combat);
        Assert.assertEquals(combat.getDefenderByAttacker(archfiend), second);
    }

    @Test
    public void lightUpTheStageAtFullCostComesLast() {
        final SpellAbility stage = spell("Light Up the Stage");
        Assert.assertEquals(CardBehavior.judge(ai, stage), Advice.HOLD);
        Assert.assertTrue(CardBehavior.comesLast(ai, stage));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, stage), Advice.NONE);
    }

    @Test
    public void demonstrationKillsWhatMatters() {
        creature("Grizzly Bears", second);
        Assert.assertEquals(judge("Iroh's Demonstration"), Advice.HOLD);
        final Card commander = creature("Hill Giant", first);
        commander.setCommander(true);
        final SpellAbility sa = spell("Iroh's Demonstration");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), commander);
        commander.setCommander(false);
        creature("Llanowar Elves", second);
        creature("Llanowar Elves", first);
        Assert.assertEquals(judge("Iroh's Demonstration"), Advice.PLAY);
    }

    @Test
    public void riseOfSozinSearchesAnOpponent() {
        creature("Craw Wurm", second);
        final Card rise = addCard("The Rise of Sozin", ai);
        final SpellAbility name = rise.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == forge.game.ability.ApiType.NameCard).findFirst().orElseThrow();
        name.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, name), Advice.PLAY);
        Assert.assertEquals(name.getSubAbility().getTargets().getFirstTargetedPlayer(), second);
    }

    @Test
    public void kohTakesNoUpkeepCosts() {
        final Card koh = addCard("Koh, the Face Stealer", ai);
        final SpellAbility choose = koh.getSpellAbilities().stream().filter(s -> s.getApi() == ApiType.ChooseCard).findFirst().orElseThrow();
        choose.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, choose), Advice.HOLD, "nothing exiled");
        final Card abomination = addCardToZone("Smothering Abomination", ai, ZoneType.Exile);
        abomination.setExiledWith(koh);
        Assert.assertEquals(CardBehavior.judge(ai, choose), Advice.HOLD);
        final Card sages = addCardToZone("Fire Sages", ai, ZoneType.Exile);
        sages.setExiledWith(koh);
        Assert.assertEquals(CardBehavior.judge(ai, choose), Advice.NONE);
        Assert.assertEquals(CardBehavior.choose(ai, choose, java.util.List.of(abomination, sages)), sages);
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player player, final SpellAbility sa) {
                return Advice.PLAY;
            }
        });
        Assert.assertEquals(CardBehavior.judge(ai, choose), Advice.PLAY, "the deck decides first");
    }

    @Test
    public void foggySwampVisionsIsKept() {
        final SpellAbility visions = addCardToZone("Foggy Swamp Visions", ai, ZoneType.Hand).getFirstSpellAbility();
        visions.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, visions), Advice.HOLD);
    }

    private AiController brain() {
        return ((PlayerControllerAi) ai.getController()).getAi();
    }

    private SpellAbility trigger(final Card c, final ApiType api) {
        final SpellAbility sa = c.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s != null && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private void deckSays(final Advice advice) {
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Advice judge(final Player p, final SpellAbility sa) {
                return advice;
            }
        });
    }

    @Test
    public void agrusSuspectsAndThenExiles() {
        final SpellAbility sa = trigger(creature("Agrus Kos, Spirit of Justice", ai), ApiType.Branch);
        final Card bear = creature("Runeclaw Bear", first);
        final Card dragon = creature("Shivan Dragon", second);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), dragon, "nobody is suspected: the best");
        bear.setSuspected(true);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), bear, "this one is exiled");
    }

    @Test
    public void equipmentGoesToSomeoneWhoStays() {
        final Card alexios = creature("Alexios, Deimos of Kosmos", ai);
        final Card giant = creature("Hill Giant", ai);
        final SpellAbility boots = ability(addCard("Swiftfoot Boots", ai), SpellAbility::isEquip);
        boots.getTargets().add(alexios);
        Assert.assertTrue(CardBehavior.carrierStays(ai, boots));
        Assert.assertEquals(boots.getTargetCard(), giant);
        game.getAction().moveToGraveyard(giant, null);
        boots.resetTargets();
        boots.getTargets().add(alexios);
        Assert.assertFalse(CardBehavior.carrierStays(ai, boots), "nobody else");
        lobby().setCardBehavior(null);
        Assert.assertTrue(CardBehavior.carrierStays(ai, boots));
    }

    @Test
    public void blackbladeForThreeOnALegend() {
        final Card blade = addCard("Blackblade Reforged", ai);
        final SpellAbility seven = ability(blade, s -> s.isEquip() && DeckBehavior.cost(s) == 7);
        creature("Alexios, Deimos of Kosmos", ai);
        Assert.assertEquals(CardBehavior.judge(ai, seven), Advice.NONE, "he does not count");
        creature("King T'Challa", ai);
        Assert.assertEquals(CardBehavior.judge(ai, seven), Advice.HOLD);
        deckSays(Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, seven), Advice.PLAY, "the deck decides first");
    }

    @Test
    public void bouncelandNeedsAnyOtherLand() {
        final Card basilica = addCardToZone("Orzhov Basilica", ai, ZoneType.Hand);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertNull(chosen(), "it would return itself");
        addCard("Command Tower", ai);
        Assert.assertEquals(chosen().getHostCard(), basilica);
        lobby().setCardBehavior(null);
        Assert.assertNull(chosen(), "Forge wants a basic land");
    }

    @Test
    public void cracklingDoomForACreatureThatMatters() {
        creature("Memnite", first);
        Assert.assertEquals(judge("Crackling Doom"), Advice.HOLD);
        creature("Shivan Dragon", second);
        Assert.assertEquals(judge("Crackling Doom"), Advice.PLAY);
        final SpellAbility doom = spell("Crackling Doom");
        final java.util.List<SpellAbility> both = new java.util.ArrayList<>(java.util.List.of(spell("Solemn Simulacrum"), doom));
        DeckBehavior.sortByPriority(ai, both);
        Assert.assertEquals(both.get(0), doom, "before creatures");
        game.getAction().exile(second.getCreaturesInPlay().get(0), null, null);
        Assert.assertEquals(judge("Crackling Doom"), Advice.HOLD);
        first.setLife(2, null);
        Assert.assertEquals(judge("Crackling Doom"), Advice.PLAY, "it knocks out");
    }

    @Test
    public void coralSwordNotForAlexiosAlone() {
        creature("Alexios, Deimos of Kosmos", ai);
        Assert.assertEquals(judge("Coral Sword"), Advice.HOLD);
        creature("Hill Giant", ai);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(judge("Coral Sword"), Advice.NONE);
    }

    @Test
    public void coralSwordAfterBlocks() {
        final Card giant = creature("Hill Giant", ai);
        final Card wurm = creature("Craw Wurm", ai);
        Assert.assertEquals(judge("Coral Sword"), Advice.HOLD, "before combat");
        final Combat combat = new Combat(ai);
        combat.addAttacker(giant, first);
        combat.addAttacker(wurm, first);
        final Card other = creature("Hill Giant", first);
        combat.addBlocker(giant, other);
        combat.setBlocked(giant, true);
        combat.setBlocked(wurm, false);
        phase(PhaseType.COMBAT_DECLARE_BLOCKERS);
        game.getPhaseHandler().setCombat(combat);
        Assert.assertEquals(judge("Coral Sword"), Advice.PLAY);
        final SpellAbility attach = trigger(addCard("Coral Sword", ai), ApiType.Attach);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, attach), Advice.PLAY);
        Assert.assertEquals(attach.getTargetCard(), giant, "strikes first and lives");
        other.addIntrinsicKeyword("First Strike");
        Assert.assertEquals(CardBehavior.aimTrigger(ai, attach), Advice.PLAY);
        Assert.assertEquals(attach.getTargetCard(), wurm, "one more damage");
    }

    @Test
    public void demolitionFieldFindsAMissingColor() {
        addCards("Mountain", 3, ai);
        final SpellAbility sa = ability(addCard("Demolition Field", ai), s -> s.getApi() == ApiType.Destroy);
        final Card tower = addCard("Command Tower", first);
        addCardToZone("Plains", ai, ZoneType.Library);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.NONE, "nothing asks for white");
        addCardToZone("Serra Angel", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), tower);
        addCard("Plains", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.NONE, "we have white");
    }

    @Test
    public void footworkSavesACreature() {
        final Card angel = creature("Serra Angel", ai);
        Assert.assertEquals(judge("Fancy Footwork"), Advice.HOLD, "nobody is in danger");
        final Combat combat = new Combat(first);
        final Card dragon = creature("Shivan Dragon", first);
        combat.addAttacker(dragon, ai);
        combat.addBlocker(dragon, angel);
        combat.setBlocked(dragon, true);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_BLOCKERS, first);
        game.getPhaseHandler().setCombat(combat);
        final SpellAbility sa = spell("Fancy Footwork");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), angel);
        dragon.addIntrinsicKeyword("Deathtouch");
        Assert.assertEquals(judge("Fancy Footwork"), Advice.HOLD, "+2/+2 does not help against deathtouch");
    }

    @Test
    public void immortalObligationForAStrongCreature() {
        inGraveyard(first, "Runeclaw Bear");
        Assert.assertEquals(judge("Immortal Obligation"), Advice.HOLD);
        inGraveyard(second, "Shivan Dragon", "Noxious Gearhulk");
        final SpellAbility sa = spell("Immortal Obligation");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard().getName(), "Shivan Dragon", "the Gearhulk destroys something of ours");
    }

    @Test
    public void joshuaDiscardsAtMostTwo() {
        addCards("Mountain", 8, ai);
        final SpellAbility sa = trigger(creature("Joshua, Phoenix's Dominant", ai), ApiType.Discard);
        addCardToZone("Swamp", ai, ZoneType.Hand);
        addCardToZone("Plains", ai, ZoneType.Hand);
        addCardToZone("Mountain", ai, ZoneType.Hand);
        final CardCollection hand = new CardCollection(ai.getCardsIn(ZoneType.Hand));
        Assert.assertEquals(brain().getCardsToDiscard(0, 2, hand, sa).size(), 2);
        lobby().setCardBehavior(null);
        Assert.assertTrue(brain().getCardsToDiscard(0, 2, hand, sa).isEmpty(), "Forge keeps everything");
    }

    @Test
    public void kataraNeedsExperience() {
        final SpellAbility sa = trigger(creature("Katara, Waterbending Master", ai), ApiType.Discard);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.HOLD);
        ai.setCounters(CounterEnumType.EXPERIENCE, 1, ai, true);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.NONE);
    }

    @Test
    public void reliquaryTowerBeforeWeDiscard() {
        final Card tower = addCardToZone("Reliquary Tower", ai, ZoneType.Hand);
        final Card plains = addCardToZone("Plains", ai, ZoneType.Hand);
        final CardCollection lands = new CardCollection(java.util.List.of(plains, tower));
        Assert.assertNull(CardBehavior.land(ai, lands));
        for (int i = 0; i < 7; i++) {
            addCardToZone("Shivan Dragon", ai, ZoneType.Hand);
        }
        Assert.assertEquals(CardBehavior.land(ai, lands), tower);
        lobby().setDeckBehavior(new DeckBehavior() {
            @Override
            protected Card land(final Player p, final forge.game.card.CardCollectionView options) {
                return plains;
            }
        });
        Assert.assertEquals(CardBehavior.land(ai, lands), plains, "the deck decides first");
    }

    @Test
    public void scavengerGroundsAgainstFullGraveyards() {
        addCards("Plains", 6, ai);
        final SpellAbility sa = ability(addCard("Scavenger Grounds", ai), s -> s.getApi() == ApiType.ChangeZoneAll);
        inGraveyard(first, "Shivan Dragon", "Runeclaw Bear");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        inGraveyard(first, "Avenger of Zendikar");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void throneWhenTheManaHasNoOtherUse() {
        addCards("Plains", 6, ai);
        final SpellAbility sa = ability(addCard("Throne of the High City", ai), s -> s.getApi() == ApiType.BecomeMonarch);
        creature("Hill Giant", ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "before combat");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        addCardToZone("Serra Angel", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "cast the angel");
    }

    @Test
    public void entomberFindsTheBestCreature() {
        final SpellAbility sa = trigger(creature("Vile Entomber", ai), ApiType.ChangeZone);
        final Card dragon = addCardToZone("Shivan Dragon", ai, ZoneType.Library);
        final Card rise = addCardToZone("Rise of the Dark Realms", ai, ZoneType.Library);
        final Card bear = addCardToZone("Runeclaw Bear", ai, ZoneType.Library);
        Assert.assertEquals(CardBehavior.choose(ai, sa, java.util.List.of(rise, bear, dragon)), dragon);
    }

    @Test
    public void evokeOnlyWhenItIsCheaper() {
        creature("Ashling, the Limitless", ai);
        addCards("Forest", 8, ai);
        final Card endurance = addCardToZone("Endurance", ai, ZoneType.Hand);
        final Card lamentation = addCardToZone("Lamentation", ai, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        final SpellAbility four = endurance.getSpellAbilities().stream().filter(s -> s.isEvoke() && DeckBehavior.cost(s) == 4).findFirst().orElseThrow();
        four.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, four), Advice.HOLD, "we keep it for {3}");
        final SpellAbility cheaper = lamentation.getSpellAbilities().stream().filter(SpellAbility::isEvoke).findFirst().orElseThrow();
        cheaper.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, cheaper), Advice.PLAY);
    }

    @Test
    public void ashlingOnlyEvokesWhatDoesSomething() {
        creature("Ashling, the Limitless", ai);
        addCards("Forest", 8, ai);
        final Card muldrotha = addCardToZone("Muldrotha, the Gravetide", ai, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        final SpellAbility evoke = muldrotha.getSpellAbilities().stream().filter(SpellAbility::isEvoke).findFirst().orElseThrow();
        evoke.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, evoke), Advice.HOLD);
    }

    @Test
    public void avatarsWrathWhenTheyLoseMore() {
        final Card angel = creature("Serra Angel", ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        Assert.assertEquals(judge("Avatar's Wrath"), Advice.HOLD);
        creature("Craw Wurm", second);
        final SpellAbility sa = spell("Avatar's Wrath");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), angel, "she stays");
        deckSays(Advice.HOLD);
        Assert.assertEquals(judge("Avatar's Wrath"), Advice.HOLD, "the deck goes first");
    }

    @Test
    public void briberyTakesNoSleepingGod() {
        final SpellAbility sa = spell("Bribery");
        final Card triad = addCardToZone("The Warring Triad", first, ZoneType.Library);
        final Card bear = addCardToZone("Runeclaw Bear", first, ZoneType.Library);
        Assert.assertEquals(CardBehavior.choose(ai, sa, java.util.List.of(triad, bear)), bear);
        inGraveyard(ai, "Swamp", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp", "Swamp");
        Assert.assertEquals(CardBehavior.choose(ai, sa, java.util.List.of(triad, bear)), triad);
    }

    @Test
    public void flawlessManeuverForWhatMatters() {
        addCards("Plains", 3, ai);
        Assert.assertEquals(judge("Flawless Maneuver"), Advice.HOLD);
        final Combat combat = new Combat(first);
        final Card wurm = creature("Craw Wurm", first);
        combat.addAttacker(wurm, ai);
        final Card memnite = creature("Memnite", ai);
        combat.addBlocker(wurm, memnite);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_BLOCKERS, first);
        game.getPhaseHandler().setCombat(combat);
        Assert.assertEquals(judge("Flawless Maneuver"), Advice.HOLD, "only a 1/1");
        combat.addBlocker(wurm, creature("Serra Angel", ai));
        combat.removeFromCombat(memnite);
        Assert.assertEquals(judge("Flawless Maneuver"), Advice.PLAY);
    }

    @Test
    public void furyNeverHitsTheTaunter() {
        final SpellAbility sa = trigger(creature("Fury", ai), ApiType.DealDamage);
        creature("Brash Taunter", first);
        creature("Boros Reckoner", second);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargets().size(), 0);
        final Card giant = creature("Hill Giant", first);
        final Card memnite = creature("Memnite", second);
        creature("Craw Wurm", first).addCounterInternal(CounterEnumType.P1P1, 3, ai, false, null, null);
        Assert.assertEquals(CardBehavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(new java.util.HashSet<>(new CardCollection(sa.getTargets().getTargetCards())), Set.of(giant, memnite));
        Assert.assertEquals((int) sa.getDividedValue(giant) + sa.getDividedValue(memnite), 4);
    }

    @Test
    public void hoofprintsMakeAFlyerAfterCombat() {
        final Card hoofprints = addCard("Hoofprints of the Stag", ai);
        final SpellAbility sa = ability(hoofprints, s -> true);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void aRiteKeepsHittingAfterAWipe() {
        lobby().setTableBehavior(TableBehavior.ALL);
        ai.setLife(5, null);
        creature("Craw Wurm", first);
        final SpellAbility wipe = spell("Day of Judgment");
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wipe), Boolean.TRUE, "it saves us");
        addCard("Rite of the Raging Storm", second);
        Assert.assertEquals(CardBehavior.damageComing(ai), 5);
        Assert.assertEquals(TableSpellBehavior.judgeWipe(ai, wipe), Boolean.FALSE);
    }

    @Test
    public void unblockableForAKnockout() {
        addCards("Plains", 5, ai);
        final SpellAbility passage = ability(addCard("Rogue's Passage", ai), s -> true);
        final Card wurm = creature("Craw Wurm", ai);
        creature("Hill Giant", first);
        Assert.assertFalse(CardBehavior.knocksOut(ai, passage));
        first.setLife(6, null);
        Assert.assertTrue(CardBehavior.knocksOut(ai, passage));
        Assert.assertEquals(CardBehavior.judge(ai, passage), Advice.PLAY);
        Assert.assertEquals(passage.getTargetCard(), wurm);
        final SpellAbility cloak = spell("Whispersilk Cloak");
        Assert.assertTrue(CardBehavior.knocksOut(ai, cloak), "3 to cast and 2 to equip");
        ai.getLandsInPlay().getFirst().setTapped(true);
        ai.getLandsInPlay().get(1).setTapped(true);
        Assert.assertFalse(CardBehavior.knocksOut(ai, cloak));
    }

    @Test
    public void tauntNeedsCreatures() {
        Assert.assertEquals(judge("Taunt from the Rampart"), Advice.HOLD);
        creature("Hill Giant", first);
        creature("Hill Giant", second);
        Assert.assertEquals(judge("Taunt from the Rampart"), Advice.PLAY);
    }

    @Test
    public void theTokenAttacksWhoItKnocksOut() {
        final Card claws = addCard("Captain's Claws", ai);
        final Card wurm = creature("Craw Wurm", ai);
        claws.attachToEntity(wurm, null);
        final SpellAbility sa = trigger(claws, ApiType.Token);
        final Combat combat = new Combat(ai);
        combat.addAttacker(wurm, first);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, ai);
        game.getPhaseHandler().setCombat(combat);
        Assert.assertEquals(CardBehavior.choose(ai, sa, java.util.List.of(first, second)), first, "along with the wurm");
        second.setLife(1, null);
        Assert.assertEquals(CardBehavior.choose(ai, sa, java.util.List.of(first, second)), second);
    }

    @Test
    public void waterWhipOnlyOnTheirs() {
        creature("Shivan Dragon", ai);
        Assert.assertEquals(judge("Water Whip"), Advice.HOLD);
        final Card giant = creature("Hill Giant", first);
        final SpellAbility sa = spell("Water Whip");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(new CardCollection(sa.getTargets().getTargetCards()), new CardCollection(giant));
    }

    @Test
    public void nellysSorceriesAreCast() {
        Assert.assertEquals(judge("Mob Verdict"), Advice.PLAY);
        Assert.assertEquals(judge("Prisoner's Dilemma"), Advice.HOLD, "after combat");
        first.setLife(4, null);
        Assert.assertEquals(judge("Prisoner's Dilemma"), Advice.PLAY, "it can knock someone out");
        first.setLife(40, null);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(judge("Prisoner's Dilemma"), Advice.PLAY);
        deckSays(Advice.HOLD);
        Assert.assertEquals(judge("Prisoner's Dilemma"), Advice.HOLD, "the deck goes first");
        Assert.assertEquals(judge("Mob Verdict"), Advice.HOLD, "the deck goes first");
    }

    @Test
    public void sevinnesReclamationTakesTheBest() {
        final SpellAbility sa = spell("Sevinne's Reclamation");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        inGraveyard(ai, "Forest", "Mind Stone", "Craw Wurm");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        addCards("Plains", 8, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD, "mana is not what we need");
        inGraveyard(ai, "Agitator Ant", "Runeclaw Bear");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard().getName(), "Agitator Ant");
    }

    @Test
    public void reanimateTakesADecentCreatureLater() {
        final SpellAbility sa = spell("Reanimate");
        inGraveyard(first, "Kazuul, Tyrant of the Cliffs");
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.HOLD);
        addCards("Swamp", 8, ai);
        Assert.assertEquals(CardBehavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void aWipeThatSparesOneIsJudgedForFreeToo() {
        final Card loyalty = spell("Promise of Loyalty").getHostCard();
        creature("Craw Wurm", ai);
        creature("Craw Wurm", ai);
        creature("Craw Wurm", first);
        Assert.assertFalse(CardBehavior.allowsForFree(ai, loyalty));
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", second);
        }
        Assert.assertTrue(CardBehavior.allowsForFree(ai, loyalty));
    }

    @Test
    public void ashlingDoesNotEvokeWhatOnlyLeaves() {
        creature("Ashling, the Limitless", ai);
        addCards("Mountain", 5, ai);
        final Card omnath = addCardToZone("Omnath, Locus of Rage", ai, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        final SpellAbility evoke = omnath.getSpellAbilities().stream().filter(SpellAbility::isEvoke).findFirst().orElseThrow();
        evoke.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, evoke), Advice.HOLD);
    }

    @Test
    public void theLandWaitsForLandfall() {
        final Card land = addCardToZone("Forest", ai, ZoneType.Hand);
        addCardToZone("Avenger of Zendikar", ai, ZoneType.Hand);
        addCards("Forest", 6, ai);
        Assert.assertFalse(CardBehavior.comesAfterSpells(ai, land), "it takes this land to cast him");
        addCard("Forest", ai);
        Assert.assertTrue(CardBehavior.comesAfterSpells(ai, land));
    }

    @Test
    public void encoreWhenTheTokensCanAttack() {
        addCards("Forest", 9, ai);
        final SpellAbility encore = addCardToZone("Jubilation", ai, ZoneType.Graveyard).getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
        encore.setActivatingPlayer(ai);
        Assert.assertEquals(CardBehavior.judge(ai, encore), Advice.PLAY);
        creature("Windborn Muse", first);
        Assert.assertEquals(CardBehavior.judge(ai, encore), Advice.HOLD, "attacking costs {2}");
        addCards("Forest", 2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, encore), Advice.PLAY);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, encore), Advice.HOLD);
    }

    @Test
    public void jeganthaPaysNoGenericMana() {
        creature("Jegantha, the Wellspring", ai);
        Assert.assertTrue(ComputerUtilMana.canPayManaCost(spell("Mass of Mysteries"), ai, 0, false));
        addCards("Forest", 1, ai);
        Assert.assertFalse(ComputerUtilMana.canPayManaCost(spell("Return of the Wildspeaker"), ai, 0, false));
        addCards("Forest", 4, ai);
        Assert.assertTrue(ComputerUtilMana.canPayManaCost(spell("Return of the Wildspeaker"), ai, 0, false));
    }

    @Test
    public void aWipeWithXGoesFirst() {
        addCards("Plains", 7, ai);
        final SpellAbility coup = spell("Martial Coup");
        Assert.assertFalse(CardBehavior.wipesNow(ai, coup));
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        Assert.assertTrue(CardBehavior.wipesNow(ai, coup));
        deckSays(Advice.HOLD);
        Assert.assertEquals(CardBehavior.judge(ai, coup), Advice.HOLD, "the deck goes first");
    }

    @Test
    public void aVowGoesOnWhatCanAttackUs() {
        final SpellAbility vow = spell("Vow of Lightning");
        final Card wurm = creature("Craw Wurm", first);
        final Card bear = creature("Runeclaw Bear", second);
        Assert.assertEquals(CardBehavior.bestToGoad(ai, vow, false), wurm);
        final Card other = addCard("Vow of Duty", ai);
        other.attachToEntity(wurm, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(CardBehavior.bestToGoad(ai, vow, false), bear);
    }

    @Test
    public void theCloakDoesNotGoBackAndForth() {
        addCards("Plains", 6, ai);
        final Card small = creature("Runeclaw Bear", ai);
        final Card big = creature("Hill Giant", ai);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        first.setLife(4, null);
        final Card cloak = addCard("Whispersilk Cloak", ai);
        cloak.attachToEntity(small, null);
        game.getAction().checkStateEffects(true);
        final SpellAbility equip = cloak.getSpellAbilities().stream().filter(SpellAbility::isEquip).findFirst().orElseThrow();
        equip.setActivatingPlayer(ai);
        Assert.assertFalse(CardBehavior.knocksOut(ai, equip), "two and three damage, but never both unblocked");
        first.setLife(3, null);
        Assert.assertTrue(CardBehavior.knocksOut(ai, equip));
        Assert.assertEquals(CardBehavior.judge(ai, equip), Advice.PLAY);
        Assert.assertEquals(equip.getTargetCard(), big);
    }


    @Test
    public void kindredSummonsNamesWhatIsInTheLibrary() {
        final SpellAbility sa = spell("Kindred Summons");
        creature("Mulldrifter", ai);
        creature("Mulldrifter", ai);
        for (int i = 0; i < 3; i++) {
            creature("Savannah Lions", ai);
        }
        addCardToZone("Shriekmaw", ai, ZoneType.Library);
        final PlayerControllerAi controller = (PlayerControllerAi) ai.getController();
        Assert.assertEquals(controller.chooseSomeType("Creature", sa, forge.card.CardType.getAllCreatureTypes(), false), "Elemental");
        lobby().setCardBehavior(null);
        Assert.assertEquals(controller.chooseSomeType("Creature", sa, forge.card.CardType.getAllCreatureTypes(), false), "Cat", "Forge");
    }

    @Test
    public void kazuulAsksForMana() {
        first.setLife(4, null);
        final java.util.List<Card> bears = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            bears.add(creature("Runeclaw Bear", ai));
        }
        Assert.assertFalse(CardBehavior.stopsKnockout(ai, first, bears));
        creature("Kazuul, Tyrant of the Cliffs", first).setTapped(true);
        Assert.assertEquals(TableAttackBehavior.attackTax(bears.get(0), first), 3);
        Assert.assertEquals(TableAttackBehavior.attackTax(bears.get(0), second), 0);
        Assert.assertTrue(CardBehavior.stopsKnockout(ai, first, bears));
        addCards("Plains", 6, ai);
        Assert.assertFalse(CardBehavior.stopsKnockout(ai, first, bears), "two bears are enough, and paid for");
    }

    @Test
    public void ashBarrensFindsTheColorWeLack() {
        addCards("Plains", 3, ai);
        addCardToZone("Mountain", ai, ZoneType.Library);
        addCardToZone("Lightning Bolt", ai, ZoneType.Hand);
        final Card barrens = addCardToZone("Ash Barrens", ai, ZoneType.Hand);
        final SpellAbility cycle = ability(barrens, SpellAbility::isCycling);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD, "our only land");
        final Card plains = addCardToZone("Plains", ai, ZoneType.Hand);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.PLAY);
        Assert.assertEquals(CardBehavior.land(ai, new forge.game.card.CardCollection(java.util.List.of(barrens, plains))), plains);
        addCard("Mountain", ai);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.HOLD, "nothing is missing");
        Assert.assertNull(CardBehavior.land(ai, new forge.game.card.CardCollection(java.util.List.of(barrens, plains))));
        deckSays(Advice.PLAY);
        Assert.assertEquals(CardBehavior.judge(ai, cycle), Advice.PLAY, "the deck goes first");
    }

    @Test
    public void waterbendersRestorationStaysInHand() {
        addCards("Island", 6, ai);
        creature("Craw Wurm", ai);
        Assert.assertEquals(judge("Waterbender's Restoration"), Advice.HOLD);
    }
}
