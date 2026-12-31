package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.PodAITest;

/** Turns in which the deck once made a mistake, see tuning/terra-upgraded/. */
public class TerraPositionTest extends PodAITest {
    private static final String DECK = "terra-upgraded";

    private static boolean has(final List<String> log, final String text) {
        return log.stream().anyMatch(l -> l.contains(text));
    }

    @Test
    public void gogoAttacksWhereItSurvives() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-6");
        Assert.assertFalse(has(log, "Gogo, Mysterious Mime (134) was put into Graveyard"), String.join("\n", log));
    }

    /** The table behavior attack-tax. */
    @Test
    public void manaIsKeptForTheAttack() throws Exception {
        final List<String> log = PodPositions.play(DECK, "r1-8");
        Assert.assertTrue(has(log, "terra-upgraded assigned Aurelia, the Warleader"), String.join("\n", log));
    }

    @Test
    public void terraGetsHerManaAlsoWhenForgeKeepsItForLater() throws Exception {
        final List<String> log = PodPositions.play("terra-upgraded", "r3-1");
        Assert.assertTrue(log.stream().anyMatch(l -> l.contains("Vile Entomber") && l.contains("Battlefield")), String.join("\n", log));
    }
}
