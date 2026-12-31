package forge.ai;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link TerraBehavior}, by number. */
public class TerraBehaviorTest extends PodAITest {
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private Card terra;
    private TerraBehavior behavior;

    /** Our first main phase with Terra ready to attack, a mana value 4 creature in the graveyard, and this many lands. */
    private void table(final int lands) {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new TerraBehavior();
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setDeckBehavior(behavior);
        for (final Player p : game.getPlayers()) {
            fillLibrary(p, 10);
        }
        terra = creature("Terra, Herald of Hope", ai);
        addCards("Swamp", lands, ai);
        addCardToZone("Solemn Simulacrum", ai, ZoneType.Graveyard);
        phase(PhaseType.MAIN1);
    }

    private void phase(final PhaseType phase) {
        game.getPhaseHandler().devModeSet(phase, ai);
        game.getAction().checkStateEffects(true);
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private DeckBehavior.Advice judge(final String card) {
        final SpellAbility sa = addCardToZone(card, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return behavior.judge(ai, sa);
    }

    private void held(final String card) {
        Assert.assertEquals(judge(card), DeckBehavior.Advice.HOLD, card);
    }

    private void free(final String card) {
        Assert.assertEquals(judge(card), DeckBehavior.Advice.NONE, card);
    }

    @Test
    public void rule2KeepsTwoManaForTerra() {
        table(4);
        held("Mortify"); // 3 of 4
        phase(PhaseType.UPKEEP);
        held("Mortify");
    }

    @Test
    public void rule2ManaRocksGiveOneBack() {
        table(3);
        free("Arcane Signet");
        held("Bedevil");
    }

    @Test
    public void rule2OnlyWhenTerraCanGetThrough() {
        table(4);
        creature("Serra Angel", first);
        held("Mortify"); // the second opponent is still open
        final Card spider = creature("Giant Spider", second);
        free("Mortify");
        spider.setTapped(true);
        held("Mortify");
        terra.setTapped(true);
        free("Mortify");
    }

    @Test
    public void rule2OnlyWithACreatureToReturn() {
        table(4);
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        addCardToZone("Serra Angel", ai, ZoneType.Graveyard); // too strong
        free("Mortify");
    }

    @Test
    public void rule2MuchBiggerSpellsGoFirst() {
        table(7);
        held("Umaro, Raging Yeti"); // 6 against 4
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        addCardToZone("Runeclaw Bear", ai, ZoneType.Graveyard);
        free("Umaro, Raging Yeti"); // 6 against 2
    }

    @Test
    public void rule1TerraFirst() {
        table(3);
        game.getAction().exile(terra, null, null);
        final Card inHand = addCardToZone("Terra, Herald of Hope", ai, ZoneType.Hand);
        final SpellAbility cast = inHand.getFirstSpellAbility();
        cast.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, cast), DeckBehavior.Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, cast) > behavior.priority(ai, spell("Shadow, Mysterious Assassin")));
        phase(PhaseType.COMBAT_BEGIN);
        Assert.assertEquals(behavior.judge(ai, cast), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule1AStrongCreatureBeforeAnExpensiveTerra() {
        table(9);
        terra.setCommander(true);
        ai.addCommander(terra);
        final SpellAbility cast = terra.getFirstSpellAbility();
        cast.setActivatingPlayer(ai);
        addCardToZone("Umaro, Raging Yeti", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, cast), DeckBehavior.Advice.PLAY, "she costs 3");
        for (int i = 0; i < 3; i++) {
            ai.incCommanderCast(terra);
        }
        Assert.assertEquals(behavior.judge(ai, cast), DeckBehavior.Advice.NONE, "she costs 9");
    }

    @Test
    public void rule2OtherSpellsWaitForCombat() {
        table(8);
        held("Palace Jailer");
        held("Night's Whisper");
        free("Gogo, Mysterious Mime");
        free("Coral Sword");
        free("Summon: Esper Valigarmanda"); // haste
        addCard("Mountain", ai);
        addCardToZone("Anger", ai, ZoneType.Graveyard);
        free("Palace Jailer");
        phase(PhaseType.MAIN2);
        free("Night's Whisper");
    }

    @Test
    public void rule3ABigSpellInsteadOfASmallCreature() {
        table(7);
        final SpellAbility pay = terra.getTriggers().get(1).ensureAbility();
        pay.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, pay), DeckBehavior.Advice.NONE);
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        Assert.assertEquals(behavior.aimTrigger(ai, pay), DeckBehavior.Advice.HOLD, "nothing to return");
        addCardToZone("Runeclaw Bear", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.aimTrigger(ai, pay), DeckBehavior.Advice.NONE);
        addCardToZone("Cyan, Vengeful Samurai", ai, ZoneType.Hand);
        addCardToZone("Runeclaw Bear", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.aimTrigger(ai, pay), DeckBehavior.Advice.NONE, "Cyan costs five of the seven");
        addCardToZone("Angel of the Ruins", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.aimTrigger(ai, pay), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule4TheKeyGoesOnTerra() {
        table(4);
        final SpellAbility key = ability("Key to the City");
        Assert.assertEquals(behavior.judge(ai, key), DeckBehavior.Advice.HOLD, "nothing to discard");
        addCardsToZone("Swamp", 2);
        Assert.assertEquals(behavior.judge(ai, key), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(key.getTargetCard(), terra);
    }

    @Test
    public void rule4ThePassageOnlyWhenSheNeedsIt() {
        table(8);
        final SpellAbility passage = ability("Rogue's Passage");
        Assert.assertEquals(behavior.judge(ai, passage), DeckBehavior.Advice.HOLD);
        creature("Serra Angel", first);
        creature("Serra Angel", second);
        Assert.assertEquals(behavior.judge(ai, passage), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(passage.getTargetCard(), terra);
        ai.setLife(40, null);
        terra.setTapped(true);
        creature("Hill Giant", ai);
        Assert.assertEquals(behavior.judge(ai, passage), DeckBehavior.Advice.HOLD, "too small");
        final Card wurm = creature("Craw Wurm", ai);
        Assert.assertEquals(behavior.judge(ai, passage), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(passage.getTargetCard(), wurm);
    }

    @Test
    public void rule5TheBootsAreHers() {
        table(6);
        final SpellAbility boots = ability("Swiftfoot Boots");
        Assert.assertEquals(behavior.judge(ai, boots), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(boots.getTargetCard(), terra);
        final Card wurm = addCard("Craw Wurm", ai);
        wurm.setSickness(true);
        Assert.assertEquals(behavior.judge(ai, boots), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(boots.getTargetCard(), wurm, "for haste");
        boots.getHostCard().attachToEntity(wurm, null);
        Assert.assertEquals(behavior.judge(ai, boots), DeckBehavior.Advice.HOLD);
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, boots), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(boots.getTargetCard(), terra);
    }

    @Test
    public void rule6GogoCopiesOnlyWhatSurvives() {
        table(4);
        final SpellAbility clone = creature("Gogo, Mysterious Mime", ai).getTriggers().get(0).ensureAbility();
        clone.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, clone), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(clone.getTargetCard(), terra);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        Assert.assertEquals(behavior.aimTrigger(ai, clone), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule6ACopyHasNoCounters() {
        table(4);
        final Card gogo = creature("Gogo, Mysterious Mime", ai);
        final SpellAbility clone = gogo.getTriggers().get(0).ensureAbility();
        clone.setActivatingPlayer(ai);
        game.getAction().exile(terra, null, null);
        final Card giant = creature("Hill Giant", ai); // 3/3
        giant.addCounterInternal(forge.game.card.CounterEnumType.P1P1, 10, ai, false, null, null);
        creature("Serra Angel", first); // 4/4
        creature("Serra Angel", second);
        Assert.assertEquals(behavior.aimTrigger(ai, clone), DeckBehavior.Advice.HOLD, "a 3/3 dies");
        gogo.addCounterInternal(forge.game.card.CounterEnumType.P1P1, 2, ai, false, null, null);
        Assert.assertEquals(behavior.aimTrigger(ai, clone), DeckBehavior.Advice.PLAY, "its own counters stay");
    }

    @Test
    public void rule6GogoAttacksWhereItSurvives() {
        table(4);
        final Card gogo = creature("Gogo, Mysterious Mime", ai);
        creature("Serra Angel", first);
        Assert.assertNull(behavior.attacks(ai, gogo, first, new Combat(ai)), "only as a copy");
        final SpellAbility clone = gogo.getTriggers().get(0).ensureAbility();
        clone.setActivatingPlayer(ai);
        clone.getTargets().add(terra);
        forge.game.ability.AbilityUtils.resolve(clone);
        Assert.assertTrue(gogo.isCloned());
        Assert.assertEquals(behavior.attacks(ai, gogo, first, new Combat(ai)), Boolean.FALSE);
        Assert.assertNull(behavior.attacks(ai, gogo, second, new Combat(ai)));
    }

    @Test
    public void rule7WhatSheReturns() {
        table(4);
        final Card anger = addCardToZone("Anger", ai, ZoneType.Graveyard);
        final SpellAbility bring = terra.getTriggers().get(1).ensureAbility().getAdditionalAbility("Execute");
        bring.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, bring), DeckBehavior.Advice.PLAY);
        Assert.assertNotEquals(bring.getTargetCard(), anger);
        final Card jailer = addCardToZone("Palace Jailer", ai, ZoneType.Graveyard);
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.aimTrigger(ai, bring), DeckBehavior.Advice.PLAY);
        Assert.assertEquals(bring.getTargetCard(), jailer);
        addCardToZone("Shivan Dragon", ai, ZoneType.Graveyard);
        for (int i = 0; i < 8; i++) {
            addCardToZone("Memnite", ai, ZoneType.Graveyard);
        }
        final Card siegfried = addCardToZone("Siegfried, Famed Swordsman", ai, ZoneType.Graveyard);
        behavior.aimTrigger(ai, bring);
        Assert.assertEquals(bring.getTargetCard(), siegfried);
    }

    @Test
    public void rule8Discards() {
        table(5); // no Mountain
        final Card land = addCardToZone("Swamp", ai, ZoneType.Hand);
        addCardToZone("Mortify", ai, ZoneType.Hand);
        Assert.assertNull(discard(), "the only land");
        addCardToZone("Swamp", ai, ZoneType.Hand);
        Assert.assertEquals(discard().getName(), land.getName());
        final Card anger = addCardToZone("Anger", ai, ZoneType.Hand);
        Assert.assertEquals(discard(), anger);
        final Card golem = addCardToZone("Meteor Golem", ai, ZoneType.Hand);
        Assert.assertEquals(discard(), anger, "Solemn Simulacrum is there to return");
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        Assert.assertEquals(discard(), golem);
        final Card titan = addCardToZone("Angel of the Ruins", ai, ZoneType.Hand);
        Assert.assertEquals(discard(), golem, "no reanimation");
        addCardToZone("Reanimate", ai, ZoneType.Hand);
        Assert.assertEquals(discard(), titan);
    }

    @Test
    public void rule9CyclingForLands() {
        table(4);
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        final SpellAbility cycling = addCardToZone("Ruin Grinder", ai, ZoneType.Hand).getSpellAbilities().stream()
                .filter(SpellAbility::isCycling).findFirst().orElseThrow();
        cycling.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, cycling), DeckBehavior.Advice.PLAY);
        addCard("Swamp", ai);
        Assert.assertEquals(behavior.judge(ai, cycling), DeckBehavior.Advice.HOLD);
    }

    @Test
    public void rule10PhoenixDownIsNotForWhatTerraReturns() {
        table(6);
        final SpellAbility down = ability("Phoenix Down");
        addCardToZone("Palace Jailer", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.judge(ai, down), DeckBehavior.Advice.HOLD);
        terra.setTapped(true);
        Assert.assertEquals(behavior.judge(ai, down), DeckBehavior.Advice.NONE);
    }

    @Test
    public void rule1TheKeyLeavesHerMana() {
        table(3);
        terra.setCommander(true);
        ai.addCommander(terra);
        final SpellAbility draw = addCard("Key to the City", ai).getTriggers().get(0).ensureAbility();
        draw.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, draw), DeckBehavior.Advice.NONE, "she is in play");
        final Card dead = game.getAction().moveTo(ZoneType.Graveyard, terra, null, null);
        final Card waiting = game.getAction().moveTo(ZoneType.Command, dead, null, null);
        Assert.assertTrue(waiting.isInZone(ZoneType.Command));
        Assert.assertEquals(behavior.aimTrigger(ai, draw), DeckBehavior.Advice.HOLD);
        addCards("Swamp", 2, ai);
        Assert.assertEquals(behavior.aimTrigger(ai, draw), DeckBehavior.Advice.NONE, "mana for both");
    }

    @Test
    public void rule7TheRehearsedTargetIsNotSkipped() {
        table(4);
        addCardToZone("Runeclaw Bear", ai, ZoneType.Graveyard);
        final SpellAbility back = terra.getTriggers().get(1).ensureAbility().getAdditionalAbility("Execute");
        back.setActivatingPlayer(ai);
        final AiController brains = ((PlayerControllerAi) ai.getController()).getAi();
        for (int i = 0; i < 2; i++) {
            Assert.assertTrue(brains.doTrigger(back, true));
            Assert.assertEquals(back.getTargetCard().getName(), "Solemn Simulacrum");
        }
    }

    @Test
    public void rule3NothingIsPaidForNothing() {
        table(4);
        final SpellAbility pay = terra.getTriggers().get(1).ensureAbility();
        pay.setActivatingPlayer(ai);
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        ai.getController().playSpellAbilityNoStack(pay, false);
        Assert.assertTrue(ai.getLandsInPlay().stream().noneMatch(Card::isTapped));
        addCardToZone("Runeclaw Bear", ai, ZoneType.Graveyard);
        ai.getController().playSpellAbilityNoStack(pay, false);
        Assert.assertEquals(ai.getLandsInPlay().stream().filter(Card::isTapped).count(), 2);
    }

    @Test
    public void rule11SheAttacksUnlessItCostsHalfOurLife() {
        table(4);
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setTableBehavior(TableBehavior.ALL);
        creature("Craw Wurm", first); // 6 damage, and she would block it when we are in trouble
        ai.setLife(14, null);
        Assert.assertEquals(behavior.attacks(ai, terra, second, new Combat(ai)), Boolean.TRUE);
        ai.setLife(6, null);
        Assert.assertNull(behavior.attacks(ai, terra, second, new Combat(ai)));
        Assert.assertNull(behavior.attacks(ai, terra, first, new Combat(ai)), "without flying the Wurm can block");
    }

    @Test
    public void rule11ForgeDoesNotKeepHerAsABlocker() {
        table(4);
        ((LobbyPlayerAi) ai.getLobbyPlayer()).setTableBehavior(TableBehavior.ALL);
        creature("Craw Wurm", first).setTapped(true); // can't block now, and can attack next turn
        ai.setLife(14, null);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, ai);
        final Combat combat = new Combat(ai);
        new AiAttackController(ai).declareAttackers(combat);
        Assert.assertTrue(combat.isAttacking(terra));
        ai.setLife(6, null);
        final Combat risky = new Combat(ai);
        new AiAttackController(ai).declareAttackers(risky);
        Assert.assertFalse(risky.isAttacking(terra));
    }

    private Card discard() {
        return behavior.discard(ai, ai.getCardsIn(ZoneType.Hand), null);
    }

    private void addCardsToZone(final String name, final int count) {
        for (int i = 0; i < count; i++) {
            addCardToZone(name, ai, ZoneType.Hand);
        }
    }

    private SpellAbility spell(final String card) {
        final SpellAbility sa = addCardToZone(card, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility ability(final String card) {
        final SpellAbility sa = addCard(card, ai).getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && !s.isManaAbility())
                .findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rule2FreeWhenBlockedOrAfterwards() {
        table(4);
        phase(PhaseType.COMBAT_DECLARE_BLOCKERS);
        final Combat combat = new Combat(ai);
        combat.addAttacker(terra, first);
        game.getPhaseHandler().setCombat(combat);
        combat.setBlocked(terra, false);
        held("Mortify");
        combat.setBlocked(terra, true);
        free("Mortify");
        game.getPhaseHandler().setCombat(null);
        phase(PhaseType.MAIN2);
        free("Mortify");
    }

    @Test
    public void rule2KeepsWhatHerAttackCosts() {
        table(7);
        free("Mortify"); // 3 of 7
        addCard("Ghostly Prison", first);
        addCard("Ghostly Prison", second);
        addCards("Swamp", 0, ai);
        ai.getLandsInPlay().getFirst().setTapped(true);
        held("Mortify"); // 3 of 6: {2} to attack and {2} for her
        final Card bear = creature("Runeclaw Bear", ai);
        final Combat combat = new Combat(ai);
        Assert.assertNull(behavior.attacks(ai, bear, first, combat));
        combat.addAttacker(terra, first);
        Assert.assertNull(behavior.attacks(ai, bear, first, combat), "6 mana is enough for all");
        ai.getLandsInPlay().get(1).setTapped(true);
        Assert.assertEquals(behavior.attacks(ai, bear, first, combat), Boolean.FALSE);
    }

    @Test
    public void rule3HerManaIsNotKeptForLater() {
        table(4);
        final SpellAbility pay = terra.getTriggers().get(1).ensureAbility();
        pay.setActivatingPlayer(ai);
        ai.getLandsInPlay().forEach(l -> AiCardMemory.rememberCard(ai, l, AiCardMemory.MemorySet.HELD_MANA_SOURCES_FOR_MAIN2));
        behavior.aimTrigger(ai, pay);
        Assert.assertTrue(AiCardMemory.isMemorySetEmpty(ai, AiCardMemory.MemorySet.HELD_MANA_SOURCES_FOR_MAIN2));
    }
}
