package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * All four things that raise a level reach the arithmetic that works one out.
 *
 * <p>Requirement seventy four: votes, visits, tips and contest places raise a plot's level, and the curve
 * is the operator's.
 *
 * <p>This guard exists because of how it was found. Requirement seventy four was about to be claimed on
 * {@code NothingAnOwnerDoesRaisesALevelTest}, which proves that every source of points has a weight in the
 * shipped file and that every weight is a source. <b>Dropping tips out of the sum left that guard green.</b>
 * Weights and sources agreeing with each other says nothing about whether the sum reads them.
 *
 * <p>And a dropped source is invisible. Nothing throws, no level goes negative, no file fails to load:
 * levels simply come out lower than they should, for ever, and the only person who could tell is an
 * operator who worked out by hand what a plot ought to be scoring. A server would read it as a curve that
 * needs tuning and turn the weights up.
 *
 * <p>Each of the four is asked of its own store, which is the other half. A level counted from one map
 * read four times would be four names for the same number.
 */
final class AllFourSourcesReachTheLevelTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path LEVELS = MAIN.resolve(Path.of("application", "PlotLevels.java"));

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

    /** The weights file, wherever it sits, because it is small and moves with the domain. */
    private static Path weightsFile() throws IOException {
        try (Stream<Path> walking = Files.walk(MAIN)) {
            return walking.filter(path -> path.getFileName().toString().equals("LevelWeights.java"))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("the weights moved and this guard has not"));
        }
    }

    @Test
    @DisplayName("every one of the four reaches the sum that makes a level")
    void allfourAreAddedUp() throws IOException {
        String adding = bodyOf(codeOf(weightsFile()), "public long pointsFor(int votes, int visitors, long tipped")
                .replaceAll("\\s+", "");
        List<String> missing = new ArrayList<>();

        for (String source : List.of("of(VOTE)*votes", "of(VISIT)*visitors", "of(TIP)*", "of(CONTEST_PLACE)")) {
            if (!adding.contains(source)) {
                missing.add(source + " is weighted in the shipped file and never added up");
            }
        }

        assertThat(missing)
                .describedAs("a dropped source throws nothing and loads nothing wrong: levels simply come"
                        + " out lower for ever, and the operator reads it as a curve that needs tuning")
                .isEmpty();
    }

    @Test
    @DisplayName("each of the four is asked of its own store")
    void eachcomesFromItsOwnStore() throws IOException {
        String counting =
                bodyOf(codeOf(LEVELS), "public long pointsOf(PlotId plot)").replaceAll("\\s+", "");

        // A level counted from one map read four times would be four names for the same number, and the
        // operator's four weights would be one weight wearing four hats.
        assertThat(counting)
                .describedAs("the ratings, the visits, the tips and the results are four stores and four" + " reads")
                .contains("ratings.of(plot).size()")
                .contains("visits.visitorsOf(plot)")
                .contains("tipped(plot)")
                .contains("placesOf(plot)");
    }

    @Test
    @DisplayName("a contest place is worth more the higher it is")
    void ahigherPlaceIsWorthMore() throws IOException {
        String adding = bodyOf(codeOf(weightsFile()), "public long pointsFor(int votes, int visitors, long tipped")
                .replaceAll("\\s+", "");

        // Divided by the place rather than counted flat, so first beats second beats third. Flat, a
        // contest with forty entrants would hand the same points to the winner and to the last one in.
        assertThat(adding)
                .describedAs("a place that counted the same however high it was would make turning up the"
                        + " whole of what a contest is worth")
                .contains("total+=of(CONTEST_PLACE)/place;")
                .contains("if(place>=1){");
    }

    @Test
    @DisplayName("the curve that turns points into a level is the operator's")
    void thecurveIsTheOperators() throws IOException {
        String working =
                bodyOf(codeOf(LEVELS), "public PlotLevel of(PlotId plot)").replaceAll("\\s+", "");

        assertThat(working)
                .describedAs("no hardcoded value an operator would want to change, and a level curve is"
                        + " the first thing any server changes")
                .contains("PlotLevel.of(pointsOf(plot),curve.get())");
    }
}
