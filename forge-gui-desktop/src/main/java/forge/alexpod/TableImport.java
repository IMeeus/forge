package forge.alexpod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import forge.StaticData;
import forge.card.CardRules;
import forge.deck.DeckUrlLoader;
import forge.item.PaperCard;

/**
 * Saves a fixed copy of a Commander deck from an Archidekt link (or another site Forge can read), so that later changes
 * on the site don't change old results; alex-pod/import.sh starts it.
 */
public final class TableImport {
    private static final Pattern CARD = Pattern.compile("(\\d+) (.+?)(?: \\[[^\\]]*\\](?: \\S+)?)?");

    /** A list as read from a site: how many of each card, and what Forge doesn't know. */
    record DeckList(Map<String, Integer> commanders, Map<String, Integer> main, List<String> unknown, List<String> badForAi,
                    List<CardRules> cards) {
        int size() {
            return commanders.values().stream().mapToInt(i -> i).sum() + main.values().stream().mapToInt(i -> i).sum();
        }

        String toDck(final String name) {
            final StringBuilder sb = new StringBuilder("[metadata]\nName=" + name + "\n[Commander]\n");
            commanders.forEach((card, n) -> sb.append(n).append(' ').append(card).append('\n'));
            sb.append("[Main]\n");
            main.forEach((card, n) -> sb.append(n).append(' ').append(card).append('\n'));
            return sb.toString();
        }
    }

    private TableImport() {
    }

    public static void main(final String[] args) throws Exception {
        if (args.length < 2 || !args[1].matches("[a-z0-9][a-z0-9-]*")) {
            throw new IllegalArgumentException("Usage: import.sh LINK NAME [replace]   (NAME: small letters, digits, dashes)");
        }
        final Path file = Path.of(System.getProperty("alexpod.dir"), "decks", args[1] + ".dck");
        if (Files.exists(file) && !(args.length > 2 && args[2].equals("replace"))) {
            throw new IllegalArgumentException(file + " exists; add 'replace' to overwrite it, and don't mix old and new results");
        }
        TableWorker.initialize();
        final DeckList deck = read(DeckUrlLoader.loadImportText(args[0]));
        System.out.println();
        final List<String> problems = problems(deck);
        if (!problems.isEmpty()) {
            problems.forEach(p -> System.out.println("PROBLEM: " + p));
            System.out.println("Nothing saved.");
            System.exit(1);
        }
        Files.writeString(file, deck.toDck(args[1]));
        TableWorker.loadDeck(file.getParent().toFile(), args[1]);
        System.out.println("Saved " + file);
        System.out.println(summary(deck));
        System.exit(0);
    }

    static DeckList read(final String importText) {
        final DeckList deck = new DeckList(new TreeMap<>(), new TreeMap<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        String section = "";
        for (final String line : importText.split("\n")) {
            final Matcher m = CARD.matcher(line.trim());
            if (!m.matches()) {
                section = line.trim();
                continue;
            }
            if (section.equals("Sideboard")) {
                continue;
            }
            final PaperCard card = find(m.group(2));
            if (card == null) {
                deck.unknown.add(m.group(2));
                continue;
            }
            final int count = Integer.parseInt(m.group(1));
            (section.equals("Commander") ? deck.commanders : deck.main).merge(card.getName(), count, Integer::sum);
            for (int i = 0; i < count; i++) {
                deck.cards.add(card.getRules());
            }
            if (card.getRules().getAiHints().getRemAIDecks()) {
                deck.badForAi.add(card.getName());
            }
        }
        return deck;
    }

    private static PaperCard find(final String name) {
        final PaperCard card = StaticData.instance().getCommonCards().getCard(name);
        return card != null || !name.contains(" // ") ? card
                : StaticData.instance().getCommonCards().getCard(name.substring(0, name.indexOf(" // ")));
    }

    static List<String> problems(final DeckList deck) {
        final List<String> problems = new ArrayList<>();
        if (!deck.unknown.isEmpty()) {
            problems.add("Forge doesn't have " + String.join("; ", deck.unknown));
        }
        if (deck.commanders.isEmpty()) {
            problems.add("no card is marked as commander");
        }
        if (deck.unknown.isEmpty() && deck.size() != 100) {
            problems.add("the deck has " + deck.size() + " cards instead of 100");
        }
        return problems;
    }

    static String summary(final DeckList deck) {
        final List<CardRules> spells = deck.cards.stream().filter(c -> !c.getType().isLand()).toList();
        final StringBuilder sb = new StringBuilder();
        sb.append("Commander: ").append(String.join(" + ", deck.commanders.keySet())).append('\n');
        sb.append(String.format(Locale.ROOT, "%d lands, %d creatures, %d instants and sorceries, average mana value %.1f%n",
                deck.cards.size() - spells.size(), spells.stream().filter(c -> c.getType().isCreature()).count(),
                spells.stream().filter(c -> c.getType().isInstant() || c.getType().isSorcery()).count(),
                spells.stream().mapToInt(c -> c.getManaCost().getCMC()).average().orElse(0)));
        sb.append(deck.badForAi.isEmpty() ? "No cards that Forge's AI is known to play badly." : "Played badly by Forge's AI: "
                + String.join("; ", deck.badForAi));
        sb.append("\nNext: add the deck to a pool in alex-pod/pools, and give it a style in alex-pod/styles/decks.txt.");
        return sb.toString();
    }
}
