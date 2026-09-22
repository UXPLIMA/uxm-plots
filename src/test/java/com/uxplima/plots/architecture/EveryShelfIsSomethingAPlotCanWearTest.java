package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    /**
     * Every shelf requirement seventy one names, by the word the window filters on.
     *
     * <p>The faces are read off the enum below. These are the other three, and they are written here
     * because each is a kind in its own file rather than a member of a type: a disc and an ambience are
     * entries of {@code personality.conf}, a sign theme is a block of {@code hologram.conf}, and a badge
     * is a word in {@code tags.conf}.
     */
    private static final List<String> THEOTHERS = List.of("music", "ambience", "hologram", "tag");

    @Test
    @DisplayName("the window has a button for every shelf, or the shelf is one nobody can reach")
    void thewindowReachesEveryShelf() throws IOException {
        String menu = Files.readString(MENU, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> unreachable = new ArrayList<>();

        // The four faces and the four that are not faces. Reading only the faces is how two of
        // requirement seventy one's seven shelves were sold and had no button: the sign themes and the
        // badges were both reachable by command and by nothing a player clicks.
        for (String face : everyFace()) {
            if (!menu.contains("kind=" + face)) {
                unreachable.add(face);
            }
        }
        for (String shelf : THEOTHERS) {
            if (!menu.contains("kind=" + shelf)) {
                unreachable.add(shelf);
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

    @Test
    @DisplayName("the seventh shelf is worn, which is a sign drawn in the theme its owner picked")
    void thesignWearsTheThemeItsOwnerPicked() throws IOException {
        String signs = codeOf(MAIN.resolve(Path.of("adapter", "inbound", "PlotSigns.java")));

        // Hologram themes are the seventh of requirement seventy one's kinds and the one that is not a
        // face of a plot or a thing sent to a player. Sold and never worn is the shape this guard is
        // named after: an entry an operator prices, a player buys and a sign that goes on looking exactly
        // as it did.
        assertThat(signs)
                .describedAs("a theme a plot cannot wear is a shelf selling nothing, and nothing anywhere"
                        + " would say so: the purchase is recorded, the menu ticks it, and the sign is"
                        + " the same sign")
                .contains("file.appearanceOf(themeOn(id))");
        assertThat(signs)
                .describedAs("and the theme is the plot's own choice rather than anything the sign works"
                        + " out for itself")
                .contains("plot.personality().chosenHologram()");
    }

    @Test
    @DisplayName("every catalogue requirement eighty four names is a file that ships")
    void everycatalogueIsAFile() throws IOException {
        // Requirement eighty four names seven and CONTRACT.md section twenty draws the line they are on:
        // a catalogue is what a server has, and a server is not this plugin. Each of the seven is a block
        // an operator opens and edits, and none of them is a list in Java.
        Map<String, String> named = new LinkedHashMap<>();
        named.put("tags", "catalogues/tags.conf:tags = [");
        named.put("floor patterns", "worlds/creative.conf:  floor {");
        named.put("borders", "worlds/creative.conf:  border {");
        named.put("walls", "worlds/creative.conf:  wall {");
        named.put("discs", "catalogues/personality.conf:music {");
        named.put("ambiences", "catalogues/personality.conf:ambience {");
        named.put("hologram themes", "catalogues/personality.conf:hologram {");

        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> one : named.entrySet()) {
            String[] where = one.getValue().split(":", 2);
            String file =
                    Files.readString(Path.of("src", "main", "resources").resolve(where[0]), StandardCharsets.UTF_8);
            if (!file.contains(where[1])) {
                missing.add(one.getKey() + " is not a block in " + where[0]);
            }
        }

        assertThat(missing)
                .describedAs("a catalogue that moved into Java is a catalogue an operator cannot change,"
                        + " and the seventh of these did not exist at all until the shop had a shelf with"
                        + " nothing on it")
                .isEmpty();

        // And the hologram themes themselves, which are the one catalogue split over two files: a theme
        // is six numbers and a catalogue entry is one name, so the numbers sit beside the appearance they
        // are read against and the entry names them.
        assertThat(Files.readString(Path.of("src", "main", "resources", "hologram.conf"), StandardCharsets.UTF_8))
                .describedAs("putting the six in the shop's file would be a second grammar in a file whose"
                        + " whole shape is word, icon, price")
                .contains("themes {");
    }

    @Test
    @DisplayName("a tag badge asks the same gate every other shelf asks, so a bought one is worn")
    void theseventhShelfIsABadge() throws IOException {
        String tagging = codeOf(Path.of(
                "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command", "PlotCommand.java"));
        int at = tagging.indexOf("public void tag(");
        assertThat(at).describedAs("there is no tag verb any more").isNotNegative();
        String verb = tagging.substring(at, tagging.indexOf("public void tags(", at));

        // The last of requirement seventy one's seven, and the one that could be sold and not worn.
        // A tag asked hasPermission directly, so an operator could price one, the till would take the
        // money, the unlock would be written, and the word would still be refused. Nothing would say so:
        // the shop worked, the payment worked, and the badge was the only thing that did not arrive.
        assertThat(verb)
                .describedAs("the tag verb asks the node itself instead of the one gate. Every other"
                        + " shelf goes through mayUse, which reads the node, the level and the purchase.")
                .contains("mayUse")
                .doesNotContain("hasPermission");
        assertThat(verb)
                .describedAs("a badge is sold under the kind the unlock store speaks, which is the one"
                        + " the catalogue names")
                .contains("TagCatalogue.KIND");

        // Allowing it is not offering it. The till sells whatever kind the file names, so a shelf with
        // no block in the shipped file is a shelf an operator has to guess the name of, and the first
        // break of this case took the block out and nothing went red.
        assertThat(Files.readString(SHOP, StandardCharsets.UTF_8))
                .describedAs("the shipped shop never names the tag shelf, so the seventh of requirement"
                        + " seventy one's seven exists in our source and nowhere an operator looks")
                .containsPattern("(?m)^tag \\{");
    }
}
