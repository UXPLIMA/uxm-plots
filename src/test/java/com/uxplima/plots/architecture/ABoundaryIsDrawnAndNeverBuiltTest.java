package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Showing somebody where their plot ends, without leaving anything behind.
 *
 * <p>Requirement thirty four: one command draws the plot's edge for a few seconds, and no block is
 * placed. The last clause is the requirement. Every competitor in this market that draws a boundary does
 * it by putting a fence or a wool line down, and every one of them eventually leaves it behind: the
 * server stops mid draw, the player logs out, the plot is reset while the line is up, and the builder
 * finds a ring of wool through their house.
 *
 * <p>A particle that was never drawn is a particle nobody misses. That is the whole argument, and the
 * thing that undoes it is not somebody deciding to place blocks. It is a line added to make the edge
 * easier to see on a bright day, by somebody who has the block placing machinery one import away.
 *
 * <p>The second rule is quieter and easier to lose. <b>It is drawn for the player who asked and for
 * nobody else.</b> The library's {@code Particles.spawn} takes a player or a world as its first argument,
 * the two read the same in a diff, and one of them lights the neighbourhood up for everybody who can see
 * the spot. Somebody checking where their plot ends has not asked for that.
 */
final class ABoundaryIsDrawnAndNeverBuiltTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path OUTLINE = MAIN.resolve(Path.of("adapter", "inbound", "PlotOutline.java"));

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotCommand.java"));

    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    /** Every way a block is put down, spelled the way this plugin spells them. */
    private static final List<String> PLACING =
            List.of("setType(", "setBlockData(", "PlotOperations", "PlotWorkQueue", "BlockPlan", "setBlock(");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("no block is placed, and the machinery that would is not even reachable from here")
    void noblockIsPlaced() throws IOException {
        String drawing = codeOf(OUTLINE);

        for (String placing : PLACING) {
            assertThat(drawing)
                    .describedAs(
                            "a boundary made of blocks is a boundary somebody finds through their"
                                    + " house after a restart, and '%s' is how it would be written",
                            placing)
                    .doesNotContain(placing);
        }
    }

    @Test
    @DisplayName("it is drawn for the one player who asked, not spawned where everybody can see it")
    void itIsDrawnForOnePlayer() throws IOException {
        String drawing = codeOf(OUTLINE).replaceAll("\\s+", "");

        // The two calls take the same arguments and read the same in a diff. One of them is a private
        // answer to a private question and the other is a firework over somebody's roof.
        assertThat(drawing)
                .describedAs("somebody checking where their plot ends has not asked to light the" + " neighbourhood up")
                .contains("Particles.spawn(player,")
                .doesNotContain("in.spawnParticle(")
                .doesNotContain("world.spawnParticle(")
                .doesNotContain("getWorld().spawnParticle(")
                .doesNotContain("Particles.spawn(in,")
                .doesNotContain("Particles.spawn(world,");
        // Every call through the library, not only one of them: Particles.spawn(player.getWorld(), ...) names the
        // player and draws for the whole world.
        assertThat(drawing.split("Particles\\.spawn\\(", -1).length - 1)
                .describedAs("every draw through the library is the one that takes the player")
                .isEqualTo(drawing.split("Particles\\.spawn\\(player,", -1).length - 1);
    }

    @Test
    @DisplayName("it runs for a few seconds and stops itself, however the player leaves")
    void itstopsItself() throws IOException {
        String drawing = codeOf(OUTLINE).replaceAll("\\s+", "");

        // Bounded twice, because the two ways it ends are different. The count is the operator's seconds
        // divided by their interval; the other is somebody logging out mid draw, which leaves a task
        // that would otherwise go on asking a player who is not there.
        assertThat(drawing)
                .describedAs("a draw with no end is a particle loop per player per plot, for ever")
                .contains("how.showFor().toMillis()/how.every().toMillis()")
                .contains("if(!player.isOnline()||drawn[0]++>=draws){task.cancel();");
    }

    @Test
    @DisplayName("one command draws it, and the operator writes what it looks like")
    void onecommandDrawsIt() throws IOException {
        // Whitespace out, because the formatter wraps a long annotation at the comma and a literal
        // written the way a human types it then matches nothing. The sentence above was written before
        // the verb could really be renamed, and it is true now: @FromConfig is what makes it so.
        assertThat(codeOf(COMMAND).replaceAll("\\s+", ""))
                .describedAs("requirement thirty four asks for one command, and a verb that can be renamed"
                        + " and disabled like every other one")
                .contains("@FromConfig(value=\"outline\"")
                .contains("@Permission(\"uxmplots.outline\")");

        // Which particle, how long, and how often. Nothing about how this looks is decided in Java: an
        // operator whose server draws a different boundary writes it.
        assertThat(Files.readString(CONFIG, StandardCharsets.UTF_8))
                .describedAs("a particle hardcoded is a boundary every server on this plugin draws the"
                        + " same way, whatever their resource pack does with it")
                .contains("border {");
    }
}
