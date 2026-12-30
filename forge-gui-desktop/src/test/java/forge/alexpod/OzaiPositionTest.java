package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;

/** Turns in which Ozai's deck once made a mistake, see tuning/. */
public class OzaiPositionTest extends PodAITest {
    private static final String ROUNDS = "ozai-2026-12-30";

    private static boolean has(final List<String> log, final String text) {
        return log.stream().anyMatch(l -> l.contains(text));
    }

    private static int line(final List<String> log, final String text) {
        for (int i = 0; i < log.size(); i++) {
            if (log.get(i).contains(text)) {
                return i;
            }
        }
        return -1;
    }

    @Test
    public void ozaiKnocksOutBeforeAWipe() throws Exception {
        final List<String> log = PodPositions.play(ROUNDS, "r1-1");
        Assert.assertTrue(has(log, "assigned Ozai, the Phoenix King (302) to attack jace"), String.join("\n", log));
        Assert.assertFalse(has(log, "cast Blasphemous Act"));
    }

    @Test
    public void carnariumAfterWarstormSurge() throws Exception {
        final List<String> log = PodPositions.play(ROUNDS, "r1-4");
        final int surge = line(log, "ozai cast Warstorm Surge");
        Assert.assertTrue(surge >= 0 && surge < line(log, "ozai played Rakdos Carnarium"), String.join("\n", log));
    }

    @Test
    public void archfiendAttacksForTheKill() throws Exception {
        final List<String> log = PodPositions.play(ROUNDS, "r1-8");
        Assert.assertTrue(has(log, "assigned Archfiend of Despair (5) to attack jace"), String.join("\n", log));
        Assert.assertTrue(has(log, "ozai cast Harvester of Souls"));
        Assert.assertTrue(has(log, "ozai cast Fang, Roku's Companion"));
    }
}
