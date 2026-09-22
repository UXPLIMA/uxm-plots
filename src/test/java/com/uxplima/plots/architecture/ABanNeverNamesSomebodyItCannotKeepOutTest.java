package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A ban is refused when it would not keep anybody out.
 *
 * <p>Requirement twelve is two rules and only the first was held. A ban keeps a player out whatever else
 * they hold: the access layer asks for the bypass node before it asks about a ban, so that one was never
 * in doubt. <b>An owner may not ban a member of staff who holds that node</b>, and nothing stopped them.
 *
 * <p>Nothing broke, which is why it sat there. The ban was written, it had no effect, and the owner was
 * told it had worked. What it cost is three things at once: a sentence that is untrue, a moderator's name
 * on a list that moderator can read, and an owner who does not want to be moderated quietly putting every
 * one of them on it.
 *
 * <p>The order is the part worth keeping. The node is asked <b>before</b> the plot is checked for an
 * existing ban, so somebody who is staff is told they are staff rather than told they are already banned;
 * the second sentence is true and useless, and it is what a check added at the end of the list would say.
 *
 * <p>It answers no for a player who is not online, and that is the honest limit rather than a hole. An
 * absent player holds nothing this plugin can read. A ban written while they are away is still a ban that
 * does nothing when they come back, because the access layer asks the node and never the list.
 */
final class ABanNeverNamesSomebodyItCannotKeepOutTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path BANNING = MAIN.resolve(Path.of("application", "BanFromPlot.java"));

    private static final Path ACCESS = MAIN.resolve(Path.of("adapter", "inbound", "PlotAccess.java"));

    private static final Path ROOT = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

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
    @DisplayName("banning asks whether the ban would do anything")
    void banningAsksFirst() throws IOException {
        String run = bodyOf(codeOf(BANNING), "public Outcome run(UUID actor, PlotId id, UUID player)")
                .replaceAll("\\s+", "");

        assertThat(run.indexOf("cannotBeShutOut.test(player)"))
                .describedAs("without it the ban is written, has no effect, and the owner is told it"
                        + " worked: an untrue sentence, a moderator's name on a list they can read, and"
                        + " an owner who does not want to be moderated banning all of them")
                .isNotNegative()
                .isLessThan(run.indexOf("plot.isBanned(player)"));
        assertThat(run)
                .describedAs("and it says which refusal it was, or the owner reads that somebody already"
                        + " banned is being banned again")
                .contains("returnnewOutcome.TheyAreStaff(");
    }

    @Test
    @DisplayName("the node it asks about is the one the access layer lets through")
    void thesameNodeBothSides() throws IOException {
        String root = codeOf(ROOT).replaceAll("\\s+", "");

        // One node named once. A ban that guarded a different node from the one the protection layer
        // honours would be the worst of both: the owner refused, and the ban that was refused would have
        // worked.
        assertThat(root)
                .describedAs("the ban and the protection have to be talking about the same people")
                // Up to the node and no further: the ban takes a way to put somebody out after it as well.
                .contains("newBanFromPlot(repository,who->holds(who,PlotAccess.BYPASS),");
        assertThat(bodyOf(codeOf(ACCESS), "public Decision decide(Player player, Location location")
                        .replaceAll("\\s+", ""))
                .describedAs("and the access layer still lets that node through before it reads a ban,"
                        + " which is the half of requirement twelve that already held")
                .contains("player.hasPermission(BYPASS)");
    }

    @Test
    @DisplayName("the application layer asks a seam rather than the server")
    void theapplicationAsksASeam() throws IOException {
        String banning = codeOf(BANNING);

        assertThat(banning)
                .describedAs("permissions belong to the platform, and a use case that asked the server"
                        + " for one would be a use case nothing can test without a server")
                .doesNotContain("org.bukkit")
                .doesNotContain("hasPermission(");
        assertThat(banning)
                .describedAs("so it takes the answer as an argument, the way everything else here does")
                .contains("Predicate<UUID> cannotBeShutOut");
    }
}
