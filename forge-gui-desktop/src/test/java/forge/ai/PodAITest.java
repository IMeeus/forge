package forge.ai;

import java.util.Random;

import org.testng.annotations.BeforeMethod;

import forge.alexpod.TableWorker;
import forge.util.MyRandom;

/** The start of all our own tests: Forge as the simulator starts it, and the same dice every time. */
public abstract class PodAITest extends AITest {
    private static boolean started = false;

    @Override
    @BeforeMethod
    public void initializeModel() {
        if (!started) {
            TableWorker.initialize();
            started = true;
        }
        // Forge rolls a die for some plays, such as making tokens
        MyRandom.setRandom(new Random(0));
    }
}
