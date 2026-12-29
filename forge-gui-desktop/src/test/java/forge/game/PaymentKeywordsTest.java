package forge.game;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.AITest;
import forge.game.card.Card;
import forge.game.player.Player;
import forge.game.zone.ZoneType;

public class PaymentKeywordsTest extends AITest {
    private boolean onlyPayment(final Game game, final String card) {
        final Player p = game.getPlayers().get(0);
        final Card c = addCardToZone(card, p, ZoneType.Battlefield);
        return c.getStaticAbilities().stream().allMatch(GameActionUtil::addsOnlyPaymentKeywords);
    }

    @Test
    public void improviseIsNoOtherWayToCast() {
        Assert.assertTrue(onlyPayment(initAndCreateGame(), "Inspiring Statuary"));
    }

    @Test
    public void evokeIsAnotherWayToCast() {
        Assert.assertFalse(onlyPayment(initAndCreateGame(), "Ashling, the Limitless"));
    }
}
