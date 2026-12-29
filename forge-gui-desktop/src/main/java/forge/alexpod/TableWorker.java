package forge.alexpod;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.common.collect.Maps;

import forge.GuiDesktop;
import forge.LobbyPlayer;
import forge.ai.CardBehavior;
import forge.ai.LobbyPlayerAi;
import forge.ai.DeckBehavior;
import forge.ai.TableBehavior;
import forge.deck.Deck;
import forge.deck.io.DeckSerializer;
import forge.game.Game;
import forge.game.GameLogEntry;
import forge.game.GameRules;
import forge.game.GameType;
import forge.game.Match;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.player.GamePlayerUtil;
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
    static final String AI_PROFILE = "Default";
    /**
     * How long the AI may think about one decision. Forge allows 5 seconds and then plays whatever it has, often nothing,
     * so on a big board the AI would play worse, and differently depending on how busy the computer is.
     */
    private static final int DECISION_SECONDS = 60;

    private TableWorker() {
    }

    public static void main(final String[] args) throws Exception {
        final PrintStream answers = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        System.setOut(System.err); // Forge prints a lot; keep it out of the answers
        System.setProperty("java.awt.headless", "true");
        initialize();
        final Path podDir = Path.of(args[0]);
        final File deckDir = podDir.resolve("decks").toFile();
        final TableBehavior tableBehavior = TableBehavior.parse(args[1]);
        TableStyles.load(podDir.resolve("styles"));
        final TableStyles styles = TableStyles.parse(args[2], TableRunner.allDecks(podDir.resolve("decks")), podDir.resolve("styles"));
        final Set<String> deckBehaviors = Set.of(args[3].split(","));
        final boolean cardBehavior = args[4].equals("all");
        final Map<String, Deck> decks = Maps.newHashMap();
        answers.println(READY);

        final BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = in.readLine(); line != null; line = in.readLine()) {
            final String[] f = line.split("\t");
            final List<String> seats = List.of(f[2].split(","));
            for (final String name : seats) {
                decks.computeIfAbsent(name, n -> loadDeck(deckDir, n));
            }
            answers.println(play(Integer.parseInt(f[0]), Long.parseLong(f[1]), seats, decks, tableBehavior, styles, deckBehaviors, cardBehavior,
                    f.length > 3 ? Path.of(f[3]) : null).toLine());
        }
        System.exit(0);
    }

    static void initialize() {
        GuiBase.setInterface(new GuiDesktop());
        FModel.initialize(null, preferences -> {
            preferences.setPref(FPref.UI_LANGUAGE, "en-US");
            return null;
        });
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
                          final TableBehavior tableBehavior, final TableStyles styles, final Set<String> deckBehaviors,
                          final boolean cardBehavior, final Path logFile) throws InterruptedException {
        MyRandom.setRandom(new Random(seed));
        final GameRules rules = new GameRules(GameType.Commander);
        rules.setAppliedVariants(EnumSet.of(GameType.Commander));
        rules.setFreeMulligans(tableBehavior.has(TableBehavior.Rule.MULLIGAN));
        final List<RegisteredPlayer> players = new ArrayList<>();
        for (final String name : seats) {
            final Deck deck = (Deck) decks.get(name).copyTo(name);
            final LobbyPlayer player = GamePlayerUtil.createAiPlayer(name, players.size(), 0, null, styles.profileOf(name));
            ((LobbyPlayerAi) player).setTableBehavior(tableBehavior);
            ((LobbyPlayerAi) player).setCardBehavior(cardBehavior ? new CardBehavior() : null);
            if (deckBehaviors.contains(name)) {
                ((LobbyPlayerAi) player).setDeckBehavior(DeckBehavior.create(name));
            }
            players.add(RegisteredPlayer.forCommander(deck).setPlayer(player));
        }
        // A match of its own for each game: otherwise the loser of the last game would start.
        final Match match = new Match(rules, players, "alex-pod");
        final Game game = match.createGame();
        game.setNoGUIUser();
        game.AI_TIMEOUT = DECISION_SECONDS;

        final Thread logWriter = new Thread(() -> writeLogWhilePlaying(game, logFile), "alex-pod log");
        logWriter.setDaemon(true);
        if (logFile != null) {
            logWriter.start();
        }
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

    private static void writeLog(final Game game, final Path file) {
        try {
            Files.writeString(file, game.getGameLog().getAllEntries().stream().map(GameLogEntry::toString).collect(Collectors.joining("\n", "", "\n")));
        } catch (final java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
