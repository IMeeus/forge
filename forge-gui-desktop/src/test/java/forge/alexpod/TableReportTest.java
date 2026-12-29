package forge.alexpod;

import java.util.List;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.alexpod.TableResult.End;

public class TableReportTest {
    private static final List<String> SEATS = List.of("a", "b", "c", "d");

    private static TableResult game(final int n, final End end, final String winner) {
        return new TableResult(n, n, SEATS, end, winner, 40, 11, 1000, 0);
    }

    @Test
    public void onlyGamesThatEndedCount() {
        final var tallies = TableReport.perDeck(List.of(game(0, End.WON, "a"), game(1, End.WON, "b"), game(2, End.DRAWN, ""),
                game(3, End.UNFINISHED, ""), game(4, End.CRASHED, "")));
        Assert.assertEquals(tallies.get("a").games, 3);
        Assert.assertEquals(tallies.get("a").wins, 1);
        Assert.assertEquals(tallies.get("c").wins, 0);
    }

    @Test
    public void marginOfEightHundredGamesIsThreePoints() {
        final TableReport.Tally t = new TableReport.Tally();
        t.games = 800;
        t.wins = 200;
        Assert.assertEquals(t.margin(), 0.03, 0.0005);
    }

    @Test
    public void resultLineRoundTrip() {
        for (final TableResult r : List.of(game(5, End.WON, "a"), game(6, End.UNFINISHED, ""))) {
            Assert.assertEquals(TableResult.parse(r.toLine()), r);
        }
    }
}
