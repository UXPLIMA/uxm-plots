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
 * Every board is built, and every board reaches all three of the places a board goes.
 *
 * <p>The three are a window, a command and a placeholder, and they are three because a board is read in
 * three different situations. A placeholder puts one line on a scoreboard, which is where somebody sees it
 * without asking. A command writes it into chat, which is what an operator copies into a message. A window
 * holds the whole of it and a click on a line goes there, which is the only one a player can browse.
 *
 * <p>The way this rots is not a board that nobody built. It is a board that was added to the list and only
 * plumbed into two of the three, and the one it misses is invisible: a window with five buttons and six
 * boards looks finished, and the missing board is only missing to whoever went looking for it.
 *
 * <p>So the list is read off {@code BoardKind} rather than written here. A board added to the enum is a
 * board this test starts demanding, on the afternoon it is added, with nothing to remember.
 *
 * <p>Requirement eighty six: five boards at least, every one of them built.
 *
 * <p>Requirement eighty seven is the clause after it: each board reaches three places, a menu, a hologram
 * an operator plants anywhere and a player clicks to be taken there, and placeholders. It used to say
 * here that this file proved only the menu, which was true, so the other two are held now as well.
 *
 * <p>They are held differently, and the difference is the point. The window has a button per board and
 * has to, because a button is a slot and a word an operator wrote. <b>The other two places must have no
 * list of boards at all.</b> A hologram is planted by naming a board in a file and a placeholder is asked
 * for by name, so both of them read the enum, and a board added on a Tuesday is plantable and readable on
 * the Tuesday. The day one of them grows a switch over the six is the day the seventh reaches two places
 * out of three, and the one it misses is invisible.
 */
final class EveryBoardReachesEveryPlaceTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path KINDS = MAIN.resolve(Path.of("domain", "board", "BoardKind.java"));

    /** Where every board is worked out. */
    private static final Path BUILDER = MAIN.resolve(Path.of("application", "Leaderboards.java"));

    /** The window, which is the third place and the one this plugin was missing. */
    private static final Path WINDOW = Path.of("src", "main", "resources", "menus", "board.conf");

    /** Where a board an operator planted is read out of their file. */
    private static final Path POSTS = MAIN.resolve(Path.of("adapter", "outbound", "BoardPosts.java"));

    /** Where a planted board is hung in the world and answers a click. */
    private static final Path SIGNS = MAIN.resolve(Path.of("adapter", "inbound", "BoardSigns.java"));

    /** Where a board is asked for by name, which is the third place. */
    private static final Path PLACEHOLDERS = MAIN.resolve(Path.of("adapter", "outbound", "PlotPlaceholders.java"));

    /** A constant of the enum: a name in capitals at the start of a line, before a comma or a semicolon. */
    private static final Pattern DECLARED = Pattern.compile("(?m)^\\s{4}([A-Z][A-Z_]*)\\s*[,;]");

    /**
     * One named block of a catalogue, cut out by counting braces.
     *
     * <p>Search the smallest thing that can hold the answer. A whole catalogue holds every word this
     * plugin has, so asking whether it contains one is asking almost nothing.
     */
    private static String blockOf(String catalogue, String opening) {
        int at = catalogue.indexOf(opening);
        assertThat(at)
                .describedAs(
                        "the catalogue has no block opening with '%s' any more, so this guard is reading a"
                                + " block that is not there. There are two board blocks in this file, the"
                                + " chat lines and the window's, which is why the window's is reached"
                                + " through the menu block rather than looked for on its own",
                        opening.strip())
                .isNotNegative();
        int open = catalogue.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < catalogue.length(); index++) {
            char character = catalogue.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return catalogue.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the block opening with " + opening.strip() + " has no closing brace");
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /**
     * Every board there is, read off the enum.
     *
     * <p>Read and not listed. A list here would be right on the day somebody wrote it and silently short
     * on the day somebody added the seventh board, which is the only day it matters.
     */
    private static List<String> everyBoard() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher declared = DECLARED.matcher(codeOf(KINDS));
        while (declared.find()) {
            found.add(declared.group(1));
        }
        assertThat(found)
                .describedAs("a reader that finds no board would let every test below pass by having"
                        + " nothing to demand, which is how a guard dies quietly")
                .contains("RATING", "TRENDING", "VISITS", "TIPS", "HONOURS");
        return found;
    }

    @Test
    @DisplayName("every board is actually built")
    void everyBoardIsBuilt() throws IOException {
        String code = codeOf(BUILDER);
        List<String> unbuilt = new ArrayList<>();

        for (String board : everyBoard()) {
            if (!code.contains("BoardKind." + board)) {
                unbuilt.add(board);
            }
        }

        assertThat(unbuilt)
                .describedAs("a board in the list that nothing fills is a board every reader gets an empty"
                        + " answer from, and the answer looks the same as a server where nobody has earned"
                        + " a place on it yet")
                .isEmpty();
    }

    @Test
    @DisplayName("every board has a button in the window")
    void everyBoardHasAButton() throws IOException {
        String window = Files.readString(WINDOW, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> missing = new ArrayList<>();

        for (String board : everyBoard()) {
            if (!window.contains("board=" + board.toLowerCase(java.util.Locale.ROOT))) {
                missing.add(board);
            }
        }

        assertThat(missing)
                .describedAs("a window with five buttons and six boards looks finished. The board it"
                        + " misses is only missing to whoever went looking for it")
                .isEmpty();
    }

    @Test
    @DisplayName("every board has a word in both languages")
    void everyBoardHasAWord() throws IOException {
        List<String> missing = new ArrayList<>();

        for (Path catalogue : List.of(
                Path.of("src", "main", "resources", "messages", "messages_en.conf"),
                Path.of("src", "main", "resources", "messages", "messages_tr.conf"))) {
            // The window's own block and not the whole catalogue. A board called "guestbook" would find
            // its own name in the guestbook window's block and pass while having no word of its own,
            // which is what this test did until a break went looking for it.
            String words =
                    blockOf(blockOf(Files.readString(catalogue, StandardCharsets.UTF_8), "\nmenu {"), "\n  board {");
            for (String board : everyBoard()) {
                // A block with a title, which is what the button's tile draws. This asked for a line of the
                // board's name, which is a word nothing drew: the tile reads the block's title, and a flat line
                // there left all six buttons printing their key paths while this passed.
                if (!Pattern.compile(
                                "(?m)^\\s*" + board.toLowerCase(java.util.Locale.ROOT) + "\\s*\\{[^}]*\\btitle\\s*=")
                        .matcher(words)
                        .find()) {
                    missing.add(catalogue.getFileName() + ": " + board);
                }
            }
        }

        assertThat(missing)
                .describedAs("a button with no word on it draws the characters of its own key, in every"
                        + " language at once")
                .isEmpty();
    }

    @Test
    @DisplayName("the window really reads the boards, so a clean pass is not a window full of empty buttons")
    void thewindowReallyReadsThem() throws IOException {
        String menu = codeOf(MAIN.resolve(Path.of("adapter", "inbound", "gui", "BoardMenu.java")));

        assertThat(menu)
                .describedAs("if this went, the buttons would still be there and every one of them would"
                        + " open on nothing")
                .contains("boards.top(")
                .contains("travel.goToPlot(");
        assertThat(Files.readString(WINDOW, StandardCharsets.UTF_8))
                .describedAs("and the window draws the list the code fills")
                .contains("source = \"plots:board\"");
    }

    @Test
    @DisplayName("a board is planted by naming it, and the planting knows no board by name")
    void everyboardCanBePlanted() throws IOException {
        String posts = codeOf(POSTS);

        // The second place. An operator writes a board's name in their file and this reads it off the
        // enum, so the seventh board is plantable on the afternoon somebody adds it.
        assertThat(posts)
                .describedAs("a planted board is a board named in a file, so the name has to be read"
                        + " rather than looked up on a list somebody keeps in Java")
                .contains("BoardKind.parse(");
        for (String kind : everyBoard()) {
            assertThat(posts)
                    .describedAs(
                            "naming %s here would be a list of boards, and a list is how the next"
                                    + " one reaches two places out of three",
                            kind)
                    .doesNotContain("BoardKind." + kind);
        }
    }

    @Test
    @DisplayName("a planted line is clicked to be taken there, to the build it was drawn with")
    void aplantedLineTakesYouThere() throws IOException {
        String signs = codeOf(SIGNS);

        // Requirement eighty seven asks for a hologram a player clicks to be taken there, so a board on a
        // wall that only reads is two thirds of it. The plot is held on the line rather than looked up at
        // click time: a board is rebuilt on a timer, and looking it up again sends somebody to a build
        // they never saw.
        assertThat(signs)
                .describedAs("a line has to answer a click and the click has to go somewhere")
                .contains("interactions.clickable(")
                .contains("line.clicked(click.player())");
        for (String kind : everyBoard()) {
            assertThat(signs)
                    .describedAs(
                            "and hanging one knows no board by name either, or %s would be the one"
                                    + " that hangs and the seventh the one that does not",
                            kind)
                    .doesNotContain("BoardKind." + kind);
        }
    }

    @Test
    @DisplayName("a board is asked for by name in a placeholder, and that reads the enum too")
    void everyboardHasAPlaceholder() throws IOException {
        String placeholders = codeOf(PLACEHOLDERS);

        // The third place, and the one somebody sees without asking for it: a line on a scoreboard.
        assertThat(placeholders)
                .describedAs("a placeholder is a name somebody typed into another plugin's file, so it is"
                        + " read off the enum rather than matched against a list")
                .contains("BoardKind.parse(");
        assertThat(placeholders)
                .describedAs("and each line answers the three things a board row has")
                .contains("case \"name\"")
                .contains("case \"value\"")
                .contains("case \"plot\"");
        for (String kind : everyBoard()) {
            assertThat(placeholders)
                    .describedAs("naming %s here is the list again, in the place nobody looks at", kind)
                    .doesNotContain("BoardKind." + kind);
        }
    }

    @Test
    @DisplayName("the placeholder table an operator reads names every board they can ask for")
    void thePlaceholderTableNamesEveryBoard() throws IOException {
        String written = Files.readString(PLACEHOLDERS, StandardCharsets.UTF_8);
        int from = written.indexOf("{@code <board>} is");
        int to = written.indexOf("{@code <place>}", from);
        assertThat(from).describedAs("the sentence that lists the boards").isNotNegative();
        String sentence = written.substring(from, to).replaceAll("\\s*\\*\\s*", " ");

        // The placeholder reads the enum, so a board the table leaves out still answers. Nobody asks for it,
        // though, because the table is where an operator learns what they may write: honours was missing here.
        for (String kind : everyBoard()) {
            assertThat(sentence)
                    .describedAs("the table should name %s", kind)
                    .contains(kind.toLowerCase(java.util.Locale.ROOT));
        }
    }
}
