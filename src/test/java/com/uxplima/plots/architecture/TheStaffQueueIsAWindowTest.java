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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The report queue is a window, and one desk decides a report however somebody reached it.
 *
 * <p>Requirement eighty asks for a menu that holds the queue. All three of its verbs existed as chat
 * commands and none as a window, which on its own is a preference. <b>Requirement eighty five makes it a
 * defect:</b> every window this plugin ships reaches a Bedrock player as a native form, and a bench that is
 * chat only is a bench no Bedrock member of staff can use at all. Typing a plot's coordinates on a phone is
 * not a workflow, and the plugin's own contract says a menu a Bedrock player cannot use is unfinished.
 *
 * <p><b>The second half is the one that rots.</b> Deciding a report is four things and not one: the
 * decision is written, the person who made it is told, a channel is told, and a reporter who was right is
 * paid. There are two ways in now. Written twice, the pair drift, and what drifts is whichever half
 * somebody forgot on the day: a queue that pays and does not announce, or a command that announces and
 * does not pay. Neither shows up in a test of either one on its own.
 *
 * <p>So the guard reads the decisions off {@code ReportState} rather than holding a list, and it counts the
 * callers of the use case rather than trusting that there is one.
 */
final class TheStaffQueueIsAWindowTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "AdminCommand.java"));

    private static final Path WINDOW = MAIN.resolve(Path.of("adapter", "inbound", "gui", "StaffMenu.java"));

    private static final Path DESK = MAIN.resolve(Path.of("adapter", "inbound", "ReportDesk.java"));

    private static final Path STATES = MAIN.resolve(Path.of("domain", "report", "ReportState.java"));

    private static final Path FILE = Path.of("src", "main", "resources", "menus", "staff.conf");

    /** A constant of the enum: a name in capitals at the start of a line, before a comma or a semicolon. */
    private static final Pattern DECLARED = Pattern.compile("(?m)^\\s{4}([A-Z][A-Z_]*)\\s*[,;]");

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

    /** Every decision a report can end in, read off the enum, without the one that means undecided. */
    private static List<String> everyDecision() throws IOException {
        List<String> found = new ArrayList<>();
        Matcher declared = DECLARED.matcher(codeOf(STATES));
        while (declared.find()) {
            if (!declared.group(1).equals("OPEN")) {
                found.add(declared.group(1));
            }
        }
        assertThat(found)
                .describedAs("a reader that finds no decision would let the tests below pass by having"
                        + " nothing to demand")
                .containsExactlyInAnyOrder("VALID", "CLEANED", "UNFOUNDED");
        return found;
    }

    @Test
    @DisplayName("a member of staff who types the queue command gets the window")
    void thequeueOpensAsAWindow() throws IOException {
        String body = bodyOf(codeOf(COMMAND), "void reports(").replaceAll("\\s+", "");

        assertThat(body.indexOf("queueWindow.accept("))
                .describedAs("a bench that is chat only is a bench no Bedrock member of staff can use, and"
                        + " the contract says a menu a Bedrock player cannot use is unfinished")
                .isNotNegative()
                .isLessThan(body.indexOf("scheduler.async("));
    }

    @Test
    @DisplayName("every decision a report can end in is a button somebody can press")
    void everyDecisionIsAButton() throws IOException {
        String window = codeOf(WINDOW);
        String file = Files.readString(FILE, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#[^\\n]*", "");
        List<String> unreachable = new ArrayList<>();

        for (String decision : everyDecision()) {
            String word = decision.toLowerCase(Locale.ROOT);
            if (!window.contains("ReportState." + decision) || !file.contains("plots:report-" + word)) {
                unreachable.add(decision);
            }
        }

        assertThat(unreachable)
                .describedAs("a decision with no button is one the queue cannot end in, so the report sits"
                        + " there and the person who filed it is never answered")
                .isEmpty();
    }

    @Test
    @DisplayName("one place in the plugin decides a report")
    void onedeskDecides() throws IOException {
        List<String> callers = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                // The use case's own shape and not a variable name. The first version of this looked for
                // the word "staff" in the call, and a break that decided from a window passed because the
                // window's player is called a viewer. A caller is told by what it passes.
                if (Pattern.compile("\\.decide\\(.{0,200}?filedAt\\(\\)")
                        .matcher(codeOf(file).replaceAll("\\s+", ""))
                        .find()) {
                    callers.add(file.getFileName().toString());
                }
            }
        }

        assertThat(callers)
                .describedAs("deciding is four things and not one: the decision, the line to the person"
                        + " who made it, the line to a channel and the money to a reporter who was right."
                        + " Written twice, what drifts is whichever half somebody forgot on the day")
                .containsExactly("ReportDesk.java");
    }

    @Test
    @DisplayName("the window really decides, so a clean pass is not three buttons that do nothing")
    void thewindowReallyDecides() throws IOException {
        String body = bodyOf(codeOf(WINDOW), "void decide(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("if this went, the buttons would still be there and the queue would never"
                        + " empty, which reads to a member of staff as the reports being stuck")
                .contains("desk.decide(viewer,report,decision)");
        assertThat(codeOf(DESK)).contains("payTheReporter.accept(").contains("announcing.accept(");
    }
}
