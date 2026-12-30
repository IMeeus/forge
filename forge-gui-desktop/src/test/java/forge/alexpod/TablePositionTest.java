package forge.alexpod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

import org.testng.Assert;
import org.testng.annotations.Test;

import com.google.common.eventbus.Subscribe;

import forge.ai.PodAITest;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.GameEndReason;
import forge.game.GameLogEntry;
import forge.game.Match;
import forge.game.card.Card;
import forge.game.event.GameEventTurnBegan;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.zone.ZoneType;
import forge.util.MyRandom;

public class TablePositionTest extends PodAITest {
    private static final Path POD = Path.of(System.getProperty("alexpod.dir"));
    private static final int TURNS = 12;

    /** Remembers where each turn begins in the log and stops after some turns. */
    private static final class Turns {
        private final Game game;
        private final Map<Integer, Integer> starts = new HashMap<>();

        Turns(final Game game) {
            this.game = game;
        }

        @Subscribe
        public void turnBegan(final GameEventTurnBegan event) {
            starts.put(event.turnNumber(), game.getGameLog().size());
            if (event.turnNumber() > TURNS) {
                game.setGameOver(GameEndReason.Draw);
            }
        }

        List<String> log(final int turn) {
            return game.getGameLog().getAllEntries().subList(starts.get(turn), starts.get(turn + 1)).stream()
                    .map(GameLogEntry::toString).collect(Collectors.toList());
        }
    }

    @Test
    public void aLoadedTurnIsPlayedAsInTheGame() throws Exception {
        TableStyles.load(POD.resolve("styles"));
        final TableSetup setup = TableSetup.tuned(POD);
        final Map<String, Deck> decks = new HashMap<>();
        final List<RegisteredPlayer> players = new ArrayList<>();
        for (final String name : List.of("jace", "ozai", "thanos", "dina")) {
            decks.put(name, TableWorker.loadDeck(POD.resolve("decks").toFile(), name));
            players.add(RegisteredPlayer.forCommander((Deck) decks.get(name).copyTo(name)).setPlayer(setup.aiPlayer(name, players.size())));
        }
        final Path run = Files.createTempDirectory("positions");
        MyRandom.setRandom(new Random(107));
        final Match match = new Match(setup.rules(), players, "test");
        final Game game = match.createGame();
        game.setNoGUIUser();
        new TablePosition.Saver(game, 1, 107, run);
        final Turns turns = new Turns(game);
        game.subscribeToEvents(turns);
        try {
            match.startGame(game);
        } catch (final RuntimeException e) {
            Assert.assertTrue(turns.starts.containsKey(TURNS + 1), "the game stopped by itself: " + e);
        }

        for (int turn = 2; turn <= TURNS; turn++) {
            Assert.assertEquals(PodPositions.play(TablePosition.file(run, 1, turn)), turns.log(turn), "turn " + turn);
        }
    }

    /** Thanos controls Ozai here. His tax and damage still belong to ozai, who also gets his own turn. */
    @Test
    public void aCommanderThatSomeoneElseControlsStaysItsOwners() throws Exception {
        final List<String> log = PodPositions.play(Path.of("src/test/resources/forge/alexpod/stolen-commander.txt"));
        Assert.assertTrue(log.get(0).contains("Turn 40 (ozai)"), log.get(0));
    }

    @Test
    public void whatForgeLeavesOutIsWritten() {
        final Game game = initAndCreateGame();
        final Player me = game.getPlayers().get(1);
        final Player other = game.getPlayers().get(0);
        final Card commander = addCard("Isamaru, Hound of Konda", me);
        me.addCommander(commander);
        me.incCommanderCast(commander);
        me.incCommanderCast(commander);
        other.addCommanderDamage(commander, 4);
        other.setLifeLostLastTurn(3);
        addToken("c_a_treasure_sac", me);
        game.getAction().becomeMonarch(me, null);
        game.getPhaseHandler().devModeSet(PhaseType.UNTAP, me);

        final String text = TablePosition.describe(game, 5);
        Assert.assertTrue(text.contains("# dice=5," + MyRandom.callCount()), text);
        Assert.assertTrue(text.contains("# cast=1|2|Isamaru, Hound of Konda"), text);
        Assert.assertTrue(text.contains("# damage=1|0|4|Isamaru, Hound of Konda"), text);
        Assert.assertTrue(text.contains("# last=3,"), text);
        Assert.assertTrue(text.contains("# monarch=1"), text);
        // with its script, so that it can still be sacrificed for mana
        Assert.assertTrue(text.contains("T:c_a_treasure_sac|"), text);
        Assert.assertFalse(text.contains("# missing="), text);
        Assert.assertTrue(me.getCardsIn(ZoneType.Battlefield).contains(commander));
    }
}
