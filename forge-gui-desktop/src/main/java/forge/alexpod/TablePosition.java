package forge.alexpod;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.google.common.eventbus.Subscribe;

import forge.ai.AiCache;
import forge.ai.PlayerControllerAi;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.GameEndReason;
import forge.game.GameLogEntry;
import forge.game.GameStage;
import forge.game.GameState;
import forge.game.Match;
import forge.game.card.Card;
import forge.game.GameRules;
import forge.game.ability.effects.DetachedCardEffect;
import forge.game.event.GameEventTurnBegan;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.trigger.Trigger;
import forge.game.player.RegisteredPlayer;
import forge.game.zone.ZoneType;
import forge.item.PaperCard;
import forge.item.PaperToken;
import forge.util.MyRandom;

/**
 * The start of a turn as a text file, to play that one turn again without the game before it.
 * <p>
 * The file is Forge's own {@link GameState}, which Forge itself can load too. What that leaves out and we need is in
 * lines that start with '#', which Forge skips: the decks, the dice, commander tax and damage, the numbers of the cards
 * and what players did last turn. The start of a turn is the moment with the least to miss: no combat, no stack, and
 * little that the AI remembers. What we know to be lost, such as an emblem or what a card copies, is on a "missing" line.
 */
final class TablePosition {
    private static final String OURS = "# ";

    private TablePosition() {
    }

    static Path file(final Path runDir, final int game, final int turn) {
        return runDir.resolve("positions").resolve("game-" + game).resolve("turn-" + turn + ".txt");
    }

    /** Writes a file for every turn of this game. It only reads: asking the AI anything would change the game. */
    static final class Saver {
        private final Game game;
        private final int number;
        private final long seed;
        private final Path runDir;
        private long nanos;

        Saver(final Game game, final int number, final long seed, final Path runDir) {
            this.game = game;
            this.number = number;
            this.seed = seed;
            this.runDir = runDir;
            game.subscribeToEvents(this);
        }

        @Subscribe
        public void turnBegan(final GameEventTurnBegan event) {
            final long start = System.nanoTime();
            final Path file = file(runDir, number, event.turnNumber());
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, describe(game, seed));
            } catch (final IOException e) {
                throw new UncheckedIOException(e);
            }
            nanos += System.nanoTime() - start;
        }

        long millis() {
            return nanos / 1_000_000;
        }
    }

    static String describe(final Game game, final long seed) {
        final List<Player> players = game.getPlayers();
        final List<String> lines = new ArrayList<>();
        lines.add(OURS + "decks=" + players.stream().map(Player::getName).collect(Collectors.joining(",")));
        lines.add(OURS + "dice=" + seed + "," + MyRandom.callCount());
        lines.add(OURS + "turns=" + players.stream().map(p -> String.valueOf(p.getTurn())).collect(Collectors.joining(",")));
        for (int i = 0; i < players.size(); i++) {
            for (final Card commander : players.get(i).getCommanders()) {
                lines.add(OURS + "cast=" + i + "|" + players.get(i).getCommanderCast(commander) + "|" + commander.getName());
                for (int j = 0; j < players.size(); j++) {
                    if (players.get(j).getCommanderDamage(commander) > 0) {
                        lines.add(OURS + "damage=" + i + "|" + j + "|" + players.get(j).getCommanderDamage(commander) + "|" + commander.getName());
                    }
                }
            }
        }
        lines.add(OURS + "last=" + players.stream().map(TablePosition::lastTurn).collect(Collectors.joining(";")));
        for (final Player p : players) {
            lines.add(OURS + "ids=" + ZONES.stream().flatMap(z -> writtenIn(game, p, z).stream()).map(c -> String.valueOf(c.getId()))
                    .collect(Collectors.joining(",")));
        }
        if (game.getMonarch() != null) {
            lines.add(OURS + "monarch=" + players.indexOf(game.getMonarch()));
        }
        for (final Card c : game.getCardsIn(ZoneType.Battlefield)) {
            int number = 0;
            for (final Trigger t : c.getTriggers()) {
                final SpellAbility ability = t.getOverridingAbility();
                final List<String> modes = ability == null ? null : c.getChosenModes(ability, "ThisGame");
                if (modes != null) {
                    for (final String mode : modes) {
                        lines.add(OURS + "mode=" + c.getId() + "|" + number + "|" + mode);
                    }
                }
                number++;
            }
        }
        missing(game).forEach(m -> lines.add(OURS + "missing=" + m));
        final GameState state = new GameState();
        state.initFromGame(game);
        for (final String line : state.toString().split("\n")) {
            lines.add(line.matches("p\\d+battlefield=.*") ? withRealTokens(line, game) : line);
        }
        return String.join("\n", lines) + "\n";
    }

    /** The zones that Forge writes, in the order in which it makes their cards again. */
    private static final List<ZoneType> ZONES = Stream.of(ZoneType.values()).filter(Set.of(ZoneType.Battlefield, ZoneType.Hand,
            ZoneType.Graveyard, ZoneType.Library, ZoneType.Exile, ZoneType.Command, ZoneType.Sideboard)::contains).toList();

    private static List<Card> writtenIn(final Game game, final Player p, final ZoneType zone) {
        return game.getCardsIncludePhasingIn(zone).stream().filter(c -> c.getZone().getPlayer().equals(p))
                .filter(c -> !(c instanceof DetachedCardEffect) && (c.isToken() || c.getPaperCard() != null)).toList();
    }

    /** What the AI looks at when it judges how much pressure a player is under, and what cards count. */
    private static String lastTurn(final Player p) {
        return Stream.of(p.getLifeLostLastTurn(), p.getSpellsCastLastTurn(), p.getNumDrawnLastTurn(), p.getLandsPlayedMyLastTurn())
                .map(String::valueOf).collect(Collectors.joining(","));
    }

    private static List<String> missing(final Game game) {
        final List<String> result = new ArrayList<>();
        for (final Card c : game.getCardsIn(ZoneType.Battlefield)) {
            if (c.isCloned()) {
                result.add(c.getPaperCard() + " (" + c.getId() + ") is a copy of something");
            }
        }
        for (final Card c : game.getCardsIn(ZoneType.Command)) {
            if (!(c instanceof DetachedCardEffect) && !c.isToken() && c.getPaperCard() == null && !c.getName().equals("The Monarch")) {
                result.add("effect of " + c.getController() + ": " + c.getName());
            }
        }
        if (game.getHasInitiative() != null) {
            result.add("initiative of " + game.getHasInitiative());
        }
        return result;
    }

    /** Forge writes a token as a creature with keywords, without its abilities. Name its script, or the card it is a copy of. */
    private static String withRealTokens(final String line, final Game game) {
        final int at = line.indexOf('=') + 1;
        if (at == line.length()) {
            return line;
        }
        final Player player = game.getPlayers().get(Integer.parseInt(line.substring(1, line.indexOf('b'))));
        final List<Card> tokens = game.getCardsIncludePhasingIn(ZoneType.Battlefield).stream()
                .filter(c -> c.isToken() && c.getZone().getPlayer().equals(player)).collect(Collectors.toList());
        final String[] cards = line.substring(at).split(";");
        int next = 0;
        for (int i = 0; i < cards.length; i++) {
            if (!cards[i].startsWith("t:")) {
                continue;
            }
            final Card token = tokens.get(next++);
            final int rest = cards[i].indexOf('|');
            final String more = rest < 0 ? "" : cards[i].substring(rest);
            if (token.getPaperCard() instanceof PaperToken paper) {
                if (token.isCreature() && (token.getBasePower() != paper.getRules().getIntPower() || token.getBaseToughness() != paper.getRules().getIntToughness())) {
                    continue; // made as an X/X: its size matters more than its abilities
                }
                cards[i] = "T:" + paper.getImageFilename(1).split("\\|")[0] + "|Set:" + paper.getEdition() + more;
            } else if (token.getPaperCard() instanceof PaperCard paper) {
                cards[i] = paper.getName() + "|Set:" + paper.getEdition() + "|IsToken" + more;
            }
        }
        return line.substring(0, at) + String.join(";", cards);
    }

    static List<String> missingIn(final Path file) throws IOException {
        final String start = OURS + "missing=";
        return Files.readAllLines(file).stream().filter(l -> l.startsWith(start)).map(l -> l.substring(start.length())).toList();
    }

    static List<String> decksOf(final Path file) throws IOException {
        return List.of(value(Files.readAllLines(file), OURS + "decks").split(","));
    }

    /** Forge's own loader, without its thread for the window. */
    private static final class Loader extends GameState {
        void load(final Game game) {
            applyGameOnThread(game);
        }
    }

    /** Gives cards the numbers they had: of cards that are worth the same, the AI takes the lowest number. */
    private static final class NumberedGame extends Game {
        private Deque<Integer> ids;
        private int next;

        NumberedGame(final List<RegisteredPlayer> players, final GameRules rules, final Match match) {
            super(players, rules, match);
        }

        void number(final List<String> lines) {
            ids = lines.stream().flatMap(l -> Stream.of(l.split(","))).filter(s -> !s.isEmpty()).map(Integer::valueOf)
                    .collect(Collectors.toCollection(ArrayDeque::new));
            next = ids.stream().max(Integer::compare).orElse(0);
        }

        @Override
        public int nextCardId() {
            if (ids == null) {
                return 1_000_000 + super.nextCardId(); // cards that Forge makes for an empty table
            }
            if (!loadsCard()) {
                return ++next;
            }
            if (ids.isEmpty()) {
                throw new IllegalStateException("More cards than numbers");
            }
            return ids.poll();
        }

        /** Not for what comes along with a card, such as the effect of a commander. */
        private static boolean loadsCard() {
            final List<String> callers = StackWalker.getInstance().walk(frames -> frames.limit(8).map(StackWalker.StackFrame::getMethodName).toList());
            final int loading = callers.indexOf("processCardsForZone");
            return loading > 0 && Set.of("fromPaperCard", "getCard", "makeOneToken").contains(callers.get(loading - 1));
        }
    }

    /** Plays the turn of this file and returns its log. */
    static List<String> play(final Path file, final Map<String, Deck> decks, final TableSetup setup) throws IOException {
        final List<String> lines = Files.readAllLines(file);
        final Map<String, List<String>> ours = new HashMap<>();
        lines.stream().filter(l -> l.startsWith(OURS)).map(l -> l.substring(OURS.length()).split("=", 2))
                .forEach(kv -> ours.computeIfAbsent(kv[0], k -> new ArrayList<>()).add(kv[1]));
        final List<RegisteredPlayer> registered = new ArrayList<>();
        for (final String name : ours.get("decks").get(0).split(",")) {
            registered.add(RegisteredPlayer.forCommander((Deck) decks.get(name).copyTo(name)).setPlayer(setup.aiPlayer(name, registered.size())));
        }
        AiCache.clear();
        final Match match = new Match(setup.rules(), registered, "alex-pod");
        final NumberedGame game = new NumberedGame(registered, match.getRules(), match);
        game.setNoGUIUser();
        game.AI_TIMEOUT = TableSetup.DECISION_SECONDS;
        game.setAge(GameStage.Play);
        final List<Player> players = List.copyOf(game.getPlayers());

        // as Match does before a game: the AI judges its deck once, and attacks more boldly with some
        for (int i = 0; i < players.size(); i++) {
            ((PlayerControllerAi) players.get(i).getController()).setupAutoProfile(registered.get(i).getDeck());
        }

        final int turn = Integer.parseInt(value(lines, "turn"));
        final Player active = players.get(Integer.parseInt(value(lines, "activeplayer").substring(1)));
        final Player before = players.stream().filter(p -> game.getNextPlayerAfter(p).equals(active)).findFirst().orElseThrow();
        game.setStartingPlayer(before);
        game.getPhaseHandler().setupFirstTurn(before, null);
        // The very end of the turn before, so that Forge begins this turn itself: untap, upkeep, draw.
        final List<String> state = new ArrayList<>(lines);
        state.addAll(List.of("turn=" + (turn - 1), "activeplayer=p" + players.indexOf(before), "activephase=CLEANUP"));
        final Loader loader = new Loader();
        loader.parse(state);
        game.number(ours.get("ids"));
        loader.load(game);
        if (!game.ids.isEmpty()) {
            throw new IllegalStateException(file + ": " + game.ids.size() + " cards could not be loaded");
        }
        // Forge puts tokens first; the order decides, for example, which of two equal attackers goes first.
        for (int i = 0; i < players.size(); i++) {
            final List<String> order = List.of(ours.get("ids").get(i).split(","));
            final List<Card> cards = new ArrayList<>(players.get(i).getCardsIn(ZoneType.Battlefield, false));
            cards.sort(Comparator.comparingInt(c -> order.indexOf(String.valueOf(c.getId()))));
            players.get(i).getZone(ZoneType.Battlefield).setCards(cards);
        }

        final String[] turns = ours.get("turns").get(0).split(",");
        for (int i = 0; i < players.size(); i++) {
            while (players.get(i).getTurn() < Integer.parseInt(turns[i])) {
                players.get(i).incrementTurn();
            }
        }
        final String[] last = ours.get("last").get(0).split(";");
        for (int i = 0; i < players.size(); i++) {
            final String[] f = last[i].split(",");
            players.get(i).setLifeLostLastTurn(Integer.parseInt(f[0]));
            players.get(i).setSpellsCastLastTurn(Integer.parseInt(f[1]));
            players.get(i).setNumDrawnLastTurn(Integer.parseInt(f[2]));
            players.get(i).setLandsPlayedMyLastTurn(Integer.parseInt(f[3]));
        }
        for (final String text : ours.getOrDefault("mode", List.of())) {
            final String[] f = text.split("\\|", 3);
            for (final Card c : game.getCardsIn(ZoneType.Battlefield)) {
                if (c.getId() == Integer.parseInt(f[0]) && c.getTriggers().size() > Integer.parseInt(f[1])) {
                    c.addChosenModes(c.getTriggers().get(Integer.parseInt(f[1])).ensureAbility(), f[2], false);
                    c.resetChosenModeTurn();
                }
            }
        }
        if (ours.containsKey("monarch")) {
            game.getAction().becomeMonarch(players.get(Integer.parseInt(ours.get("monarch").get(0))), null);
        }
        // Forge gives a commander to whoever controls it
        for (final Player p : players) {
            for (final Card c : List.copyOf(p.getCommanders())) {
                if (!c.getOwner().equals(p)) {
                    p.removeCommander(c);
                    c.getOwner().addCommander(c);
                    c.getOwner().createCommanderEffect();
                }
            }
        }
        for (final String text : ours.getOrDefault("cast", List.of())) {
            final String[] f = text.split("\\|", 3);
            final Player p = players.get(Integer.parseInt(f[0]));
            for (int n = 0; n < Integer.parseInt(f[1]); n++) {
                p.incCommanderCast(commander(p, f[2]));
            }
        }
        for (final String text : ours.getOrDefault("damage", List.of())) {
            final String[] f = text.split("\\|", 4);
            players.get(Integer.parseInt(f[1])).addCommanderDamage(commander(players.get(Integer.parseInt(f[0])), f[3]), Integer.parseInt(f[2]));
        }

        final String[] dice = ours.get("dice").get(0).split(",");
        final OneTurn one = new OneTurn(game, turn, Long.parseLong(dice[0]), Long.parseLong(dice[1]));
        try {
            game.getPhaseHandler().mainGameLoop();
        } catch (final RuntimeException e) {
            if (one.to < 0) {
                throw e;
            } // else Forge tripped over the game that we stopped
        }
        return one.log();
    }

    /** By the name of any side: King T'Challa may be in play as Black Panther. */
    private static Card commander(final Player p, final String name) {
        return p.getCommanders().stream().filter(c -> c.getName().equals(name) || c.getStates().stream().anyMatch(s -> c.getState(s).getName().equals(name))).findFirst()
                .orElseThrow(() -> new IllegalStateException(p + " has no commander " + name));
    }

    private static String value(final List<String> lines, final String key) {
        return lines.stream().filter(l -> l.startsWith(key + "=")).findFirst().orElseThrow().substring(key.length() + 1);
    }

    /** Hands out the dice of the original game when the turn begins, and stops the game when the next one does. */
    private static final class OneTurn {
        private final Game game;
        private final int turn;
        private final long seed;
        private final long rolled;
        private int from;
        private int to = -1;

        OneTurn(final Game game, final int turn, final long seed, final long rolled) {
            this.game = game;
            this.turn = turn;
            this.seed = seed;
            this.rolled = rolled;
            game.subscribeToEvents(this);
        }

        @Subscribe
        public void turnBegan(final GameEventTurnBegan event) {
            final int size = game.getGameLog().size();
            if (event.turnNumber() == turn) {
                from = size;
                MyRandom.setRandom(new Random(seed));
                for (long i = 0; i < rolled; i++) {
                    MyRandom.getRandom().nextInt();
                }
            } else {
                to = size;
                game.setGameOver(GameEndReason.Draw);
            }
        }

        List<String> log() {
            final List<GameLogEntry> all = new ArrayList<>(game.getGameLog().getAllEntries());
            return all.subList(from, to < 0 ? all.size() : to).stream().map(GameLogEntry::toString).collect(Collectors.toList());
        }
    }
}
