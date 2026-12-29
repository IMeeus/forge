package forge.alexpod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.testng.Assert;
import org.testng.annotations.Test;

import forge.alexpod.PodSchedule.PodGame;

public class PodScheduleTest {
    private static final List<String> SIX = List.of("cloud", "elementals", "nelly-borca", "sauron", "terra", "teval");

    @Test
    public void everyTableAndEverySeatEquallyOften() {
        final PodSchedule schedule = new PodSchedule(SIX, 1);
        Assert.assertEquals(schedule.tableCount(), 15);
        final Map<String, Integer> tables = new HashMap<>();
        final Map<String, Integer> seats = new HashMap<>();
        for (int n = 0; n < 60; n++) {
            final PodGame g = schedule.game(n);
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
        final PodSchedule schedule = new PodSchedule(SIX.subList(0, 4), 1);
        Assert.assertEquals(java.util.stream.IntStream.range(0, 24).mapToObj(n -> schedule.game(n).seats()).distinct().count(), 24);
    }

    @Test
    public void sameSeedSameGames() {
        final PodSchedule other = new PodSchedule(List.of("teval", "terra", "sauron", "nelly-borca", "elementals", "cloud"), 7);
        for (int n = 0; n < 400; n++) {
            Assert.assertEquals(other.game(n), new PodSchedule(SIX, 7).game(n));
        }
    }

    @Test(expectedExceptions = IllegalArgumentException.class)
    public void threeDecksAreNoTable() {
        new PodSchedule(SIX.subList(0, 3), 1);
    }
}
