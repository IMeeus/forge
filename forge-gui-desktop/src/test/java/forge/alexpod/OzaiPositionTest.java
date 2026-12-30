package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;

/** Turns in which Ozai's deck once made a mistake, see tuning/. */
public class OzaiPositionTest extends PodAITest {
    private static final String DECK = "ozai";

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
        final List<String> log = PodPositions.play(DECK, "r1-1");
        Assert.assertTrue(has(log, "assigned Ozai, the Phoenix King (302) to attack jace"), String.join("\n", log));
        Assert.assertFalse(has(log, "cast Blasphemous Act"));
    }

    @Test
    public void carnariumAfterWarstormSurge() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-4");
        final int surge = line(log, "ozai cast Warstorm Surge");
        Assert.assertTrue(surge >= 0 && surge < line(log, "ozai played Rakdos Carnarium"), String.join("\n", log));
    }

    @Test
    public void archfiendAttacksForTheKill() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-8");
        Assert.assertTrue(has(log, "assigned Archfiend of Despair (5) to attack jace"), String.join("\n", log));
        Assert.assertTrue(has(log, "ozai cast Harvester of Souls"));
        Assert.assertTrue(has(log, "ozai cast Fang, Roku's Companion"));
    }

    @Test
    public void insurrectionBeforeOzai() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-1");
        Assert.assertTrue(has(log, "ozai cast Insurrection"), String.join("\n", log));
    }

    @Test
    public void bothOzaisAndTheVultureKnockOut() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-2");
        // thanos answers with the power-up of Thanos, which kills the vulture: 1 life left
        Assert.assertTrue(has(log, "assigned Ozai, the Phoenix King (29), Ozai, the Phoenix King (100) and Lion Vulture (42) to attack thanos"), String.join("\n", log));
    }

    @Test
    public void rokuComesBeforeCombat() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-5");
        final int roku = line(log, "ozai cast Avatar Roku, Firebender");
        Assert.assertTrue(roku >= 0 && roku < line(log, "Combat: ozai assigned Ozai, the Phoenix King"), String.join("\n", log));
        Assert.assertTrue(has(log, "dina 26 > 0"), "also for the life that Gwenom gains");
    }

    /** The table behavior skip-unbeatable: jace has 5 life and Darksteel Angel, sauron-dark-lord has no creatures. */
    @Test
    public void ozaiLeavesAloneWhoCantLose() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r3-4");
        Assert.assertTrue(has(log, "assigned Ozai, the Phoenix King (201) to attack sauron-dark-lord"), String.join("\n", log));
    }
}
