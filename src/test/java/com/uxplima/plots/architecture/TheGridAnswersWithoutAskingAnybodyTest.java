package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Which plot a block is in is arithmetic, and the arithmetic works west of nothing.
 *
 * <p>Requirement six: the grid id is the identity and never changes, and the arithmetic answers "which
 * plot is this" without a query, and answers road when the block lands between plots.
 *
 * <p><b>Without a query is the half that decides whether this plugin can be run at all.</b> Sixteen places
 * ask the grid, and the ones that matter are on the protection layer: every block broken, every block
 * placed, every right click, every piston, every liquid flow. A grid that read a store to answer would put
 * a lookup on every block event on the server, and the plugin would work perfectly in a test and fall over
 * on the first build night.
 *
 * <p><b>West of nothing is the other half, and it is the bug every competitor in this market has shipped.</b>
 * Java's {@code /} rounds towards zero and its {@code %} keeps the sign of the left side, so at
 * {@code -1 / 100} and {@code -1 % 100} the plot one step west of the origin comes out as plot zero with a
 * negative offset. Two different squares answer as the same plot: build on one and the other changes,
 * claim one and you own both. Nothing is wrong east of spawn, which is where everybody tests.
 *
 * <p>So the floor functions are the feature and not a style choice, and a reader who tidies them into
 * operators is making the map wrong on one side only.
 */
final class TheGridAnswersWithoutAskingAnybodyTest {

    private static final Path GRID =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "domain", "PlotGrid.java");

    /**
     * Division or remainder written with an operator, which is the shape that breaks west of the origin.
     *
     * <p>A closing bracket counts as a left side. Asking only for a word there was the first version, and
     * it missed {@code (blockX - originX) / cellSize()}, which is exactly how somebody would write the
     * change: the subtraction has to be bracketed, so the operator never follows a bare word.
     */
    private static final Pattern AN_OPERATOR = Pattern.compile("([\\w)])\\s*([/%])\\s*([\\w(])");

    /** What a lookup would have to name to happen at all. */
    private static final List<String> ASKS_SOMEBODY =
            List.of("Repository", "plots.", "find(", "database", "Database", "Optional<Plot>");

    /**
     * The file without its comments, its package line or its imports.
     *
     * <p>The package is dropped because this plugin lives under {@code com.uxplima.plots}, so a sweep for
     * the word "plots." found the package statement of the very file it was reading and reported the grid
     * for asking a store it has never heard of.
     */
    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("(?m)^(?:package|import) [^;]*;", "");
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

    @Test
    @DisplayName("the grid asks nobody anything")
    void thegridAsksNobody() throws IOException {
        String code = codeOf(GRID);
        List<String> asking = new ArrayList<>();

        for (String what : ASKS_SOMEBODY) {
            if (code.contains(what)) {
                asking.add("the grid names " + what);
            }
        }

        assertThat(asking)
                .describedAs("sixteen places ask the grid and the ones that matter are on the protection"
                        + " layer, so a lookup here is a lookup on every block event on the server")
                .isEmpty();
    }

    @Test
    @DisplayName("which plot a block is in is floor arithmetic, so it is right west of the origin too")
    void thearithmeticFloors() throws IOException {
        String finding = bodyOf(codeOf(GRID), "public Optional<PlotCoordinates> plotAt(int blockX, int blockZ)")
                .replaceAll("\\s+", "");

        assertThat(finding)
                .describedAs("Java's division rounds towards zero, so one step west of the origin answers"
                        + " as plot zero: two squares reading as one plot, and nothing wrong east of"
                        + " spawn where everybody tests")
                .contains("Math.floorMod(blockX-originX,cellSize())")
                .contains("Math.floorMod(blockZ-originZ,cellSize())")
                .contains("Math.floorDiv(blockX-originX,cellSize())")
                .contains("Math.floorDiv(blockZ-originZ,cellSize())");
    }

    @Test
    @DisplayName("nothing in the grid divides a coordinate with an operator")
    void nocoordinateIsDividedByHand() throws IOException {
        String code = codeOf(GRID);
        List<String> byHand = new ArrayList<>();

        Matcher operator = AN_OPERATOR.matcher(code);
        while (operator.find()) {
            // A size divided by two is a middle, which is the one honest use: it is a length and not a
            // place, so it has no sign to get wrong.
            // A size divided by two is a middle, which is the one honest use here: it is a length and not
            // a place, so it has no sign to get wrong. Read from the words before the operator rather than
            // from the character the pattern captured, which is one letter of the name and says nothing.
            int from = Math.max(0, operator.start() - 24);
            String before = code.substring(from, operator.start() + 1);
            if (before.endsWith("plotSize") && "2".equals(operator.group(3))) {
                continue;
            }
            byHand.add(operator.group(1) + " " + operator.group(2) + " " + operator.group(3));
        }

        assertThat(byHand)
                .describedAs("the floor functions are the feature and not a style choice, and tidying them"
                        + " into operators makes the map wrong on one side only")
                .isEmpty();
    }

    @Test
    @DisplayName("a block between plots is a road rather than a plot with a strange offset")
    void betweenPlotsIsARoad() throws IOException {
        String finding = bodyOf(codeOf(GRID), "public Optional<PlotCoordinates> plotAt(int blockX, int blockZ)")
                .replaceAll("\\s+", "");

        // The offset past the plot's own width is the road. Answered as empty rather than as a plot,
        // because a road that read as a plot would be a road somebody owns.
        assertThat(finding)
                .describedAs("a road is nobody's, and it has to answer as nobody's before any owner is" + " looked up")
                .contains("if(offsetX>=plotSize||offsetZ>=plotSize){returnOptional.empty();}");
    }
}
