package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A rating is a number and how many people said it, and this plugin never ships one without the other.
 *
 * <p>Requirement thirty seven, in its own words: the average is always shown beside the count, because a
 * single five is not a rank. It is a sentence about arithmetic that is really a sentence about a market.
 * A plot with one five star vote and a plot with two hundred votes averaging 4.6 read identically when the
 * count is left off, and the first one is at the top of the gallery.
 *
 * <p>That is not a hypothetical about strangers. It is the cheapest way to game any server that ranks
 * builds: one friend, one vote, one afternoon on the front page. Every defence this plugin has against
 * rating fraud, and there are several, is worth nothing if the number a player reads hides how thin it is.
 *
 * <p><b>The count is what makes an average honest, so it travels with it.</b> Every line this plugin ships
 * that writes an average writes the count beside it, and the one exception is a line that cannot be seen
 * on its own: a per category average is only ever sent after the overall line, which carries the count for
 * all of them. Repeating it on each category would be noise rather than honesty.
 *
 * <p>The ordering is therefore part of the rule and not a detail of the method. Sent the other way round,
 * a reader sees four numbers with no count and then the count, which is the failure this guard is about
 * with an extra line underneath it.
 */
final class AnAverageNeverStandsWithoutItsCountTest {

    private static final Path SHIPPED = Path.of("src", "main", "resources");

    private static final Path REPLIES = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command", "PlotReplies.java");

    /** How a line writes an average, in a catalogue and in a file of tokens. */
    private static final List<String> WRITES_AN_AVERAGE = List.of("<average>", "%plot_rating%");

    /** How the same line writes how many people said it. */
    private static final List<String> WRITES_A_COUNT = List.of("<votes>", "%plot_votes%");

    /**
     * The lines allowed to write an average alone, and why.
     *
     * <p>One, and it is not an oversight. A per category average is sent only after the overall line,
     * which carries the count for every category under it, and a count repeated on each one would be four
     * copies of the same fact. The ordering that makes that true is asked about below, so this exception
     * cannot survive somebody reversing it.
     */
    private static final Set<String> MAY_STAND_ALONE = Set.of("rating-part");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "there is no method matching '%s' any more, so this guard is reading"
                                + " something that is not there",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    /** Every shipped line that writes an average, with the file and line it is on. */
    private record Line(String file, int number, String text) {}

    private static List<Line> everyAverage() throws IOException {
        List<Line> found = new ArrayList<>();
        try (Stream<Path> walking = Files.walk(SHIPPED)) {
            for (Path file : walking.filter(Files::isRegularFile).sorted().toList()) {
                int number = 0;
                for (String line :
                        Files.readString(file, StandardCharsets.UTF_8).split("\n", -1)) {
                    number++;
                    if (line.strip().startsWith("#")) {
                        continue;
                    }
                    if (WRITES_AN_AVERAGE.stream().anyMatch(line::contains)) {
                        found.add(new Line(file.getFileName().toString(), number, line.strip()));
                    }
                }
            }
        }
        return found;
    }

    @Test
    @DisplayName("every shipped line that writes an average writes the count beside it")
    void everyaverageCarriesItsCount() throws IOException {
        List<String> bare = new ArrayList<>();

        for (Line line : everyAverage()) {
            if (WRITES_A_COUNT.stream().anyMatch(line.text()::contains)) {
                continue;
            }
            if (MAY_STAND_ALONE.stream().anyMatch(allowed -> line.text().startsWith(allowed))) {
                continue;
            }
            bare.add(line.file() + ":" + line.number() + " writes an average and not how many said it");
        }

        assertThat(bare)
                .describedAs("one five star vote and two hundred votes averaging 4.6 read identically"
                        + " without the count, and the first one is at the top of the gallery")
                .isEmpty();
    }

    @Test
    @DisplayName("a per category average is only ever sent under the line that carries the count")
    void thepartsComeSecond() throws IOException {
        String sending = bodyOf(codeOf(REPLIES), "private void sendScore(Player player, PlotScore score)")
                .replaceAll("\\s+", "");

        assertThat(sending.indexOf("Keys.PLOT_INFO_RATING,"))
                .describedAs("sent the other way round, a reader sees four numbers with no count and then"
                        + " the count, which is this guard's failure with a line underneath it")
                .isNotNegative()
                .isLessThan(sending.indexOf("Keys.PLOT_INFO_RATING_PART,"));
        assertThat(sending.indexOf("Keys.PLOT_INFO_UNRATED"))
                .describedAs("and a plot nobody has rated says so instead, or it reads as a zero out of"
                        + " five, which is a rank nobody gave it")
                .isNotNegative()
                .isLessThan(sending.indexOf("Keys.PLOT_INFO_RATING,"));
    }

    @Test
    @DisplayName("the line excused here is one that still exists")
    void theexceptionIsReal() throws IOException {
        List<Line> averages = everyAverage();
        List<String> stale = new ArrayList<>();

        for (String allowed : MAY_STAND_ALONE) {
            if (averages.stream().noneMatch(line -> line.text().startsWith(allowed))) {
                stale.add(allowed + " is excused here and no shipped line writes it");
            }
        }

        // An excuse outliving the line it excused is an excuse nobody can see is spent, and the next line
        // to be added quietly inherits the reader's trust in the list.
        assertThat(stale)
                .describedAs("the exception is one line with one reason, and it has to keep being true")
                .isEmpty();
        assertThat(MAY_STAND_ALONE)
                .describedAs("one of them, and a second is a conversation rather than an edit")
                .hasSize(1);
    }

    @Test
    @DisplayName("the sweep above reads the shipped files it says it reads")
    void thesweepReadsTheFiles() throws IOException {
        List<Line> averages = everyAverage();

        // Without this the guard passes by finding nothing, which a rename of the token would do quietly.
        assertThat(averages)
                .describedAs("this plugin writes a rating into a hologram and into both catalogues, so a"
                        + " sweep that finds one has stopped reading")
                .hasSizeGreaterThan(3);
        assertThat(averages.stream().map(Line::file).distinct())
                // The sign over a plot names its rating line from the catalogue, @plot.sign.rating, so the line
                // the sign draws is the one both catalogues carry and this sweep reads there.
                .describedAs("and every language answers this, not just the one somebody reads")
                .contains("messages_en.conf", "messages_tr.conf");
    }
}
