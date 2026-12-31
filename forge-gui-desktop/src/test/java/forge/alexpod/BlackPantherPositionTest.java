package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;

/** Turns in which the deck once made a mistake, see tuning/black-panther/. */
public class BlackPantherPositionTest extends PodAITest {
    private static final String DECK = "black-panther";

    private static boolean has(final List<String> log, final String text) {
        return log.stream().anyMatch(l -> l.contains(text));
    }

    @Test
    public void hePicksUpTheBladeAndAttacks() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-3");
        Assert.assertTrue(has(log, "activated Blackblade Reforged targeting [Black Panther, Hope Enduring"), String.join("\n", log));
        Assert.assertTrue(has(log, "assigned Black Panther, Hope Enduring"), "not at who asks {2} for it");
    }

    @Test
    public void heAttacksAfterChanging() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-5");
        Assert.assertTrue(has(log, "assigned Black Panther, Hope Enduring"), String.join("\n", log));
    }

    @Test
    public void hakodaDoesNotAttackAlone() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-6");
        Assert.assertFalse(has(log, "assigned Hakoda"), String.join("\n", log));
    }

    @Test
    public void unblockableForAKnockout() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r2-5");
        Assert.assertTrue(has(log, "activated Rogue's Passage targeting [Black Panther, Hope Enduring"), String.join("\n", log));
        Assert.assertTrue(has(log, "assigned Black Panther, Hope Enduring"));
    }

    @Test
    public void theWipeGoesBeforeTheChange() throws Exception {
        final List<String> log = PodPositions.play("black-panther", "r3-1");
        Assert.assertTrue(log.stream().anyMatch(l -> l.contains("cast Martial Coup")), String.join("\n", log));
    }
}
