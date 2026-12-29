package forge.alexpod;

import java.nio.file.Path;
import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.ai.AITest;
import forge.ai.AiProfileUtil;
import forge.ai.AiProps;
import forge.ai.LobbyPlayerAi;

public class TableStylesTest extends AITest {
    private static final Path POD = Path.of(System.getProperty("alexpod.dir"));
    private static final Path DIR = POD.resolve("styles");
    private static final List<String> DECKS = List.of("cloud", "sauron", "terra");

    private static String setting(final String profile, final AiProps prop) {
        final LobbyPlayerAi player = new LobbyPlayerAi("x", null);
        player.setAiProfile(profile);
        return AiProfileUtil.getAIProp(player, prop);
    }

    @Test
    public void everyDeckHasAStyleThatExists() throws Exception {
        final List<String> decks = TableRunner.allDecks(POD.resolve("decks"));
        Assert.assertEquals(TableStyles.ownStyles(DIR).keySet(), new java.util.TreeSet<>(decks));
        TableStyles.parse("all", decks, DIR);
    }

    @Test
    public void onlyTheAskedDecksGetAStyle() throws Exception {
        final TableStyles s = TableStyles.parse("cloud,sauron:midrange", DECKS, DIR);
        Assert.assertEquals(s.toString(), "cloud:aggro,sauron:midrange");
        Assert.assertEquals(s.profileOf("cloud"), "table-aggro");
        Assert.assertEquals(s.profileOf("terra"), "Default");
        Assert.assertEquals(TableStyles.parse("none", DECKS, DIR).toString(), "none");
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void unknownStyle() throws Exception {
        TableStyles.parse("cloud:agro", DECKS, DIR);
    }

    @Test
    public void aStyleOnlyChangesWhatItLists() throws Exception {
        TableStyles.load(DIR);
        Assert.assertEquals(setting("table-aggro", AiProps.PLAY_AGGRO), "true");
        Assert.assertEquals(setting("Default", AiProps.PLAY_AGGRO), "false");
        Assert.assertEquals(setting("table-aggro", AiProps.MULLIGAN_THRESHOLD), setting("Default", AiProps.MULLIGAN_THRESHOLD));
    }
}
