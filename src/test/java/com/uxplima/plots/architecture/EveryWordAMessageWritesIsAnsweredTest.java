package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.text.style.Theme;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A line that writes a word is a line whose sender hands the word over.
 *
 * <p>A message is a sentence with holes in it. {@code plot.unknown-player} writes
 * {@code This server has never seen <name>.} and the caller fills {@code name} in. A caller that fills in
 * something else leaves the hole open, and <b>the player reads the sentence with the hole still in it</b>.
 *
 * <p>That is the whole of the failure this guard exists for, and it is worth saying why it is worse than it
 * looks. The messages with holes in them are the ones that name something: the player who was not found,
 * the plot that was taken, the amount that was short. <b>They are refusals, and the hole is the reason.</b>
 * A staff member who mistypes a name and reads "this server has never seen" with nothing after it has been
 * told the one thing they already knew and not the one thing they asked. The message is grammatical, the
 * console is quiet, no test fails, and it is the operator's own typo they cannot see.
 *
 * <p>It was found on the staff bench, which is the shape of it: three of the four places that send
 * {@code plot.unknown-player} hand over {@code name} and the fourth handed over {@code input}. Nothing
 * reads across four call sites in three files by eye, and there is no reason anybody would: each one is
 * correct on its own page.
 *
 * <p><b>A word is a word even when the theme has one by that name.</b> The theme paints text through the
 * same brackets, so {@code <body>} and {@code <value>} are colours rather than holes and this guard has to
 * let them past. But {@code level} is both: the theme paints with it and {@code plot.level.at} writes the
 * number of the level into it. A guard that dropped every name the theme knows would stop reading that
 * line, and the first sweep written here did exactly that and called a correct caller an offender. So a
 * name the theme knows is a colour <b>only while no sender anywhere answers it</b>, and the moment one
 * does it is a word again.
 */
final class EveryWordAMessageWritesIsAnsweredTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /**
     * A hole in a sentence.
     *
     * <p>Nothing with a colon or a slash in it: {@code <tag:'PLOTS'>} carries its own argument and
     * {@code </body>} closes a colour. Both are the theme's and neither is anybody's to fill.
     */
    private static final Pattern WORD = Pattern.compile("<([a-z][a-z0-9_]*)>");

    /** Where a message is handed to somebody. The three verbs the catalogue offers, and no other. */
    private static final Pattern SEND = Pattern.compile("messages\\.(?:send|sendActionBar|render)\\(");

    /** How a caller hands a word over. Every form uxmLib's {@code Text} offers. */
    private static final Pattern GIVEN =
            Pattern.compile("(?:placeholder|component|unparsed|parsed|number)\\(\\s*\"([a-z0-9_]+)\"");

    /** Which key a call names, which must be exactly one or the call is not one this guard can read. */
    private static final Pattern NAMES_A_KEY = Pattern.compile("Keys\\.([A-Z][A-Z0-9_]*)");

    /** One call to one of the sending verbs, read off one file. */
    private record Site(Path file, int line, Keys key, Set<String> given) {}

    private static List<Path> everySource() throws IOException {
        try (Stream<Path> walking = Files.walk(MAIN)) {
            return walking.filter(file -> file.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }

    /**
     * The text of a call, from its opening bracket to the one that closes it.
     *
     * <p>String literals are stepped over rather than counted. A message key is a path and a placeholder
     * is a name, so a bracket inside a literal is unlikely; a reader that counted one anyway would run to
     * the end of the file and report every later call as part of this one, which is the kind of wrong that
     * looks like a passing test.
     */
    private static String callAt(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '"') {
                index++;
                while (index < code.length() && code.charAt(index) != '"') {
                    index += code.charAt(index) == '\\' ? 2 : 1;
                }
            } else if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("a call beginning at " + open + " is never closed");
    }

    private static Set<String> wordsIn(String text, Pattern pattern) {
        Set<String> found = new TreeSet<>();
        Matcher word = pattern.matcher(text);
        while (word.find()) {
            found.add(word.group(1));
        }
        return found;
    }

    /** Every place this plugin hands a message to somebody, with the words it hands over. */
    private static List<Site> everySite() throws IOException {
        List<Site> sites = new ArrayList<>();
        for (Path file : everySource()) {
            String code = Files.readString(file, StandardCharsets.UTF_8);
            Matcher sending = SEND.matcher(code);
            while (sending.find()) {
                String call = callAt(code, sending.end() - 1);
                Set<String> named = wordsIn(call, NAMES_A_KEY);
                if (named.size() != 1) {
                    // A call that names no key takes one from a variable, and one that names two is a
                    // choice between them. Neither can be read from here, and neither is guessed at.
                    continue;
                }
                sites.add(new Site(
                        file,
                        code.substring(0, sending.start()).split("\n", -1).length,
                        Keys.valueOf(named.iterator().next()),
                        wordsIn(call, GIVEN)));
            }
        }
        return sites;
    }

    /**
     * Whether a name in brackets is a hole somebody has to fill, or a colour.
     *
     * <p>A method rather than a line inside the sweep, so that the rule can be read on its own. The sweep
     * below would pass with this rule wrong in the one direction that costs nothing today: a rule that
     * called every theme name a colour would stop checking {@code <level>}, and no caller is getting that
     * one wrong this morning. So the rule is asked directly, and the sweep and the rule fail separately.
     */
    private static boolean isAWord(Theme theme, String token, Set<String> answeredSomewhere) {
        return !theme.hasColour(token) || answeredSomewhere.contains(token);
    }

    /** Every word this plugin hands over anywhere, which is what tells a hole from a colour. */
    private static Set<String> everythingAnswered(List<Site> sites) {
        Set<String> answered = new HashSet<>();
        for (Site site : sites) {
            answered.addAll(site.given());
        }
        return answered;
    }

    @Test
    @DisplayName("every word a message writes is one its sender hands over")
    void everywordIsAnswered() throws IOException {
        List<Site> sites = everySite();
        Theme theme = Theme.defaults();
        Set<String> answeredSomewhere = everythingAnswered(sites);

        List<String> open = new ArrayList<>();
        for (Site site : sites) {
            for (String word : wordsIn(site.key().defaultTemplate(), WORD)) {
                if (!isAWord(theme, word, answeredSomewhere)) {
                    continue;
                }
                if (!site.given().contains(word)) {
                    open.add(site.file().getFileName() + ":" + site.line() + " sends "
                            + site.key().name() + ", which writes <" + word + ">, and does not hand it over");
                }
            }
        }

        assertThat(open)
                .describedAs("the messages with holes in them are the refusals, and the hole is the"
                        + " reason. The player reads a grammatical sentence that names nothing, no test"
                        + " fails and the console is quiet")
                .isEmpty();
    }

    @Test
    @DisplayName("the sweep above reads the calls it says it reads")
    void thesweepReadsRealCalls() throws IOException {
        List<Site> sites = everySite();

        // Without this the guard above passes by finding nothing. A rename of the catalogue field, a move
        // to a different verb, or a regex that stops matching all leave it green and reading an empty
        // list, which is the way a guard dies without anybody noticing.
        assertThat(sites)
                .describedAs("this plugin sends hundreds of messages, so a sweep that finds a handful has"
                        + " stopped reading rather than stopped finding")
                .hasSizeGreaterThan(300);
        assertThat(sites.stream().map(Site::key).distinct().count())
                .describedAs("and it reaches most of the catalogue rather than one file of it")
                .isGreaterThan(200);
        assertThat(sites)
                .describedAs("a call that hands a word over is the case this guard is about, so at least"
                        + " one has to be in the list or it is only reading calls with nothing to check")
                .anyMatch(site -> !site.given().isEmpty());
    }

    @Test
    @DisplayName("a name the theme paints with is still a word when a sender answers it")
    void athemeNameCanBeAWord() throws IOException {
        Theme theme = Theme.defaults();

        assertThat(theme.hasColour("level"))
                .describedAs("the theme paints with a role called level, which is why the first version of"
                        + " this sweep stopped reading a line that wrote <level>")
                .isTrue();
        // That line no longer writes <level>. An answered role never reached a player: the style pass paints
        // it when the plugin loads, so "This plot is at level , on 40 points" left the number out, and
        // NoValueIsNamedLikeAColourTest now keeps every value off a role's name. The line writes <reached>.
        assertThat(wordsIn(Keys.PLOT_LEVEL_AT.defaultTemplate(), WORD))
                .contains("reached")
                .doesNotContain("level");
        assertThat(everythingAnswered(everySite())).contains("reached").doesNotContain("level", "value");

        // The rule itself, asked directly with a sender that answers level. The sweep must still treat such
        // a name as a hole, so a line that writes it is checked rather than waved through as a colour.
        Set<String> answered = Set.of("level");
        assertThat(isAWord(theme, "level", answered))
                .describedAs("a name the theme knows is a colour only while nobody answers it. Answered,"
                        + " it is a hole again, and a rule that forgets that stops reading a line nobody"
                        + " would notice had stopped being read")
                .isTrue();
        assertThat(isAWord(theme, "body", answered))
                .describedAs("and the other way round holds too, or the rule lets nothing past and every"
                        + " colour in the catalogue becomes an offender")
                .isFalse();
    }
}
