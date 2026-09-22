package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Any number of plot worlds, and nothing about one of them decided anywhere else.
 *
 * <p>Requirement one lists what a world carries: its plot size, its road size, its road material, its
 * border and wall materials, its block layers, its biome, its flag defaults, its limits, its claim price,
 * its starter template and its visit policy. Then one sentence: <b>nothing about a world is global.</b>
 *
 * <p>That last line is the whole requirement and it is the one that rots. Every setting here started out
 * per world. What happens later is that somebody adds a twelfth thing a world should decide, finds no
 * obvious place for it, puts it in {@code config.conf} because that file is already open, and now a
 * server with a staff world and a creative world has to run both the same way. Nothing looks wrong: one
 * world works perfectly.
 *
 * <p>The visit policy is exactly that story caught late. Requirement one has named it since the first
 * draft, {@code PlotWorldSpec} did not carry it, and every plot on every world was born open because
 * {@code VisitPolicy.DEFAULT} said so. A staff world had no way to say otherwise, and no operator would
 * have called it a bug: they would have called it a missing feature and gone looking for a setting.
 *
 * <p>So this reads the requirement's own list against the record, and then holds the two places a world's
 * answer is actually used: a claim asks the world it is in, and nothing in product code makes a plot
 * without one.
 */
final class NothingAboutAWorldIsGlobalTest {

    private static final Path SOURCE = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path WORLDS = Path.of("src", "main", "resources", "worlds");

    /** Every setting requirement one names, against the component of the record that carries it. */
    private static final Map<String, String> NAMED = Map.ofEntries(
            Map.entry("plot size", "grid"),
            Map.entry("road size", "grid"),
            Map.entry("road material", "roadMaterial"),
            Map.entry("border material", "walls"),
            Map.entry("wall material", "walls"),
            Map.entry("block layers", "layers"),
            Map.entry("biome", "biome"),
            Map.entry("flag defaults", "flagDefaults"),
            Map.entry("limits", "entities"),
            Map.entry("claim price", "price"),
            Map.entry("starter template", "starterTemplate"),
            Map.entry("visit policy", "visitPolicy"));

    private static Set<String> componentsOf(Class<?> record) {
        return Arrays.stream(java.util.Objects.requireNonNull(record.getRecordComponents()))
                .map(RecordComponent::getName)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("every setting the requirement names is a thing one world carries")
    void everysettingIsOnTheWorld() {
        Set<String> carried = componentsOf(PlotWorldSpec.class);

        for (Map.Entry<String, String> setting : NAMED.entrySet()) {
            assertThat(carried)
                    .describedAs(
                            "requirement one says a world carries its own %s, and PlotWorldSpec has"
                                    + " no %s. A setting that is not on the world is a setting every world on the"
                                    + " server shares, and one of them is always the wrong one.",
                            setting.getKey(), setting.getValue())
                    .contains(setting.getValue());
        }
    }

    @Test
    @DisplayName("a claim asks the world it is standing in rather than taking the plainest answer")
    void aclaimAsksTheWorld() throws IOException {
        String claiming = codeOf(SOURCE.resolve(Path.of("application", "ClaimPlot.java")));

        assertThat(claiming)
                .describedAs("the world is already found here to know it is one of ours. Claiming without"
                        + " reading it is this plugin deciding the gate for every world there is.")
                .contains("visitPolicy()");
    }

    @Test
    @DisplayName("nothing in product code makes a plot without the gate of the world it stands in")
    void nothingmakesAPlotWithoutAWorld() throws IOException {
        List<String> plain = new ArrayList<>();

        try (Stream<Path> files = Files.walk(SOURCE)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = codeOf(file);
                int at = code.indexOf("Plot.claimedBy(");
                while (at >= 0) {
                    // The three argument form is the plainest listing there is, which is a world's answer
                    // only by luck. A test may use it; product code may not.
                    if (argumentsOf(code, at + "Plot.claimedBy(".length()) < 4) {
                        plain.add(file.getFileName().toString());
                    }
                    at = code.indexOf("Plot.claimedBy(", at + 1);
                }
            }
        }

        assertThat(plain)
                .describedAs("a plot born with the plainest listing is a plot whose gate nobody decided."
                        + " Pass the gate of the world it stands in, the way ClaimPlot does.")
                .isEmpty();
    }

    /** How many arguments a call that starts at {@code from} passes, counting nesting and strings. */
    private static int argumentsOf(String code, int from) {
        int depth = 0;
        int count = 1;
        boolean inString = false;
        for (int at = from; at < code.length(); at++) {
            char here = code.charAt(at);
            if (inString) {
                if (here == '\\') {
                    at++;
                } else if (here == '"') {
                    inString = false;
                }
                continue;
            }
            switch (here) {
                case '"' -> inString = true;
                case '(', '[', '{' -> depth++;
                case ')' -> {
                    if (depth == 0) {
                        return count;
                    }
                    depth--;
                }
                case ']', '}' -> depth--;
                case ',' -> {
                    if (depth == 0) {
                        count++;
                    }
                }
                default -> {
                    // Everything else is part of an argument.
                }
            }
        }
        return count;
    }

    @Test
    @DisplayName("the world we ship writes every one of them, so an operator reads the list in one file")
    void theshippedWorldWritesThem() throws IOException {
        List<String> keys = List.of(
                "plot-size",
                "road-size",
                "road-material",
                "walls",
                "layers",
                "biome",
                "max-plots-per-player",
                "starter-template",
                "visit-policy");

        try (Stream<Path> files = Files.list(WORLDS)) {
            List<Path> shipped = files.toList();
            assertThat(shipped).isNotEmpty();
            for (Path world : shipped) {
                String written = Files.readString(world, StandardCharsets.UTF_8);
                for (String key : keys) {
                    assertThat(written)
                            .describedAs(
                                    "%s never writes %s, so an operator setting up a second world"
                                            + " has no example of it",
                                    world.getFileName(), key)
                            .containsPattern("(?m)^\\s*" + key + "\\s*[={]");
                }
            }
        }
    }
}
