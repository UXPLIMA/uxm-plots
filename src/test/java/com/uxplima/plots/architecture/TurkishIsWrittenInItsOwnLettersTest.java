package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Fails when the Turkish file is written without its own letters.
 *
 * <p>It was, all of it. Every line a Turkish player read said "alindi" for alındı, "uyeler" for üyeler and "kimse
 * bir sey soylememis" for kimse bir şey söylememiş: nine hundred lines typed on a keyboard with no Turkish
 * letters. Every test passed, because a key was present in both languages and nothing asked what the words
 * were. A booted server and a player set to Turkish showed it in one command.
 *
 * <p>Two checks, because each misses what the other sees. A file folded whole has no pair of spellings to
 * compare, so most of its longer lines must carry a Turkish letter. A single folded line in a good file passes
 * that count, so no word may appear both with its letters and without them.
 */
final class TurkishIsWrittenInItsOwnLettersTest {

    private static final Path FILE = Path.of("src", "main", "resources", "messages", "messages_tr.conf");

    private static final Pattern VALUE = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern MARKUP = Pattern.compile("<[^>]*>|%[^%\\s]*%");
    private static final Pattern WORD = Pattern.compile("[A-Za-zçğıöşüÇĞİÖŞÜâ]+");
    private static final Pattern TURKISH_LETTER = Pattern.compile("[çğıöşüÇĞİÖŞÜ]");
    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    /** Two different words that differ only by a letter, each right where it stands. */
    private static final Map<String, String> BOTH_ARE_WORDS = Map.of("şu", "şu an is now, and su akışı is water flow");

    /** A line this long with no Turkish letter at all is rare in Turkish, and a folded file is all of them. */
    private static final int LONG = 5;

    private static final double MOST = 0.8;

    @Test
    @DisplayName("most longer Turkish lines carry a Turkish letter")
    void mostLinesCarryALetter() throws IOException {
        List<String> values = values(Files.readString(FILE, StandardCharsets.UTF_8));
        long longer =
                values.stream().filter(value -> words(value).size() >= LONG).count();
        long lettered = values.stream()
                .filter(value -> words(value).size() >= LONG)
                .filter(value -> TURKISH_LETTER.matcher(value).find())
                .count();

        assertThat(longer).isPositive();
        assertThat((double) lettered / longer)
                .describedAs(
                        "%d of %d lines of %d words or more carry a Turkish letter. A file typed without"
                                + " them reads as broken Turkish to every player who picked it",
                        lettered, longer, LONG)
                .isGreaterThanOrEqualTo(MOST);
    }

    @Test
    @DisplayName("no word is spelt both with its Turkish letters and without them")
    void noWordHasAFoldedTwin() throws IOException {
        assertThat(twins(Files.readString(FILE, StandardCharsets.UTF_8)))
                .describedAs("the folded spelling is the one to fix. A pair that are really two words goes in"
                        + " BOTH_ARE_WORDS with what each one means")
                .isEmpty();
    }

    @Test
    @DisplayName("the twin scan sees one folded word in a good file, and never reads markup")
    void theScansCanSeeOne() {
        String good = "a = \"<body>Bu plot artık senin, değil mi?\"\nb = \"<body>Bu değil.\"";
        String oneFolded = good + "\nc = \"<body>Bu degil.\"";

        assertThat(twins(good)).isEmpty();
        assertThat(twins(oneFolded)).containsExactly("değil");
        assertThat(values("a = \"<tag:'PLOTS'> <body>Bu plot artik senin, %x% degil\""))
                .singleElement()
                .asString()
                .doesNotContain("PLOTS", "%x%");
    }

    /** Every value's plain text: markup and placeholders out, comments and keys never read. */
    private static List<String> values(String file) {
        List<String> found = new ArrayList<>();
        for (String line : file.split("\n", -1)) {
            if (line.stripLeading().startsWith("#")) {
                continue;
            }
            Matcher value = VALUE.matcher(line);
            while (value.find()) {
                found.add(MARKUP.matcher(value.group(1)).replaceAll(" "));
            }
        }
        return found;
    }

    private static List<String> words(String value) {
        List<String> found = new ArrayList<>();
        Matcher word = WORD.matcher(value);
        while (word.find()) {
            found.add(word.group().toLowerCase(TURKISH));
        }
        return found;
    }

    /** Every lettered word whose folded spelling is also in the file. */
    private static Set<String> twins(String file) {
        Set<String> words = new HashSet<>();
        values(file).forEach(value -> words.addAll(words(value)));
        Set<String> twins = new TreeSet<>();
        for (String word : words) {
            if (TURKISH_LETTER.matcher(word).find()
                    && !BOTH_ARE_WORDS.containsKey(word)
                    && words.contains(folded(word))) {
                twins.add(word);
            }
        }
        return twins;
    }

    private static String folded(String word) {
        StringBuilder out = new StringBuilder(word.length());
        for (int at = 0; at < word.length(); at++) {
            char letter = word.charAt(at);
            out.append(
                    switch (letter) {
                        case 'ç' -> 'c';
                        case 'ğ' -> 'g';
                        case 'ı' -> 'i';
                        case 'ö' -> 'o';
                        case 'ş' -> 's';
                        case 'ü' -> 'u';
                        default -> letter;
                    });
        }
        return out.toString();
    }
}
