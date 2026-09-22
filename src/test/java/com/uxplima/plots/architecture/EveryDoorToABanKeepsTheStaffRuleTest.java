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
 * Every place that builds a ban hands it the staff rule.
 *
 * <p>Requirement twelve: an owner may not ban a member of staff. {@code BanFromPlot} asks a predicate whether
 * somebody cannot be shut out, and the compiler insists on a predicate without caring which. The command
 * built it with the bypass node; the members window, the second door to a ban, had to be built the same way,
 * and one written {@code who -> false} would compile, pass every test of its own, and let an owner lock staff
 * out of their plot from a window.
 */
final class EveryDoorToABanKeepsTheStaffRuleTest {

    private static final Path MAIN = Path.of("src", "main", "java");

    private static final String BUILT = "newBanFromPlot(";

    @Test
    @DisplayName("every ban this plugin builds asks the bypass node who cannot be shut out")
    void everyBanKeepsTheRule() throws IOException {
        List<String> builds = new ArrayList<>();
        List<String> without = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8)
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("//[^\\n]*", "")
                        .replaceAll("\\s+", "");
                for (int at = code.indexOf(BUILT); at >= 0; at = code.indexOf(BUILT, at + 1)) {
                    String call = code.substring(at, Math.min(code.length(), code.indexOf("),", at) + 1));
                    builds.add(file.getFileName() + ": " + call);
                    if (!call.contains("PlotAccess.BYPASS")) {
                        without.add(file.getFileName() + ": " + call);
                    }
                }
            }
        }

        assertThat(builds)
                .describedAs("no ban was found, which is a pattern that stopped matching")
                .isNotEmpty();
        assertThat(without)
                .describedAs("a ban built without the bypass node lets an owner shut a member of staff out")
                .isEmpty();
    }
}
