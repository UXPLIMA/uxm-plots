package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * How many votes somebody has been paid for today is counted, never kept.
 *
 * <p>A counter is the obvious way to write this and it is wrong in four directions at once. It does not
 * survive a restart, so a server that reboots at teatime hands everybody a second day. It resets on its
 * own schedule rather than the operator's, so the cap turns over in the middle of the evening for half the
 * servers that run it. It disagrees with the votes the first time anything is deleted. And it grows with
 * the number of players who have ever voted, so it is also a leak.
 *
 * <p>The votes already carry the moment they were cast. Counting them is one pass over what one person has
 * said, which is a handful of rows, and it is right by construction: there is nothing to be out of step
 * with.
 *
 * <p>This is the same rule as everywhere else in this plugin, and it is a guard here because a cap is the
 * one place a counter looks like the simple answer.
 *
 * <p>Requirement sixty one: voting pays with a daily cap, and without the cap it is a reward farm.
 */
final class TheVoteCapIsCountedFromTheVotesTest {

    private static final Path REWARDS =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "VoteRewards.java");

    private String rewards() throws IOException {
        return Files.readString(REWARDS, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("the count comes off the votes somebody has cast")
    void thecountComesOffTheVotes() throws IOException {
        assertThat(rewards())
                .describedAs("the votes already carry when they were cast, so the count is a pass over them"
                        + " and nothing else")
                .contains("votes.castBy(voter)");
    }

    /** A field declaration, which is a private something with a name and no bracket after it. */
    private static final java.util.regex.Pattern FIELD =
            java.util.regex.Pattern.compile("private (?:final )?[\\w.<>,?\\[\\] ]+ \\w+\\s*[;=]");

    @Test
    @DisplayName("nothing about a voter is held between calls")
    void nothingIsHeld() throws IOException {
        String source = rewards();

        assertThat(source)
                .describedAs("a counter per voter does not survive a restart, resets on its own schedule"
                        + " rather than the operator's, disagrees with the votes the first time anything is"
                        + " deleted, and grows with everybody who has ever voted")
                .doesNotContain("HashMap")
                .doesNotContain("AtomicInteger");

        java.util.List<String> fields = FIELD.matcher(source)
                .results()
                .map(java.util.regex.MatchResult::group)
                .filter(field -> !field.contains("ContestVoteRepository votes")
                        && !field.contains("Supplier<Rules> rules")
                        && !field.contains("Clock clock"))
                .toList();

        assertThat(fields)
                .describedAs("the three collaborators are the whole of what this holds. A fourth field is a"
                        + " cache of something it can count, and a cache of a count is the thing this"
                        + " class exists to not have.")
                .isEmpty();
    }

    @Test
    @DisplayName("the day is the operator's day and not the machine's")
    void thedayIsTheOperators() throws IOException {
        String source = rewards();

        assertThat(source)
                .describedAs("a cap that turned over at the machine's midnight would turn over in the"
                        + " middle of the evening for half the servers that run it")
                .contains("ZoneId day")
                .contains("LocalDate.ofInstant");
        assertThat(source)
                .describedAs("a day worked out from a duration since some epoch is a day that drifts"
                        + " against the calendar, which is what a player counts in")
                .doesNotContain("Duration.ofDays");
    }

    @Test
    @DisplayName("the vote being asked about is one of the ones counted")
    void thevoteAskedAboutIsCounted() throws IOException {
        assertThat(rewards())
                .describedAs("the count includes the vote just written, so the comparison has to be greater"
                        + " than rather than greater or equal, or the cap pays one too many every day")
                .contains("today > how.perDay()");
    }
}
