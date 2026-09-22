package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What the random button leaves out is one rule, asked in one place.
 *
 * <p>The command looks the facts up, because looking a plot up is what an adapter is for. What those
 * facts mean is {@code BrowsePlots.notWorthSending}, because whether a build is somewhere worth sending
 * somebody is a question about what the gallery is for, and it is the kind of question that grows a
 * second clause every few months.
 *
 * <p>It already grew one. "A plot they have not seen" was answered by asking the visit store, and the
 * visit counter never writes down the owner or the crew: the store says no for exactly the plots a player
 * knows best, so the button that sends somebody somewhere new sent them home. The next clause will be
 * found the same way, by somebody using it, and it has to have one place to go.
 *
 * <p>So the command may not decide any of this itself. A copy in the adapter is the copy that drifts,
 * and the half nobody is looking at is the half that keeps the old answer.
 */
final class TheRandomDrawAsksOneRuleTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /**
     * Where the draw is looked up. It was the command's own until the gallery's button needed the same draw,
     * and it moved to the one class both reach rather than being copied into the window.
     */
    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "RandomVisit.java"));

    private static final Path RULE = MAIN.resolve(Path.of("application", "BrowsePlots.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs("there is no method matching '%s' any more, so this guard reads nothing", signature)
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
                    return code.substring(open, index + 1).replaceAll("\\s+", "");
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the command looks the facts up and asks the rule what they mean")
    void thecommandAsksTheRule() throws IOException {
        String deciding = bodyOf(codeOf(COMMAND), "private boolean notWorthSending(Player player, PlotId plot)");

        assertThat(deciding)
                .describedAs("a copy of this in the adapter is the copy that drifts, and the half nobody"
                        + " is looking at keeps the old answer")
                .contains("BrowsePlots.notWorthSending(");
    }

    @Test
    @DisplayName("the command decides none of it itself")
    void thecommandDecidesNothing() throws IOException {
        String deciding = bodyOf(codeOf(COMMAND), "private boolean notWorthSending(Player player, PlotId plot)");

        // The facts it may look up and the judgements it may not. Owning a plot, building on one and being
        // admitted to one are all things the rule weighs; asking them here is the start of a second copy.
        assertThat(deciding)
                .describedAs("looking a plot up is what an adapter is for. Deciding what that means is not.")
                .doesNotContain("isOwner(")
                .doesNotContain("isMember(")
                .doesNotContain("admits(");
    }

    @Test
    @DisplayName("the rule weighs all three, so the command has nothing left to add")
    void theruleWeighsThem() throws IOException {
        String rule =
                bodyOf(codeOf(RULE), "public static boolean notWorthSending(Optional<Plot> held, UUID player, boolean");

        assertThat(rule)
                .describedAs("a rule that left one of these out would be a rule the command has a reason"
                        + " to second guess")
                .contains("isOwner(player)")
                .contains("isMember(player)")
                .contains("admits(player)");
    }
}
