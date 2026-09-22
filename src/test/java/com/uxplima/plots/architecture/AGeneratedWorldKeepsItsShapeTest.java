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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every part of a world's settled shape is compared, and every part is written down.
 *
 * <p>The shape is what the generator put into chunks. Changing it afterwards moves no block: it moves
 * where this plugin thinks the plots are, so every boundary comes off the walls that mark it, every road
 * lands inside somebody's plot, and every claim in the database names ground that is no longer the ground
 * it named. The refusal is the whole feature, and it is worth exactly as much as its least compared part.
 *
 * <p>So the danger here is not somebody deciding against the rule. It is a hand written list falling
 * behind the record it lists. {@code PlotWorldSpec.Shape} gains a sixth component one afternoon, the
 * comparison keeps comparing five, and a change to the sixth is accepted in silence on a world that is
 * already standing. Nothing else in this repository could see that: the code compiles, the tests pass, and
 * the feature is quietly half of what it says it is.
 *
 * <p>This is the same hole as the overwrite list, which was keyed by file and went blind when a new
 * overwrite appeared in a file that was already on it. The answer is the same: read the record, not the
 * list, and make the record the thing that has to be satisfied.
 *
 * <p>Requirement two: the generator is ours, so the shape a world was made with is the shape it keeps.
 */
final class AGeneratedWorldKeepsItsShapeTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The record that says what the generator wrote. */
    private static final Path SPEC = MAIN.resolve(Path.of("domain", "world", "PlotWorldSpec.java"));

    /** The one reader, the one writer and the one comparison. */
    private static final Path CODEC = MAIN.resolve(Path.of("adapter", "outbound", "world", "ShapeCodec.java"));

    /** The class that decides what a world actually runs on. */
    private static final Path SHAPES = MAIN.resolve(Path.of("adapter", "outbound", "world", "WorldShapes.java"));

    /** The reader that asks it. */
    private static final Path FILES = MAIN.resolve(Path.of("adapter", "outbound", "world", "PlotWorldFiles.java"));

    /** A record component: a type, a space, a name, then a comma or the closing bracket. */
    private static final Pattern COMPONENT = Pattern.compile("(?:[A-Za-z0-9_.<>\\[\\]]+)\\s+([a-zA-Z0-9_]+)\\s*[,)]");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method's body, cut out by counting braces. A whole file answers questions nobody asked. */
    private static String bodyOf(String code, String signature) {
        int at = code.replaceAll("\\s+", "").indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        String tight = code.replaceAll("\\s+", "");
        int open = tight.indexOf('{', at + signature.length());
        int depth = 0;
        for (int index = open; index < tight.length(); index++) {
            char character = tight.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return tight.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    /**
     * The names {@code PlotWorldSpec.Shape} is declared with, read off the record itself.
     *
     * <p>Read rather than listed. A list here would be the very thing this guard exists to stop somebody
     * relying on.
     */
    private static List<String> partsOfTheShape() throws IOException {
        String code = codeOf(SPEC);
        int at = code.indexOf("record Shape(");
        assertThat(at)
                .describedAs("the settled part of a world is no longer a record called Shape, so this guard"
                        + " is reading a record that is not there")
                .isNotNegative();
        int close = code.indexOf(')', at);
        String declared = code.substring(at + "record Shape(".length(), close);
        List<String> names = new ArrayList<>();
        Matcher component = COMPONENT.matcher(declared + ")");
        while (component.find()) {
            names.add(component.group(1));
        }
        assertThat(names)
                .describedAs("a reader that finds no component, or that misses the one part without which"
                        + " none of this matters, would let every test below pass by having nothing to"
                        + " check")
                .isNotEmpty()
                .contains("grid");
        return names;
    }

    @Test
    @DisplayName("every part of the settled shape is compared, so no part can change in silence")
    void everyPartIsCompared() throws IOException {
        String body = bodyOf(codeOf(CODEC), "staticList<String>differences(");
        List<String> uncompared = new ArrayList<>();

        for (String part : partsOfTheShape()) {
            if (!body.contains("was." + part + "()")) {
                uncompared.add(part);
            }
        }

        assertThat(uncompared)
                .describedAs("a part of the shape that nothing compares is a part an operator can change"
                        + " under a world that is already standing, with no line anywhere saying so. The"
                        + " refusal is worth exactly as much as its least compared part")
                .isEmpty();
    }

    @Test
    @DisplayName("every part of the settled shape is written into the world's own record")
    void everyPartIsWrittenDown() throws IOException {
        String body = bodyOf(codeOf(CODEC), "staticvoidwrite(");
        List<String> unwritten = new ArrayList<>();

        for (String part : partsOfTheShape()) {
            if (!body.contains("shape." + part + "()")) {
                unwritten.add(part);
            }
        }

        assertThat(unwritten)
                .describedAs("a part that is compared and never written down is a part that reads as"
                        + " unchanged for ever, which is the same hole with an extra step in front of it")
                .isEmpty();
    }

    @Test
    @DisplayName("one place decides what a world runs on")
    void oneplaceSubstitutesAShape() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(SPEC) || file.equals(SHAPES)) {
                    continue;
                }
                if (codeOf(file).contains("withShape(")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("a second place that swaps a world's shape is a second answer to which shape"
                        + " is true, and the one nobody reads is the one that runs")
                .isEmpty();
    }

    @Test
    @DisplayName("the refusal really happens, so a clean pass is not a plugin that never refuses anything")
    void itreallyRefuses() throws IOException {
        String settling = bodyOf(codeOf(SHAPES), "publicPlotWorldSpecsettle(");

        assertThat(settling)
                .describedAs("if any of these went, the tests above would pass by nothing ever being"
                        + " compared against anything, which is how a guard dies quietly")
                .contains("ShapeCodec.differences(")
                .contains("problems.accept(")
                .contains("withShape(");
        assertThat(codeOf(FILES).replaceAll("\\s+", ""))
                .describedAs("and the reader has to ask. A refusal nothing calls refuses nothing")
                .contains("settling.settle(");
    }
}
