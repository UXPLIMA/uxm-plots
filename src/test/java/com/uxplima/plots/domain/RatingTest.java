package com.uxplima.plots.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * One opinion, however many parts it is given in.
 *
 * <p>This is the thing every product in this market gets wrong the moment it adds categories: three parts
 * become three rows, three stars and three contributions, and one person counts three times. What a vote is
 * worth to an average is one number here, and the record refuses to hold an overall that disagrees with its
 * parts.
 */
final class RatingTest {

    private static final PlotId PLOT = PlotId.of("creative", 1, 1);

    private static final UUID VOTER = UUID.nameUUIDFromBytes("voter".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");

    @Test
    @DisplayName("a vote with no parts is worth the number they gave")
    void aplainVoteIsWorthItself() {
        Rating rating = Rating.plain(PLOT, VOTER, new Stars(4), NOW);

        assertThat(rating.score()).isEqualTo(4.0d);
        assertThat(rating.byCategory()).isEmpty();
    }

    @Test
    @DisplayName("a vote in parts is worth one number, and it is the exact mean")
    void avoteInPartsIsWorthOneNumber() {
        Rating rating = Rating.scored(PLOT, VOTER, parts(5, 4, 4), NOW);

        assertThat(rating.score())
                .describedAs("the exact mean and not the rounded one: a voter who said five, four and four"
                        + " said four and a third, and rounding that before it reaches an average throws a"
                        + " third of a star away on every vote in the same direction")
                .isEqualTo(13.0d / 3.0d);
    }

    @Test
    @DisplayName("the whole number is worked out from the parts and never passed in")
    void thewholeNumberComesFromTheParts() {
        assertThat(Rating.scored(PLOT, VOTER, parts(5, 4, 4), NOW).stars()).isEqualTo(new Stars(4));
        assertThat(Rating.scored(PLOT, VOTER, parts(5, 5, 4), NOW).stars()).isEqualTo(new Stars(5));
    }

    @Test
    @DisplayName("a vote whose overall disagrees with its parts cannot be made at all")
    void adisagreeingVoteIsRefused() {
        assertThatThrownBy(() -> new Rating(PLOT, VOTER, new Stars(5), parts(1, 1, 1), NOW))
                .describedAs("one number in the gallery and another on the plot is the kind of wrong that"
                        + " nobody ever notices")
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("changing one part leaves the rest of what they said alone")
    void changingOnePartKeepsTheRest() {
        Rating first = Rating.scored(PLOT, VOTER, parts(5, 4, 4), NOW);

        Rating second = first.scoring("b", new Stars(1), NOW.plusSeconds(60L));

        assertThat(second.byCategory())
                .describedAs(
                        "changing your mind about the detail of a build is not changing your mind" + " about the build")
                .containsExactly(
                        Map.entry("a", new Stars(5)), Map.entry("b", new Stars(1)), Map.entry("c", new Stars(4)));
        assertThat(second.score()).isEqualTo(10.0d / 3.0d);
    }

    @Test
    @DisplayName("the parts keep the order the operator wrote them in")
    void thepartsKeepTheirOrder() {
        Rating rating = Rating.scored(PLOT, VOTER, parts(5, 4, 3), NOW);

        assertThat(rating.byCategory().keySet())
                .describedAs("the order they were written in is the order every window draws them in, and"
                        + " an immutable map makes no promise about the order it hands them back")
                .containsExactly("a", "b", "c");
    }

    @Test
    @DisplayName("a vote scored in no parts at all is not a vote in parts")
    void anemptyScoredVoteIsRefused() {
        assertThatThrownBy(() -> Rating.scored(PLOT, VOTER, Map.of(), NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Map<String, Stars> parts(int... given) {
        Map<String, Stars> parts = new LinkedHashMap<>();
        List<String> names = List.of("a", "b", "c");
        for (int at = 0; at < given.length; at++) {
            parts.put(names.get(at), new Stars(given[at]));
        }
        return parts;
    }
}
