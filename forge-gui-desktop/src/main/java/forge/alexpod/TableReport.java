package forge.alexpod;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Win rates with their 95% margin. Games without a normal end count for nobody and are shown apart. */
public final class TableReport {
    static final class Tally {
        int games;
        int wins;

        double rate() {
            return games == 0 ? 0 : (double) wins / games;
        }

        /** Half the width of the 95% Wilson interval, which stays sensible for few games and rates near 0 or 1. */
        double margin() {
            if (games == 0) {
                return 1;
            }
            final double z = 1.96;
            final double p = rate();
            return z / (1 + z * z / games) * Math.sqrt(p * (1 - p) / games + z * z / (4.0 * games * games));
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%5.1f%% ±%4.1f  (%d of %d)", 100 * rate(), 100 * margin(), wins, games);
        }
    }

    private TableReport() {
    }

    static Map<String, Tally> perDeck(final Collection<TableResult> results) {
        final Map<String, Tally> tallies = new TreeMap<>();
        for (final TableResult r : results) {
            if (!counts(r)) {
                continue;
            }
            for (final String deck : r.seats()) {
                final Tally t = tallies.computeIfAbsent(deck, d -> new Tally());
                t.games++;
                if (deck.equals(r.winner())) {
                    t.wins++;
                }
            }
        }
        return tallies;
    }

    private static boolean counts(final TableResult r) {
        return r.end() == TableResult.End.WON || r.end() == TableResult.End.DRAWN;
    }

    public static String of(final Collection<TableResult> results) {
        final StringBuilder sb = new StringBuilder();
        sb.append(results.size()).append(" games");
        for (final TableResult.End end : TableResult.End.values()) {
            final long n = results.stream().filter(r -> r.end() == end).count();
            sb.append(", ").append(n).append(' ').append(end.name().toLowerCase(Locale.ROOT));
        }
        sb.append('\n');
        final List<TableResult> ended = results.stream().filter(TableReport::counts).toList();
        if (ended.isEmpty()) {
            return sb.toString();
        }
        sb.append(String.format(Locale.ROOT, "average game: %.1f rounds (%.0f turns), %.0f s%n",
                ended.stream().mapToInt(TableResult::rounds).average().orElse(0),
                ended.stream().mapToInt(TableResult::turns).average().orElse(0),
                ended.stream().mapToLong(TableResult::millis).average().orElse(0) / 1000));

        final int failures = results.stream().mapToInt(TableResult::stratFailures).sum();
        if (failures > 0) {
            sb.append("WARNING: deck or card behavior crashed ").append(failures).append(" times and Forge decided instead; see worker-*.log\n");
        }
        sb.append("\nWin rate per deck (25% is average)\n");
        appendSorted(sb, "  ", perDeck(ended));

        final Map<String, List<TableResult>> tables = new TreeMap<>();
        for (final TableResult r : ended) {
            tables.merge(String.join(",", r.seats().stream().sorted().toList()), List.of(r),
                    (a, b) -> java.util.stream.Stream.concat(a.stream(), b.stream()).toList());
        }
        if (tables.size() > 1) {
            sb.append("\nPer table\n");
            tables.forEach((table, games) -> {
                sb.append("  ").append(table.replace(",", ", ")).append('\n');
                appendSorted(sb, "    ", perDeck(games));
            });
        }
        return sb.toString();
    }

    private static void appendSorted(final StringBuilder sb, final String indent, final Map<String, Tally> tallies) {
        tallies.entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<String, Tally> e) -> e.getValue().rate()).reversed())
                .forEach(e -> sb.append(indent).append(String.format("%-16s", e.getKey())).append(e.getValue()).append('\n'));
    }
}
