package forge.alexpod;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.common.collect.Maps;

import forge.GuiDesktop;
import forge.ai.LobbyPlayerAi;
import forge.ai.TableBehavior;
import forge.deck.Deck;
import forge.deck.io.DeckSerializer;
import forge.game.Game;
import forge.game.GameLogEntry;
import forge.game.Match;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.util.MyRandom;

/**
 * Plays the games {@link TableRunner} sends it, one at a time: Forge's random generator is shared by the whole process,
 * so games side by side in one process would not be repeatable.
 * <p>
 * Reads "number TAB seed TAB seats [TAB log file]" lines and answers each with a {@link TableResult} line. Starting here
 * instead of in {@link forge.view.Main} also means that no crash reports are sent to Forge's developers.
 */
public final class TableWorker {
    static final String READY = "READY";
    /** Starts a line that asks for one turn: TURN TAB position file TAB log file. */
    static final String TURN = "TURN";
    static final String AI_PROFILE = "Default";

    private TableWorker() {
    }

    public static void main(final String[] args) throws Exception {
        final PrintStream answers = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        System.setOut(System.err); // Forge prints a lot; keep it out of the answers
        System.setProperty("java.awt.headless", "true");
        initialize();
        final Path podDir = Path.of(args[0]);
        final File deckDir = podDir.resolve("decks").toFile();
        TableStyles.load(podDir.resolve("styles"));
        final TableSetup setup = new TableSetup(TableBehavior.parse(args[1]),
                TableStyles.parse(args[2], TablePool.allDecks(podDir), podDir.resolve("styles")),
                Set.of(args[3].split(",")), args[4].equals("all"));
        final Path runDir = Path.of(args.length > 5 ? args[5] : "");
        final boolean positions = args.length > 6 && args[6].equals("yes");
        final Map<String, Deck> decks = Maps.newHashMap();
        answers.println(READY);

        final BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = in.readLine(); line != null; line = in.readLine()) {
            final String[] f = line.split("\t");
            if (f[0].equals(TURN)) {
                answers.println(playTurn(Path.of(f[1]), Path.of(f[2]), deckDir, decks, setup));
                continue;
            }
            final List<String> seats = List.of(f[2].split(","));
            for (final String name : seats) {
                decks.computeIfAbsent(name, n -> loadDeck(deckDir, n));
            }
            answers.println(play(Integer.parseInt(f[0]), Long.parseLong(f[1]), seats, decks, setup,
                    f.length > 3 ? Path.of(f[3]) : null, runDir, positions).toLine());
        }
        System.exit(0);
    }

    /**
     * With Forge's default settings, whatever was changed in the window of {@link TablePlay}: runs must stay comparable.
     * Without the data for making random decks, which takes longer to load than everything else together.
     */
    public static void initialize() {
        GuiBase.setInterface(new GuiDesktop());
        FModel.initialize(null, preferences -> {
            for (final FPref setting : FPref.values()) {
                preferences.setPref(setting, setting.getDefault());
            }
            preferences.setPref(FPref.UI_LANGUAGE, "en-US");
            return null;
        }, false);
    }

    /** Fails on a missing card: Forge itself would leave it out and play on with a smaller deck. */
    static Deck loadDeck(final File dir, final String name) {
        final Deck deck = DeckSerializer.fromFile(new File(dir, name + ".dck"));
        if (deck == null) {
            throw new IllegalArgumentException("Cannot read deck " + name + " in " + dir);
        }
        final int cards = deck.getMain().countAll() + deck.getCommanders().size();
        if (deck.getCommanders().isEmpty() || cards != 100) {
            throw new IllegalArgumentException("Deck " + name + " has " + deck.getCommanders().size() + " commander(s) and "
                    + cards + " cards in total instead of 100; is a card name misspelled or unknown to Forge?");
        }
        return deck;
    }

    static TableResult play(final int number, final long seed, final List<String> seats, final Map<String, Deck> decks,
                          final TableSetup setup, final Path logFile, final Path runDir, final boolean positions) throws InterruptedException {
        MyRandom.setRandom(new Random(seed));
        final List<RegisteredPlayer> players = new ArrayList<>();
        for (final String name : seats) {
            final Deck deck = (Deck) decks.get(name).copyTo(name);
            players.add(RegisteredPlayer.forCommander(deck).setPlayer(setup.aiPlayer(name, players.size())));
        }
        // A match of its own for each game: otherwise the loser of the last game would start.
        final Match match = new Match(setup.rules(), players, "alex-pod");
        final Game game = match.createGame();
        game.setNoGUIUser();
        game.AI_TIMEOUT = TableSetup.DECISION_SECONDS;

        final Thread logWriter = new Thread(() -> writeLogWhilePlaying(game, logFile), "alex-pod log");
        logWriter.setDaemon(true);
        if (logFile != null) {
            logWriter.start();
        }
        final Thread watcher = SlowDecisions.watch(game, number, runDir.resolve(SlowDecisions.FILE));
        final TablePosition.Saver saver = positions ? new TablePosition.Saver(game, number, seed, runDir) : null;
        final long start = System.nanoTime();
        TableResult.End end;
        String winner = "";
        try {
            match.startGame(game);
            final RegisteredPlayer won = game.getOutcome().getWinningPlayer();
            end = won == null ? TableResult.End.DRAWN : TableResult.End.WON;
            winner = won == null ? "" : won.getPlayer().getName();
        } catch (final Exception | StackOverflowError e) {
            System.err.println("Game " + number + " crashed");
            e.printStackTrace();
            end = TableResult.End.CRASHED;
        }
        final long millis = (System.nanoTime() - start) / 1_000_000;
        watcher.interrupt();
        watcher.join();
        if (saver != null) {
            System.err.println("Game " + number + ": saving positions took " + saver.millis() + " of " + millis + " ms");
        }
        if (logFile != null) {
            logWriter.interrupt();
            logWriter.join();
            writeLog(game, logFile);
        }
        final int failures = players.stream().map(p -> (LobbyPlayerAi) p.getPlayer())
                .mapToInt(p -> (p.getDeckBehavior() == null ? 0 : p.getDeckBehavior().getFailures())
                        + (p.getCardBehavior() == null ? 0 : p.getCardBehavior().getFailures())).sum();
        final int rounds = game.getRegisteredPlayers().stream().mapToInt(Player::getTurn).max().orElse(0);
        return new TableResult(number, seed, seats, end, winner, game.getPhaseHandler().getTurn(), rounds, millis, failures);
    }

    /** Plays one turn from its file, see {@link TablePosition}. Answers with the milliseconds it took. */
    private static String playTurn(final Path position, final Path log, final File deckDir, final Map<String, Deck> decks, final TableSetup setup) {
        final long start = System.nanoTime();
        try {
            TablePosition.decksOf(position).forEach(name -> decks.computeIfAbsent(name, n -> loadDeck(deckDir, n)));
            Files.write(log, TablePosition.play(position, decks, setup));
            return TURN + "\t" + (System.nanoTime() - start) / 1_000_000 + " ms";
        } catch (final Exception | StackOverflowError e) {
            System.err.println(position + " crashed");
            e.printStackTrace();
            return TURN + "\tcrashed: " + e.toString().replaceAll("\\s+", " ");
        }
    }

    /** So that a game stopped at the time limit can still be read. */
    private static void writeLogWhilePlaying(final Game game, final Path file) {
        try {
            while (true) {
                Thread.sleep(5000);
                writeLog(game, file);
            }
        } catch (final InterruptedException e) {
            // the game is over
        }
    }

    static void writeLog(final Game game, final Path file) {
        try {
            Files.writeString(file, game.getGameLog().getAllEntries().stream().map(GameLogEntry::toString).collect(Collectors.joining("\n", "", "\n")));
        } catch (final java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
