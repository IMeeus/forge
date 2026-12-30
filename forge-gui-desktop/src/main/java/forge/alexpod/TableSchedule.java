package forge.alexpod;

import java.util.ArrayList;
import java.util.List;

/**
 * Which decks meet in game n, in which seats and with which seed. It depends on nothing but the deck names, the base
 * seed and n, so two runs with the same decks and seed play the same tables: that is what makes them comparable, and
 * what lets a stopped run continue.
 */
public final class TableSchedule {
    public static final int SEATS = 4;

    /** The games of one full cycle after which every table has had every seating once: 24 per table. */
    private static final List<int[]> SEATINGS = seatings();

    public record TableGame(int number, long seed, List<String> seats) {
        /** The same four decks give the same table, whoever sits where. */
        public String table() {
            return String.join(",", seats.stream().sorted().toList());
        }
    }

    private final List<List<String>> tables = new ArrayList<>();
    private final long baseSeed;

    public TableSchedule(final List<String> decks, final long baseSeed) {
        this(decks, baseSeed, null);
    }

    /** Only the tables with this deck, or all when it is null. */
    public TableSchedule(final List<String> decks, final long baseSeed, final String with) {
        final List<String> sorted = decks.stream().sorted().distinct().toList();
        if (sorted.size() != decks.size()) {
            throw new IllegalArgumentException("A deck is listed twice: " + decks);
        }
        if (sorted.size() < SEATS) {
            throw new IllegalArgumentException("A table needs " + SEATS + " decks, got " + sorted);
        }
        this.baseSeed = baseSeed;
        if (with != null && !sorted.contains(with)) {
            throw new IllegalArgumentException(with + " is not one of the decks of this run: " + sorted);
        }
        addTables(sorted, 0, new ArrayList<>());
        tables.removeIf(table -> with != null && !table.contains(with));
    }

    private void addTables(final List<String> decks, final int from, final List<String> chosen) {
        if (chosen.size() == SEATS) {
            tables.add(List.copyOf(chosen));
            return;
        }
        for (int i = from; i < decks.size(); i++) {
            chosen.add(decks.get(i));
            addTables(decks, i + 1, chosen);
            chosen.remove(chosen.size() - 1);
        }
    }

    public int tableCount() {
        return tables.size();
    }

    public TableGame game(final int number) {
        final List<String> table = tables.get(number % tables.size());
        final int[] seating = SEATINGS.get(number / tables.size() % SEATINGS.size());
        final List<String> seats = new ArrayList<>();
        for (final int deck : seating) {
            seats.add(table.get(deck));
        }
        return new TableGame(number, baseSeed + number, seats);
    }

    /** All 24 seatings, ordered so that every four in a row put each deck in each seat once. */
    private static List<int[]> seatings() {
        final int[][] circles = {{0, 1, 2, 3}, {0, 2, 1, 3}, {0, 1, 3, 2}, {0, 3, 1, 2}, {0, 2, 3, 1}, {0, 3, 2, 1}};
        final List<int[]> all = new ArrayList<>();
        for (final int[] circle : circles) {
            for (int shift = 0; shift < SEATS; shift++) {
                final int[] seating = new int[SEATS];
                for (int seat = 0; seat < SEATS; seat++) {
                    seating[seat] = circle[(seat + shift) % SEATS];
                }
                all.add(seating);
            }
        }
        return all;
    }
}
