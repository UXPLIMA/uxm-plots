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
 * Shutting the door is not the same as leaving the room, and the gallery only knows the second one.
 *
 * <p>Requirement forty three: a visit policy per plot, open to everyone, trusted only or closed, and <b>a
 * closed plot is still listed unless its owner hides it</b>. Two switches that sound like one.
 *
 * <p>The mistake anybody would make is helpful. A closed plot cannot be visited, so why put it on the
 * front page. Because a build is worth looking at from the boundary, because the rating and the tips and
 * the guestbook are all still there to read, and because the owner who wanted to disappear has a second
 * switch for exactly that and did not throw it. Filtering closed plots out of the gallery takes a decision
 * away from the owner and gives it to whoever wrote the query.
 *
 * <p>It is also the change that looks like a bug fix. Somebody reports that clicking a closed plot in the
 * gallery says no, and the smallest patch is to stop listing them. The patch is wrong and the report is
 * about a message.
 *
 * <p>So the two are held apart in both directions: the gallery and the boards know only about hiding, and
 * the policy is asked where somebody tries to go in. A policy that filtered nothing would be the opposite
 * failure and is worth as little.
 */
final class AClosedPlotIsStillOnTheFrontPageTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path QUERY = MAIN.resolve(Path.of("domain", "gallery", "GalleryQuery.java"));

    private static final Path BOARDS = MAIN.resolve(Path.of("application", "Leaderboards.java"));

    private static final Path TRAVEL = MAIN.resolve(Path.of("adapter", "inbound", "command", "PlotTravel.java"));

    private static final Path SETTING = MAIN.resolve(Path.of("application", "SetListing.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("nothing that lists a plot asks what its visit policy is")
    void listingNeverAsksThePolicy() throws IOException {
        List<String> filtered = new ArrayList<>();

        for (Path reader : List.of(QUERY, BOARDS)) {
            String code = codeOf(reader);
            if (code.contains("VisitPolicy") || code.contains(".policy()")) {
                filtered.add(reader.getFileName() + " reads the visit policy while deciding what to show");
            }
        }

        assertThat(filtered)
                .describedAs("a closed plot is still a build worth looking at from the boundary, and its"
                        + " owner has a second switch for disappearing which they did not throw")
                .isEmpty();
    }

    @Test
    @DisplayName("what lists a plot asks only whether it is hidden")
    void listingAsksAboutHiding() throws IOException {
        // The other half. A gallery that asked neither question would pass the test above and show a plot
        // whose owner had asked to be left alone, which is the failure that matters to a person.
        assertThat(codeOf(QUERY))
                .describedAs("hiding is the one thing that takes a plot off the front page")
                .contains("card.listing().listed()");
        assertThat(codeOf(BOARDS))
                .describedAs("and a board is a front page too, so it obeys the same switch")
                .contains("card.listing().listed()");
    }

    @Test
    @DisplayName("the policy decides who may go in, so it is not a switch that does nothing")
    void thepolicyGuardsTheDoor() throws IOException {
        assertThat(codeOf(TRAVEL))
                .describedAs("a policy nothing asks is a setting an owner throws and watches do nothing,"
                        + " which is the opposite failure and worth as little")
                .contains("admits(player.getUniqueId())");
    }

    @Test
    @DisplayName("setting one of the two never changes the other")
    void thetwoSwitchesStayApart() throws IOException {
        String setting = codeOf(SETTING).replaceAll("\\s+", " ");

        // They live in one record and are set by two verbs a line apart. A withPolicy that also cleared
        // hidden, or the other way round, would make the pair a single switch wearing two names, and the
        // owner would find out by disappearing.
        //
        // The closing bracket is part of the text on purpose. Without it the break that wrote
        // `withPolicy(policy).withHidden(false)` still held the string this asks for, and the guard passed
        // on the one change it exists to stop: a substring is not a statement.
        assertThat(setting)
                .describedAs("the policy verb changes the policy and stops there")
                .contains("listing -> listing.withPolicy(policy));");
        assertThat(setting)
                .describedAs(
                        "and the hiding verb changes hiding and stops there, so neither drags the" + " other along")
                .contains("listing -> listing.withHidden(hidden));");
    }

    @Test
    @DisplayName("the files this reads are the ones that decide what a player sees")
    void thefilesAreTheRightOnes() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Path file : List.of(QUERY, BOARDS, TRAVEL, SETTING)) {
            if (!Files.exists(file)) {
                missing.add(file.getFileName().toString());
            }
        }

        // Without this a rename leaves every check above reading a file that is not there, and a guard
        // that throws is at least loud; one that quietly reads an empty string is not.
        assertThat(missing)
                .describedAs("this guard names four files, and a rename of any of them has to be a red"
                        + " build rather than a quiet pass")
                .isEmpty();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            assertThat(walking.filter(path -> path.toString().endsWith("VisitPolicy.java"))
                            .count())
                    .describedAs("and the policy itself still exists, or there are no three choices left")
                    .isEqualTo(1);
        }
    }
}
