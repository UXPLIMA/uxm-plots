package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A contest is a file, and everything it is is in that file.
 *
 * <p>Requirement forty eight lists what one carries: a name, a theme, a description, the schedule, the
 * entry mode, the entry fee, the capacity, the judging, the reward ladder, the effect lists and what
 * happens to its plots afterwards. Eleven things, and the list is the requirement: a contest missing one
 * of them is a contest an operator has to configure somewhere else, which is the same defect requirement
 * one names for worlds.
 *
 * <p>The effect lists were the one that was not there. A phase turn reached Discord and nothing else, so a
 * contest opened for building and every player on the server was told nothing at all. Nobody would have
 * called that a bug either: the Discord line worked, and the operator would have gone looking for the
 * chat setting and concluded there was not one.
 *
 * <p>Two of the eleven are kept beside the contest rather than on it, and that is on purpose. A reward
 * line and an effect line are things this server does; the domain decides who won and what phase it is in
 * and has no opinion about horns. So the guard asks the reader for them rather than the record, which is
 * the honest question: what matters is that one file carries them, not which class holds them after.
 *
 * <p>The last case is the one that would rot. <b>The lists a phase turn plays are this contest's own.</b>
 * A future version that reads one list out of {@code config.conf} for every contest would pass every
 * other case here and would quietly take the feature back.
 */
final class AContestIsOneFileAndSaysSoItselfTest {

    private static final Path SOURCE = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path CONTESTS = Path.of("src", "main", "resources", "contests");

    private static final Path READER = SOURCE.resolve(Path.of("adapter", "outbound", "contest", "ContestFiles.java"));

    private static final Path WATCH = SOURCE.resolve(Path.of("adapter", "inbound", "ContestWatch.java"));

    /** The nine of the eleven the spec itself carries, against the component that holds each. */
    private static final Map<String, String> ONTHESPEC = Map.ofEntries(
            Map.entry("name", "name"),
            Map.entry("theme", "theme"),
            Map.entry("description", "description"),
            Map.entry("schedule", "schedule"),
            Map.entry("entry mode", "mode"),
            Map.entry("entry fee", "entryFee"),
            Map.entry("capacity", "capacity"),
            Map.entry("judging", "judging"));

    /** The rest, which one file carries and the reader hands out beside the contest. */
    private static final Map<String, String> BESIDEIT = Map.ofEntries(
            Map.entry("reward ladder", "ladderOf"),
            Map.entry("effect lists", "effectsOf"),
            Map.entry("what happens to its plots afterwards", "Afterwards"));

    /**
     * Every key the file we ship has to write, so an operator copying it gets a whole contest.
     *
     * <p>Matched at the start of a line and never indented. A reward rung writes {@code effects} too, and
     * a pattern that allowed leading space read the rung's line as the contest's block: the first break of
     * this guard deleted the whole block and this case stayed green.
     */
    private static final List<String> KEYS = List.of(
            "name",
            "theme",
            "description",
            "entry-mode",
            "entry-fee",
            "capacity",
            "schedule",
            "judging",
            "rewards",
            "effects");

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
    @DisplayName("everything the requirement lists is carried by the contest or handed out beside it")
    void everythingTheRequirementListsIsThere() throws IOException {
        Set<String> carried = componentsOf(ContestSpec.class);
        for (Map.Entry<String, String> named : ONTHESPEC.entrySet()) {
            assertThat(carried)
                    .describedAs("requirement forty eight says a contest carries its own %s", named.getKey())
                    .contains(named.getValue());
        }

        String reader = codeOf(READER);
        for (Map.Entry<String, String> named : BESIDEIT.entrySet()) {
            assertThat(reader)
                    .describedAs(
                            "requirement forty eight says the file carries its %s, and the reader"
                                    + " never mentions %s. A thing a contest does not carry is a thing the"
                                    + " operator sets somewhere else, for every contest at once.",
                            named.getKey(), named.getValue())
                    .contains(named.getValue());
        }
    }

    @Test
    @DisplayName("the contest we ship writes every one of them, so a copy of it is a whole contest")
    void theshippedContestWritesThem() throws IOException {
        try (Stream<Path> files = Files.list(CONTESTS)) {
            List<Path> shipped = files.toList();
            assertThat(shipped).isNotEmpty();
            for (Path contest : shipped) {
                String written = Files.readString(contest, StandardCharsets.UTF_8);
                for (String key : KEYS) {
                    assertThat(written)
                            .describedAs(
                                    "%s never writes %s, so an operator writing their second contest"
                                            + " has no example of it",
                                    contest.getFileName(), key)
                            .containsPattern("(?m)^" + key + "\\s*[={\\[]");
                }
            }
        }
    }

    @Test
    @DisplayName("a phase turn plays the lists of the contest that turned, not one list for all of them")
    void thelistsAreTheContestsOwn() throws IOException {
        String watching = codeOf(WATCH);

        assertThat(watching)
                .describedAs("the watch has the contest in its hand when a phase turns. Playing anything"
                        + " but that contest's own list makes two contests on one server the same event.")
                .contains("fanfares.apply(contest.id())");
        assertThat(watching)
                .describedAs("a phase the operator wrote a list for is a phase that plays it. Restricting"
                        + " it to the two the Discord line carries is this plugin deciding which moments"
                        + " are worth hearing about.")
                .doesNotContain("ContestPhase.BUILDING ==");
    }

    @Test
    @DisplayName("every phase can be written, so no moment is one the file cannot reach")
    void everyphaseCanBeWritten() throws IOException {
        String shipped = Files.readString(CONTESTS.resolve("example.conf"), StandardCharsets.UTF_8);

        for (ContestPhase phase : ContestPhase.values()) {
            // Documented rather than switched on: the file names every phase it may write a list for,
            // whether or not the shipped example writes one.
            assertThat(shipped)
                    .describedAs(
                            "the shipped contest never names the phase '%s', so an operator writing a"
                                    + " list for it has to read our source to learn it exists",
                            phase.id())
                    .contains(phase.id());
        }
    }
}
