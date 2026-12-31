package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;

/** Turns in which the deck once made a mistake, see tuning/elementals/. */
public class ElementalsPositionTest extends PodAITest {
    private static final String DECK = "elementals";

    private static boolean has(final List<String> log, final String text) {
        return log.stream().anyMatch(l -> l.contains(text));
    }

    @Test
    public void thePlantsKnockTerraOut() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-4");
        Assert.assertTrue(log.stream().anyMatch(l -> l.contains("to attack terra-upgraded")), String.join("\n", log));
    }


    @Test
    public void theTappedLandWithNewColors() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-6");
        Assert.assertFalse(has(log, "elementals played Plains"), String.join("\n", log));
    }


    @Test
    public void theTokenThatHasToAttackJoinsTheOthers() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r4-1");
        Assert.assertTrue(log.stream().anyMatch(l -> l.contains("Horde of Notions") && l.contains("to attack nelly-upgraded")), String.join("\n", log));
    }

    @Test
    public void notEveryoneIntoKazuul() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r4-4");
        Assert.assertFalse(log.stream().anyMatch(l -> l.contains("assigned") && l.contains("Vernal Sovereign") && l.contains("to attack")), String.join("\n", log));
    }
}
