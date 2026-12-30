package forge.ai;

import java.util.List;
import java.util.Random;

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
import forge.util.MyRandom;

/** The rules at the top of {@link SauronDarkLordBehavior}, by number. */
public class SauronDarkLordBehaviorTest extends AITest {
    private static final String SAURON = "Sauron, the Dark Lord";
    private static final String BALROG = "The Balrog of Moria";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private SauronDarkLordBehavior behavior;

    @BeforeMethod
    public void table() {
        MyRandom.setRandom(new Random(0));
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new SauronDarkLordBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> fillLibrary(p, 30));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        phase(PhaseType.MAIN1);
    }

    private void phase(final PhaseType phase) {
        game.getPhaseHandler().devModeSet(phase, ai);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card commander(final ZoneType zone) {
        final Card c = addCardToZone(SAURON, ai, zone);
        c.setSickness(false);
        c.setCommander(true);
        ai.addCommander(c);
        return c;
    }

    private Card army(final int size) {
        final Card c = addToken("b_0_0_orc_army", ai);
        c.setSickness(false);
        c.setCounters(CounterEnumType.P1P1, size);
        game.getAction().checkStateEffects(true);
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
        addCards("Swamp", each, ai);
        addCards("Island", each, ai);
        addCards("Mountain", each, ai);
    }

    private SpellAbility trade(final Card sauron) {
        final SpellAbility sa = sauron.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.Draw).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rule1SauronFirst() {
        final SpellAbility sauron = of(commander(ZoneType.Command));
        lands(2);
        Assert.assertEquals(behavior.judge(ai, sauron), Advice.PLAY);
        spell("Etali, Primal Storm");
        final SpellAbility act = spell("Blasphemous Act");
        Assert.assertEquals(behavior.priority(ai, act), 0, "nothing to wipe");
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay().get(0).getHostCard().getName(), SAURON);
        for (int i = 0; i < 4; i++) {
            creature("Craw Wurm", first);
        }
        Assert.assertTrue(behavior.priority(ai, act) > behavior.priority(ai, sauron), "a good wipe");
        for (int i = 0; i < 3; i++) {
            ai.incCommanderCast(sauron.getHostCard());
        }
        Assert.assertTrue(behavior.priority(ai, sauron) < 0, "he costs 12");
        phase(PhaseType.COMBAT_BEGIN);
        Assert.assertEquals(behavior.judge(ai, sauron), Advice.HOLD);
    }

    @Test
    public void rule2PermanentsBeforeTheArmyAttacks() {
        final SpellAbility ugluk = spell("Uglúk of the White Hand");
        final SpellAbility draw = spell("Deep Analysis");
        commander(ZoneType.Battlefield);
        Assert.assertEquals(behavior.judge(ai, ugluk), Advice.NONE, "no Army");
        army(5);
        Assert.assertEquals(behavior.judge(ai, ugluk), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, draw), Advice.NONE);
        Assert.assertEquals(behavior.judge(ai, spell("Hostage Taker")), Advice.NONE, "Forge knows when");
        creature("Uglúk of the White Hand", ai);
        Assert.assertEquals(behavior.judge(ai, ugluk), Advice.NONE, "legendary");
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, spell("Treasure Nabber")), Advice.NONE);
    }

    @Test
    public void rule3TemptingCardsAfterSauron() {
        final SpellAbility saga = spell("In the Darkness Bind Them");
        Assert.assertEquals(behavior.priority(ai, saga), 0);
        commander(ZoneType.Battlefield);
        Assert.assertEquals(behavior.judge(ai, saga), Advice.PLAY);
        final SpellAbility nabber = spell("Treasure Nabber");
        army(5);
        lands(2);
        Assert.assertTrue(behavior.priority(ai, saga) > behavior.priority(ai, nabber));
        lands(1);
        Assert.assertTrue(behavior.priority(ai, saga) < behavior.priority(ai, nabber), "mana for both");
        Assert.assertTrue(behavior.priority(ai, spell("Anger")) < 0);
    }

    @Test
    public void rule4TradesASmallHand() {
        final Card sauron = commander(ZoneType.Battlefield);
        lands(2);
        final SpellAbility trade = trade(sauron);
        Assert.assertEquals(behavior.aimTrigger(ai, trade), Advice.PLAY, "an empty hand");
        for (int i = 0; i < 3; i++) {
            spell("Treasure Nabber");
        }
        spell("Cavern-Hoard Dragon");
        Assert.assertEquals(behavior.aimTrigger(ai, trade), Advice.PLAY, "the Dragon costs too much");
        spell("Languish");
        Assert.assertEquals(behavior.aimTrigger(ai, trade), Advice.HOLD, "four good cards");
    }

    @Test
    public void rule4KeepsALibrary() {
        final Card sauron = commander(ZoneType.Battlefield);
        while (ai.getCardsIn(ZoneType.Library).size() > 13) {
            game.getAction().exile(ai.getCardsIn(ZoneType.Library).getFirst(), null, null);
        }
        Assert.assertEquals(behavior.aimTrigger(ai, trade(sauron)), Advice.HOLD);
    }

    @Test
    public void rule4ReallyHappens() {
        commander(ZoneType.Battlefield);
        spell("Treasure Nabber");
        final SpellAbility tempt = addCard("Fiery Inscription", ai).getTriggers().stream().map(t -> t.ensureAbility())
                .filter(s -> s.getApi() == ApiType.RingTemptsYou).findFirst().orElseThrow();
        tempt.setActivatingPlayer(ai);
        game.getTriggerHandler().resetActiveTriggers();
        tempt.resolve();
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();
        while (!game.getStack().isEmpty()) {
            game.getStack().resolveStack();
        }
        Assert.assertEquals(ai.getCardsIn(ZoneType.Hand).size(), 4);
        Assert.assertEquals(ai.getCardsIn(ZoneType.Graveyard).size(), 1);
    }

    @Test
    public void rule5TheArmyBearsTheRing() {
        final Card sauron = commander(ZoneType.Battlefield);
        final Card snipe = creature("Treasure Nabber", ai);
        final SpellAbility tempt = addCard("Fiery Inscription", ai).getTriggers().stream().map(t -> t.ensureAbility())
                .filter(s -> s.getApi() == ApiType.RingTemptsYou).findFirst().orElseThrow();
        tempt.setActivatingPlayer(ai);
        Assert.assertEquals(ai.getController().chooseSingleEntityForEffect(new CardCollection(List.of(snipe, sauron)), tempt, "", false, null), sauron,
                "Forge: who hits hardest");
        final Card army = army(1);
        Assert.assertEquals(ai.getController().chooseSingleEntityForEffect(new CardCollection(List.of(snipe, sauron, army)), tempt, "", false, null), army);
    }

    @Test
    public void rule6TheArmyAttacksPlayers() {
        final Card army = army(5);
        final Combat combat = new Combat(ai);
        Assert.assertNull(behavior.attacks(ai, army, addCard("Jace Beleren", first), combat), "Sauron is not there");
        commander(ZoneType.Battlefield);
        Assert.assertEquals(behavior.attacks(ai, army, first, combat), Boolean.TRUE);
        Assert.assertEquals(behavior.attacks(ai, army, first.getPlaneswalkersInPlay().get(0), combat), Boolean.FALSE);
        creature("Craw Wurm", first);
        Assert.assertNull(behavior.attacks(ai, army, first, combat), "a 6/4 blocks");
        Assert.assertEquals(behavior.attacks(ai, army, second, combat), Boolean.TRUE);
        ai.setLife(10, null);
        Assert.assertNull(behavior.attacks(ai, army, second, combat), "needed at home");
    }

    @Test
    public void rule7WhoIsAttackedFirst() {
        Assert.assertNull(behavior.defender(ai), "no Army");
        commander(ZoneType.Battlefield).setTapped(true);
        army(8);
        final Card small = creature("Hill Giant", first);
        Assert.assertEquals(behavior.defender(ai), second, "nobody can block");
        final Card enemy = creature("Hill Giant", second);
        enemy.setCommander(true);
        second.addCommander(enemy);
        ai.addCommanderDamage(enemy, 7);
        Assert.assertEquals(behavior.defender(ai), second);
        small.setTapped(true);
        Assert.assertEquals(behavior.defender(ai), first);
        second.setLife(5, null);
        enemy.setTapped(true);
        Assert.assertEquals(behavior.defender(ai), second, "a knockout");
    }

    @Test
    public void rule8CorsairsHelpTheArmy() {
        final SpellAbility help = ability(creature("Corsairs of Umbar", ai), ApiType.Effect);
        commander(ZoneType.Battlefield);
        final Card army = army(5);
        creature("Hill Giant", first);
        Assert.assertEquals(behavior.judge(ai, help), Advice.NONE, "the other can't block");
        Assert.assertTrue(behavior.priority(ai, help) < 0);
        creature("Hill Giant", second);
        Assert.assertEquals(behavior.judge(ai, help), Advice.PLAY);
        Assert.assertEquals(help.getTargetCard(), army);
        Assert.assertTrue(behavior.priority(ai, help) > 0);
    }

    @Test
    public void rule8TheBlackGateHelpsTheArmy() {
        final SpellAbility help = ability(addCard("The Black Gate", ai), ApiType.ChoosePlayer);
        commander(ZoneType.Battlefield);
        final Card army = army(5);
        creature("Hill Giant", first);
        creature("Hill Giant", second);
        first.setLife(41, null);
        Assert.assertEquals(behavior.judge(ai, help), Advice.PLAY);
        Assert.assertEquals(help.getSubAbility().getTargetCard(), army);
        Assert.assertEquals(behavior.choose(ai, help, List.of(first, ai)), first);
        ai.setLife(42, null);
        Assert.assertEquals(behavior.judge(ai, help), Advice.HOLD, "we have the most life");
    }

    @Test
    public void rule9BigOnesAttackWhenTheySurvive() {
        final Card etali = creature("Etali, Primal Storm", ai);
        final Card small = creature("Treasure Nabber", ai);
        Assert.assertEquals(behavior.attacks(ai, etali, first, new Combat(ai)), Boolean.TRUE);
        Assert.assertNull(behavior.attacks(ai, small, first, new Combat(ai)));
        creature("Colossal Dreadmaw", first);
        Assert.assertNull(behavior.attacks(ai, etali, first, new Combat(ai)), "a 6/6 blocks");
    }

    @Test
    public void rule10WhatToDiscard() {
        final Card balrog = addCardToZone(BALROG, ai, ZoneType.Hand);
        final Card swamp = addCardToZone("Swamp", ai, ZoneType.Hand);
        final CardCollection hand = new CardCollection(List.of(balrog, swamp));
        Assert.assertNull(behavior.discard(ai, hand, null), "Forge's choice");
        addCardToZone("Reanimate", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.discard(ai, hand, null), balrog);
        addCards("Swamp", 7, ai);
        Assert.assertEquals(behavior.discard(ai, hand, null), swamp);
        final Card anger = addCardToZone("Anger", ai, ZoneType.Hand);
        hand.add(anger);
        Assert.assertEquals(behavior.discard(ai, hand, null), anger);
    }

    @Test
    public void rule11GandalfAtTheEndOfTheirTurn() {
        final SpellAbility gandalf = spell("Gandalf, Friend of the Shire");
        Assert.assertEquals(behavior.judge(ai, gandalf), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, first);
        Assert.assertEquals(behavior.judge(ai, gandalf), game.getNextPlayerAfter(first).equals(ai) ? Advice.PLAY : Advice.NONE);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, second);
        Assert.assertEquals(behavior.judge(ai, gandalf), game.getNextPlayerAfter(second).equals(ai) ? Advice.PLAY : Advice.NONE);
    }

    @Test
    public void rule12BeforeOtherSpells() {
        final SpellAbility kraken = spell("Monstrosity of the Lake");
        Assert.assertEquals(behavior.priority(ai, kraken), 0, "no mana for its ability");
        lands(10);
        creature("Treasure Nabber", ai);
        creature("Treasure Nabber", ai.getOpponents().getFirst());
        Assert.assertTrue(behavior.priority(ai, kraken) > 0);
        final SpellAbility harvest = spell("Dream Harvest");
        Assert.assertTrue(behavior.priority(ai, harvest) > 0);
        Assert.assertTrue(behavior.priority(ai, spell("Sauron, the Dark Lord")) > behavior.priority(ai, harvest));
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.priority(ai, harvest), 0);
    }

    @Test
    public void rule12ChainerGoesFirst() {
        final Card chainer = creature("Chainer, Nightmare Adept", ai);
        Assert.assertTrue(behavior.priority(ai, ability(chainer, ApiType.Effect)) > behavior.priority(ai, spell("Treasure Nabber")));
        Assert.assertTrue(behavior.priority(ai, of(addCardToZone(BALROG, ai, ZoneType.Graveyard))) > 0);
    }

    @Test
    public void neverCrashed() {
        commander(ZoneType.Battlefield);
        army(6);
        lands(3);
        creature("Craw Wurm", first);
        addCard("The Black Gate", ai);
        for (final String n : List.of(BALROG, "Rakdos Charm", "Decree of Pain", "Everflowing Chalice", "Arcane Denial", "Grishnákh, Brash Instigator")) {
            spell(n);
        }
        game.getAction().checkStateEffects(true);
        ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, new Combat(ai));
        Assert.assertEquals(behavior.getFailures(), 0);
        Assert.assertEquals(((LobbyPlayerAi) ai.getLobbyPlayer()).getCardBehavior().getFailures(), 0);
    }
}
