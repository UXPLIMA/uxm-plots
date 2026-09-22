package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot climbs on what this plugin counted, and on nothing another product of ours keeps.
 *
 * <p>Requirement seventy six is one line: nothing here touches uxmLevels, and a server may own only one
 * of the two. It reads like a note about a plugin nobody has installed. It is the workspace's oldest rule
 * written out for the one place in this plugin where breaking it would feel like a feature.
 *
 * <p>Both products say <em>level</em> and mean different things. uxmLevels levels a player. This plugin
 * levels a plot, out of the votes it was given, the people who came, the tips it was paid and the places
 * it took in contests, and every one of those is already in memory here. The two are one line apart: read
 * the player's level off the other plugin and add it, and a build climbs because its owner plays a lot.
 * That is exactly the thing requirement fifteen says a level must never be, and the server that bought
 * only this plugin gets a different answer from the server that bought both.
 *
 * <p>So the guard is about how the other plugin would get in rather than about the arithmetic.
 *
 * <ul>
 *   <li><b>By name.</b> {@code NoPluginDependsOnAnotherTest} catches an import and a required
 *       dependency. It does not catch {@code getPlugin("uxmLevels")}, which compiles against nothing,
 *       declares nothing and is how an optional link is actually written. A name in a string is a name
 *       this plugin asks the server for.
 *   <li><b>Through the player.</b> A plot's level must not be worked out from anything the player
 *       carries. The experience bar is the obvious one, and it is the one an economy plugin has already
 *       taught everybody to reach for.
 * </ul>
 *
 * <p>The suite's shared theme folder is allowed and is not a link. It is a folder beside the plugins that
 * whichever of our plugins starts first writes a palette into. Nothing has to be installed for it to be
 * read, and nothing breaks when it is empty.
 */
final class APlotsLevelIsOursAloneTest {

    private static final Path SOURCE = Path.of("src", "main", "java");

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /** Every product name this plugin is allowed to write down, lowercased. */
    private static final List<String> OURS = List.of("uxmplots", "uxmlib", "uxmtheme");

    /**
     * A product name, wherever it is written.
     *
     * <p>Two letters at least after the prefix. A bare {@code uxm} is a database name, a folder or the
     * first half of a hyphenated repository, and reading those as products would make this guard a thing
     * people work around rather than obey.
     */
    private static final Pattern NAMED = Pattern.compile("(?i)uxm[a-z]{2,}");

    /** A string literal, which is where a plugin name goes when nobody wants to declare it. */
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");

    /** Where a plot's level is worked out, read against the player's own. */
    private static final List<Path> LADDER = List.of(
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "application", "PlotLevels.java")),
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "adapter", "outbound", "LevelFile.java")),
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "domain", "level", "LevelCurve.java")),
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "domain", "level", "LevelWeights.java")),
            SOURCE.resolve(Path.of("com", "uxplima", "plots", "domain", "level", "PlotLevel.java")));

    /** Everything a player carries that is called a level or is counted in experience. */
    private static final List<String> THEPLAYERS =
            List.of("getLevel(", "setLevel(", "giveExp(", "setExp(", "getTotalExperience(", "getExpToLevel(");

    private static String withoutComments(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCE)) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    private static boolean isOurs(String named) {
        String lowered = named.toLowerCase(Locale.ROOT);
        return OURS.stream().anyMatch(lowered::startsWith);
    }

    @Test
    @DisplayName("no product of ours is asked for by name, which is how an optional link is really written")
    void nootherProductIsNamedInAString() throws IOException {
        List<String> asked = new ArrayList<>();

        for (Path file : javaFiles()) {
            Matcher literal = LITERAL.matcher(withoutComments(file));
            while (literal.find()) {
                Matcher named = NAMED.matcher(literal.group(1));
                while (named.find()) {
                    if (!isOurs(named.group())) {
                        asked.add(file.getFileName() + " writes " + named.group());
                    }
                }
            }
        }

        assertThat(asked)
                .describedAs("a product of ours in a string is this plugin asking the server whether the"
                        + " operator bought something else. Requirement seventy six says a server may own"
                        + " only one of this and uxmLevels, and a plugin that behaves differently"
                        + " depending on what else is installed is two products pretending to be one.")
                .isEmpty();
    }

    @Test
    @DisplayName("no file we ship names one either, so no operator is asked to install one")
    void noshippedFileNamesOne() throws IOException {
        List<String> asked = new ArrayList<>();

        try (Stream<Path> files = Files.walk(RESOURCES)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Matcher named = NAMED.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (named.find()) {
                    if (!isOurs(named.group())) {
                        asked.add(RESOURCES.relativize(file) + " names " + named.group());
                    }
                }
            }
        }

        assertThat(asked)
                .describedAs("a shipped file that names another product of ours reads as a requirement to"
                        + " whoever opens it, whatever the comment above it says")
                .isEmpty();
    }

    @Test
    @DisplayName("a plot's level is worked out from what this plugin counted and nothing the player carries")
    void thelevelIsNotThePlayers() throws IOException {
        for (Path file : LADDER) {
            String code = withoutComments(file);

            for (String carried : THEPLAYERS) {
                assertThat(code)
                        .describedAs(
                                "%s reads %s. A plot that climbed because its owner plays a lot says"
                                        + " nothing about the build, and it is the same defect whether the"
                                        + " number came from another plugin or straight off the player.",
                                file.getFileName(), carried)
                        .doesNotContain(carried);
            }
        }
    }

    @Test
    @DisplayName("the ladder is fed by this plugin's own ports and its own file")
    void theladderIsFedByUs() throws IOException {
        String levels = Files.readString(LADDER.get(0), StandardCharsets.UTF_8);
        Matcher imported =
                Pattern.compile("(?m)^import\\s+(?:static\\s+)?([^;]+);").matcher(levels);

        while (imported.find()) {
            String named = imported.group(1);
            // The library is a mechanism and is allowed anywhere. Another product is not, and neither is
            // the server: what a plot has earned is ours, and the day it is read off a Bukkit type it is
            // being read off whatever else wrote it there.
            assertThat(named.startsWith("com.uxplima.plots.")
                            || named.startsWith("java.")
                            || named.startsWith("org.jspecify."))
                    .describedAs("PlotLevels imports %s. The four things that raise a plot are all held here.", named)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("the scan reads real files, so it cannot pass on an empty read")
    void thescanReadsSomething() throws IOException {
        assertThat(javaFiles()).hasSizeGreaterThan(200);
        for (Path file : LADDER) {
            assertThat(file).isRegularFile();
        }
        assertThat(withoutComments(LADDER.get(0)))
                .describedAs("PlotLevels stripped of its comments still works out a level")
                .contains("class PlotLevels");
    }
}
