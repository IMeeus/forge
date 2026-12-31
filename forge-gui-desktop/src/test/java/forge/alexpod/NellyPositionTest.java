package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;

/** Turns in which the deck once made a mistake, see tuning/nelly-upgraded/. */
public class NellyPositionTest extends PodAITest {
    private static final String DECK = "nelly-upgraded";

    private static boolean has(final List<String> log, final String text) {
        return log.stream().anyMatch(l -> l.contains(text));
    }

    @Test
    public void theWipeComesBeforeOurCreatures() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-7");
        final int wipe = log.indexOf(log.stream().filter(l -> l.contains("cast Beyond the Quiet")).findFirst().orElse(null));
        Assert.assertTrue(wipe >= 0, String.join("\n", log));
        Assert.assertTrue(log.subList(0, wipe).stream().noneMatch(l -> l.contains("nelly-upgraded cast")), "it goes first");
    }
}
