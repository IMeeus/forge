package forge.alexpod;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import forge.ai.CardBehavior;
import forge.ai.DeckBehavior;
import forge.ai.LobbyPlayerAi;
import forge.ai.TableBehavior;
import forge.game.GameRules;
import forge.game.GameType;
import forge.player.GamePlayerUtil;

/**
 * The rules of a game and how its AI players play: one place for the simulator ({@link TableWorker}) and for games in
 * Forge's own window ({@link TablePlay}), so that what is seen there is what the simulator does.
 */
record TableSetup(TableBehavior table, TableStyles styles, Set<String> deckBehaviors, boolean cardBehavior) {
    /**
     * How long the AI may think about one decision. Forge allows 5 seconds and then plays whatever it has, often nothing,
     * so on a big board the AI would play worse, and differently depending on how busy the computer is.
     */
    static final int DECISION_SECONDS = 60;

    /** Everything we taught the AI. Load the styles first, see {@link TableStyles#load}. */
    static TableSetup tuned(final Path podDir) throws IOException {
        final List<String> decks = TablePool.allDecks(podDir);
        return new TableSetup(TableBehavior.parse("all"), TableStyles.parse("all", decks, podDir.resolve("styles")),
                Set.of(TableRunner.behaviorsOf("all", decks).split(",")), true);
    }

    GameRules rules() {
        final GameRules rules = new GameRules(GameType.Commander);
        rules.setAppliedVariants(EnumSet.of(GameType.Commander));
        rules.setGamesPerMatch(1);
        rules.setWarnAboutAICards(false); // deck and card behavior play those cards
        rules.setFreeMulligans(table.has(TableBehavior.Rule.MULLIGAN));
        return rules;
    }

    LobbyPlayerAi aiPlayer(final String deck, final int seat) {
        final LobbyPlayerAi player = (LobbyPlayerAi) GamePlayerUtil.createAiPlayer(deck, seat, 0, null, styles.profileOf(deck));
        player.setTableBehavior(table);
        renewBehavior(player);
        return player;
    }

    /** Deck and card behavior remember things about the game, so every game needs new ones. */
    void renewBehavior(final LobbyPlayerAi player) {
        player.setCardBehavior(cardBehavior ? new CardBehavior() : null);
        player.setDeckBehavior(deckBehaviors.contains(player.getName()) ? DeckBehavior.create(player.getName()) : null);
    }
}
