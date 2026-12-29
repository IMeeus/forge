package forge.alexpod;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.AITest;

public class PodImportTest extends AITest {
    @Test
    public void readsSectionsAndPrintings() {
        final var deck = PodImport.read("Commander\n1 Cloud, Ex-SOLDIER [FIC] 2\nMain\n98 Plains [FIN] 294\n1 Faithless Looting\nSideboard\n1 Sol Ring\n");
        Assert.assertEquals(deck.size(), 100);
        Assert.assertTrue(PodImport.problems(deck).isEmpty());
        Assert.assertEquals(deck.badForAi().toString(), "[Faithless Looting]");
        Assert.assertEquals(deck.toDck("x"), "[metadata]\nName=x\n[Commander]\n1 Cloud, Ex-SOLDIER\n[Main]\n1 Faithless Looting\n98 Plains\n");
    }

    @Test
    public void reportsWhatIsWrong() {
        final var deck = PodImport.read("Main\n1 Sol Ring\n1 No Such Card\n");
        Assert.assertEquals(PodImport.problems(deck).size(), 2);
        Assert.assertEquals(deck.unknown().toString(), "[No Such Card]");
    }
}
