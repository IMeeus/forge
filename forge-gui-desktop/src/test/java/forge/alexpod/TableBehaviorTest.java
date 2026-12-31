package forge.alexpod;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.TableBehavior;

public class TableBehaviorTest {
    @Test
    public void textRoundTrip() {
        for (final String s : new String[] {"none", "mulligan", "safe-knockouts", "commander-safety", "board-wipes", "save-removal", "mana-rocks", "keep-defence", "own-upkeep", "expiring-first", "find-lands", "save-library", "skip-unbeatable", "attack-tax", "airbent-commander", "tapped-lands", "forced-attackers"}) {
            Assert.assertEquals(TableBehavior.parse(s).toString(), s);
        }
        Assert.assertEquals(TableBehavior.parse("all").toString(), "mulligan,safe-knockouts,commander-safety,board-wipes,save-removal,mana-rocks,keep-defence,own-upkeep,expiring-first,find-lands,save-library,skip-unbeatable,attack-tax,airbent-commander,tapped-lands,forced-attackers");
        Assert.assertEquals(TableBehavior.parse(TableBehavior.ALL.toString()), TableBehavior.ALL);
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void typosAreNoticed() {
        TableBehavior.parse("muligan");
    }
}
