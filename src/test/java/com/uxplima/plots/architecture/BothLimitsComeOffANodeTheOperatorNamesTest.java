package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Two limits, both taken off a node whose name the operator chose, and both asked before a claim.
 *
 * <p>Requirement nine: a limit per world and a limit across all worlds, each a number read from whichever
 * node the player holds, with the operator naming the node.
 *
 * <p><b>Two limits and not one, because they answer different questions.</b> A player who may hold ten
 * plots altogether and three in the creative world is a normal arrangement: the total is what the server
 * can carry and the per world number is what one world's grid can. A plugin with only the total lets
 * somebody fill one world; a plugin with only the per world number lets them hold thirty by spreading out.
 *
 * <p><b>The number is a rung, not a node.</b> The operator writes a prefix and hangs
 * {@code uxmplots.limit.total.12} off whichever group they like, and the plugin reads the best rung the
 * player holds. That is what keeps a rank name out of this code: there is nothing here to name, only a
 * prefix and an integer, and the group that carries it is the operator's business. A plugin that shipped
 * a node per rank would be a plugin that has to ship a new release when a server renames one.
 *
 * <p>A prefix an operator blanked is off rather than broken, and a node under the prefix that is not a
 * number belongs to somebody else. Both are the kind of thing an operator does by accident on a Tuesday,
 * and neither should cost them a claim.
 */
final class BothLimitsComeOffANodeTheOperatorNamesTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path CLAIMING = MAIN.resolve(Path.of("application", "ClaimPlot.java"));

    private static final Path READER = MAIN.resolve(Path.of("adapter", "outbound", "PermissionPlotLimits.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "config.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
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

    @Test
    @DisplayName("a claim asks both limits, and each against its own count")
    void bothlimitsAreAsked() throws IOException {
        String claiming = codeOf(CLAIMING).replaceAll("\\s+", "");

        // Each against its own count, which is the part that looks like a duplicate line. The per world
        // limit counted against the total would let somebody fill one world; the total counted against one
        // world's tally would let them hold thirty by spreading out.
        assertThat(claiming)
                .describedAs("one limit is not two: the total is what the server can carry and the per"
                        + " world number is what one world's grid can")
                .contains("if(worldLimit>0&&plots.countIn(player,id.world())>=worldLimit){")
                .contains("if(totalLimit>0&&plots.countEverywhere(player)>=totalLimit){");
    }

    @Test
    @DisplayName("both numbers come off a prefix the operator wrote")
    void bothcomeOffTheOperatorsPrefix() throws IOException {
        String reading = codeOf(READER).replaceAll("\\s+", "");

        assertThat(reading)
                .describedAs(
                        "a plugin that shipped a node per rank would ship a new release when a" + " server renames one")
                .contains("highest(player,settings.get().worldNode(),")
                .contains("highest(player,settings.get().totalNode(),");
        assertThat(Files.readString(SHIPPED, StandardCharsets.UTF_8))
                .describedAs("and the prefixes are in the file an operator reads, ending in a dot so the"
                        + " rung hangs off them")
                .contains("world-node    = \"uxmplots.limit.world.\"")
                .contains("total-node    = \"uxmplots.limit.total.\"");
    }

    @Test
    @DisplayName("the best rung wins, and a node that is not a number belongs to somebody else")
    void thebestRungWins() throws IOException {
        String highest = bodyOf(codeOf(READER), "private int highest(UUID id, String prefix, int fallback)")
                .replaceAll("\\s+", "");

        assertThat(highest)
                .describedAs("a player who holds two rungs holds the better of them, or an operator who"
                        + " adds a node to a group takes a limit away from whoever was in two")
                .contains("best=Math.max(best,Integer.parseInt(suffix));");
        assertThat(highest)
                .describedAs("and a node under the prefix that is not a number is somebody else's node or"
                        + " a typo, neither of which should cost a claim")
                .contains("catch(NumberFormatExceptionnotARung){");
    }

    @Test
    @DisplayName("a prefix an operator blanked is off rather than broken")
    void ablankPrefixIsOff() throws IOException {
        String highest = bodyOf(codeOf(READER), "private int highest(UUID id, String prefix, int fallback)")
                .replaceAll("\\s+", "");

        // Blanking a setting is how an operator says no in every other file this plugin ships, and a
        // blank prefix that matched every node would hand the whole server whatever the first rung said.
        assertThat(highest)
                .describedAs("a blank prefix falls back rather than matching everything")
                .contains("if(player==null||prefix.isBlank()){returnfallback;}");
    }
}
