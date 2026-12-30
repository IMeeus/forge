package forge.alexpod;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import forge.ai.DeckBehavior;
import forge.ai.TableBehavior;
import forge.alexpod.TableSchedule.TableGame;

/**
 * Plays a run of Commander games on several {@link TableWorker} processes and keeps its results; alex-pod/sim.sh starts it.
 * <p>
 * A run is a folder with its settings and one line per game. Running it again continues where it stopped, but only with
 * the same settings and code: results of different rules must never end up in one win rate.
 */
public final class TableRunner {
    /** Loading all cards takes some 15 s; far longer means that the worker is stuck. */
    private static final int START_SECONDS = 180;

    private final Map<String, String> options;
    private final Path podDir;
    private final Path runDir;
    private final Path resultsFile;
    private final Map<Integer, TableResult> results = new TreeMap<>();
    private final TableSchedule schedule;
    private final int games;
    private final int gameSeconds;
    private final long stopAt;
    private final TableBehavior table;
    private final String cards;
    private final TableStyles styles;
    private final String deckBehaviors;
    private int next;

    /** For a turn of a run that was played: with the settings of that run, unless others are given, and today's code. */
    private static TableRunner ofRun(final Path podDir, final Map<String, String> options) throws IOException {
        for (final String line : Files.readAllLines(podDir.resolve("results").resolve(options.get("name")).resolve("settings.txt"))) {
            final String[] kv = line.split("=", 2);
            options.putIfAbsent(kv[0], kv[1]);
        }
        return new TableRunner(podDir, options, true);
    }

    private TableRunner(final Path podDir, final Map<String, String> options, final boolean anyCode) throws IOException {
        this.podDir = podDir;
        this.options = options;
        final TablePool pool = TablePool.read(podDir, options.get("pool"));
        final List<String> decks = pool.choose(options.get("decks"));
        final long seed = Long.parseLong(options.getOrDefault("seed", "1"));
        schedule = new TableSchedule(decks, seed, options.get("with"));
        games = Integer.parseInt(options.getOrDefault("games", "60"));
        table = TableBehavior.parse(options.getOrDefault("table", "none"));
        cards = options.getOrDefault("cards", "none");
        if (!cards.equals("none") && !cards.equals("all")) {
            throw new IllegalArgumentException("cards= is none or all, not " + cards);
        }
        styles = TableStyles.parse(options.getOrDefault("styles", "none"), decks, podDir.resolve("styles"));
        deckBehaviors = behaviorsOf(options.getOrDefault("decks-behavior", "none"), decks);
        gameSeconds = Integer.parseInt(options.getOrDefault("game-seconds", "900"));
        stopAt = options.containsKey("minutes")
                ? System.nanoTime() + TimeUnit.MINUTES.toNanos(Long.parseLong(options.get("minutes"))) : Long.MAX_VALUE;
        runDir = podDir.resolve("results").resolve(options.get("name"));
        resultsFile = runDir.resolve("results.tsv");

        final String settings = "code=" + System.getProperty("alexpod.version", "unknown") + "\npool=" + pool.name() + "\ndecks="
                + String.join(",", decks.stream().sorted().toList()) + "\nseed=" + seed + "\ntable=" + table + "\ncards=" + cards + "\nstyles=" + styles + "\ndecks-behavior=" + deckBehaviors + "\ngame-seconds=" + gameSeconds + "\n"
                + (options.containsKey("with") ? "with=" + options.get("with") + "\n" : "");
        final Path settingsFile = runDir.resolve("settings.txt");
        Files.createDirectories(runDir);
        if (Files.exists(settingsFile)) {
            final String before = Files.readString(settingsFile);
            if (!anyCode && !before.equals(settings)) {
                throw new IllegalArgumentException("Run " + options.get("name") + " was started with other settings; use a new "
                        + "name.\n--- before\n" + before + "--- now\n" + settings);
            }
            readResults(resultsFile).forEach(r -> results.put(r.number(), r));
        } else {
            Files.writeString(settingsFile, settings);
            Files.writeString(resultsFile, TableResult.HEADER + "\n");
        }
    }

    public static void main(final String[] args) throws Exception {
        final Path podDir = Path.of(System.getProperty("alexpod.dir")).toAbsolutePath().normalize();
        final Map<String, String> options = new TreeMap<>();
        for (int i = 1; i < args.length; i++) {
            final String[] kv = args[i].split("=", 2);
            if (kv.length != 2) {
                throw new IllegalArgumentException("Expected name=value, got " + args[i]);
            }
            options.put(kv[0], kv[1]);
        }
        final String name = options.get("name");
        if (name == null || !name.matches("[A-Za-z0-9._-]+") || name.startsWith(".")) {
            throw new IllegalArgumentException("Give the run a name=... of letters, digits, dots and dashes");
        }
        switch (args[0]) {
        case "run" -> new TableRunner(podDir, options, false).run();
        case "report" -> report(podDir.resolve("results").resolve(name));
        case "turn" -> {
            final TableRunner run = ofRun(podDir, options);
            if (options.containsKey("from")) {
                run.keptTurns(Path.of(options.get("from")));
            } else {
                run.turns(Integer.parseInt(options.get("game")), options.getOrDefault("turn", "all"));
            }
        }
        case "log" -> new TableRunner(podDir, options, false).log(Integer.parseInt(options.get("game")));
        default -> throw new IllegalArgumentException("Unknown command " + args[0]);
        }
    }

    /** "none", "all" (every deck that has a behavior) or some of the decks. */
    static String behaviorsOf(final String text, final List<String> decks) {
        if (text.equals("none")) {
            return text;
        }
        final List<String> asked = text.equals("all") ? decks.stream().filter(DeckBehavior::exists).toList() : List.of(text.split(","));
        for (final String deck : asked) {
            if (!decks.contains(deck) || !DeckBehavior.exists(deck)) {
                throw new IllegalArgumentException("No behavior for " + deck + " in this run");
            }
        }
        return asked.isEmpty() ? "none" : String.join(",", asked.stream().sorted().toList());
    }

    private static List<TableResult> readResults(final Path file) throws IOException {
        return Files.readAllLines(file).stream().skip(1).filter(l -> !l.isBlank()).map(TableResult::parse).toList();
    }

    private static void report(final Path runDir) throws IOException {
        System.out.println(Files.readString(runDir.resolve("settings.txt")));
        System.out.println(TableReport.of(readResults(runDir.resolve("results.tsv"))));
        System.out.print(SlowDecisions.report(SlowDecisions.read(runDir)));
    }

    private void run() throws Exception {
        final int workers = Integer.parseInt(options.getOrDefault("workers", "4"));
        final long start = System.nanoTime();
        final int before = results.size();
        System.out.println(schedule.tableCount() + " table(s), " + before + " of " + games + " games already played");
        final List<Thread> threads = new ArrayList<>();
        final List<Exception> failures = new ArrayList<>();
        for (int i = 0; i < workers; i++) {
            final int id = i;
            final Thread t = new Thread(() -> {
                try {
                    playGames(id);
                } catch (final Exception e) {
                    synchronized (failures) {
                        failures.add(e);
                    }
                }
            }, "table-" + i);
            t.start();
            threads.add(t);
        }
        for (final Thread t : threads) {
            t.join();
        }
        final double hours = (System.nanoTime() - start) / 3.6e12;
        report(runDir);
        System.out.printf("%d games in %.1f minutes with %d workers: %.0f games per hour%n", results.size() - before,
                hours * 60, workers, (results.size() - before) / hours);
        if (!failures.isEmpty()) {
            throw failures.get(0);
        }
    }

    /**
     * The next game to play, or null. When time is up no new games start, but those under way are played to the end:
     * dropping them would drop long games more often than short ones, and favour the fast decks.
     */
    private synchronized TableGame nextGame() {
        while (results.containsKey(next)) {
            next++;
        }
        return next >= games || System.nanoTime() > stopAt ? null : schedule.game(next++);
    }

    private synchronized void record(final TableResult r) throws IOException {
        results.put(r.number(), r);
        Files.writeString(resultsFile, r.toLine() + "\n", StandardOpenOption.APPEND);
        System.out.printf("game %d (%s): %s %s, %d rounds (%d turns), %d s%n", r.number(), String.join(", ", r.seats()),
                r.end().name().toLowerCase(), r.winner(), r.rounds(), r.turns(), r.millis() / 1000);
    }

    private void playGames(final int id) throws IOException, InterruptedException {
        Worker worker = null;
        try {
            for (TableGame g = nextGame(); g != null; g = nextGame()) {
                if (worker == null) {
                    worker = new Worker(id);
                }
                final TableResult r = worker.play(g, "yes".equals(options.get("logs")) ? logFile(g.number()) : null);
                record(r);
                if (r.end() == TableResult.End.UNFINISHED || r.end() == TableResult.End.CRASHED) {
                    worker.kill(); // whatever state it is in, don't let the next game inherit it
                    worker = null;
                }
            }
        } finally {
            if (worker != null) {
                worker.kill();
            }
        }
    }

    private Path logFile(final int number) {
        return runDir.resolve("game-" + number + ".log");
    }

    /** Plays one game of the run again, now with its full log. */
    private void log(final int number) throws IOException, InterruptedException {
        final Path file = logFile(number);
        final Worker worker = new Worker(99);
        try {
            final TableResult r = worker.play(schedule.game(number), file);
            System.out.println(r.toLine());
            System.out.print(SlowDecisions.report(SlowDecisions.read(runDir).stream().filter(s -> s.game() == number).toList()));
            final TableResult first = results.get(number);
            if (first != null && (first.end() != r.end() || !first.winner().equals(r.winner()) || first.turns() != r.turns())) {
                System.out.println("NOTE: this is not how the game went in the run: " + first.toLine());
            }
            System.out.println(file);
        } finally {
            worker.kill();
        }
    }

    /** Plays turns of a game of this run again from their positions: "23", "23,24" or "all". */
    private void turns(final int number, final String which) throws IOException, InterruptedException {
        final Path positions = TablePosition.file(runDir, number, 0).getParent();
        final List<Integer> turns;
        if (which.equals("all")) {
            try (Stream<Path> files = Files.list(positions)) {
                turns = files.map(f -> Integer.parseInt(f.getFileName().toString().replaceAll("\\D", ""))).sorted().toList();
            }
        } else {
            turns = Stream.of(which.split(",")).map(Integer::parseInt).toList();
        }
        final Map<Path, Path> logs = new LinkedHashMap<>();
        for (final int turn : turns) {
            logs.put(TablePosition.file(runDir, number, turn), runDir.resolve("turns").resolve("game-" + number).resolve("turn-" + turn + ".log"));
        }
        playTurns(logs, 100 + number);
    }

    /** Plays all positions of a folder, such as those that a tuning kept to check its fixes. */
    private void keptTurns(final Path folder) throws IOException, InterruptedException {
        final Map<Path, Path> logs = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(folder)) {
            files.filter(f -> f.toString().endsWith(".txt")).sorted()
                    .forEach(f -> logs.put(f, runDir.resolve("turns").resolve("kept").resolve(f.getFileName().toString().replace(".txt", ".log"))));
        }
        playTurns(logs, 98);
    }

    private void playTurns(final Map<Path, Path> logs, final int workerId) throws IOException, InterruptedException {
        final Worker worker = new Worker(workerId);
        try {
            for (final Map.Entry<Path, Path> e : logs.entrySet()) {
                Files.createDirectories(e.getValue().getParent());
                final String answer = worker.ask(String.join("\t", TableWorker.TURN, e.getKey().toAbsolutePath().toString(), e.getValue().toString()));
                System.out.println(e.getKey().getFileName().toString().replace(".txt", "") + ": "
                        + (answer == null ? "stopped at the time limit" : answer.replace(TableWorker.TURN + "\t", "")) + " (ms)  " + e.getValue());
                TablePosition.missingIn(e.getKey()).forEach(m -> System.out.println("    not restored: " + m));
                if (answer == null || answer.equals(Worker.GONE)) {
                    throw new IOException("The worker stopped at " + e.getKey() + "; see worker-" + workerId + ".log");
                }
            }
        } finally {
            worker.kill();
        }
    }

    private final class Worker {
        private static final String GONE = "GONE";

        private final Process process;
        private final BufferedWriter commands;
        private final BlockingQueue<String> answers = new LinkedBlockingQueue<>();

        Worker(final int id) throws IOException, InterruptedException {
            final List<String> command = new ArrayList<>(List.of(
                    Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-Xmx" + options.getOrDefault("worker-memory", "1600m"), "-Xss8m",
                    // One processor: Forge works out attacks on as many threads as there are, in an order that differs each time.
                    "-XX:ActiveProcessorCount=1", "-Dfile.encoding=UTF-8",
                    "-cp", System.getProperty("java.class.path"), TableWorker.class.getName(), podDir.toString(), table.toString(), styles.toString(), deckBehaviors, cards, runDir.toString(),
                    options.getOrDefault("positions", "no")));
            if (options.containsKey("worker-flags")) { // for experiments with Java itself
                command.addAll(1, List.of(options.get("worker-flags").split(" ")));
            }
            final File log = runDir.resolve("worker-" + id + ".log").toFile();
            process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.appendTo(log)).start();
            Runtime.getRuntime().addShutdownHook(new Thread(process::destroyForcibly));
            commands = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
            final Thread reader = new Thread(() -> {
                try (BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    in.lines().forEach(answers::add);
                } catch (final IOException | java.io.UncheckedIOException e) {
                    // the process is gone
                }
                answers.add(GONE);
            }, "answers-" + id);
            reader.setDaemon(true);
            reader.start();
            final String ready = answers.poll(START_SECONDS, TimeUnit.SECONDS);
            if (!TableWorker.READY.equals(ready)) {
                kill();
                throw new IOException("A worker did not start; see " + log);
            }
        }

        TableResult play(final TableGame g, final Path log) throws InterruptedException {
            final long start = System.nanoTime();
            String answer = GONE;
            try {
                commands.write(Stream.of(String.valueOf(g.number()), String.valueOf(g.seed()), String.join(",", g.seats()),
                        log == null ? "" : log.toString()).filter(s -> !s.isEmpty()).collect(Collectors.joining("\t")) + "\n");
                commands.flush();
                answer = answers.poll(gameSeconds, TimeUnit.SECONDS);
            } catch (final IOException e) {
                // the process is gone
            }
            if (answer != null && !answer.equals(GONE)) {
                return TableResult.parse(answer);
            }
            return new TableResult(g.number(), g.seed(), g.seats(),
                    answer == null ? TableResult.End.UNFINISHED : TableResult.End.CRASHED, "", 0, 0,
                    (System.nanoTime() - start) / 1_000_000, 0);
        }

        /** Sends one line and waits for the answer; null at the time limit. */
        String ask(final String line) throws IOException, InterruptedException {
            commands.write(line + "\n");
            commands.flush();
            return answers.poll(gameSeconds, TimeUnit.SECONDS);
        }

        void kill() throws InterruptedException {
            process.destroyForcibly().waitFor();
        }
    }
}
