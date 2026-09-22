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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every milestone a follower can be told about is one something actually reports.
 *
 * <p>Requirement forty five: a player follows a builder and is told when that builder publishes a new
 * build, wins a contest place or reaches a plot level. Three things, and they are reported from three
 * places that have nothing to do with each other: a command when a plot is first named or comes out of hiding, a settlement
 * seam when a contest is paid out, and a timer that walks the plots of followed builders because a level
 * is worked out rather than stored and nothing happens at the moment one changes.
 *
 * <p><b>Three wirings is three chances to lose one silently.</b> A milestone with nobody reporting it is a
 * name in an enum, a line in the operator's config that they will write effects into, and a notice that
 * never arrives. Nothing fails: the list is read, the list is non empty, and the moment never comes.
 *
 * <p>The one at real risk is the level. It is the only one with no event behind it, so it depends on a
 * timer somebody has to remember to start, and a timer that is not started looks exactly like a server
 * where nobody has levelled up yet.
 *
 * <p>The mute is the other half of the requirement and is checked here for the same reason: it lives in
 * the list of who to tell rather than at the moment of telling, so a second way of delivering a notice
 * would not pass through it.
 */
final class EveryMilestoneReachesAFollowerTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path MILESTONES = MAIN.resolve(Path.of("domain", "social", "Milestone.java"));

    private static final Path FOLLOWING = MAIN.resolve(Path.of("application", "Following.java"));

    private static final Path NOTICES = MAIN.resolve(Path.of("adapter", "inbound", "FollowNotices.java"));

    /** A constant of the enum: a name on its own line, with or without the comma the last one lacks. */
    private static final Pattern A_MILESTONE = Pattern.compile("(?m)^    ([A-Z][A-Z_]*)\\s*(?:,|;|$)");

    /** Where a report begins. What it carries is counted out by brackets. */
    private static final Pattern A_REPORT = Pattern.compile("\\btell\\(");

    /** A milestone named inside one. */
    private static final Pattern NAMES_ONE = Pattern.compile("Milestone\\.([A-Z][A-Z_]*)");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** From an opening bracket to the one that closes it, so a nested call is not mistaken for the end. */
    private static String argumentsFrom(String code, int open) {
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '(') {
                depth++;
            } else if (character == ')') {
                depth--;
                if (depth == 0) {
                    return code.substring(open + 1, index);
                }
            }
        }
        return code.substring(open);
    }

    /** Every milestone a follower can hear about. */
    private static Set<String> everyMilestone() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        Matcher named = A_MILESTONE.matcher(codeOf(MILESTONES));
        while (named.find()) {
            found.add(named.group(1));
        }
        return found;
    }

    @Test
    @DisplayName("every milestone is reported by something outside the enum")
    void everymilestoneIsReported() throws IOException {
        Set<String> reported = new LinkedHashSet<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                if (file.equals(MILESTONES)) {
                    continue;
                }
                // Named inside a report and not merely named. The operator's effect lists are built in
                // a map keyed by milestone, so every one of them is mentioned in the settings reader: a
                // sweep for the name alone counted a setting as a report and passed the break that took
                // the only report of a level away.
                String code = codeOf(file).replaceAll("\\s+", " ");
                Matcher reports = A_REPORT.matcher(code);
                while (reports.find()) {
                    Matcher names = NAMES_ONE.matcher(argumentsFrom(code, reports.end() - 1));
                    while (names.find()) {
                        reported.add(names.group(1));
                    }
                }
            }
        }

        List<String> silent = new ArrayList<>();
        for (String milestone : everyMilestone()) {
            if (!reported.contains(milestone)) {
                silent.add(milestone + " is a name in an enum and a line in the operator's file, and the"
                        + " moment it describes never comes");
            }
        }

        assertThat(silent)
                .describedAs("nothing fails when one is lost: the list is read, the list is not empty,"
                        + " and the notice never arrives")
                .isEmpty();
    }

    @Test
    @DisplayName("the level milestone is watched, because nothing fires when a level changes")
    void thelevelIsWatched() throws IOException {
        String notices = codeOf(NOTICES).replaceAll("\\s+", " ");

        // The only one with no event behind it. A level is worked out from votes, visits, tips and contest
        // places rather than stored, so somebody has to look, and a watch that was never started looks
        // exactly like a server where nobody has levelled up yet.
        assertThat(notices)
                .describedAs("a level has no moment of its own, so it is looked for")
                .contains("public void watchLevels()")
                .contains("tell(builder, Milestone.LEVELLED,");
        assertThat(notices)
                .describedAs("and the first look tells nobody, or everybody who follows anybody is"
                        + " congratulated on every level every one of their plots already had")
                .contains("boolean seeding = lastSeen.isEmpty()");
    }

    @Test
    @DisplayName("a muted follow is left out of the list rather than told and ignored")
    void amuteIsHonoured() throws IOException {
        String following = codeOf(FOLLOWING).replaceAll("\\s+", " ");

        assertThat(following)
                .describedAs("the mute belongs to the list of who to tell, so a second way of delivering"
                        + " a notice cannot go around it")
                .contains(".filter(Follow::wantsTelling)");
        assertThat(codeOf(NOTICES))
                .describedAs("and the notice asks that list rather than the followers, which is the same"
                        + " rule read from the other end")
                .contains("following.toTellAbout(builder)");
    }

    @Test
    @DisplayName("an operator who writes no effects for a milestone turns it off")
    void anemptyListIsOff() throws IOException {
        String notices = codeOf(NOTICES).replaceAll("\\s+", " ");

        // The interaction rule this family keeps: every notice is a list the operator writes, and an empty
        // one is how they say no. Read before anybody is found, so turning a milestone off costs nothing
        // rather than costing a walk over the social graph.
        assertThat(notices.indexOf("if (list.isEmpty())"))
                .describedAs("an empty list is off, and it is answered before the work rather than after")
                .isNotNegative()
                .isLessThan(notices.indexOf("following.toTellAbout(builder)"));
    }

    @Test
    @DisplayName("the sweep above reads the milestones it says it reads")
    void thesweepReadsTheMilestones() throws IOException {
        assertThat(everyMilestone())
                .describedAs("the brief names three things a follower hears about, so a reader that finds"
                        + " one has stopped reading rather than found a shorter enum")
                .hasSizeGreaterThan(2)
                .contains("PUBLISHED", "PLACED", "LEVELLED");
    }

    /**
     * A build is announced when it is named for the first time, and not only when it comes out of hiding.
     *
     * <p>Publishing was reported from one place: a plot coming out of hiding. A plot is visible from the day it
     * is claimed, so almost nobody ever hid one, and the first of requirement forty five's three notices almost
     * never went out. The milestone's own words say naming a build is the builder saying it is finished.
     */
    @Test
    @DisplayName("naming a build for the first time is reported as published too")
    void afirstNameIsAPublication() throws IOException {
        String command = codeOf(MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotCommand.java")))
                .replaceAll("\\s+", "");

        assertThat(command)
                .describedAs("the rename reports a first name to the builder's followers")
                .contains("named.firstName()");
        assertThat(command.split("Milestone\\.PUBLISHED", -1).length - 1)
                .describedAs("two ways a build is published: coming out of hiding, and a first name")
                .isEqualTo(2);
    }
}
