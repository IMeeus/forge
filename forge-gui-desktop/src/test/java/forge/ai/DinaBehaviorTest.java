package forge.ai;

import java.util.Random;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.GameType;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.util.MyRandom;

/** The rules at the top of {@link DinaBehavior}, by number. */
public class DinaBehaviorTest extends AITest {
    private static final String DINA = "Dina, Essence Brewer";
    private static final String CACTUAR = "Jumbo Cactuar";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private DinaBehavior behavior;

    @BeforeMethod
    public void table() {
        // Forge rolls a die for some plays, such as making tokens: give it the same roll every time.
        MyRandom.setRandom(new Random(0));
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new DinaBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> fillLibrary(p, 40));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        ai.setLifeGainedThisTurn(0);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
    }

    /** The end of the turn before ours. */
    private void endBeforeOurs() {
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, first);
        Assert.assertTrue(game.getPhaseHandler().isPlayerNextTurn(ai));
    }

    private Card creature(final String name, final Player p) {
        final Card c = addCard(name, p);
        c.setSickness(false);
        return c;
    }

    private Card dina() {
        final Card c = creature(DINA, ai);
        c.setCommander(true);
        ai.addCommander(c);
        addCards("Swamp", 3, ai);
        addCards("Forest", 3, ai);
        return c;
    }

    private Card pest() {
        final Card c = addToken("bg_1_1_pest_lifegain", ai);
        c.setSickness(false);
        return c;
    }

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility ability(final Card c, final ApiType api) {
        final SpellAbility sa = c.getSpellAbilities().stream().filter(s -> s.isActivatedAbility() && s.getApi() == api).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private Combat attack(final Player defender, final Card... attackers) {
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_BLOCKERS, ai);
        final Combat combat = new Combat(ai);
        for (final Card c : attackers) {
            combat.addAttacker(c, defender);
        }
        game.getPhaseHandler().setCombat(combat);
        return combat;
    }

    private void afterBlocks(final Combat combat) {
        combat.getAttackers().forEach(a -> combat.setBlocked(a, !combat.getBlockers(a).isEmpty()));
    }

    @Test
    public void rule1RampThenDina() {
        final Card dina = addCardToZone(DINA, ai, ZoneType.Command);
        dina.setCommander(true);
        ai.addCommander(dina);
        final SpellAbility sa = dina.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        addCards("Forest", 3, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, spell("Cultivate")) > behavior.priority(ai, sa));
        Assert.assertTrue(behavior.priority(ai, sa) > behavior.priority(ai, spell("Poison-Tip Archer")));
        addCards("Forest", 2, ai);
        Assert.assertTrue(behavior.priority(ai, spell("Cultivate")) < behavior.priority(ai, sa));
        ai.incCommanderCast(dina);
        ai.incCommanderCast(dina);
        Assert.assertTrue(behavior.priority(ai, sa) < behavior.priority(ai, spell("Poison-Tip Archer")), "she costs 7");
    }

    @Test
    public void rule2SomethingThatMakesCreaturesFirst() {
        Assert.assertTrue(behavior.priority(ai, spell("Ophiomancer")) > behavior.priority(ai, spell("Sengir, the Dark Baron")));
        creature("Tendershoot Dryad", ai);
        Assert.assertEquals(behavior.priority(ai, spell("Ophiomancer")), 0);
    }

    @Test
    public void rule4AtTheEndOfTheTurn() {
        final Card dina = dina();
        final SpellAbility seer = ability(creature("Viscera Seer", ai), ApiType.Scry);
        creature("Sengir, the Dark Baron", ai);
        endBeforeOurs();
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD, "nothing small");
        final Card pest = pest();
        Assert.assertEquals(behavior.judge(ai, seer), Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, seer), pest);
        game.getPhaseHandler().devModeSet(PhaseType.END_OF_TURN, second);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.PLAY, "every turn");
        final SpellAbility backwoods = ability(addCard("Grim Backwoods", ai), ApiType.Draw);
        Assert.assertEquals(behavior.judge(ai, backwoods), Advice.HOLD, "costs mana");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, ai);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD);
        endBeforeOurs();
        dina.getTriggers().get(0).ensureAbility();
        dina.getTriggers().get(0).triggerRun();
        dina.addAbilityActivated(dina.getTriggers().get(0).getOverridingAbility());
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD, "she has drawn this turn");
    }

    @Test
    public void rule3WhatComesBackFirst() {
        dina();
        final SpellAbility seer = ability(creature("Viscera Seer", ai), ApiType.Scry);
        creature("Pest Rescuer", ai);
        addToken("c_0_1_eldrazi_spawn_sac", ai);
        final Card pest = pest();
        endBeforeOurs();
        Assert.assertEquals(behavior.sacrifice(ai, seer), pest);
    }

    @Test
    public void rule5ErebosKillsWhatMatters() {
        final SpellAbility sa = ability(creature("Erebos, Bleak-Hearted", ai), ApiType.Pump);
        pest();
        final Card elf = creature("Llanowar Elves", first);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        elf.setCommander(true);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), elf);
    }

    @Test
    public void rule6DinaStaysHome() {
        final Card dina = dina();
        Assert.assertEquals(behavior.attacks(ai, dina, first, new Combat(ai)), Boolean.FALSE);
        first.setLife(2, null);
        Assert.assertEquals(behavior.attacks(ai, dina, first, new Combat(ai)), Boolean.TRUE);
    }

    @Test
    public void rule7TheSmallCreatureWithTheMostPower() {
        final SpellAbility sa = ability(dina(), ApiType.GainLife);
        final Card dryad = creature("Tendershoot Dryad", ai);
        pest();
        final Card shaper = creature("Simulacrum Shaper", ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD, "not in our first main phase");
        endBeforeOurs();
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, sa), shaper);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), dryad);
    }

    @Test
    public void rule7InOurOwnTurnForLifeGain() {
        final SpellAbility sa = ability(dina(), ApiType.GainLife);
        pest();
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        creature("Witch of the Moors", ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void rule8WhatIsAboutToDie() {
        final SpellAbility sa = ability(dina(), ApiType.GainLife);
        final Card sengir = creature("Sengir, the Dark Baron", ai);
        pest();
        final SpellAbility removal = addCardToZone("Murder", first, ZoneType.Hand).getFirstSpellAbility();
        removal.setActivatingPlayer(first);
        removal.getTargets().add(sengir);
        game.getStack().add(removal);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, sa), sengir);
        Assert.assertNotEquals(sa.getSubAbility().getTargetCard(), sengir);
    }

    @Test
    public void rule9WhereTheCountersGo() {
        final SpellAbility sa = ability(dina(), ApiType.GainLife);
        final Card sage = creature("Gyre Sage", ai);
        creature("Sengir, the Dark Baron", ai);
        pest();
        endBeforeOurs();
        behavior.judge(ai, sa);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), sage);
        final Card roaster = creature("Ribtruss Roaster", ai);
        behavior.judge(ai, sa);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), roaster);
    }

    @Test
    public void rule10JenovaFeedsAToken() {
        final Card jenova = creature("Jenova, Ancient Calamity", ai);
        final Card sengir = creature("Sengir, the Dark Baron", ai);
        final Card pest = pest();
        final SpellAbility sa = jenova.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.PutCounter).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), sengir);
        final SpellAbility seer = ability(creature("Viscera Seer", ai), ApiType.Scry);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), pest);
        pest.addChangedCardTypes(new forge.card.CardType(java.util.List.of("Mutant"), true), null, false, java.util.Set.of(), 1, 0, true, false);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.PLAY, "a card for its power");
        pest.setCounters(CounterEnumType.P1P1, 35);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD, "too many cards");
    }

    @Test
    public void rule11CactuarAttacks() {
        final Card cactuar = creature(CACTUAR, ai);
        Assert.assertEquals(behavior.attacks(ai, cactuar, first, new Combat(ai)), Boolean.TRUE);
        creature("Vampire Nighthawk", first);
        Assert.assertEquals(behavior.attacks(ai, cactuar, first, new Combat(ai)), Boolean.FALSE, "deathtouch");
        dina();
        Assert.assertEquals(behavior.attacks(ai, cactuar, first, new Combat(ai)), Boolean.TRUE, "Dina takes it");
        Assert.assertEquals(behavior.judge(ai, spell("Sengir, the Dark Baron")), Advice.HOLD, "her mana");
        Assert.assertEquals(behavior.judge(ai, spell("Pawn of Ulamog")), Advice.NONE);
    }

    @Test
    public void rule12CactuarFeedsWhoGetsThrough() {
        final SpellAbility sa = ability(dina(), ApiType.GainLife);
        final Card cactuar = creature(CACTUAR, ai);
        creature("Ribtruss Roaster", ai);
        final Card seer = creature("Viscera Seer", ai);
        final Card bears = creature("Grizzly Bears", first);
        cactuar.addPTBoost(9999, 0, 1, 0);
        final Combat combat = attack(first, cactuar, seer);
        combat.addBlocker(cactuar, bears);
        afterBlocks(combat);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, sa), cactuar);
        Assert.assertEquals(sa.getSubAbility().getTargetCard(), seer);
        game.getPhaseHandler().setCombat(null);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertNotEquals(sa.getSubAbility().getTargetCard().getName(), "Ribtruss Roaster", "10,000 Pests");
    }

    @Test
    public void rule13WhatWeSearchFor() {
        final SpellAbility guidance = spell("Dina's Guidance");
        final Card cactuar = addCardToZone(CACTUAR, ai, ZoneType.Library);
        final Card dryad = addCardToZone("Tendershoot Dryad", ai, ZoneType.Library);
        final Card snakes = addCardToZone("Ophiomancer", ai, ZoneType.Library);
        final java.util.List<Card> all = java.util.List.of(cactuar, dryad, snakes);
        addCards("Swamp", 2, ai);
        Assert.assertEquals(behavior.choose(ai, guidance, all), snakes);
        addCards("Forest", 2, ai);
        Assert.assertEquals(behavior.choose(ai, guidance, all), dryad);
        dina();
        Assert.assertEquals(behavior.choose(ai, guidance, all), cactuar);
    }

    @Test
    public void rule13WhatEldritchEvolutionTakes() {
        final SpellAbility sa = spell("Eldritch Evolution");
        addCardToZone("Tendershoot Dryad", ai, ZoneType.Library);
        dina();
        pest();
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD, "a token brings nothing");
        final Card shaper = creature("Simulacrum Shaper", ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(behavior.sacrifice(ai, sa), shaper);
    }

    @Test
    public void rule14TendThePests() {
        final SpellAbility sa = spell("Tend the Pests");
        final Card sengir = creature("Sengir, the Dark Baron", ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        final SpellAbility removal = addCardToZone("Murder", first, ZoneType.Hand).getFirstSpellAbility();
        removal.setActivatingPlayer(first);
        removal.getTargets().add(sengir);
        game.getStack().add(removal);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        sengir.setCounters(CounterEnumType.P1P1, 30);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD, "too many tokens");
    }

    @Test
    public void rule15DrainForTheKill() {
        final SpellAbility seer = ability(creature("Viscera Seer", ai), ApiType.Scry);
        addCard("Bastion of Remembrance", ai);
        pest();
        pest();
        first.setLife(3, null);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD);
        first.setLife(2, null);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.PLAY);
    }

    @Test
    public void rule16ErebosAndOurLife() {
        final SpellAbility sa = creature("Erebos, Bleak-Hearted", ai).getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.NONE);
        ai.setLife(10, null);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.HOLD);
    }

    private SpellAbility chosen() {
        game.getAction().checkStateEffects(true);
        final java.util.List<SpellAbility> all = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        return all == null || all.isEmpty() ? null : all.get(0);
    }

    private SpellAbility dinaFor(final int timesCast) {
        final Card dina = addCardToZone(DINA, ai, ZoneType.Command);
        dina.setCommander(true);
        ai.addCommander(dina);
        for (int i = 0; i < timesCast; i++) {
            ai.incCommanderCast(dina);
        }
        final SpellAbility sa = dina.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    @Test
    public void rule1ExpensiveDinaWaits() {
        final SpellAbility sa = dinaFor(2);
        addCards("Forest", 8, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void rule1ForFiveManaAfterATokenMaker() {
        final SpellAbility sa = dinaFor(1);
        addCards("Forest", 6, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        final SpellAbility dryad = spell("Tendershoot Dryad");
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        Assert.assertTrue(behavior.priority(ai, dryad) > behavior.priority(ai, sa));
        Assert.assertTrue(behavior.priority(ai, sa) > 0);
    }

    @Test
    public void rule1ToxicDelugeGoesFirst() {
        dinaFor(0);
        addCards("Swamp", 3, ai);
        addCards("Forest", 1, ai);
        addCardToZone("Toxic Deluge", ai, ZoneType.Hand);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", second);
        final SpellAbility sa = chosen();
        Assert.assertNotNull(sa);
        Assert.assertEquals(sa.getHostCard().getName(), "Toxic Deluge");
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(4));
    }

    @Test
    public void rule4NotWithoutCardsToDraw() {
        dina();
        final SpellAbility seer = ability(creature("Viscera Seer", ai), ApiType.Scry);
        pest();
        endBeforeOurs();
        Assert.assertEquals(behavior.judge(ai, seer), Advice.PLAY);
        while (ai.getCardsIn(ZoneType.Library).size() > 10) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD);
    }

    @Test
    public void rule6HermitDruidStaysHome() {
        Assert.assertEquals(behavior.attacks(ai, creature("Hermit Druid", ai), first, new Combat(ai)), Boolean.FALSE);
        Assert.assertNull(behavior.attacks(ai, creature("Sengir, the Dark Baron", ai), first, new Combat(ai)));
    }

    @Test
    public void rule7KeepsManaForDina() {
        dina();
        ai.getLandsInPlay().get(0).setTapped(true);
        final SpellAbility archer = spell("Poison-Tip Archer");
        Assert.assertEquals(behavior.judge(ai, archer), Advice.NONE, "nothing to sacrifice");
        pest();
        Assert.assertEquals(behavior.judge(ai, archer), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, spell("Pawn of Ulamog")), Advice.NONE, "two mana left");
        Assert.assertEquals(behavior.judge(ai, spell("Tendershoot Dryad")), Advice.NONE, "makes creatures");
        Assert.assertEquals(behavior.judge(ai, spell("Sengir, the Dark Baron")), Advice.NONE, "expensive");
        creature("Viscera Seer", ai);
        Assert.assertEquals(behavior.judge(ai, archer), Advice.NONE, "sacrifices for free");
    }

    @Test
    public void rule13WhenToCastDinasGuidance() {
        final SpellAbility sa = spell("Dina's Guidance");
        addCards("Swamp", 6, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, sa) < 0);
        addCardToZone("Tendershoot Dryad", ai, ZoneType.Library);
        Assert.assertTrue(behavior.priority(ai, sa) > 0);
        endBeforeOurs();
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void rule1RampComesLastWithEnoughLands() {
        final SpellAbility sa = spell("Restorative Technique");
        addCards("Forest", 4, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.NONE);
        addCards("Forest", 2, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.NONE);
        Assert.assertTrue(behavior.priority(ai, sa) < 0);
    }

    @Test
    public void rule2SmotheringAbominationWaitsForFood() {
        final SpellAbility sa = spell("Smothering Abomination");
        creature("Sengir, the Dark Baron", ai);
        pest();
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        pest();
        Assert.assertEquals(behavior.judge(ai, sa), Advice.NONE);
    }

    @Test
    public void rule2VisceraSeerIsCast() {
        addCards("Swamp", 1, ai);
        addCardToZone("Viscera Seer", ai, ZoneType.Hand);
        Assert.assertNull(chosen());
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        final SpellAbility sa = chosen();
        Assert.assertNotNull(sa);
        Assert.assertEquals(sa.getHostCard().getName(), "Viscera Seer");
    }

    @Test
    public void rule3GrownTokensThatComeBack() {
        dina();
        final SpellAbility seer = ability(creature("Viscera Seer", ai), ApiType.Scry);
        final Card worm = addToken("bg_1_1_worm", ai);
        worm.setCounters(CounterEnumType.P1P1, 2);
        endBeforeOurs();
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD);
        creature("Creakwood Liege", ai);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.HOLD, "the only one");
        addToken("bg_1_1_worm", ai).setCounters(CounterEnumType.P1P1, 2);
        Assert.assertEquals(behavior.judge(ai, seer), Advice.PLAY);
    }

    @Test
    public void rule11CactuarAttacksWhoCannotBlock() {
        Assert.assertNull(behavior.defender(ai));
        creature(CACTUAR, ai);
        creature("Craw Wurm", first);
        first.setLife(50, null);
        Assert.assertEquals(behavior.defender(ai), second);
        game.getAction().checkStateEffects(true);
        game.getPhaseHandler().devModeSet(PhaseType.COMBAT_DECLARE_ATTACKERS, ai);
        final Combat combat = new Combat(ai);
        new AiAttackController(ai).declareAttackers(combat);
        Assert.assertEquals(combat.getAttackersOf(second).size(), 1);
        creature("Craw Wurm", second);
        Assert.assertNull(behavior.defender(ai));
    }

    @Test
    public void rule16ErebosAndTheirCreatures() {
        final SpellAbility sa = creature("Erebos, Bleak-Hearted", ai).getTriggers().get(0).ensureAbility();
        sa.setActivatingPlayer(ai);
        ai.setLife(13, null);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.NONE);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.HOLD, "12 damage, with one of the three blocked");
    }

    @Test
    public void rule2RibtrussRoasterComesLast() {
        addCards("Forest", 5, ai);
        addCardToZone("Ribtruss Roaster", ai, ZoneType.Hand);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        final SpellAbility sa = chosen();
        Assert.assertNotNull(sa);
        Assert.assertEquals(sa.getHostCard().getName(), "Ribtruss Roaster");
        Assert.assertTrue(behavior.priority(ai, sa) < 0);
    }

    @Test
    public void rule6TokenMakersStayHome() {
        final Card dryad = creature("Tendershoot Dryad", ai);
        final Combat combat = new Combat(ai);
        Assert.assertNull(behavior.attacks(ai, dryad, first, combat), "nobody can block it");
        creature("Craw Wurm", first);
        Assert.assertEquals(behavior.attacks(ai, dryad, first, combat), Boolean.FALSE);
        Assert.assertNull(behavior.attacks(ai, dryad, second, combat));
    }

    @Test
    public void rule13JenovaIsNotUpgraded() {
        final SpellAbility sa = addCardToZone("Eldritch Evolution", ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        addCardToZone("Jumbo Cactuar", ai, ZoneType.Library);
        dina();
        creature("Jenova, Ancient Calamity", ai);
        Assert.assertNull(behavior.sacrifice(ai, sa));
        final Card sengir = creature("Sengir, the Dark Baron", ai);
        Assert.assertEquals(behavior.sacrifice(ai, sa), sengir);
    }

    @Test
    public void rule15BastionBeforeCombat() {
        addCards("Swamp", 3, ai);
        addCardToZone("Bastion of Remembrance", ai, ZoneType.Hand);
        final SpellAbility sa = chosen();
        Assert.assertNotNull(sa);
        Assert.assertEquals(sa.getHostCard().getName(), "Bastion of Remembrance");
    }

    @Test
    public void rule7AnExpensiveCardGoesFirst() {
        dina();
        pest();
        addCards("Forest", 1, ai).forEach(l -> l.setTapped(true));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        final SpellAbility roaster = spell("Ribtruss Roaster");
        Assert.assertEquals(behavior.judge(ai, roaster), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, spell("Poison-Tip Archer")), Advice.NONE);
        ai.getLandsInPlay().stream().filter(l -> !l.isTapped()).limit(1).forEach(l -> l.setTapped(true));
        Assert.assertEquals(behavior.judge(ai, spell("Poison-Tip Archer")), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, roaster), Advice.PLAY);
    }

    /** The spell of a creature that is prepared: a copy in exile. */
    private void prepare(final Card c) {
        final SpellAbility sa = forge.game.ability.AbilityFactory.getAbility("DB$ AlterAttribute | Defined$ Self | Attributes$ Prepared", c);
        sa.setActivatingPlayer(ai);
        sa.resolve();
        Assert.assertTrue(c.isPrepared());
    }

    @Test
    public void rule15ExsanguinateIsCast() {
        addCards("Swamp", 9, ai);
        prepare(creature("Stensian Sanguinist", ai));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        SpellAbility sa = chosen();
        Assert.assertNotNull(sa, "Exsanguinate");
        Assert.assertEquals(sa.getHostCard().getName(), "Exsanguinate");
        Assert.assertEquals(sa.getXManaCostPaid(), Integer.valueOf(7));
        addCardToZone("Sengir, the Dark Baron", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.priority(ai, sa), 0);
        first.setLife(7, null); // rule 15
        Assert.assertTrue(behavior.priority(ai, sa) > 0);
        Assert.assertEquals(chosen().getHostCard().getName(), "Exsanguinate");
    }

    @Test
    public void preparedTurnStonesIsCast() {
        addCards("Swamp", 1, ai);
        addCards("Forest", 1, ai);
        prepare(creature("Eccentric Pestfinder", ai));
        game.getPhaseHandler().devModeSet(PhaseType.MAIN2, ai);
        final SpellAbility sa = chosen();
        Assert.assertNotNull(sa);
        Assert.assertEquals(sa.getHostCard().getName(), "Turn Stones");
    }
}
