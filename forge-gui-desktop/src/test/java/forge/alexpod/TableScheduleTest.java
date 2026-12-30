package forge.alexpod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.alexpod.TableSchedule.TableGame;

public class TableScheduleTest {
    private static final List<String> SIX = List.of("cloud", "elementals", "nelly-borca", "sauron", "terra", "teval");

    @Test
    public void onlyTablesWithADeck() {
        final TableSchedule schedule = new TableSchedule(List.of("a", "b", "c", "d", "e"), 7, "c");
        Assert.assertEquals(schedule.tableCount(), 4);
        for (int n = 0; n < 20; n++) {
            Assert.assertTrue(schedule.game(n).seats().contains("c"));
        }
        Assert.assertThrows(IllegalArgumentException.class, () -> new TableSchedule(List.of("a", "b", "c", "d"), 7, "x"));
    }

    @Test
    public void everyTableAndEverySeatEquallyOften() {
        final TableSchedule schedule = new TableSchedule(SIX, 1);
        Assert.assertEquals(schedule.tableCount(), 15);
        final Map<String, Integer> tables = new HashMap<>();
        final Map<String, Integer> seats = new HashMap<>();
        for (int n = 0; n < 60; n++) {
            final TableGame g = schedule.game(n);
            tables.merge(g.table(), 1, Integer::sum);
            for (int seat = 0; seat < 4; seat++) {
                seats.merge(g.seats().get(seat) + seat, 1, Integer::sum);
            }
        }
        Assert.assertEquals(tables.size(), 15);
        Assert.assertTrue(tables.values().stream().allMatch(c -> c == 4), tables.toString());
        Assert.assertEquals(seats.size(), 24);
        Assert.assertTrue(seats.values().stream().allMatch(c -> c == 10), seats.toString());
    }

    @Test
    public void allSeatingsOfATableOccur() {
        final TableSchedule schedule = new TableSchedule(SIX.subList(0, 4), 1);
        Assert.assertEquals(java.util.stream.IntStream.range(0, 24).mapToObj(n -> schedule.game(n).seats()).distinct().count(), 24);
    }

    @Test
    public void sameSeedSameGames() {
        final TableSchedule other = new TableSchedule(List.of("teval", "terra", "sauron", "nelly-borca", "elementals", "cloud"), 7);
        for (int n = 0; n < 400; n++) {
            Assert.assertEquals(other.game(n), new TableSchedule(SIX, 7).game(n));
        }
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void threeDecksAreNoTable() {
        new TableSchedule(SIX.subList(0, 3), 1);
    }
}
