package forge.alexpod;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;
import forge.ai.CardBehavior;
import forge.ai.DeckBehavior;
import forge.ai.LobbyPlayerAi;
import forge.ai.TableBehavior;
import forge.game.GameRules;
import forge.game.GameType;

public class TablePlayTest extends PodAITest {
    private static final Path POD = Path.of(System.getProperty("alexpod.dir"));
    private static final TablePool POOL = new TablePool("mine", List.of("a", "b", "c", "d", "e", "f"));

    private static String error(final Assert.ThrowingRunnable r) {
        return Assert.expectThrows(IllegalArgumentException.class, r).getMessage();
    }

    @Test
    public void youPlayYourDeckAgainstThreeDifferentOthers() {
        final Set<String> met = new HashSet<>();
        for (int seed = 0; seed < 50; seed++) {
            final List<String> seats = TablePlay.seats(POOL, "b", false, new Random(seed));
            Assert.assertEquals(seats.get(0), "b");
            Assert.assertEquals(new HashSet<>(seats).size(), 4);
            met.addAll(seats);
        }
        Assert.assertEquals(met, new HashSet<>(POOL.decks()));
    }

    @Test
    public void aWatchedDeckIsAlwaysThereInAnySeat() {
        final Set<Integer> places = new HashSet<>();
        for (int seed = 0; seed < 50; seed++) {
            final List<String> seats = TablePlay.seats(POOL, "b", true, new Random(seed));
            Assert.assertEquals(new HashSet<>(seats).size(), 4);
            places.add(seats.indexOf("b"));
        }
        Assert.assertEquals(places, Set.of(0, 1, 2, 3));
        Assert.assertEquals(new HashSet<>(TablePlay.seats(POOL, null, true, new Random(1))).size(), 4);
    }

    @Test
    public void mistakesInTheCommandAreExplained() {
        Assert.assertEquals(error(() -> TablePlay.seats(POOL, null, false, new Random())), "Which deck do you play? Give a deck=...; pool mine has a, b, c, d, e, f");
        Assert.assertEquals(error(() -> TablePlay.seats(POOL, "x", false, new Random())), "x is not in pool mine; it has a, b, c, d, e, f");
        Assert.assertEquals(error(() -> TablePlay.seats(POOL, "a,b", true, new Random())), "deck= is one deck, not a,b");
        Assert.assertEquals(error(() -> TablePlay.options(List.of("against=terra"))), "Expected [watch] deck=... pool=..., got against=terra");
    }

    @Test
    public void theAiHasEverythingWeTaughtIt() throws Exception {
        TableStyles.load(POD.resolve("styles"));
        final TableSetup setup = TableSetup.tuned(POD);
        for (final String deck : TablePool.allDecks(POD)) {
            final LobbyPlayerAi player = setup.aiPlayer(deck, 1);
            Assert.assertEquals(player.getDeckBehavior() != null, DeckBehavior.exists(deck), deck);
            Assert.assertNotNull(player.getCardBehavior());
            Assert.assertTrue(player.getAiProfile().startsWith("table-"), deck);
            for (final TableBehavior.Rule rule : TableBehavior.Rule.values()) {
                Assert.assertTrue(player.getTableBehavior().has(rule), rule.name());
            }
        }
        final GameRules rules = setup.rules();
        Assert.assertTrue(rules.hasFreeMulligans());
        // Not Constructed with a Commander variant, as in Forge's lobby: War Room doesn't work there.
        Assert.assertEquals(rules.getGameType(), GameType.Commander);
        Assert.assertEquals(rules.getGamesPerMatch(), 1);
    }

    @Test
    public void aNewGameGetsNewBehavior() throws Exception {
        TableStyles.load(POD.resolve("styles"));
        final TableSetup setup = TableSetup.tuned(POD);
        final LobbyPlayerAi player = setup.aiPlayer("terra", 1);
        final DeckBehavior deck = player.getDeckBehavior();
        final CardBehavior cards = player.getCardBehavior();
        setup.renewBehavior(player);
        Assert.assertNotSame(player.getDeckBehavior(), deck);
        Assert.assertNotSame(player.getCardBehavior(), cards);
    }
}
