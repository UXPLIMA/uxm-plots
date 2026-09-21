package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.uxplima.plots.domain.level.LevelWeights;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot's level is raised only by things other people did, and every one of them is in the file.
 *
 * <p>Both halves of this are the feature.
 *
 * <p>The first: a vote, a visit, a tip and a place in a contest are all somebody else deciding the build
 * was worth something. Nothing the owner does earns a point. Every level system in this market can be
 * farmed by its owner, and a level that can be farmed says nothing about the build, which makes every
 * unlock hanging off it worthless. The plot's own repository is therefore not something the level ladder
 * may read: an owner's claim date, their plot count, their name are all things they control.
 *
 * <p>The second: the weights are the operator's, so every source the code counts has to be a line in the
 * shipped {@code levels.conf} and every line in the file has to be a source the code counts. A source with
 * no line cannot be turned off; a line with no source is a knob that does nothing, and an operator who
 * turns it to zero and sees no change concludes the whole file is ignored.
 */
final class NothingAnOwnerDoesRaisesALevelTest {

    private static final Path LEVELS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "PlotLevels.java");

    private static final Path FILE = Path.of("src", "main", "resources", "levels.conf");

    /** A weight written in the file: {@code vote = 10} under the weights block. */
    private static final Pattern WRITTEN = Pattern.compile("(?m)^\\s{2}([a-z-]+)\\s*=\\s*-?\\d+\\s*$");

    @Test
    @DisplayName("the level ladder never reads the plot itself, because an owner controls that")
    void theladderNeverReadsThePlot() throws IOException {
        String source = Files.readString(LEVELS, StandardCharsets.UTF_8);

        assertThat(source)
                .describedAs("A level that counted anything off the plot would count something its owner"
                        + " controls, and a level that can be farmed by its owner says nothing about the"
                        + " build. Count what other people did.")
                .doesNotContain("PlotRepository")
                .doesNotContain("plots.find(")
                .doesNotContain("plots.ownedBy(");
    }

    @Test
    @DisplayName("every source of points has a weight in the shipped file")
    void everysourceIsInTheFile() throws IOException {
        Set<String> written = weightsInTheFile();
        List<String> missing = new ArrayList<>();

        for (String name : LevelWeights.NAMES) {
            if (!written.contains(name)) {
                missing.add(name);
            }
        }

        assertThat(missing)
                .describedAs("A source of points with no line in levels.conf cannot be turned off, and an"
                        + " operator who wanted to has no way of knowing it is there.")
                .isEmpty();
    }

    @Test
    @DisplayName("every weight in the shipped file is a source of points")
    void everyweightIsASource() throws IOException {
        List<String> dead = new ArrayList<>();

        for (String name : weightsInTheFile()) {
            if (!LevelWeights.NAMES.contains(name)) {
                dead.add(name);
            }
        }

        assertThat(dead)
                .describedAs("A weight nothing reads is a knob that does nothing. An operator who turns it"
                        + " to zero and sees no change concludes the whole file is ignored.")
                .isEmpty();
    }

    /** Every weight the shipped file names, read out of the weights block alone. */
    private static Set<String> weightsInTheFile() throws IOException {
        String file = Files.readString(FILE, StandardCharsets.UTF_8);
        int from = file.indexOf("weights {");
        int to = file.indexOf("\n}", from);
        assertThat(from)
                .describedAs("the shipped level file has a weights block, so a read that finds none is broken")
                .isPositive();

        Set<String> found = new LinkedHashSet<>();
        Matcher weights = WRITTEN.matcher(file.substring(from, to < 0 ? file.length() : to));
        while (weights.find()) {
            found.add(weights.group(1));
        }
        return found;
    }
}
