package forge.alexpod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.testng.Assert;
import org.testng.annotations.Test;

public class TablePoolTest {
    private static final Path POD = Path.of(System.getProperty("alexpod.dir"));

    /** A pod with decks a to e, and a pool of the given lines. */
    private static Path pod(final String... pool) throws Exception {
        final Path pod = Files.createTempDirectory("table-pool");
        Files.createDirectories(pod.resolve("decks"));
        Files.createDirectories(pod.resolve("pools"));
        for (final String deck : List.of("a", "b", "c", "d", "e")) {
            Files.writeString(pod.resolve("decks").resolve(deck + ".dck"), "");
        }
        Files.write(pod.resolve("pools").resolve("mine.txt"), List.of(pool));
        return pod;
    }

    private static String error(final Assert.ThrowingRunnable r) {
        return Assert.expectThrows(IllegalArgumentException.class, r).getMessage();
    }

    @Test
    public void ourPoolsCanPlayAndHaveEveryDeck() throws Exception {
        final Set<String> pooled = new HashSet<>();
        for (final String name : TablePool.allPools(POD)) {
            final TablePool pool = TablePool.read(POD, name);
            new TableSchedule(pool.decks(), 1);
            pooled.addAll(pool.decks());
        }
        Assert.assertEquals(pooled, new HashSet<>(TablePool.allDecks(POD)));
    }

    @Test
    public void readsOneDeckPerLine() throws Exception {
        Assert.assertEquals(TablePool.read(pod("# ours", "", "a", " b ", "c", "d"), "mine").decks(), List.of("a", "b", "c", "d"));
    }

    @Test
    public void aRunNeedsAPoolThatExists() throws Exception {
        final Path pod = pod("a", "b", "c", "d");
        Assert.assertEquals(error(() -> TablePool.read(pod, null)), "Give the run a pool=...; there are mine");
        Assert.assertEquals(error(() -> TablePool.read(pod, "yours")), "Unknown pool yours; there are mine");
    }

    @Test
    public void aMisspelledDeckIsNoticed() throws Exception {
        final Path pod = pod("a", "b", "c", "x");
        Assert.assertEquals(error(() -> TablePool.read(pod, "mine")), "Pool mine has a deck that is not in decks/: x");
    }

    @Test
    public void decksComeFromThePoolOnly() {
        final TablePool pool = new TablePool("mine", List.of("a", "b", "c", "d"));
        Assert.assertEquals(pool.choose(null), pool.decks());
        Assert.assertEquals(pool.choose("d,a"), List.of("d", "a"));
        Assert.assertEquals(error(() -> pool.choose("a,e")), "e is not in pool mine; it has a, b, c, d");
    }
}
