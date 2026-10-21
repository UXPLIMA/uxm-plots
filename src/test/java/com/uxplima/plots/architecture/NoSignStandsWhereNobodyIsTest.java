package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A sign exists only where somebody can see it.
 *
 * <p>A sign is sent rather than spawned, but each one still runs a loop that asks who is near it. A plugin
 * that hung one over every claimed plot would run fifty thousand of those loops on a server with fifty
 * thousand plots, from boot, for nobody. It is the obvious way to write this, it is one line, and it works
 * beautifully on the test server with nine plots on it.
 *
 * <p>So the sweep walks the people online and puts a sign over the plots near each of them. The number in
 * the air is bounded by how many players are on and how far they can see, which is a number an operator can
 * reason about and a number that does not grow when the estate does.
 *
 * <p>The other half is taking them down. A sign let go of without being removed keeps its loop running for
 * ever, held by nothing that can stop it, and stays in the clients that were sent it. There is no garbage
 * collector for that.
 */
final class NoSignStandsWhereNobodyIsTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SIGNS = MAIN.resolve(Path.of("adapter", "inbound", "PlotSigns.java"));

    /** The board posts, the one other class that hangs a hologram, and takes every one of its own down. */
    private static final Path BOARDS = MAIN.resolve(Path.of("adapter", "inbound", "BoardSigns.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** The body of a method, cut out so a mention elsewhere in the file cannot pass a test. */
    private static String methodOf(String signature) throws IOException {
        String source = codeOf(SIGNS);
        int start = source.indexOf(signature);
        assertThat(start)
                .describedAs("%s has been renamed or removed, and this guard now proves nothing", signature)
                .isNotNegative();
        return source.substring(start, source.indexOf("\n    }", start));
    }

    @Test
    @DisplayName("the sweep walks the people online, never the plots")
    void thesweepWalksPeople() throws IOException {
        String sweep = methodOf("public void sweep()");

        assertThat(sweep)
                .describedAs("one sign per claimed plot is fifty thousand loops on a server with fifty"
                        + " thousand plots, and it works beautifully on the one with nine")
                .contains("server.getOnlinePlayers()")
                .doesNotContain("plots.all()");
    }

    @Test
    @DisplayName("how near is counted in plots rather than in blocks")
    void countedInPlots() throws IOException {
        assertThat(methodOf("private Set<PlotId> plotsNear(Player player)"))
                .describedAs("an operator who makes their plots bigger should not have to change a radius"
                        + " to keep the same number of signs in the air")
                .contains("nearestPlot(");
    }

    @Test
    @DisplayName("a sign nobody is near is removed and not merely forgotten")
    void removedNotForgotten() throws IOException {
        String sweep = methodOf("public void sweep()");

        assertThat(sweep)
                .describedAs("a sign let go of without being removed keeps its loop for ever and stays in"
                        + " the clients that were sent it")
                .contains("held.getValue().hologram().remove()");
        assertThat(codeOf(SIGNS))
                .describedAs("and the same at shutdown, where otherwise every sign on the server is left"
                        + " standing by a reload")
                .contains("up.values().forEach(sign -> sign.hologram().remove())");
    }

    @Test
    @DisplayName("a sign already up is redrawn rather than respawned")
    void redrawnNotRespawned() throws IOException {
        assertThat(methodOf("private void draw(PlotId id)"))
                .describedAs("taking one down and putting it back every few seconds makes it flicker for"
                        + " everybody standing near it")
                .contains("held.words().set(");
    }

    @Test
    @DisplayName("nothing else in the plugin hangs a hologram")
    void onlyOneClassSpawnsThem() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(SIGNS) || file.equals(BOARDS)) {
                    continue;
                }
                String code = codeOf(file);
                if (code.contains("PacketHologram.show")
                        || code.contains("Holograms.builder()")
                        || code.contains("Holograms.spawn")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("the signs hang them and take them down, and so do the board posts. A third"
                        + " place that hung one would be a hologram nothing takes down, because taking them"
                        + " down is the half everybody forgets.")
                .isEmpty();
    }
}
