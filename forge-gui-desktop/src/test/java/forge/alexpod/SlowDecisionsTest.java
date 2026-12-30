package forge.alexpod;

import java.util.ArrayList;
import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

public class SlowDecisionsTest {
    private final List<SlowDecisions.Slow> found = new ArrayList<>();
    private final SlowDecisions slow = new SlowDecisions(3, 60, found::add);

    private void look(final double... seconds) {
        for (final double s : seconds) {
            slow.look("dina", 41, s, () -> "at " + s);
        }
    }

    @Test
    public void onlyLongDecisionsAreNoted() {
        found.clear();
        look(-1, 2, 9.5, -1, 4, 12, 12.5, -1);
        Assert.assertEquals(found, List.of(new SlowDecisions.Slow(3, 41, "dina", 13, false, "at 12.0")));
    }

    @Test
    public void aDecisionAtTheLimitWasCutOff() {
        found.clear();
        look(30, 59.6, -1);
        Assert.assertTrue(found.get(0).cutOff());
    }

    @Test
    public void theNextDecisionStartsAgain() {
        found.clear();
        look(11, 3, 11, -1);
        Assert.assertEquals(found.size(), 2);
    }

    @Test
    public void secondsFromForgesTimerBar() {
        Assert.assertEquals(SlowDecisions.seconds(-1, 60), -1.0);
        Assert.assertEquals(SlowDecisions.seconds(1, 60), 2.0);
        Assert.assertEquals(SlowDecisions.seconds(0.5f, 60), 31.0);
    }

    @Test
    public void namesOurOwnRule() {
        final StackTraceElement[] stack = {frame("forge.ai.ComputerUtil", "predict"), frame("forge.ai.TableSpellBehavior", "savesUs"),
                frame("forge.ai.CardBehavior", "judgeDeluge"), frame("forge.ai.AiController", "canPlaySa")};
        Assert.assertEquals(SlowDecisions.describe(stack), "TableSpellBehavior.savesUs < CardBehavior.judgeDeluge");
        Assert.assertEquals(SlowDecisions.describe(new StackTraceElement[] {stack[0], stack[3]}), "ComputerUtil.predict < AiController.canPlaySa");
    }

    @Test
    public void lineRoundTrip() {
        final SlowDecisions.Slow s = new SlowDecisions.Slow(1, 40, "dina", 60, true, "CardBehavior.judgeDeluge");
        Assert.assertEquals(SlowDecisions.Slow.parse(s.toLine()), s);
        Assert.assertTrue(SlowDecisions.report(List.of(s)).contains("cut off after 60 s in CardBehavior.judgeDeluge"));
    }

    private static StackTraceElement frame(final String type, final String method) {
        return new StackTraceElement(type, method, null, 1);
    }
}
