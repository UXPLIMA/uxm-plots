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

import com.uxplima.plots.application.message.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A server that cannot take money is never reported as a thing that is not for sale.
 *
 * <p>Everything in this plugin that costs money asks the same question first: is there a currency by the
 * name the price is written in, and can this server use it? The answer is no when the economy plugin is
 * absent, still starting, or naming its money something the price does not. <b>None of that is about the
 * thing being bought.</b> The plot is for sale, the sign is up, the sponsored row has a place free and the
 * slot is on the shelf.
 *
 * <p>Four of the nine places that ask said it was about the thing anyway, by sending the same refusal they
 * send when nothing is for sale. The cost is not the buyer's feelings, it is the diagnosis: the buyer walks
 * away, and the complaint that reaches the operator is "this will not sell", which points at the sign, the
 * price and the seller. Those are the three things that are right. The operator reads the config from the
 * top looking for the one that is wrong, and it is in a different file.
 *
 * <p>The other five had it right from the start, so this was never a thing nobody had thought of:
 * {@code plot.tip.not-ready}, {@code shop.cannot-be-paid} and {@code contest.fee.cannot-be-paid} all exist
 * and all name the currency. It is the kind of thing that is obvious in the file you are writing and
 * invisible across nine of them, which is what this guard is for.
 *
 * <p>Three rules. The branch says something of its own, it says it in a sentence nothing else in the
 * method uses, and the sentence names the currency, because the name is the whole of what the operator
 * needs and the only part the buyer cannot guess.
 */
final class NoPurchaseBlamesTheThingForTheServerTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The question every path that costs money asks: can this server use the money the price names? */
    private static final Pattern ASKS = Pattern.compile("isReady\\(\\)");

    private static final Pattern NAMES_A_KEY = Pattern.compile("Keys\\.([A-Z][A-Z0-9_]*)");

    /** A method of a class, indented once, which is where every one of these branches lives. */
    private static final Pattern METHOD =
            Pattern.compile("(?m)^    (?:public|private|protected)[\\w\\s<>,\\[\\]\\.]*?\\s(\\w+)\\(");

    /** One branch that found the server cannot take the money, and the method holding it. */
    private record Branch(String file, String method, String inside, String rest) {}

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /**
     * From an opening brace to the one that closes it.
     *
     * <p>String literals are stepped over rather than counted, so a brace inside a message path cannot run
     * the reader to the end of the file and swallow every later method into this one.
     */
    private static String bracesFrom(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '"') {
                index++;
                while (index < code.length() && code.charAt(index) != '"') {
                    index += code.charAt(index) == '\\' ? 2 : 1;
                }
            } else if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("a block beginning at " + open + " is never closed");
    }

    private static List<String> keysIn(String code) {
        List<String> named = new ArrayList<>();
        Matcher key = NAMES_A_KEY.matcher(code);
        while (key.find()) {
            named.add(key.group(1));
        }
        return named;
    }

    /** Every place in this plugin that asks whether the server can take the money. */
    private static List<Branch> everyAsking() throws IOException {
        List<Branch> found = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> walking = Files.walk(MAIN)) {
            files = walking.filter(file -> file.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
        for (Path file : files) {
            String code = codeOf(file);
            Matcher method = METHOD.matcher(code);
            while (method.find()) {
                String body = bracesFrom(code, code.indexOf('{', method.end() - 1));
                Matcher asking = ASKS.matcher(body);
                if (!asking.find()) {
                    continue;
                }
                // The port that declares the question and the currencies that answer it are not purchases.
                if (file.toString().contains("port") || file.toString().contains("currency")) {
                    continue;
                }
                String inside = bracesFrom(body, body.indexOf('{', asking.end()));
                found.add(new Branch(file.getFileName().toString(), method.group(1), inside, body.replace(inside, "")));
            }
        }
        return found;
    }

    @Test
    @DisplayName("a refusal because the server cannot take the money is its own sentence")
    void theserverGetsItsOwnSentence() throws IOException {
        List<String> blaming = new ArrayList<>();

        for (Branch branch : everyAsking()) {
            List<String> said = keysIn(branch.inside());
            if (said.isEmpty()) {
                // A branch that tells nobody is a branch that hands the answer back to a caller, or logs
                // it because there is no player in front of it. Neither can blame the thing.
                continue;
            }
            if (said.size() > 1) {
                blaming.add(branch.file() + "." + branch.method() + " says " + said + " in one branch");
                continue;
            }
            if (keysIn(branch.rest()).contains(said.get(0))) {
                blaming.add(branch.file() + "." + branch.method() + " tells a buyer " + said.get(0)
                        + ", which is what it says when there is nothing to buy");
            }
        }

        assertThat(blaming)
                .describedAs("the plot is for sale, the sign is up and what is wrong is the server. Told"
                        + " otherwise the buyer walks away and the operator hears a complaint about the"
                        + " three things that are right")
                .isEmpty();
    }

    @Test
    @DisplayName("that sentence names the money it cannot use")
    void thesentenceNamesTheMoney() throws IOException {
        List<String> nameless = new ArrayList<>();

        for (Branch branch : everyAsking()) {
            List<String> said = keysIn(branch.inside());
            if (said.size() != 1) {
                continue;
            }
            if (!Keys.valueOf(said.get(0)).defaultTemplate().contains("<currency>")) {
                nameless.add(
                        branch.file() + "." + branch.method() + " sends " + said.get(0) + ", which names no currency");
            }
        }

        assertThat(nameless)
                .describedAs("the operator is the only person who can fix this and the name of the money is"
                        + " the whole of the diagnosis. Without it they read the config from the top")
                .isEmpty();
    }

    @Test
    @DisplayName("the sweep above reads every place that asks")
    void thesweepReadsEveryAsking() throws IOException {
        List<Branch> asking = everyAsking();

        // Without this the two guards above pass by finding nothing, which is what a rename of the port
        // method or a change of the condition's shape would do to them quietly.
        assertThat(asking)
                .describedAs("everything that costs money asks this, and this plugin sells plots, slots,"
                        + " rent, sponsored rows, shop lines and contest entries")
                .hasSizeGreaterThan(7);
        assertThat(asking.stream().map(Branch::file).distinct().count())
                .describedAs(
                        "and they are spread across the files that take money rather than sitting in" + " one of them")
                .isGreaterThan(5);
        assertThat(asking)
                .describedAs("at least one of them tells the player something, or the sweep is reading"
                        + " only the branches with nothing to check")
                .anyMatch(branch -> !keysIn(branch.inside()).isEmpty());
    }
}
