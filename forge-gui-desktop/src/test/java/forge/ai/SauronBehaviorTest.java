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
import forge.game.combat.Combat;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;

/** The rules at the top of {@link SauronBehavior}, by number. */
public class SauronBehaviorTest extends AITest {
    private static final String SAURON = "Sauron, Lord of the Rings";
    private static final String BALROG = "The Balrog of Moria";
    private Game game;
    private Player ai;
    private Player first;
    private Player second;
    private SauronBehavior behavior;
    private Card sauron;

    @BeforeMethod
    public void table() {
        game = initAndCreateThreePlayerGame();
        first = game.getPlayers().get(0);
        ai = game.getPlayers().get(1);
        second = game.getPlayers().get(2);
        behavior = new SauronBehavior();
        final LobbyPlayerAi lobby = (LobbyPlayerAi) ai.getLobbyPlayer();
        lobby.setDeckBehavior(behavior);
        lobby.setCardBehavior(new CardBehavior());
        lobby.setTableBehavior(TableBehavior.ALL);
        game.getRules().addAppliedVariant(GameType.Commander);
        game.getPlayers().forEach(p -> fillLibrary(p, 30));
        game.getPlayers().forEach(p -> p.setLife(40, null));
        sauron = addCardToZone(SAURON, ai, ZoneType.Command);
        sauron.setCommander(true);
        ai.addCommander(sauron);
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

    private SpellAbility spell(final String name) {
        final SpellAbility sa = addCardToZone(name, ai, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    private SpellAbility castSauron() {
        final SpellAbility sa = sauron.getFirstSpellAbility();
        sa.setActivatingPlayer(ai);
        return sa;
    }

    /** Mana for Sauron and this much more. */
    private void manaForSauronAnd(final int more) {
        addCards("Swamp", 3, ai);
        addCards("Island", 3, ai);
        addCards("Mountain", 2 + more, ai);
    }

    private SpellAbility opponentCasts(final String name, final Card target) {
        final SpellAbility sa = addCardToZone(name, first, ZoneType.Hand).getFirstSpellAbility();
        sa.setActivatingPlayer(first);
        if (target != null) {
            sa.getTargets().add(target);
        }
        game.getStack().addAndUnfreeze(sa);
        return sa;
    }

    @Test
    public void rule1SauronBeforeEverythingElse() {
        manaForSauronAnd(0);
        Assert.assertEquals(behavior.judge(ai, castSauron()), Advice.PLAY);
        spell("Inferno Titan");
        spell("Guttersnipe");
        game.getAction().checkStateEffects(true); // the commander can be cast from the command zone
        final List<SpellAbility> chosen = ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        Assert.assertEquals(chosen.get(0).getHostCard(), sauron);
    }

    @Test
    public void rule1ARockFirstOnlyWithManaForBoth() {
        manaForSauronAnd(0);
        final SpellAbility signet = spell("Arcane Signet");
        final SpellAbility ring = spell("Sol Ring");
        Assert.assertTrue(behavior.priority(ai, signet) > 0 && behavior.priority(ai, signet) < behavior.priority(ai, castSauron()));
        Assert.assertEquals(behavior.priority(ai, ring), 0, "it pays for itself: the table behavior puts it first");
        addCard("Mountain", ai);
        Assert.assertEquals(behavior.priority(ai, signet), 0, "mana for both");
    }

    @Test
    public void rule1NothingElseGetsHisMana() {
        manaForSauronAnd(1);
        final SpellAbility cycling = addCardToZone("Rampaging War Mammoth", ai, ZoneType.Hand).getSpellAbilities().stream()
                .filter(SpellAbility::isCycling).findFirst().orElseThrow();
        cycling.setActivatingPlayer(ai);
        phase(PhaseType.UPKEEP);
        Assert.assertEquals(behavior.judge(ai, cycling), Advice.HOLD, "leaves 6");
        addCards("Mountain", 2, ai);
        Assert.assertEquals(behavior.judge(ai, cycling), Advice.NONE, "mana for both");
    }

    @Test
    public void rule1WithoutManaForHimAnythingGoes() {
        addCards("Mountain", 6, ai);
        final SpellAbility cycling = addCardToZone("Rampaging War Mammoth", ai, ZoneType.Hand).getSpellAbilities().stream()
                .filter(SpellAbility::isCycling).findFirst().orElseThrow();
        cycling.setActivatingPlayer(ai);
        phase(PhaseType.UPKEEP);
        Assert.assertEquals(behavior.judge(ai, cycling), Advice.NONE);
    }

    @Test
    public void rule2DiscardsABigOneFirst() {
        spell(BALROG);
        final SpellAbility looting = spell("Faithless Looting");
        manaForSauronAnd(0);
        Assert.assertEquals(behavior.judge(ai, looting), Advice.HOLD, "Sauron could not follow");
        addCard("Mountain", ai);
        Assert.assertEquals(behavior.judge(ai, looting), Advice.PLAY);
        Assert.assertTrue(behavior.priority(ai, looting) > behavior.priority(ai, castSauron()));
        addCardToZone("Inferno Titan", ai, ZoneType.Graveyard);
        Assert.assertEquals(behavior.judge(ai, looting), Advice.HOLD, "a big one is there already");
    }

    @Test
    public void rule2TheScavengerDiscardsToo() {
        manaForSauronAnd(0);
        final SpellAbility rummage = creature("Moria Scavenger", ai).getSpellAbilities().stream()
                .filter(s -> s.isActivatedAbility() && s.getApi() == ApiType.Draw).findFirst().orElseThrow();
        rummage.setActivatingPlayer(ai);
        Assert.assertEquals(behavior.judge(ai, rummage), Advice.NONE);
        spell(BALROG);
        Assert.assertEquals(behavior.judge(ai, rummage), Advice.PLAY);
    }

    @Test
    public void rule3ReturnsTheBestCreature() {
        final SpellAbility back = sauron.getTriggers().stream().map(t -> t.ensureAbility()).filter(s -> s.getApi() == ApiType.Amass)
                .findFirst().orElseThrow().getSubAbility().getSubAbility();
        final CardCollection found = new CardCollection();
        for (final String n : List.of("Guttersnipe", "Moria Scavenger", "Orcish Siegemaster", "Inferno Titan")) {
            found.add(addCardToZone(n, ai, ZoneType.Graveyard));
        }
        Assert.assertEquals(((Card) behavior.choose(ai, back, found)).getName(), "Inferno Titan");
        found.add(addCardToZone(BALROG, ai, ZoneType.Graveyard));
        Assert.assertEquals(((Card) behavior.choose(ai, back, found)).getName(), BALROG);
    }

    @Test
    public void rule4WhatToDiscard() {
        final Card balrog = addCardToZone(BALROG, ai, ZoneType.Hand);
        final Card snipe = addCardToZone("Guttersnipe", ai, ZoneType.Hand);
        final Card swamp = addCardToZone("Swamp", ai, ZoneType.Hand);
        final CardCollection hand = new CardCollection(List.of(balrog, snipe, swamp));
        Assert.assertEquals(behavior.discard(ai, hand, null), balrog);
        final CardCollection two = ((PlayerControllerAi) ai.getController()).getAi().getCardsToDiscard(2, 2, new CardCollection(hand), null);
        Assert.assertEquals(two.size(), 2);
        Assert.assertTrue(two.contains(balrog));
        addCardToZone("Inferno Titan", ai, ZoneType.Graveyard);
        Assert.assertNull(behavior.discard(ai, hand, null), "Forge's choice");
        addCards("Swamp", 7, ai);
        Assert.assertEquals(behavior.discard(ai, hand, null), swamp);
    }

    @Test
    public void rule5LootingAfterCombat() {
        final SpellAbility looting = spell("Faithless Looting");
        phase(PhaseType.MAIN2);
        Assert.assertEquals(behavior.judge(ai, looting), Advice.HOLD, "nothing to discard");
        spell(BALROG);
        Assert.assertEquals(behavior.judge(ai, looting), Advice.PLAY);
        phase(PhaseType.MAIN1);
        Assert.assertEquals(behavior.judge(ai, looting), Advice.HOLD);
    }

    @Test
    public void rule6BigOnesAttackWhenTheySurvive() {
        final Card titan = creature("Inferno Titan", ai);
        final Card snipe = creature("Guttersnipe", ai);
        creature("Hill Giant", first);
        Assert.assertEquals(behavior.attacks(ai, titan, first, new Combat(ai)), Boolean.TRUE);
        Assert.assertNull(behavior.attacks(ai, snipe, first, new Combat(ai)));
        creature("Colossal Dreadmaw", first);
        Assert.assertNull(behavior.attacks(ai, titan, first, new Combat(ai)), "a 6/6 blocks");
        Assert.assertEquals(behavior.attacks(ai, titan, second, new Combat(ai)), Boolean.TRUE);
        ai.setLife(15, null);
        Assert.assertNull(behavior.attacks(ai, titan, second, new Combat(ai)), "needed at home");
    }

    @Test
    public void rule7DenialForWhatMatters() {
        final SpellAbility denial = spell("Arcane Denial");
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, first);
        final Card snipe = creature("Guttersnipe", ai);
        final Card titan = creature("Inferno Titan", ai);
        opponentCasts("Hill Giant", null);
        Assert.assertEquals(behavior.judge(ai, denial), Advice.HOLD, "four mana");
        final SpellAbility wurm = opponentCasts("Craw Wurm", null);
        Assert.assertEquals(behavior.judge(ai, denial), Advice.PLAY);
        Assert.assertEquals(denial.getTargets().getFirstTargetedSpell(), wurm);
        final SpellAbility evoked = addCardToZone("Mulldrifter", first, ZoneType.Hand).getSpellAbilities().stream()
                .filter(SpellAbility::isEvoke).findFirst().orElseThrow();
        evoked.setActivatingPlayer(first);
        game.getStack().addAndUnfreeze(evoked);
        Assert.assertEquals(behavior.judge(ai, denial), Advice.HOLD, "it is sacrificed anyway");
        opponentCasts("Murder", snipe);
        Assert.assertEquals(behavior.judge(ai, denial), Advice.HOLD);
        opponentCasts("Murder", titan);
        Assert.assertEquals(behavior.judge(ai, denial), Advice.PLAY);
        opponentCasts("Wrath of God", null);
        Assert.assertEquals(behavior.judge(ai, denial), Advice.PLAY);
    }

    @Test
    public void rule8NoImpetusAgainstTheLastOpponent() {
        creature("Craw Wurm", first);
        Assert.assertEquals(CardBehavior.judge(ai, spell("Shiny Impetus")), Advice.HOLD, "two opponents: after combat");
        phase(PhaseType.MAIN2);
        Assert.assertEquals(CardBehavior.judge(ai, spell("Shiny Impetus")), Advice.PLAY);
        second.loseConditionMet(forge.game.player.GameLossReason.Conceded, null);
        game.getAction().checkStateEffects(true);
        Assert.assertEquals(CardBehavior.judge(ai, spell("Shiny Impetus")), Advice.HOLD);
    }

    @Test
    public void neverCrashed() {
        creature("Inferno Titan", ai);
        creature("Craw Wurm", first);
        manaForSauronAnd(1);
        spell("Faithless Looting");
        spell(BALROG);
        ((PlayerControllerAi) ai.getController()).getAi().chooseSpellAbilityToPlay();
        ((PlayerControllerAi) ai.getController()).getAi().declareAttackers(ai, new Combat(ai));
        Assert.assertEquals(behavior.getFailures(), 0);
        Assert.assertEquals(((LobbyPlayerAi) ai.getLobbyPlayer()).getCardBehavior().getFailures(), 0);
    }
}
