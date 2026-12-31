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
        final boolean replace = args.length > 0 && args[args.length - 1].equals("replace");
        final int count = args.length - (replace ? 1 : 0);
        if (count < 2 || count % 2 != 0) {
            throw new IllegalArgumentException("Usage: import.sh LINK NAME [LINK NAME ...] [replace]");
        }
        final Path folder = Path.of(System.getProperty("alexpod.dir"), "decks");
        for (int i = 1; i < count; i += 2) {
            if (!args[i].matches("[a-z0-9][a-z0-9-]*")) {
                throw new IllegalArgumentException(args[i] + " is not a name: use small letters, digits and dashes");
            }
            if (!replace && Files.exists(folder.resolve(args[i] + ".dck"))) {
                throw new IllegalArgumentException(args[i] + " exists; add 'replace' to overwrite it, and don't mix old and new results");
            }
        }
        TableWorker.initialize();
        boolean allSaved = true;
        for (int i = 0; i < count; i += 2) {
            allSaved &= save(args[i], args[i + 1], folder);
        }
        System.exit(allSaved ? 0 : 1);
    }

    /** Says what the link leads to, so that a wrong link stands out, and saves the deck when nothing is wrong with it. */
    private static boolean save(final String link, final String name, final Path folder) {
        System.out.println("\n== " + name + ": " + link);
        try {
            final var remote = DeckUrlLoader.fetch(link);
            final DeckList deck = read(remote.importText());
            System.out.println("Name on " + remote.providerName() + ": " + remote.name());
            final List<String> problems = problems(deck);
            if (!problems.isEmpty()) {
                problems.forEach(p -> System.out.println("PROBLEM: " + p));
                System.out.println("Not saved.");
                return false;
            }
            Files.writeString(folder.resolve(name + ".dck"), deck.toDck(name));
            TableWorker.loadDeck(folder.toFile(), name);
            System.out.println(summary(deck));
            System.out.println("Saved decks/" + name + ".dck");
            return true;
        } catch (final Exception e) {
            System.out.println("PROBLEM: " + e);
            System.out.println("Not saved.");
            return false;
        }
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
        return sb.toString();
    }
}
