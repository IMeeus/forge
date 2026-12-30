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
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link CardBehavior}, and that a deck goes before them. */
public class CardBehaviorTest extends AITest {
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
}
