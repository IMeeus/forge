package forge.alexpod;

import java.awt.Dialog;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import forge.GuiDesktop;
import forge.LobbyPlayer;
import forge.Singletons;
import forge.ai.LobbyPlayerAi;
import forge.deck.Deck;
import forge.error.ExceptionHandler;
import forge.game.Game;
import forge.game.player.RegisteredPlayer;
import forge.gamemodes.match.HostedMatch;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgePreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.player.GamePlayerUtil;
import forge.toolbox.FOverlay;

/**
 * One game in Forge's own window against the AI as it plays in the simulator; alex-pod/play.sh starts it. Either Alex
 * plays a deck against three others of its pool, or watches four AI players.
 * <p>
 * Starting here instead of in {@link forge.view.Main} also means that no crash reports are sent to Forge's developers.
 */
public final class TablePlay {
    private static final int SEATS = 4;
    private static final long LOG_MILLIS = 5000;

    private final Path podDir;
    private final boolean watch;
    private final TablePool pool;
    private final List<String> seats;
    private final Path gameDir;
    private Game logged;
    private int games;

    private TablePlay(final Path podDir, final boolean watch, final TablePool pool, final List<String> seats, final Path gameDir) {
        this.podDir = podDir;
        this.watch = watch;
        this.pool = pool;
        this.seats = seats;
        this.gameDir = gameDir;
    }

    public static void main(final String[] args) throws Exception {
        final Path podDir = Path.of(System.getProperty("alexpod.dir")).toAbsolutePath().normalize();
        final boolean watch = args.length > 0 && args[0].equals("watch");
        final TablePool pool;
        final List<String> seats;
        try {
            final Map<String, String> options = options(List.of(args).subList(watch ? 1 : 0, args.length));
            pool = TablePool.read(podDir, options.get("pool"));
            seats = seats(pool, options.get("deck"), watch, new Random());
        } catch (final IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
            return;
        }
        final String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")) + "-" + (watch ? "watch" : seats.get(0));
        new TablePlay(podDir, watch, pool, seats, podDir.resolve("results").resolve("played").resolve(name)).start();
    }

    static Map<String, String> options(final List<String> args) {
        final Map<String, String> options = new TreeMap<>();
        for (final String arg : args) {
            final String[] kv = arg.split("=", 2);
            if (kv.length != 2 || !List.of("deck", "pool").contains(kv[0])) {
                throw new IllegalArgumentException("Expected [watch] deck=... pool=..., got " + arg);
            }
            options.put(kv[0], kv[1]);
        }
        return options;
    }

    /** The decks in turn order: the asked deck and random others, all different. Whoever plays himself has the first seat. */
    static List<String> seats(final TablePool pool, final String deck, final boolean watch, final Random random) {
        if (deck == null && !watch) {
            throw new IllegalArgumentException("Which deck do you play? Give a deck=...; pool " + pool.name() + " has " + String.join(", ", pool.decks()));
        }
        final List<String> seats = new ArrayList<>(deck == null ? List.of() : pool.choose(deck));
        if (seats.size() > 1) {
            throw new IllegalArgumentException("deck= is one deck, not " + deck);
        }
        final List<String> others = new ArrayList<>(pool.decks());
        others.removeAll(seats);
        Collections.shuffle(others, random);
        if (seats.size() + others.size() < SEATS) {
            throw new IllegalArgumentException("Pool " + pool.name() + " has fewer than " + SEATS + " decks");
        }
        seats.addAll(others.subList(0, SEATS - seats.size()));
        if (watch) {
            Collections.shuffle(seats, random);
        }
        return seats;
    }

    private void start() throws Exception {
        System.out.println((watch ? "Watching " : "You play " + seats.get(0) + " against ")
                + String.join(", ", watch ? seats : seats.subList(1, SEATS)) + "\nLog: " + gameDir);
        GuiBase.setInterface(new GuiDesktop());
        ExceptionHandler.registerErrorHandling();
        Singletons.initializeOnce(true);
        adjustSettings(FModel.getPreferences());
        TableStyles.load(podDir.resolve("styles"));
        final TableSetup setup = TableSetup.tuned(podDir);
        final List<RegisteredPlayer> players = players(setup);
        writeSettings(setup);
        Singletons.getControl().initialize();
        SwingUtilities.invokeLater(() -> whenForgeIsReady(() -> startMatch(setup, players)));
    }

    /** Forge may have questions when it opens, such as about downloading pictures; the game doesn't start behind them. */
    private static void whenForgeIsReady(final Runnable action) {
        final Timer timer = new Timer(200, null);
        timer.addActionListener(e -> {
            if (!FOverlay.SINGLETON_INSTANCE.getPanel().isVisible() && Arrays.stream(Window.getWindows()).noneMatch(w -> w.isVisible() && w instanceof Dialog d && d.isModal())) {
                timer.stop();
                action.run();
            }
        });
        timer.start();
    }

    /** What the game takes from Forge's settings, as the simulator has it. The other settings are Alex's own. */
    static void adjustSettings(final ForgePreferences preferences) {
        preferences.setPref(FPref.MATCH_AI_FLAT_MONTE_CARLO, false);
        preferences.setPref(FPref.MATCH_AI_TIMEOUT, String.valueOf(TableSetup.DECISION_SECONDS));
        preferences.setPref(FPref.DEV_MODE_ENABLED, true);
        ForgePreferences.DEV_MODE = true;
        preferences.setPref(FPref.CHECK_SNAPSHOT_AT_STARTUP, false); // an update would undo our changes to Forge
        if (preferences.getPref(FPref.PLAYER_NAME).isBlank()) {
            preferences.setPref(FPref.PLAYER_NAME, "Human"); // or Forge asks for it in the middle of the game
        }
        preferences.save();
    }

    private List<RegisteredPlayer> players(final TableSetup setup) {
        final File deckDir = podDir.resolve("decks").toFile();
        final List<RegisteredPlayer> players = new ArrayList<>();
        for (final String name : seats) {
            final Deck deck = TableWorker.loadDeck(deckDir, name);
            final LobbyPlayer player = !watch && players.isEmpty()
                    ? GamePlayerUtil.getGuiPlayer(name + " (you)", 0, 0, false) : setup.aiPlayer(name, players.size());
            players.add(RegisteredPlayer.forCommander(deck).setPlayer(player));
        }
        return players;
    }

    private void writeSettings(final TableSetup setup) throws IOException {
        Files.createDirectories(gameDir);
        Files.writeString(gameDir.resolve("settings.txt"), "code=" + System.getProperty("alexpod.version", "unknown") + "\npool=" + pool.name()
                + "\nseats=" + String.join(",", seats) + "\nplayed-by-alex=" + (watch ? "none" : seats.get(0)) + "\ntable=" + setup.table()
                + "\ncards=" + (setup.cardBehavior() ? "all" : "none") + "\nstyles=" + setup.styles() + "\ndecks-behavior="
                + String.join(",", setup.deckBehaviors().stream().sorted().toList()) + "\n");
    }

    private void startMatch(final TableSetup setup, final List<RegisteredPlayer> players) {
        final HostedMatch match = GuiBase.getInterface().hostMatch();
        // "Start new match" at the end plays the same table again.
        match.setStartGameHook(() -> players.stream().map(RegisteredPlayer::getPlayer).filter(LobbyPlayerAi.class::isInstance)
                .forEach(p -> setup.renewBehavior((LobbyPlayerAi) p)));
        if (watch) {
            // Without a human player Forge closes the game as soon as it ends; keep it open until Alex leaves.
            match.setEndGameHook(TablePlay::waitForever);
        }
        match.setOnMatchOver(() -> SwingUtilities.invokeLater(() -> System.exit(0)));
        final Thread writer = new Thread(() -> keepLog(match), "alex-pod log");
        writer.setDaemon(true);
        writer.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> log(null)));
        final RegisteredPlayer human = watch ? null : players.get(0);
        match.startMatch(setup.rules(), null, players, human, watch ? null : GuiBase.getInterface().getNewGuiGame());
    }

    private static void waitForever() {
        try {
            new CountDownLatch(1).await();
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void keepLog(final HostedMatch match) {
        try {
            while (true) {
                log(match.getGame());
                Thread.sleep(LOG_MILLIS);
            }
        } catch (final InterruptedException e) {
            // Forge is closing
        }
    }

    /** Writes the log of the game so far; without a game that of the last one, which Forge has let go of. */
    private synchronized void log(final Game now) {
        if (now != null && now != logged) {
            if (logged != null) {
                TableWorker.writeLog(logged, logFile());
            }
            logged = now;
            games++;
        }
        if (logged != null) {
            TableWorker.writeLog(logged, logFile());
        }
    }

    private Path logFile() {
        return gameDir.resolve("game-" + games + ".log");
    }
}
