package forge.ai;

import forge.card.CardStateName;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;

/** The rules at the top of {@link BlackPantherBehavior}, by number. */
public class BlackPantherBehaviorTest extends PodAITest {
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private BlackPantherBehavior behavior;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new BlackPantherBehavior();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(behavior);
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setCardBehavior(new CardBehavior());
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setTableBehavior(TableBehavior.ALL);
        game.getPlayers().forEach(p -> fillLibrary(p, 20));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card panther() {
        final Card c = creature("King T'Challa", ai);
        c.setState(CardStateName.Backside, true);
        c.setBackSide(true);
        game.getAction().checkStateEffects(true);
        return c;
    }

    private SpellAbility equip(final Card equipment, final int cost) {
        final SpellAbility sa = equipment.getSpellAbilities().stream().filter(s -> s.isEquip() && DeckBehavior.cost(s) == cost).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rule1EquipmentGoesOnTChalla() {
        addCards("Plains", 4, ai);
        final SpellAbility boots = equip(addCard("Swiftfoot Boots", ai), 1);
        creature("Serra Angel", ai);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.NONE, "he is not there");
        final Card king = creature("King T'Challa", ai);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.PLAY);
        Assert.assertEquals(boots.getTargetCard(), king);
        king.setSickness(true);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.HOLD, "he can't attack yet");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.PLAY);
        boots.getHostCard().attachToEntity(king, boots);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.HOLD, "it stays there");
    }

    @Test
    public void rule1TheCheapWayToEquip() {
        addCards("Plains", 8, ai);
        final Card blade = addCard("Blackblade Reforged", ai);
        panther();
        Assert.assertEquals(behavior.judge(ai, equip(blade, 7)), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, equip(blade, 3)), Advice.PLAY);
    }

    @Test
    public void rule1WhatAttachesItself() {
        creature("Serra Angel", ai);
        final Card king = creature("King T'Challa", ai);
        final SpellAbility attach = addCard("Biorganic Carapace", ai).getTriggers().get(0).ensureAbility();
        attach.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, attach), Advice.PLAY);
        Assert.assertEquals(attach.getTargetCard(), king);
    }

    @Test
    public void rule2TheKingChangesFirst() {
        addCards("Plains", 3, ai);
        addCards("Island", 3, ai);
        final SpellAbility boots = equip(addCard("Swiftfoot Boots", ai), 1);
        final Card king = creature("King T'Challa", ai);
        final SpellAbility change = king.getSpellAbilities().stream().filter(s -> s.getApi() == ApiType.SetState).findFirst().orElseThrow();
        change.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, change), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.HOLD, "that mana is for changing");
        Assert.assertTrue(behavior.priority(ai, change) > behavior.priority(ai, boots));
        addCard("Island", ai);
        Assert.assertEquals(behavior.judge(ai, boots), Advice.PLAY, "there is enough for both");
    }

    @Test
    public void rule3BlackPantherAttacks() {
        final Card panther = panther();
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        ai.setLife(20, null);
        Assert.assertEquals(behavior.attacks(ai, panther, first, new Combat(ai)), Boolean.TRUE);
        Assert.assertTrue(behavior.leavesHome(ai, panther, new Combat(ai)));
        ai.setLife(10, null);
        Assert.assertNull(behavior.attacks(ai, panther, first, new Combat(ai)), "two wurms would kill us, one doesn't");
        Assert.assertFalse(behavior.leavesHome(ai, panther, new Combat(ai)));
    }

    @Test
    public void rule4AlliesAttackWhenItIsSafe() {
        final Card hakoda = creature("Hakoda, Selfless Commander", ai); // 3/5
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.attacks(ai, hakoda, first, new Combat(ai)), Boolean.FALSE);
        Assert.assertNull(behavior.attacks(ai, hakoda, second, new Combat(ai)), "nobody there");
        first.setLife(3, null);
        Assert.assertEquals(behavior.attacks(ai, hakoda, first, new Combat(ai)), Boolean.FALSE, "the wurm blocks");
        Assert.assertNull(behavior.attacks(ai, creature("Craw Wurm", ai), first, new Combat(ai)), "no Ally");
    }

    @Test
    public void rule3HeAlwaysAttacksForAKnockout() {
        final Card panther = panther();
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        ai.setLife(10, null);
        second.setLife(6, null);
        Assert.assertEquals(behavior.attacks(ai, panther, second, new Combat(ai)), Boolean.TRUE);
        Assert.assertTrue(behavior.leavesHome(ai, panther, new Combat(ai)));
    }

    @Test
    public void rule5HeIsCastFirst() {
        final Card king = addCardToZone("King T'Challa", ai, forge.game.zone.ZoneType.Hand);
        king.setCommander(true);
        addCards("Plains", 4, ai);
        addCards("Island", 4, ai);
        final SpellAbility front = king.getFirstSpellAbility();
        front.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, front), Advice.PLAY);
        final SpellAbility back = king.getState(CardStateName.Backside).getFirstSpellAbility();
        back.setActivatingPlayer(ai);
        Assert.assertTrue(behavior.priority(ai, back) > behavior.priority(ai, front), "the Black Panther side first");
        Assert.assertTrue(behavior.priority(ai, front) > behavior.priority(ai, spell("Serra Angel")));
    }

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, forge.game.zone.ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rule6EquipmentIsDiscardedLast() {
        final Card spear = addCardToZone("Shadowspear", ai, forge.game.zone.ZoneType.Hand);
        final Card bear = addCardToZone("Runeclaw Bear", ai, forge.game.zone.ZoneType.Hand);
        final Card land = addCardToZone("Plains", ai, forge.game.zone.ZoneType.Hand);
        Assert.assertEquals(behavior.discard(ai, ai.getCardsIn(forge.game.zone.ZoneType.Hand), null), bear);
        final Card dragon = addCardToZone("Shivan Dragon", ai, forge.game.zone.ZoneType.Hand);
        Assert.assertEquals(behavior.discard(ai, ai.getCardsIn(forge.game.zone.ZoneType.Hand), null), dragon, "too expensive");
        addCards("Plains", 6, ai);
        Assert.assertEquals(behavior.discard(ai, ai.getCardsIn(forge.game.zone.ZoneType.Hand), null), land);
        Assert.assertNull(behavior.discard(ai, new forge.game.card.CardCollection(spear), null));
    }


    @Test
    public void rule1ACreatureGoesBeforeEquippingAnother() {
        addCards("Plains", 4, ai);
        creature("Runeclaw Bear", ai);
        final SpellAbility spear = equip(addCard("Shadowspear", ai), 2);
        Assert.assertEquals(behavior.judge(ai, spear), Advice.NONE);
        addCardToZone("Thalia, the Survivor", ai, forge.game.zone.ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, spear), Advice.HOLD);
        addCards("Plains", 2, ai);
        Assert.assertEquals(behavior.judge(ai, spear), Advice.NONE, "enough for both");
    }
}
