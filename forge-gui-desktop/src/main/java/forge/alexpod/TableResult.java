package forge.alexpod;

import java.util.List;

/** How one game ended; one line in a run's results file. Turns count every player's; rounds are the most turns one player had. Behavior
 * failures are how often a deck behavior crashed and Forge decided instead. */
public record TableResult(int number, long seed, List<String> seats, End end, String winner, int turns, int rounds, long millis, int stratFailures) {
    public enum End {
        WON,
        DRAWN,
        /** Stopped at the time limit: nobody won. */
        UNFINISHED,
        /** Forge threw an exception or its process died: nobody won. */
        CRASHED
    }

    public static final String HEADER = "game\tseed\tseats\tend\twinner\tturns\trounds\tmillis\tbehavior-failures";

    public String toLine() {
        return String.join("\t", String.valueOf(number), String.valueOf(seed), String.join(",", seats), end.name(),
                winner, String.valueOf(turns), String.valueOf(rounds), String.valueOf(millis), String.valueOf(stratFailures));
    }

    public static TableResult parse(final String line) {
        final String[] f = line.split("\t", -1);
        if (f.length != 9) {
            throw new IllegalArgumentException("Not a result: " + line);
        }
        return new TableResult(Integer.parseInt(f[0]), Long.parseLong(f[1]), List.of(f[2].split(",")), End.valueOf(f[3]),
                f[4], Integer.parseInt(f[5]), Integer.parseInt(f[6]), Long.parseLong(f[7]), Integer.parseInt(f[8]));
    }
}
