package forge.alexpod;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.game.TableRules;

public class TableRulesTest {
    @Test
    public void textRoundTrip() {
        for (final String s : new String[] {"none", "mulligan", "safe-knockouts", "commander-safety", "board-wipes", "save-removal", "mana-rocks"}) {
            Assert.assertEquals(TableRules.parse(s).toString(), s);
        }
        Assert.assertEquals(TableRules.parse("all").toString(), "mulligan,safe-knockouts,commander-safety,board-wipes,save-removal,mana-rocks");
        Assert.assertEquals(TableRules.parse(TableRules.ALL.toString()), TableRules.ALL);
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void typosAreNoticed() {
        TableRules.parse("muligan");
    }
}
