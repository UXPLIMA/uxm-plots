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
 * <p>A hologram is an entity. A plugin that put one over every claimed plot would put fifty thousand
 * entities into a server with fifty thousand plots: spawned at boot, ticked for ever, and read by nobody.
 * It is the obvious way to write this, it is one line, and it works beautifully on the test server with
 * nine plots on it.
 *
 * <p>So the sweep walks the people online and puts a sign over the plots near each of them. The number in
 * the air is bounded by how many players are on and how far they can see, which is a number an operator can
 * reason about and a number that does not grow when the estate does.
 *
 * <p>The other half is taking them down. An entity let go of without being removed is an entity nothing
 * owns, ticking in a chunk nobody is in, until somebody finds it a month later and has no idea what put it
 * there. There is no garbage collector for that.
 *
 * <p>Requirement thirty two: the hologram at the entrance, which exists only where somebody can read it.
 */
final class NoSignStandsWhereNobodyIsTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SIGNS = MAIN.resolve(Path.of("adapter", "inbound", "PlotSigns.java"));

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
                .describedAs("one sign per claimed plot is fifty thousand entities on a server with fifty"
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
                .describedAs("an entity let go of without being removed is an entity nothing owns, ticking"
                        + " in a chunk nobody is in, until somebody finds it a month later")
                .contains("held.getValue().remove()");
        assertThat(codeOf(SIGNS))
                .describedAs("and the same at shutdown, where otherwise every sign on the server is left"
                        + " standing by a reload")
                .contains("up.values().forEach(Hologram::remove)");
    }

    @Test
    @DisplayName("a sign already up is redrawn rather than respawned")
    void redrawnNotRespawned() throws IOException {
        assertThat(methodOf("private void draw(PlotId id)"))
                .describedAs("taking one down and putting it back every few seconds makes it flicker for"
                        + " everybody standing near it")
                .contains("held.setText(");
    }

    @Test
    @DisplayName("nothing else in the plugin spawns a hologram")
    void onlyOneClassSpawnsThem() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(SIGNS)) {
                    continue;
                }
                if (codeOf(file).contains("Holograms.builder()") || codeOf(file).contains("Holograms.spawn")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("one class spawns them and one class removes them. A second place that spawned"
                        + " one would be a sign nothing takes down, because taking them down is the half"
                        + " everybody forgets.")
                .isEmpty();
    }
}
