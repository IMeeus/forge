package forge.alexpod;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.testng.Assert;

import forge.deck.Deck;

/**
 * Plays a turn that the findings of a deck kept, for tests of what a rule test can't cover, such as attacking and wiping. A test is in
 * &lt;Deck&gt;PositionTest here, extends PodAITest and checks one thing that happens in the turn, or doesn't.
 */
final class PodPositions {
    private static final Path POD = Path.of(System.getProperty("alexpod.dir"));

    private PodPositions() {
    }

    /** For example play("ozai", "r1-4"). Everything is on, as in the looks. */
    static List<String> play(final String deck, final String finding) throws IOException {
        return play(POD.resolve("tuning").resolve(deck).resolve("positions").resolve(finding + ".txt"));
    }

    static List<String> play(final Path position) throws IOException {
        TableStyles.load(POD.resolve("styles"));
        final Map<String, Deck> decks = new HashMap<>();
        for (final String name : TablePosition.decksOf(position)) {
            decks.put(name, TableWorker.loadDeck(POD.resolve("decks").toFile(), name));
        }
        final long start = System.nanoTime();
        final List<String> log = TablePosition.play(position, decks, TableSetup.tuned(POD));
        final long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start);
        Assert.assertTrue(seconds < TableSetup.DECISION_SECONDS, position + " took " + seconds + " s: a decision may have hit the time limit");
        return log;
    }
}
