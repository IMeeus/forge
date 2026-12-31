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

    @Test
    public void nellyOpensTheWayToAKnockout() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-1");
        Assert.assertTrue(has(log, "Life: elementals 6 > -"), String.join("\n", log));
    }

    @Test
    public void noImpetusOnNellyWithOneOpponentLeft() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-6");
        Assert.assertFalse(has(log, "Martial Impetus targeting [Nelly Borca"), String.join("\n", log));
    }


    @Test
    public void comeuppanceKeepsItsMana() throws Exception {
        final List<String> log = PodPositions.play("nelly-upgraded", "r4-3");
        Assert.assertFalse(log.stream().anyMatch(l -> l.contains("cast Fast Forward") || l.contains("cast Anya")), String.join("\n", log));
    }
}
