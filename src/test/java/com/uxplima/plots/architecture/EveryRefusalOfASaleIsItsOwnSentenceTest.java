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

import com.uxplima.plots.application.message.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A purchase that is refused says which refusal it was.
 *
 * <p>Buying a plot can be refused three ways and two of them are not about the plot. Nobody is selling it;
 * or somebody is and the server cannot use the money the price is written in; or somebody is and the money
 * lives inside a player who is not logged in. All three used to send {@code plot.sale.not-for-sale}, which
 * reads <b>This plot is not for sale</b>, and in two of the three that sentence is false: <b>the plot is
 * for sale and the sign is up.</b>
 *
 * <p>What the lie costs is not the buyer's feelings. It is that the buyer walks away and the operator
 * never hears the sentence that names their own mistake. The complaint that reaches them is "this plot
 * will not sell", which points at the sign, the price and the seller: the three things that are right. The
 * currency branch at least wrote a line to the console. <b>The offline branch wrote nothing at all</b>, so
 * a server whose economy pays only online players refused every purchase of every plot whose seller had
 * logged off, silently, forever.
 *
 * <p>The tip path in this same plugin asks those two questions and answers them separately:
 * {@code plot.tip.not-ready} and {@code plot.tip.owner-away} both exist and both name the currency. So this
 * was never a thing nobody had thought of. One path got it right and the other collapsed three answers
 * into one, and no test read the two paths together.
 *
 * <p>The rule is the one this guard holds: <b>a branch that refuses gets a key nothing else in the method
 * uses.</b> Distinctness is what makes a refusal diagnosable, and collapsing is the cheapest thing a
 * writer can do at the moment they add the third branch.
 */
final class EveryRefusalOfASaleIsItsOwnSentenceTest {

    private static final Path SALES = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command", "PlotSales.java");

    private static final Pattern NAMES_A_KEY = Pattern.compile("Keys\\.([A-Z][A-Z0-9_]*)");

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

    /** Every key a method names, in the order it names them, duplicates kept. */
    private static List<String> keysNamedIn(String body) {
        List<String> named = new ArrayList<>();
        Matcher key = NAMES_A_KEY.matcher(body);
        while (key.find()) {
            named.add(key.group(1));
        }
        return named;
    }

    /**
     * A purchase, which is two methods and one thing happening.
     *
     * <p>{@code buy} asks the questions and {@code handOver} moves the money, and reading only the first
     * is how the fourth refusal survived this guard's own first draft: the seller who could not be paid is
     * refused in the second method, and it said the plot was not for sale like the other three. One
     * purchase, so one list of sentences.
     */
    private static List<String> everyRefusalOfAPurchase(String code) {
        List<String> named = new ArrayList<>(keysNamedIn(bodyOf(code, "public void buy(Player buyer")));
        named.addAll(keysNamedIn(bodyOf(code, "private void handOver(Player buyer")));
        return named;
    }

    @Test
    @DisplayName("no two refusals of a purchase share a sentence")
    void norefusalIsSaidTwice() throws IOException {
        List<String> named = everyRefusalOfAPurchase(codeOf(SALES));

        assertThat(named)
                .describedAs("a purchase this plugin will not make has to say which of the three it was."
                        + " Collapsed, the buyer walks away and the operator hears a complaint about the"
                        + " sign, the price and the seller: the three things that are right")
                .hasSizeGreaterThan(5)
                .doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("the plot's own sentence is said once in the whole of a purchase")
    void theplotsSentenceIsSaidOnce() throws IOException {
        List<String> named = everyRefusalOfAPurchase(codeOf(SALES));

        // Counted across both methods rather than inside one. Read a method at a time, the second use of
        // it looks like the only use of it, which is exactly what the fourth one did: it sat in handOver,
        // alone on its page, saying the sign was down about a plot whose sign was up.
        assertThat(named.stream().filter("PLOT_SALE_NOT_FOR_SALE"::equals).count())
                .describedAs("there is one question about the plot, asked once, before anything else. Every"
                        + " other refusal is about the server or the seller and owns a sentence of its own")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("the sentence that says nobody is selling runs before anybody asks about the money")
    void thesignIsReadFirst() throws IOException {
        String body = bodyOf(codeOf(SALES), "public void buy(Player buyer").replaceAll("\\s+", "");

        // The last one rather than the first. Read from the front this passed a break that put the plot's
        // sentence back on the currency branch: the honest use of it is still there, first, and the check
        // never reached the second. A guard that asks where a thing starts cannot see a second one.
        assertThat(body.lastIndexOf("Keys.PLOT_SALE_NOT_FOR_SALE"))
                .describedAs("there is one refusal that is about the plot and it is the first question"
                        + " asked. Any later use of it is a refusal about the server wearing the plot's"
                        + " sentence, which is the defect this guard exists for")
                .isNotNegative()
                .isLessThan(body.indexOf("currencies.find("));
    }

    @Test
    @DisplayName("a refusal about the money names the money")
    void themoneyIsNamed() {
        // The operator is the only person who can fix either of these, and the currency is the only part
        // of the sentence that tells them which one to look at. A line that says the payment cannot be
        // made without saying in what is a line that sends them to read the config from the top.
        assertThat(Keys.PLOT_SALE_NOT_READY.defaultTemplate())
                .describedAs("a currency this server cannot use is an operator's mistake, and the name of"
                        + " it is the whole of the diagnosis")
                .contains("<currency>");
        assertThat(Keys.PLOT_SALE_SELLER_AWAY.defaultTemplate())
                .describedAs("and a currency that cannot reach a sleeping player is a fact about that"
                        + " currency rather than about the seller")
                .contains("<currency>");

        // The plot's own refusal names nothing, deliberately: there is nothing to name. A guard that asked
        // every refusal for a currency would push one into this line and make it worse.
        assertThat(Keys.PLOT_SALE_NOT_FOR_SALE.defaultTemplate()).doesNotContain("<currency>");
    }
}
