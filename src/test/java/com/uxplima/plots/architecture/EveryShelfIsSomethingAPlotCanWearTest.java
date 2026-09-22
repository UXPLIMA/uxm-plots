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
 * The shop sells every kind of thing a plot can wear, and nothing it cannot.
 *
 * <p>Requirement seventy one names seven: discs, ambiences, borders, floors, walls, hologram themes and tag
 * badges. The shop sold two of them, because it was written against an enum of four personality kinds and
 * knew that enum by name. <b>The other four faces already had a gate that reads the unlock store, and no
 * way for an unlock of those kinds to ever exist.</b> A player could be granted a floor by a permission
 * node and never by a purchase, and the branch that asked about the purchase could not be reached.
 *
 * <p>That is the dead path this plugin keeps growing, in its quietest form yet: not a switch nothing reads
 * and not an operation nothing calls, but <b>a question asked of an answer nothing can produce.</b> Every
 * test passed. The code was correct. It simply had nothing to be correct about.
 *
 * <p>So the till stopped knowing what it sells. A kind is a word, an offer is a row, and the unlock store
 * has always spoken in exactly those two. Adding an eighth kind is a block in a file.
 *
 * <p>The other half is the one the doctor watches at runtime and this one watches in the shipped files: a
 * price list and the thing it prices live in two files on purpose, so a name that does not match is money
 * taken for an unlock nothing will ever read. Nobody finds that from inside the game. The row is drawn, the
 * wallet takes the money, the unlock is written, and the floor is still not on the list.
 */
final class EveryShelfIsSomethingAPlotCanWearTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path TILL = MAIN.resolve(Path.of("adapter", "inbound", "Shop.java"));

    private static final Path WINDOW = MAIN.resolve(Path.of("adapter", "inbound", "gui", "ShopMenu.java"));

    private static final Path FACES = MAIN.resolve(Path.of("domain", "world", "Surface.java"));

    private static final Path SHOP = Path.of("src", "main", "resources", "catalogues", "shop.conf");

    private static final Path WORLD = Path.of("src", "main", "resources", "worlds", "creative.conf");

    private static final Path MENU = Path.of("src", "main", "resources", "menus", "shop.conf");

    /** A constant of the enum: a name in capitals at the start of a line, before a comma or a semicolon. */
    private static final Pattern DECLARED = Pattern.compile("(?m)^\\s{4}([A-Z][A-Z_]*)\\s*[,;]");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One named block of a file, cut out by counting braces, so a search happens where the answer is. */
    private static String blockOf(String text, String opening) {
        int at = text.indexOf(opening);
        assertThat(at)
                .describedAs(
                        "there is no block opening with '%s' any more, so this guard is reading"
                                + " something that is not there",
                        opening.strip())
                .isNotNegative();
        int open = text.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return text.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the block opening with " + opening.strip() + " has no closing brace");
    }

    /** The four faces of a plot, read off the enum rather than listed here. */
    private static List<String> everyFace() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher declared = DECLARED.matcher(codeOf(FACES));
        while (declared.find()) {
            found.add(declared.group(1).toLowerCase(Locale.ROOT));
        }
        assertThat(found)
                .describedAs(
                        "a reader that finds no face would let every test below pass by having" + " nothing to demand")
                .contains("floor", "wall", "border", "ground");
        return found;
    }

    @Test
    @DisplayName("the till knows no kinds: it sells words")
    void thetillKnowsNoKinds() throws IOException {
        String code = codeOf(TILL);

        assertThat(code)
                .describedAs("written against an enum, the shop can only ever sell what that enum lists,"
                        + " and the four faces had a gate nothing could ever satisfy")
                .doesNotContain("Kind")
                .doesNotContain("Surface")
                .contains("Shelves");
    }

    @Test
    @DisplayName("the shipped shop offers every face of a plot")
    void everyFaceIsOnSale() throws IOException {
        String shop = Files.readString(SHOP, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> unsold = new ArrayList<>();

        for (String face : everyFace()) {
            if (!Pattern.compile("(?m)^" + face + "\\s*\\{").matcher(shop).find()) {
                unsold.add(face);
            }
        }

        assertThat(unsold)
                .describedAs("a face an operator cannot sell is a face they can only grant, and the whole"
                        + " reason this slice exists is that granting was the only half that worked")
                .isEmpty();
    }

    @Test
    @DisplayName("everything the shipped shop sells is something the shipped world offers")
    void everyShippedOfferIsWearable() throws IOException {
        String patterns = blockOf(Files.readString(WORLD, StandardCharsets.UTF_8), "\npatterns {");
        String shop = Files.readString(SHOP, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> stray = new ArrayList<>();

        for (String face : everyFace()) {
            Matcher offered = Pattern.compile("(?m)^\\s{2}([a-z0-9][a-z0-9-]*)\\s*\\{")
                    .matcher(blockOf(shop, "\n" + face + " {"));
            while (offered.find()) {
                if (!blockOf(patterns, "\n  " + face + " {").contains(offered.group(1))) {
                    stray.add(face + " '" + offered.group(1) + "'");
                }
            }
        }

        assertThat(stray)
                .describedAs("the row is drawn, the wallet takes the money, the unlock is written, and the"
                        + " floor is still not on the list when they type the command. It looks to them"
                        + " like the purchase failed and it did not")
                .isEmpty();
    }

    @Test
    @DisplayName("the window has a button for every face, or the shelf is one nobody can reach")
    void thewindowReachesEveryFace() throws IOException {
        String menu = Files.readString(MENU, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> unreachable = new ArrayList<>();

        for (String face : everyFace()) {
            if (!menu.contains("kind=" + face)) {
                unreachable.add(face);
            }
        }

        assertThat(unreachable)
                .describedAs("a shelf the window cannot show is a shelf only somebody who read the"
                        + " configuration knows is there")
                .isEmpty();
    }

    @Test
    @DisplayName("the use button refuses a thing that does not go on a plot from a window")
    void theuseButtonRefusesWhatItCannotApply() throws IOException {
        String body = codeOf(WINDOW).replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a floor is laid with its own verb over the ground it belongs to. A button"
                        + " that pretended otherwise would report a change nothing made, which is the"
                        + " worst of the three answers it could give")
                .contains("Kind.parse(row.kind())")
                .contains("Keys.SHOP_USED_ELSEWHERE");
    }
}
