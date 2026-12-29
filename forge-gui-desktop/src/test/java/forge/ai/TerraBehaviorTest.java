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
public class TerraBehaviorTest extends AITest {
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
    public void rule1KeepsTwoManaForTerra() {
        table(4);
        held("Mortify"); // 3 of 4
        free("Night's Whisper"); // 2 of 4
        phase(PhaseType.UPKEEP);
        held("Mortify");
    }

    @Test
    public void rule1ManaRocksGiveOneBack() {
        table(3);
        free("Arcane Signet");
        held("Night's Whisper");
    }

    @Test
    public void rule1OnlyWhenTerraCanGetThrough() {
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
    public void rule1OnlyWithACreatureToReturn() {
        table(4);
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        addCardToZone("Serra Angel", ai, ZoneType.Graveyard); // too strong
        free("Mortify");
    }

    @Test
    public void rule2MuchBiggerSpellsGoFirst() {
        table(8);
        held("Angel of the Ruins"); // 7 against 4
        game.getAction().exile(ai.getCardsIn(ZoneType.Graveyard).getFirst(), null, null);
        addCardToZone("Runeclaw Bear", ai, ZoneType.Graveyard);
        free("Angel of the Ruins"); // 7 against 2
    }

    @Test
    public void rule3FreeWhenBlockedOrAfterwards() {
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
}
