package forge.alexpod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * A deck pool: decks that play against each other, and only against each other. It is a file in alex-pod/pools with the
 * name of one deck per line; a deck can be in several pools.
 */
record TablePool(String name, List<String> decks) {
    static TablePool read(final Path podDir, final String name) throws IOException {
        final List<String> pools = allPools(podDir);
        if (name == null || !pools.contains(name)) {
            throw new IllegalArgumentException((name == null ? "Give the run a pool=..." : "Unknown pool " + name)
                    + "; there are " + String.join(", ", pools));
        }
        final List<String> decks = Files.readAllLines(podDir.resolve("pools").resolve(name + ".txt")).stream().map(String::trim)
                .filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
        final List<String> known = allDecks(podDir);
        for (final String deck : decks) {
            if (!known.contains(deck)) {
                throw new IllegalArgumentException("Pool " + name + " has a deck that is not in decks/: " + deck);
            }
        }
        return new TablePool(name, decks);
    }

    /** The whole pool, or the asked decks of it: "cloud,sauron,terra,teval". */
    List<String> choose(final String asked) {
        if (asked == null) {
            return decks;
        }
        final List<String> chosen = List.of(asked.split(","));
        for (final String deck : chosen) {
            if (!decks.contains(deck)) {
                throw new IllegalArgumentException(deck + " is not in pool " + name + "; it has " + String.join(", ", decks));
            }
        }
        return chosen;
    }

    /** Every deck there is, whatever pool it is in. */
    static List<String> allDecks(final Path podDir) throws IOException {
        return names(podDir, "decks", ".dck");
    }

    static List<String> allPools(final Path podDir) throws IOException {
        return names(podDir, "pools", ".txt");
    }

    private static List<String> names(final Path podDir, final String folder, final String extension) throws IOException {
        try (Stream<Path> files = Files.list(podDir.resolve(folder))) {
            return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(extension))
                    .map(f -> f.substring(0, f.length() - extension.length())).sorted().toList();
        }
    }
}
