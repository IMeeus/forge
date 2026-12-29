package forge.alexpod;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import forge.ai.AiProfileUtil;

/**
 * How decks are played in a run: a style is a Forge AI profile in alex-pod/styles that lists only what differs from
 * Forge's default. A deck without a style is played by plain Forge.
 */
public final class TableStyles {
    private static final String NONE = "none";
    private static final String PROFILE_PREFIX = "table-";

    private final Map<String, String> styles = new TreeMap<>();

    private TableStyles() {
    }

    /**
     * "none", "all" (every deck its own style from decks.txt), or some of the decks: "cloud,sauron:midrange" plays Cloud
     * in its own style, Sauron as midrange and the others plain.
     */
    static TableStyles parse(final String text, final List<String> decks, final Path styleDir) throws IOException {
        final TableStyles result = new TableStyles();
        if (text.equals(NONE)) {
            return result;
        }
        final Map<String, String> own = ownStyles(styleDir);
        final List<String> asked = text.equals("all") ? decks.stream().filter(own::containsKey).toList() : List.of(text.split(","));
        for (final String s : asked) {
            final String[] f = s.split(":", 2);
            if (!decks.contains(f[0])) {
                throw new IllegalArgumentException("Style for a deck that is not in this run: " + f[0]);
            }
            final String style = f.length == 2 ? f[1] : own.get(f[0]);
            if (style == null) {
                throw new IllegalArgumentException(f[0] + " has no style in " + styleDir.resolve("decks.txt"));
            }
            if (!available(styleDir).contains(style)) {
                throw new IllegalArgumentException("Unknown style " + style + "; there are " + available(styleDir));
            }
            result.styles.put(f[0], style);
        }
        return result;
    }

    static Map<String, String> ownStyles(final Path styleDir) throws IOException {
        return Files.readAllLines(styleDir.resolve("decks.txt")).stream().map(String::trim)
                .filter(l -> !l.isEmpty() && !l.startsWith("#")).map(l -> l.split("=", 2))
                .collect(Collectors.toMap(f -> f[0].trim(), f -> f[1].trim(), (a, b) -> b, TreeMap::new));
    }

    static List<String> available(final Path styleDir) throws IOException {
        try (Stream<Path> files = Files.list(styleDir)) {
            return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".ai"))
                    .map(f -> f.substring(0, f.length() - 3)).sorted().toList();
        }
    }

    /** Makes the styles known to Forge, after its own profiles are loaded. */
    static void load(final Path styleDir) throws IOException {
        for (final String style : available(styleDir)) {
            AiProfileUtil.addProfile(PROFILE_PREFIX + style, TableWorker.AI_PROFILE, new File(styleDir.toFile(), style + ".ai"));
        }
    }

    String profileOf(final String deck) {
        final String style = styles.get(deck);
        return style == null ? TableWorker.AI_PROFILE : PROFILE_PREFIX + style;
    }

    /** What {@link #parse} reads. */
    @Override
    public String toString() {
        return styles.isEmpty() ? NONE
                : styles.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(","));
    }
}
