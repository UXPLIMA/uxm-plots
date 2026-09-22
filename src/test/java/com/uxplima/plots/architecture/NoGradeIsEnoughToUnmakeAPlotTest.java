package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A grade lets somebody build on a plot. Nothing lets them unmake it.
 *
 * <p>Requirement eleven: four grades granted separately, a member with build cannot change a flag, and a
 * member with settings cannot delete the plot. The first half is a check in one place. <b>The second half
 * is a rule about everything</b>, because the list of ways to unmake a plot is long and grows: reset it,
 * clear it, lay a different floor, paint a wall, put the border somewhere else, change the biome, apply a
 * template over the top, give it away, sell it, let it, merge it into another one.
 *
 * <p>Every one of those is something an owner does and nobody else, and every one of them is also a
 * perfectly reasonable button to put on a settings menu. That is the whole risk: <b>settings is the grade
 * that sounds like it covers them.</b> A member trusted to set a flag is not trusted to lay a new floor
 * over somebody's build, and the two live one line apart in every menu file anybody would write.
 *
 * <p>So the list is read off the tree rather than written here. A command that reaches the block
 * operations, the surfaces, the templates or the biomes goes through the owner gate, and the day somebody
 * adds a seventh way to repaint a plot it is on this list without anybody remembering to add it.
 *
 * <p>The use cases that dispose of a plot are held to the same rule from the other side: they ask whether
 * the actor owns it and never what grade they hold.
 */
final class NoGradeIsEnoughToUnmakeAPlotTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotCommand.java"));

    private static final Path USE_CASES = MAIN.resolve("application");

    /**
     * A verb of the command tree, in either spelling.
     *
     * <p>A branch an operator can rename carries {@code @FromConfig} and the library produces the
     * {@code @Subcommand} at registration, so the bare form is not in the file. The word this wants is
     * the one a player types, which is the fallback name.
     */
    private static final Pattern A_VERB =
            Pattern.compile("@(?:Subcommand\\(|FromConfig\\([^)]*fallbackName\\s*=\\s*)\"([\\w -]*)\"");

    /**
     * What reaching any of these means: this verb can change ground somebody built on.
     *
     * <p>Written as the collaborators rather than the verbs, so a new command reaching an old collaborator
     * is covered. The collaborators are few and they are the seams the composition root hands over, which
     * is why they can be named here and the verbs cannot.
     */
    private static final List<String> UNMAKES =
            List.of("operations()", ".templates()", ".surfaces()", ".biomes()", ".snapshots()");

    /** The gate that asks whether the plot is theirs before the verb runs. */
    private static final String OWNER_GATE = "onTheirOwnPlot(";

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** From an opening brace to the one that closes it. */
    private static String bracesFrom(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '"') {
                index++;
                while (index < code.length() && code.charAt(index) != '"') {
                    index += code.charAt(index) == '\\' ? 2 : 1;
                }
            } else if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("a block beginning at " + open + " is never closed");
    }

    /** Every verb that can change ground, with whether the owner gate is in front of it. */
    private record Verb(String name, boolean gated) {}

    private static List<Verb> everyVerbThatUnmakes() throws IOException {
        String code = codeOf(COMMAND);
        List<Verb> found = new ArrayList<>();
        Matcher named = A_VERB.matcher(code);
        while (named.find()) {
            int method = code.indexOf("public void", named.end());
            if (method < 0) {
                continue;
            }
            String body = bracesFrom(code, code.indexOf('{', method));
            if (UNMAKES.stream().anyMatch(body::contains)) {
                found.add(new Verb(named.group(1), body.contains(OWNER_GATE)));
            }
        }
        return found;
    }

    @Test
    @DisplayName("every verb that can change ground asks whether the plot is theirs")
    void everyunmakingVerbIsGated() throws IOException {
        List<String> open = new ArrayList<>();

        for (Verb verb : everyVerbThatUnmakes()) {
            if (!verb.gated()) {
                open.add("'" + verb.name() + "' can change ground without the plot being theirs");
            }
        }

        assertThat(open)
                .describedAs("settings is the grade that sounds like it covers these, and a member trusted"
                        + " to set a flag is not trusted to lay a new floor over somebody's build")
                .isEmpty();
    }

    @Test
    @DisplayName("a use case that disposes of a plot asks the owner, never a grade")
    void disposingAsksTheOwner() throws IOException {
        List<String> loose = new ArrayList<>();

        try (Stream<Path> walking = Files.walk(USE_CASES)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                String code = codeOf(file);
                // Taking the row away is the one that cannot be undone, so it is the one asked about.
                if (!code.contains("plots.delete(")) {
                    continue;
                }
                // The receiver named, not the verb. Three different things in this plugin spell isOwner,
                // and NoGuardProvesACallByItsVerbAloneTest failed this file's first draft over exactly
                // that, which is the guard written two slices ago doing its work on the person who wrote
                // it.
                if (!code.contains("plot.isOwner(")) {
                    loose.add(file.getFileName() + " takes a plot away without asking whose it is");
                }
            }
        }

        assertThat(loose)
                .describedAs("a grade is a loan of the build. Nothing lends the right to end it")
                .isEmpty();
    }

    @Test
    @DisplayName("the grade that sets things never takes a plot away")
    void thesettingsGradeDestroysNothing() throws IOException {
        List<String> wrong = new ArrayList<>();

        try (Stream<Path> walking = Files.walk(USE_CASES)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                String code = codeOf(file);
                if (code.contains("TrustGrade.SETTINGS") && code.contains("plots.delete(")) {
                    wrong.add(file.getFileName() + " accepts the settings grade and takes a plot away");
                }
            }
        }

        // The two facts in one file, which is how it would arrive: somebody adds a delete to a use case
        // that already had a settings check, and the check above still passes because isOwner is in the
        // file for a different verb.
        assertThat(wrong)
                .describedAs(
                        "requirement eleven says it in those words: a member with settings cannot" + " delete the plot")
                .isEmpty();
    }

    @Test
    @DisplayName("the sweep above finds the verbs it says it reads")
    void thesweepFindsTheVerbs() throws IOException {
        List<Verb> verbs = everyVerbThatUnmakes();

        // Without this the first guard passes by finding nothing, which a rename of one collaborator
        // would do to it quietly: five names are listed and a plugin that renamed all five is not the
        // thing being defended against.
        assertThat(verbs)
                .describedAs("this plugin can reset, clear, lay a floor, paint a wall, move a border,"
                        + " change a biome and apply a template")
                .hasSizeGreaterThan(5);
        assertThat(verbs.stream().map(Verb::name))
                .describedAs("and the two that destroy outright are among them")
                .contains("reset", "clear");
    }
}
