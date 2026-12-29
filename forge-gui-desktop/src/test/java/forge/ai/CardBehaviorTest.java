package forge.ai;

import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import forge.ai.DeckBehavior.Advice;
import forge.game.Game;
import forge.game.card.Card;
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
}
