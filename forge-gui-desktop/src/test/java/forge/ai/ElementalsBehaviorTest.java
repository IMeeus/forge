package forge.ai;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.GameType;
import forge.game.ability.AbilityKey;
import forge.game.ability.ApiType;
import forge.game.card.Card;
import forge.game.card.CardCollection;
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link ElementalsBehavior}, by number. */
public class ElementalsBehaviorTest extends PodAITest {
    private static final String MASS = "Mass of Mysteries";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private ElementalsBehavior behavior;
    private Card mass;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new ElementalsBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> fillLibrary(p, 40));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        mass = addCardToZone(MASS, ai, ZoneType.Command);
        mass.setCommander(true);
        ai.addCommander(mass);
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

    private Card justCast(final String name) {
        final Card c = addCard(name, ai);
        c.setSickness(true);
        return c;
    }

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility castMass() {
        final SpellAbility sa = mass.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private void fiveColors() {
        for (final String land : List.of("Plains", "Island", "Swamp", "Mountain", "Forest")) {
            addCard(land, ai);
        }
    }

    private Card massInPlay() {
        ai.getZone(ZoneType.Command).remove(mass);
        return creature(MASS, ai);
    }

    private SpellAbility chosen() {
        game.getAction().checkStateEffects(true);
        final List<SpellAbility> all = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        return all == null || all.isEmpty() ? null : all.get(0);
    }

    private SpellAbility haste(final Card village) {
        final SpellAbility sa = village.getSpellAbilities().stream().filter(s -> s.getApi() == ApiType.Pump).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility myriad(final Card source) {
        final SpellAbility sa = source.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.Pump).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private Card myriadGoesTo() {
        game.getAction().checkStateEffects(true);
        final SpellAbility sa = myriad(massInPlay());
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.PLAY);
        return sa.getTargetCard();
    }

    @Test
    public void rule1TheBestTargetFirst() {
        fiveColors();
        Assert.assertTrue(behavior.priority(ai, spell("Shimmercreep")) > behavior.priority(ai, spell("Realmwalker")));
        Assert.assertTrue(behavior.priority(ai, spell("Smokebraider")) > behavior.priority(ai, spell("Shimmercreep")), "ramp");
        creature("Mulldrifter", ai);
        Assert.assertEquals(behavior.priority(ai, spell("Avenger of Zendikar")), 0, "there is a target");
    }

    @Test
    public void rule1ManaCreaturesAreNoTarget() {
        fiveColors();
        creature("Smokebraider", ai);
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.HOLD);
    }

    @Test
    public void rule2MassWithATargetThatCanAttack() {
        fiveColors();
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.HOLD, "nobody there");
        final Card drifter = justCast("Mulldrifter");
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.HOLD, "it can't attack yet");
        drifter.setSickness(false);
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.PLAY);
        spell("Shimmercreep");
        Assert.assertEquals(chosen().getHostCard(), mass);
    }

    @Test
    public void rule2ARockFirstOnlyWithManaForBoth() {
        fiveColors();
        creature("Mulldrifter", ai);
        final SpellAbility signet = spell("Arcane Signet");
        final int early = behavior.priority(ai, signet);
        Assert.assertTrue(early > 0 && early < behavior.priority(ai, castMass()));
        addCard("Forest", ai);
        Assert.assertEquals(behavior.priority(ai, signet), 0, "mana for both");
    }

    @Test
    public void rule3TheSameAfterMassWasRemoved() {
        fiveColors();
        addCards("Forest", 2, ai);
        ai.incCommanderCast(mass);
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.HOLD);
        creature("Mulldrifter", ai);
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.PLAY);
        Assert.assertEquals(chosen().getHostCard(), mass);
    }

    @Test
    public void rule4WithoutTargetOnlyOnAWastedTurn() {
        fiveColors();
        phase(PhaseType.MAIN2);
        final SpellAbility creep = spell("Shimmercreep");
        Assert.assertEquals(chosen().getHostCard(), creep.getHostCard(), "a target comes first");
        ai.getZone(ZoneType.Hand).remove(creep.getHostCard());
        Assert.assertEquals(chosen().getHostCard(), mass, "nothing else to do");
        game.getStack().addAndUnfreeze(creep);
        game.getStack().clear();
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.HOLD, "the turn was well spent");
    }

    @Test
    public void rule4RagingRavineLeavesTheManaForMass() {
        fiveColors();
        final SpellAbility ravine = addCard("Raging Ravine", ai).getSpellAbilities().stream().filter(s -> s.getApi() == ApiType.Animate)
                .findFirst().orElseThrow();
        ravine.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, ravine), Advice.HOLD);
        addCards("Forest", 4, ai);
        Assert.assertEquals(behavior.judge(ai, ravine), Advice.NONE, "enough for both");
        massInPlay();
        ai.getCardsIn(ZoneType.Battlefield).stream().filter(c -> c.getName().equals("Forest")).limit(4).forEach(c -> c.setTapped(true));
        Assert.assertEquals(behavior.judge(ai, ravine), Advice.NONE, "Mass is already there");
    }

    @Test
    public void rule5TheVillageGivesHaste() {
        massInPlay();
        final Card village = addCard("Flamekin Village", ai);
        addCard("Mountain", ai);
        Assert.assertEquals(behavior.judge(ai, haste(village)), Advice.HOLD, "nobody needs it");
        final Card creep = justCast("Shimmercreep");
        final SpellAbility sa = haste(village);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), creep);
        creature("Mulldrifter", ai);
        Assert.assertEquals(behavior.judge(ai, haste(village)), Advice.HOLD, "someone can attack");
    }

    @Test
    public void rule5NoHasteWithoutMass() {
        final Card village = addCard("Flamekin Village", ai);
        fiveColors();
        justCast("Shimmercreep");
        Assert.assertEquals(behavior.judge(ai, haste(village)), Advice.HOLD, "Mass can't follow");
        addCards("Forest", 2, ai);
        Assert.assertEquals(behavior.judge(ai, haste(village)), Advice.PLAY);
    }

    @Test
    public void rule5AnElementalBeforeCombatWithTheManaKept() {
        massInPlay();
        final Card village = addCard("Flamekin Village", ai);
        fiveColors();
        final SpellAbility creep = spell("Shimmercreep");
        Assert.assertEquals(behavior.judge(ai, creep), Advice.NONE, "no mana for haste");
        addCard("Swamp", ai);
        Assert.assertEquals(behavior.judge(ai, creep), Advice.PLAY);
        Assert.assertTrue(AiCardMemory.isRememberedCard(ai, village, AiCardMemory.MemorySet.HELD_MANA_SOURCES_FOR_NEXT_SPELL));
        Assert.assertEquals(chosen().getHostCard(), creep.getHostCard());
    }

    @Test
    public void rule5EverythingBeforeCombatWithTheWanderer() {
        massInPlay();
        fiveColors();
        final SpellAbility creep = spell("Shimmercreep");
        Assert.assertEquals(behavior.judge(ai, creep), Advice.NONE);
        creature("Maelstrom Wanderer", ai);
        Assert.assertEquals(behavior.judge(ai, creep), Advice.PLAY);
    }

    @Test
    public void rule5TheVillageIsPlayedEarly() {
        final Card village = addCardToZone("Flamekin Village", ai, ZoneType.Hand);
        final CardCollection lands = new CardCollection(List.of(addCardToZone("Forest", ai, ZoneType.Hand), village));
        Assert.assertNull(behavior.land(ai, lands), "nothing to reveal");
        spell("Mulldrifter");
        Assert.assertEquals(behavior.land(ai, lands), village);
    }

    @Test
    public void rule6MyriadGoesToWhatDoesMost() {
        creature("Realmwalker", ai);
        justCast("Lamentation");
        final Card creep = creature("Shimmercreep", ai);
        creature("Horde of Notions", ai);
        creature("Smokebraider", ai);
        Assert.assertEquals(myriadGoesTo(), creep, "Lamentation can't attack, a copy of Horde dies");
    }

    @Test
    public void rule6ShriekmawNeedsEnoughToAimAt() {
        creature("Shriekmaw", ai);
        final Card walker = creature("Realmwalker", ai);
        Assert.assertEquals(myriadGoesTo(), walker);
        creature("Hill Giant", first);
        final Card target = myriadGoesTo();
        Assert.assertEquals(target.getName(), "Shriekmaw");
    }

    @Test
    public void rule6NotToWhatHasToBlock() {
        creature("Shimmercreep", ai);
        final Card walker = creature("Realmwalker", ai);
        walker.addIntrinsicKeyword("Vigilance");
        addCards("Hill Giant", 3, first).forEach(c -> c.setSickness(false)); // against Mass and these two
        ai.setLife(3, null);
        Assert.assertEquals(myriadGoesTo(), walker, "without Shimmercreep at home a giant kills us");
        ai.setLife(20, null);
        Assert.assertEquals(myriadGoesTo().getName(), "Shimmercreep");
    }

    @Test
    public void rule7ItAttacksWhenItSurvivesOrPaysOff() {
        final Card creep = creature("Shimmercreep", ai);
        final Card walker = creature("Realmwalker", ai);
        creature("Hill Giant", first);
        creature("Colossal Dreadmaw", first);
        creature("Colossal Dreadmaw", first);
        Assert.assertNull(behavior.attacks(ai, creep, first, new Combat(ai)), "without myriad Forge decides");
        creep.addIntrinsicKeyword("Myriad");
        walker.addIntrinsicKeyword("Myriad");
        Assert.assertEquals(behavior.attacks(ai, creep, first, new Combat(ai)), Boolean.TRUE, "the copy drains five");
        Assert.assertNull(behavior.attacks(ai, walker, first, new Combat(ai)), "dies for a 2/3");
        Assert.assertEquals(behavior.attacks(ai, walker, second, new Combat(ai)), Boolean.TRUE, "nobody blocks");
    }

    @Test
    public void rule7NotWhenWeWouldDieForIt() {
        final Card creep = creature("Shimmercreep", ai);
        creep.addIntrinsicKeyword("Myriad");
        creature("Hill Giant", first);
        ai.setLife(3, null);
        Assert.assertNull(behavior.attacks(ai, creep, second, new Combat(ai)), "it has to block");
        ai.setLife(4, null);
        Assert.assertEquals(behavior.attacks(ai, creep, second, new Combat(ai)), Boolean.TRUE);
    }

    @Test
    public void rule7ForgeDoesNotKeepItAsABlocker() {
        massInPlay();
        final Card creep = creature("Shimmercreep", ai);
        creep.addIntrinsicKeyword("Myriad");
        creature("Craw Wurm", first);
        creature("Craw Wurm", first);
        ai.setLife(14, null);
        final Combat combat = new Combat(ai);
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, combat);
        Assert.assertTrue(combat.getAttackers().contains(creep));
    }

    @Test
    public void rule2TheRecastGoesFirstInARealGame() {
        fiveColors();
        addCards("Forest", 2, ai);
        creature("Mulldrifter", ai);
        final int early = behavior.priority(ai, castMass());
        // the list of commanders keeps the card as it was on the stack
        final Card old = forge.game.card.CardCopyService.getLKICopy(mass);
        old.setLastKnownZone(game.getStackZone());
        ai.getCommanders().clear();
        ai.addCommander(old);
        Assert.assertEquals(behavior.priority(ai, castMass()), early);
        Assert.assertTrue(early > 0);
    }

    @Test
    public void rule12HordeBringsBackWhatDoesMost() {
        final SpellAbility sa = creature("Horde of Notions", ai).getSpellAbilities().stream().filter(s -> s.getApi() == ApiType.Play)
                .findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        addCardToZone("Foundation Breaker", ai, ZoneType.Graveyard);
        addCardToZone("Crib Swap", ai, ZoneType.Graveyard);
        creature("Runeclaw Bear", first);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD, "nothing to destroy");
        addCardToZone("Mulldrifter", ai, ZoneType.Graveyard);
        final Card best = addCardToZone("Shimmercreep", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
        Assert.assertEquals(sa.getTargetCard(), best);
    }

    @Test
    public void rule13KeepsALibrary() {
        phase(PhaseType.MAIN2);
        creature("Mulldrifter", ai);
        creature("Shimmercreep", ai);
        creature("Lamentation", ai);
        Assert.assertEquals(behavior.judge(ai, spell("Kindred Summons")), Advice.PLAY);
        while (ai.getCardsIn(ZoneType.Library).size() > 20) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        Assert.assertEquals(behavior.judge(ai, spell("Kindred Summons")), Advice.PLAY, "nothing draws a card for each creature");
        Assert.assertEquals(behavior.judge(ai, spell("Distant Melody")), Advice.PLAY);
        final SpellAbility toPlay = creature("Risen Reef", ai).getTriggers().get(0).ensureAbility().getSubAbility();
        Assert.assertEquals(behavior.judge(ai, spell("Kindred Summons")), Advice.HOLD, "Risen Reef does");
        Assert.assertNull(behavior.confirm(ai, toPlay));
        creature("Omnath, Locus of Rage", ai);
        Assert.assertEquals(behavior.confirm(ai, toPlay), Boolean.FALSE);
        while (ai.getCardsIn(ZoneType.Library).size() > 14) {
            ai.getZone(ZoneType.Library).remove(ai.getCardsIn(ZoneType.Library).get(0));
        }
        Assert.assertEquals(behavior.judge(ai, spell("Endurance")), Advice.HOLD, "Risen Reef draws");
        Assert.assertEquals(behavior.judge(ai, spell("Yarok, the Desecrated")), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, castMass()), Advice.PLAY);
    }

    @Test
    public void rule8ManaCreaturesStayHome() {
        for (final String n : List.of("Smokebraider", "Flamebraider", "Selvala, Heart of the Wilds")) {
            Assert.assertEquals(behavior.attacks(ai, creature(n, ai), first, new Combat(ai)), Boolean.FALSE);
        }
    }

    @Test
    public void rule9RisenReefFirst() {
        Assert.assertTrue(behavior.priority(ai, spell("Risen Reef")) > behavior.priority(ai, spell("Lamentation")));
    }

    @Test
    public void rule10PayoffsFromThreeElementals() {
        phase(PhaseType.MAIN2);
        final SpellAbility summons = spell("Kindred Summons");
        final SpellAbility melody = spell("Distant Melody");
        creature("Mulldrifter", ai);
        creature("Realmwalker", ai);
        Assert.assertEquals(behavior.judge(ai, summons), Advice.HOLD);
        Assert.assertEquals(behavior.judge(ai, melody), Advice.HOLD);
        creature("Smokebraider", ai);
        game.getAction().checkStateEffects(true); // Realmwalker is every creature type
        Assert.assertEquals(behavior.judge(ai, summons), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, melody), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, summons) < behavior.priority(ai, spell("Endurance")));
    }

    @Test
    public void rule11TheFuryTakesSomethingSmall() {
        final SpellAbility sa = addCard("Descendants' Fury", ai).getTriggers().stream().map(t -> t.ensureAbility())
                .filter(s -> s.getApi() == ApiType.DigUntil).findFirst().orElseThrow();
        sa.setActivatingPlayer(ai);
        final Card commander = massInPlay();
        final Card titan = creature("Titan of Industry", ai);
        sa.setTriggeringObject(AbilityKey.Sources, new CardCollection(List.of(commander, titan)));
        Assert.assertNull(behavior.sacrifice(ai, sa));
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.HOLD);
        final Card small = creature("Runeclaw Bear", ai);
        sa.setTriggeringObject(AbilityKey.Sources, new CardCollection(List.of(commander, titan, small)));
        Assert.assertEquals(behavior.sacrifice(ai, sa), small);
        Assert.assertEquals(behavior.aimTrigger(ai, sa), Advice.PLAY);
    }

    @Test
    public void neverCrashed() {
        creature("Shimmercreep", ai);
        creature("Craw Wurm", first);
        fiveColors();
        addCard("Flamekin Village", ai);
        spell("Lamentation");
        spell("Kindred Summons");
        chosen();
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, new Combat(ai));
        Assert.assertEquals(behavior.getFailures(), 0);
        Assert.assertEquals(((LobbyPlayerAi) ai.getLobbyPlayer()).getCardBehavior().getFailures(), 0);
    }

    @Test
    public void rule14SoulstokeIsCast() {
        addCards("Mountain", 4, ai);
        final SpellAbility sa = spell("Incandescent Soulstoke");
        Assert.assertEquals(behavior.judge(ai, sa), Advice.HOLD);
        creature("Titan of Industry", ai);
        creature("Titan of Industry", ai);
        creature("Titan of Industry", ai);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY, "three attackers get larger");
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, sa), Advice.PLAY);
    }

    @Test
    public void rule10ManyElementalsMakeThemGoFirst() {
        final SpellAbility summons = spell("Kindred Summons");
        final SpellAbility melody = spell("Distant Melody");
        for (int i = 0; i < 4; i++) {
            Assert.assertEquals(behavior.judge(ai, summons), Advice.HOLD);
            creature("Mulldrifter", ai);
        }
        Assert.assertEquals(behavior.judge(ai, summons), Advice.PLAY);
        Assert.assertEquals(behavior.judge(ai, melody), Advice.HOLD);
        creature("Mulldrifter", ai);
        Assert.assertEquals(behavior.judge(ai, melody), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, melody) > behavior.priority(ai, spell("Endurance")));
        fiveColors();
        Assert.assertEquals(behavior.judge(ai, melody), Advice.HOLD, "Mass goes first");
    }

    @Test
    public void rule1NothingTakesTheManaOfTheFirstTarget() {
        addCards("Forest", 6, ai);
        final SpellAbility fury = spell("Descendants' Fury");
        Assert.assertEquals(behavior.judge(ai, fury), Advice.NONE);
        addCardToZone("Belonging", ai, ZoneType.Hand);
        Assert.assertEquals(behavior.judge(ai, fury), Advice.HOLD);
        addCards("Forest", 4, ai);
        Assert.assertEquals(behavior.judge(ai, fury), Advice.NONE);
    }
}
