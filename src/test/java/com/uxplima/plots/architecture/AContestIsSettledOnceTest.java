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
 * A contest is settled once, and the result is written before anybody is paid.
 *
 * <p>A phase is read off the clock, so there is no moment when judging closes: only a moment after which
 * it is closed. Nothing can subscribe to that, so a sweep asks every minute for ever, and the only thing
 * standing between a server and paying its whole ladder once a minute is that a settled contest is never
 * settled twice.
 *
 * <p>Two things hold it and both are checked here.
 *
 * <p>The first is that the answer lives in the result store and nowhere else. A boolean field, a set of
 * ids, a cache of what has been paid: any of them would be a second record of the same fact, and it would
 * be the one that is empty after a restart. The store survives a restart, a crash halfway through paying
 * and an operator reloading the file.
 *
 * <p>The second is the order. The result is written first and the paying happens afterwards, which is the
 * opposite of the order a plot claim uses and deliberately so. A claim can be undone by giving the money
 * back; a contest cannot be unclosed. A crash between the two costs one payout an operator makes by hand;
 * a crash the other way round pays the whole ladder again on every restart, for ever.
 */
final class AContestIsSettledOnceTest {

    private static final Path SETTLING =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "application", "SettleContest.java");

    private static final Path MIGRATIONS = Path.of("src", "main", "resources", "db", "migration");

    private static final Path SWEEP =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "ContestSettlement.java");

    /**
     * A column that stores what is worked out: a paid flag, a settled flag, a phase or a score.
     *
     * <p>Read as a column declaration rather than as text anywhere in the file, because these words belong
     * in the comments explaining why the columns are not there.
     */
    private static final Pattern FORBIDDEN_COLUMN =
            Pattern.compile("(?mi)^\\s*(paid|settled|current_phase|phase)\\s+(?:varchar|int|bigint|boolean)");

    /** A field that remembers something, which is what a second record of what has been paid would look like. */
    private static final Pattern REMEMBERS =
            Pattern.compile("(?m)^\\s*private\\s+(?:final\\s+)?(?:Set|Map|List|boolean|Boolean)\\b");

    @Test
    @DisplayName("settling asks the result store and remembers nothing of its own")
    void settlingRemembersNothing() throws IOException {
        String source = Files.readString(SETTLING, StandardCharsets.UTF_8);

        assertThat(source)
                .describedAs("the question has to be asked of the store, which is the thing that survives a"
                        + " restart and a crash halfway through paying")
                .contains("results.settled(");

        List<String> remembered = new ArrayList<>();
        Matcher fields = REMEMBERS.matcher(source);
        while (fields.find()) {
            remembered.add(fields.group().strip());
        }

        assertThat(remembered)
                .describedAs("A field remembering what has been paid is a second record of the same fact, and"
                        + " it is the one that is empty after a restart. Ask the result store.")
                .isEmpty();
    }

    @Test
    @DisplayName("once per run, which is asked about the run the clock is in")
    void oncePerRunAndNotPerContest() throws IOException {
        String code = Files.readString(SETTLING, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("\\s+", "");

        // Requirement fifty seven: a contest may repeat, and a repeating contest is one file read again
        // and again. Asked about the contest rather than about the run, a weekly contest is announced,
        // built, judged and paid once and then runs every week afterwards with nothing happening at all.
        assertThat(code)
                .describedAs("a question about the contest cannot tell this week from the first week, and"
                        + " every part of a run that is never settled works: people enter, people vote,"
                        + " judging closes, and the sweep says it has been dealt with")
                .contains("results.settled(contest.id(),contest.runStartedAt(now))");
    }

    @Test
    @DisplayName("a run is forgotten once it has been paid, archived and handed back")
    void therunIsForgottenLast() throws IOException {
        String sweeping = Files.readString(SWEEP, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("\\s+", "");

        // Everything above the forgetting reads the entries: the archive photographs them, the ladder
        // pays them, and the ground hands their plots back. Forgetting first would settle a run by
        // throwing it away.
        // The call and not its semicolon: each step runs on its own, inside a lambda, so a step that fails
        // cannot stop the ones after it.
        int ground = sweeping.indexOf("ground.accept(contest)");
        int forgetting = sweeping.indexOf("forgetting.accept(contest)");

        assertThat(forgetting)
                .describedAs("a run that leaves its entries behind is next week's standing, next week's"
                        + " capacity, and a pool handing back plots it handed back last time")
                .isNotNegative()
                .isGreaterThan(ground);
    }

    @Test
    @DisplayName("the result is written before anybody is paid")
    void theresultIsWrittenFirst() throws IOException {
        String source = Files.readString(SETTLING, StandardCharsets.UTF_8);

        // The use case writes the result and hands the places back; the caller pays them. So the write has
        // to come before the return, which is what makes a crash between the two cost one payout rather
        // than repeat every one of them on every restart.
        int write = source.indexOf("results.save(");
        int handBack = source.indexOf("new Outcome.Settled(");

        assertThat(write).describedAs("settling has to write the result").isPositive();
        assertThat(write)
                .describedAs("the result is written before the places are handed to whoever pays them")
                .isLessThan(handBack);
    }

    @Test
    @DisplayName("no migration stores a score or a paid flag, because both would go stale")
    void nomigrationStoresWhatIsWorkedOut() throws IOException {
        List<String> stored = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MIGRATIONS)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String sql = Files.readString(file, StandardCharsets.UTF_8);
                Matcher columns = FORBIDDEN_COLUMN.matcher(sql);
                while (columns.find()) {
                    stored.add(file.getFileName() + " declares " + columns.group(1));
                }
            }
        }

        assertThat(stored)
                .describedAs("A paid flag, a settled flag or a stored phase is a fact that goes stale and a"
                        + " routine to fix it that only ever runs on the morning it is needed. The result"
                        + " rows already answer all three.")
                .isEmpty();
    }
}
