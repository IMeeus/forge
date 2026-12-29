package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.alexpod.PodResult.End;

public class PodReportTest {
    private static final List<String> SEATS = List.of("a", "b", "c", "d");

    private static PodResult game(final int n, final End end, final String winner) {
        return new PodResult(n, n, SEATS, end, winner, 40, 11, 1000, 0);
    }

    @Test
    public void onlyGamesThatEndedCount() {
        final var tallies = PodReport.perDeck(List.of(game(0, End.WON, "a"), game(1, End.WON, "b"), game(2, End.DRAWN, ""),
                game(3, End.UNFINISHED, ""), game(4, End.CRASHED, "")));
        Assert.assertEquals(tallies.get("a").games, 3);
        Assert.assertEquals(tallies.get("a").wins, 1);
        Assert.assertEquals(tallies.get("c").wins, 0);
    }

    @Test
    public void marginOfEightHundredGamesIsThreePoints() {
        final PodReport.Tally t = new PodReport.Tally();
        t.games = 800;
        t.wins = 200;
        Assert.assertEquals(t.margin(), 0.03, 0.0005);
    }

    @Test
    public void resultLineRoundTrip() {
        for (final PodResult r : List.of(game(5, End.WON, "a"), game(6, End.UNFINISHED, ""))) {
            Assert.assertEquals(PodResult.parse(r.toLine()), r);
        }
    }
}
