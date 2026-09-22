package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot has four faces an owner may choose the look of, and all four are the same verb.
 *
 * <p>A floor, a wall, a border and the ground under them are one list of materials laid over four shapes.
 * Everything else about them is identical: the same catalogue in the world's file, the same gate, the same
 * plan, the same lane. Written four times they would be four chances to get the gate wrong, and the one
 * that was wrong would be whichever face an operator happened not to sell, which is the one nobody would
 * test.
 *
 * <p>So the list is read off {@code Surface}, and a fifth face added on a Tuesday is demanded on the
 * Tuesday: a command, a set of words, a shape, and a block in the shipped world file. The fourth face
 * arrived a day after this guard did, and the guard failed on it before a line of it was written.
 *
 * <p><b>The shape is the part a compiler cannot hold.</b> The switch over the faces is exhaustive, so a
 * missing arm fails to compile; an arm that builds the wrong shape does not. A wall is the body of the ring
 * and a border is the course on top of it, and the two are one argument apart in the same constructor. That
 * swap would pass every other test here and every test in the plugin: an owner would type
 * {@code /plot wall} and watch the block on top of their wall change.
 */
final class EveryFaceOfAPlotIsOneVerbTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path FACES = MAIN.resolve(Path.of("domain", "world", "Surface.java"));

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotCommand.java"));

    private static final Path ADAPTER = MAIN.resolve(Path.of("adapter", "inbound", "PlotSurfaces.java"));

    private static final Path OPERATIONS = MAIN.resolve(Path.of("adapter", "outbound", "work", "PlotOperations.java"));

    private static final Path KEYS = MAIN.resolve(Path.of("application", "message", "Keys.java"));

    private static final Path WORLD = Path.of("src", "main", "resources", "worlds", "creative.conf");

    /** A constant of the enum: a name in capitals at the start of a line, before a comma or a semicolon. */
    private static final Pattern DECLARED = Pattern.compile("(?m)^\\s{4}([A-Z][A-Z_]*)\\s*[,;]");

    /** The seven things a player reads about one face. */
    private static final String[] WORDS = {"UNKNOWN", "LOCKED", "LAYING", "DONE", "NONE", "ROW", "ROW_LOCKED"};

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces, so a question is asked where it runs. */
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

    /** Every face there is, read off the enum rather than listed here. */
    private static List<String> everyFace() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher declared = DECLARED.matcher(codeOf(FACES));
        while (declared.find()) {
            found.add(declared.group(1));
        }
        assertThat(found)
                .describedAs("a reader that finds no face would let every test below pass by having"
                        + " nothing to demand, which is how a guard dies quietly")
                .contains("FLOOR", "WALL", "BORDER", "GROUND");
        return found;
    }

    private static String typed(String face) {
        return face.toLowerCase(Locale.ROOT);
    }

    @Test
    @DisplayName("every face is a verb a player can type, and a list they can read")
    void everyFaceHasACommand() throws IOException {
        String command = codeOf(COMMAND).replaceAll("\\s+", "");
        List<String> missing = new ArrayList<>();

        for (String face : everyFace()) {
            // The word a player types is the fallback name: a branch an operator can rename carries
            // @FromConfig, and the @Subcommand this used to look for is produced at registration.
            if (!command.contains("fallbackName=\"" + typed(face) + "\"")
                    || !command.contains("fallbackName=\"" + typed(face) + "list\"")
                    || !command.contains("Surface." + face)) {
                missing.add(face);
            }
        }

        assertThat(missing)
                .describedAs("a face the catalogue offers and no command reaches is a block of a world"
                        + " file that an operator writes and nobody can use")
                .isEmpty();
    }

    @Test
    @DisplayName("every face has its own seven words, in its own sentences")
    void everyFaceHasItsOwnWords() throws IOException {
        String keys = codeOf(KEYS);
        String adapter = codeOf(ADAPTER).replaceAll("\\s+", "");
        List<String> missing = new ArrayList<>();

        for (String face : everyFace()) {
            for (String word : WORDS) {
                if (!keys.contains("PLOT_" + face + "_" + word + "(")
                        || !adapter.contains("Keys.PLOT_" + face + "_" + word)) {
                    missing.add(face + "." + word);
                }
            }
        }

        assertThat(missing)
                .describedAs("a sentence per face rather than one sentence with the name dropped into"
                        + " it. A noun substituted into a sentence reads badly in a language that"
                        + " declines them, and Turkish is one of the two this plugin ships")
                .isEmpty();
    }

    @Test
    @DisplayName("every face has a block in the world file an operator copies")
    void everyFaceIsInTheShippedWorld() throws IOException {
        String world = Files.readString(WORLD, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> missing = new ArrayList<>();

        for (String face : everyFace()) {
            if (!Pattern.compile("(?m)^\\s*" + typed(face) + "\\s*\\{")
                    .matcher(world)
                    .find()) {
                missing.add(face);
            }
        }

        assertThat(missing)
                .describedAs("this is the file every world after the first is copied from. A face with"
                        + " no block here is a face most operators never find out they have")
                .isEmpty();
    }

    @Test
    @DisplayName("a wall is the body of the ring and a border is the course on top of it")
    void thetwoRingFacesAreNotTheSameShape() throws IOException {
        String plan = bodyOf(codeOf(OPERATIONS), "BlockPlan plan(").replaceAll("\\s+", "");
        String wall = arm(plan, "caseWALL->");
        String border = arm(plan, "caseBORDER->");

        assertThat(wall.indexOf("pattern"))
                .describedAs("the wall's pattern is the body, which is the first of the two lists. A"
                        + " compiler cannot hold this: the arms are exhaustive, so a missing one fails to"
                        + " build and a swapped one does not")
                .isNotNegative()
                .isLessThan(wall.indexOf("List.of()"));
        assertThat(border.indexOf("List.of()"))
                .describedAs("and the border's is the top, which is the second. Swapped, an owner types"
                        + " /plot wall and watches the block on top of their wall change")
                .isNotNegative()
                .isLessThan(border.indexOf("pattern"));
    }

    @Test
    @DisplayName("the gate names the face, so a floor called brick is not the wall called brick")
    void thegateNamesTheFace() throws IOException {
        String body = bodyOf(codeOf(ADAPTER), "boolean mayLay(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("one namespace for all three would sell an operator's gold floor and hand"
                        + " over the gold wall with it, and they would find out from a customer")
                .contains("surface.kind()")
                .contains("owning.mayUse(");

        // And the call is not the answer. Asking the face for its namespace proves nothing if the face
        // hands the same one back for all three, and that break passes every assertion above.
        assertThat(bodyOf(codeOf(FACES), "String kind()"))
                .describedAs("a namespace written as a word here is one namespace wearing three names,"
                        + " and nothing at the call site would look wrong")
                .doesNotContain("\"");
    }

    @Test
    @DisplayName("the face says whether it can bury a build, and nothing else gets a say")
    void thefaceDecidesWhoPhotographs() throws IOException {
        String decides = bodyOf(codeOf(FACES), "boolean canBuryABuild()");
        String lay = bodyOf(codeOf(ADAPTER), "void lay(").replaceAll("\\s+", "");

        assertThat(decides)
                .describedAs("three of the four write one course of the shell the generator laid and"
                        + " nothing is standing in those. The ground is the body a plot has been"
                        + " hollowed out of, so a basement is inside it")
                .contains("GROUND");
        assertThat(lay)
                .describedAs("and the adapter must not name a face. A fifth face that can bury a build"
                        + " would be added to the enum, and an adapter holding its own list would go on"
                        + " photographing the old one")
                .doesNotContain("Surface.");
        assertThat(lay.indexOf("surface.canBuryABuild()"))
                .describedAs("asked before the picture, because the picture is what it decides")
                .isNotNegative()
                .isLessThan(lay.indexOf("photograph.thenRun("));
    }

    /** One arm of the switch, up to the next one or the end. */
    private static String arm(String plan, String opening) {
        int at = plan.indexOf(opening);
        assertThat(at)
                .describedAs(
                        "there is no '%s' arm any more, so this guard is reading something that is" + " not there",
                        opening)
                .isNotNegative();
        int next = plan.indexOf("case", at + opening.length());
        return next < 0 ? plan.substring(at) : plan.substring(at, next);
    }
}
