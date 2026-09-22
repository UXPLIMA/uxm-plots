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
 * A merged plot is resolved in one place, and everything else reads through it.
 *
 * <p>Dozens of things in this plugin ask the plot store: the protection layer on every block event, the
 * flags, the trust list, the gallery, the sign, the personality, the panel, every placeholder. If each of
 * them had to remember that a plot might be part of a merge, one of them would forget.
 *
 * <p>The one that forgot would be a visitor who can break blocks in one half of a merged plot and not the
 * other, or a sign over the second half saying it is unclaimed, or a flag that holds on one square and not
 * the one next to it. Every competitor in this market has shipped at least one of those, and they are hard
 * to find because each half is correct on its own.
 *
 * <p>So it is settled once, in a decorator in front of the store. Above that line nothing knows merges
 * exist, which is the only arrangement where nothing can forget.
 */
final class OneAnswerForAMergedPlotTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path RESOLVER = MAIN.resolve(Path.of("adapter", "outbound", "store", "MergedPlots.java"));

    private static final Path ROOT = MAIN.resolve(Path.of("bootstrap", "PluginModule.java"));

    /** The three classes that may know a merge exists: the resolver, the use case and the store. */
    private static final List<String> MAY_KNOW =
            List.of("MergedPlots.java", "MergePlots.java", "SqlMergeRepository.java", "PlotMerges.java");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the resolver answers a member with its root's plot")
    void theresolverResolves() throws IOException {
        String code = codeOf(RESOLVER);

        assertThat(code)
                .describedAs("one line, and it is the whole feature: ask about any plot of a group and you"
                        + " are answered about the group")
                .contains("return plots.find(rootOf(id));");
        assertThat(code)
                .describedAs("a limit counts land, so a four plot merge is four plots against it. A merge"
                        + " that cost one slot would be the way to hold the whole map.")
                .contains("public List<Plot> ownedBy(UUID owner) {\n        return plots.ownedBy(owner);");
    }

    @Test
    @DisplayName("nothing above the store asks the merge store itself")
    void nobodyElseAsks() throws IOException {
        List<String> askers = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString();
                if (MAY_KNOW.contains(name) || name.equals("MergeRepository.java")) {
                    continue;
                }
                String code = codeOf(file);
                if (code.contains("groupHolding(") || code.contains("MergeRepository")) {
                    askers.add(name);
                }
            }
        }

        assertThat(askers)
                .describedAs("a second reader is a second place that has to remember merges exist, and the"
                        + " one that forgets is a visitor breaking blocks in one half of a plot")
                .containsExactly("PluginModule.java");
    }

    @Test
    @DisplayName("the protection layer reads through the resolver")
    void theprotectionLayerResolves() throws IOException {
        String packed = codeOf(ROOT).replaceAll("\\s+", "");

        // Packed, because the formatter is free to break these across lines and a guard that matched the
        // formatted text would pass the very thing it exists to catch. That has happened twice here.
        assertThat(packed)
                .describedAs("PlotAccess is asked on every block event. Handed the raw store, it would"
                        + " answer unclaimed for every square of a merge but the root.")
                .contains("newPlotAccess(locations,Objects.requireNonNull(resolvedPlots,");
        assertThat(packed)
                .describedAs("and so is the flag lookup, which decides what a world lets happen there")
                .contains("newPlotFlagLookup(locations,Objects.requireNonNull(resolvedPlots,");
    }

    @Test
    @DisplayName("the resolver is built once and held")
    void builtOnce() throws IOException {
        String code = codeOf(ROOT);

        assertThat(code.split("new MergedPlots\\(", -1).length - 1)
                .describedAs("two of these would be two answers to what a merged plot is, which is the"
                        + " thing having one resolver exists to prevent")
                .isEqualTo(1);
    }

    /**
     * Every plot that changes hands leaves its group first.
     *
     * <p>A merge answers every question about a member with its root's plot, and asks nobody who owns either.
     * A plot given back already left its group, and two other ways of changing hands did not: a plot sold,
     * which went on answering as the seller's root, and a plot the staff bench handed to somebody, whose new
     * owner's name went on a row nothing read. Found here by the call that writes a new owner, so a fourth
     * way is held to it too.
     */
    @Test
    @DisplayName("every plot that changes hands leaves its group before the new owner is written")
    void achangeOfHandsBreaksTheGroup() throws IOException {
        List<String> kept = new java.util.ArrayList<>();
        int found = 0;
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8)
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("//[^\\n]*", "");
                for (int at = code.indexOf(".ownedBy("); at >= 0; at = code.indexOf(".ownedBy(", at + 1)) {
                    if (!handsOver(code, at + ".ownedBy".length())) {
                        continue;
                    }
                    found++;
                    int method =
                            Math.max(code.lastIndexOf("\n    private ", at), code.lastIndexOf("\n    public ", at));
                    if (!code.substring(Math.max(method, 0), at).contains("unmerge.accept(")) {
                        kept.add(file.getFileName().toString());
                    }
                }
            }
        }

        assertThat(found)
                .describedAs("no change of hands was found, which is a scan that stopped matching")
                .isPositive();
        assertThat(kept)
                .describedAs("a plot handed to a new owner while it is still in a group goes on answering as the"
                        + " old owner's root. Break the group up first, the way a plot given back does")
                .isEmpty();
    }

    /** Whether the call opening at {@code open} takes a second argument, which a new owner and a time is. */
    private static boolean handsOver(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
                if (depth == 0) {
                    return false;
                }
            } else if (character == ',' && depth == 1) {
                return true;
            }
        }
        return false;
    }
}
