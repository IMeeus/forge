package forge.alexpod;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import forge.game.Game;
import forge.game.player.Player;
import forge.util.AITimeoutTracker;

/**
 * Notes every decision the AI needs long for. At {@link TableSetup#DECISION_SECONDS} Forge stops it without a word and
 * plays on with what it has; how far it got differs each time, so from there on the game does not repeat. A slow
 * decision is a mistake to look into, often in one of our own rules.
 * <p>
 * It only reads, from a thread of its own: asking the AI anything would change the game.
 */
final class SlowDecisions {
    static final String FILE = "slow-decisions.tsv";
    static final int SLOW_SECONDS = 10;
    private static final double SECONDS_BETWEEN_LOOKS = 0.5;

    record Slow(int game, int turn, String player, int seconds, boolean cutOff, String where) {
        String toLine() {
            return String.join("\t", String.valueOf(game), String.valueOf(turn), player, String.valueOf(seconds), cutOff ? "cut-off" : "slow", where);
        }

        static Slow parse(final String line) {
            final String[] f = line.split("\t", -1);
            return new Slow(Integer.parseInt(f[0]), Integer.parseInt(f[1]), f[2], Integer.parseInt(f[3]), f[4].equals("cut-off"), f[5]);
        }

        @Override
        public String toString() {
            return "game " + game + ", turn " + turn + ", " + player + ": " + (cutOff ? "cut off after " : "") + seconds + " s in " + where;
        }
    }

    private static final class Thinking {
        private double seconds;
        private int turn;
        private String where;
    }

    private final int number;
    private final int limit;
    private final Consumer<Slow> found;
    private final Map<String, Thinking> thinking = new HashMap<>();

    SlowDecisions(final int number, final int limit, final Consumer<Slow> found) {
        this.number = number;
        this.limit = limit;
        this.found = found;
    }

    /** One look at a player: the seconds it has been thinking, or a negative number when it isn't (or only just began). */
    void look(final String player, final int turn, final double seconds, final Supplier<String> where) {
        final Thinking before = thinking.get(player);
        if (before != null && seconds < before.seconds) {
            thinking.remove(player);
            if (before.where != null) {
                found.accept(new Slow(number, before.turn, player, (int) Math.round(before.seconds),
                        before.seconds > limit - 2 * SECONDS_BETWEEN_LOOKS, before.where));
            }
        }
        if (seconds < 0) {
            return;
        }
        final Thinking now = thinking.computeIfAbsent(player, p -> new Thinking());
        now.seconds = seconds;
        now.turn = turn;
        if (now.where == null && seconds >= SLOW_SECONDS) {
            now.where = where.get();
        }
    }

    /** Watches this game until the thread is interrupted. */
    static Thread watch(final Game game, final int number, final Path file) {
        final Thread player = Thread.currentThread();
        final SlowDecisions slow = new SlowDecisions(number, game.AI_TIMEOUT, s -> append(file, s));
        final List<Player> players = List.copyOf(game.getRegisteredPlayers());
        final Thread t = new Thread(() -> {
            try {
                while (true) {
                    lookAt(slow, game, players, player);
                    Thread.sleep((long) (1000 * SECONDS_BETWEEN_LOOKS));
                }
            } catch (final InterruptedException e) {
                lookAt(slow, game, players, player);
            }
        }, "alex-pod slow decisions");
        t.setDaemon(true);
        t.start();
        return t;
    }

    private static void lookAt(final SlowDecisions slow, final Game game, final List<Player> players, final Thread player) {
        for (final Player p : players) {
            slow.look(p.getName(), game.getPhaseHandler().getTurn(),
                    seconds(AITimeoutTracker.getRemainingFraction(AITimeoutTracker.key(game.getId(), p.getId())), game.AI_TIMEOUT), () -> where(player));
        }
    }

    /** From what Forge draws its timer bar with: that appears after two seconds and is empty at the limit. */
    static double seconds(final float fractionLeft, final int limit) {
        final double hidden = AITimeoutTracker.SHOW_AFTER_NANOS / 1e9;
        return fractionLeft < 0 ? -1 : hidden + (1 - fractionLeft) * (limit - hidden);
    }

    private static String where(final Thread player) {
        // Forge weighs which spell to play on a thread of its own, while the game waits
        final Map<Thread, StackTraceElement[]> threads = Thread.getAllStackTraces();
        return describe(threads.entrySet().stream().filter(e -> e.getKey().getName().equals("Game AI Eval")).findFirst()
                .map(Map.Entry::getValue).orElseGet(() -> threads.getOrDefault(player, new StackTraceElement[0])));
    }

    /** Our own rules that are being worked out, the innermost first; without one, what Forge is doing. */
    static String describe(final StackTraceElement[] stack) {
        final List<StackTraceElement> ai = Arrays.stream(stack).filter(e -> e.getClassName().startsWith("forge.ai.")
                && !e.getMethodName().startsWith("lambda$")).collect(Collectors.toList());
        final List<StackTraceElement> ours = ai.stream().filter(e -> e.getClassName().endsWith("Behavior")
                && !e.getMethodName().equals("ask")).collect(Collectors.toList());
        final String text = (ours.isEmpty() ? ai : ours).stream()
                .map(e -> e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1) + "." + e.getMethodName())
                .distinct().limit(4).collect(Collectors.joining(" < "));
        return text.isEmpty() ? "unknown" : text;
    }

    private static void append(final Path file, final Slow s) {
        try {
            Files.writeString(file, s.toLine() + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static List<Slow> read(final Path runDir) throws IOException {
        final Path file = runDir.resolve(FILE);
        return !Files.exists(file) ? List.of()
                : Files.readAllLines(file).stream().filter(l -> !l.isBlank()).map(Slow::parse).collect(Collectors.toList());
    }

    /** For the report: every one of them, the longest first. */
    static String report(final List<Slow> all) {
        if (all.isEmpty()) {
            return "";
        }
        return "WARNING: " + all.size() + " slow decisions, " + all.stream().filter(Slow::cutOff).count()
                + " cut off (such a game does not repeat from there)\n"
                + all.stream().sorted((a, b) -> b.seconds() - a.seconds()).map(s -> "  " + s + "\n").collect(Collectors.joining());
    }
}
