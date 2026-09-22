package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What is trending is what is happening, and a build nobody has voted on yet is allowed to be happening.
 *
 * <p>Requirement thirty eight asks for two things and only one of them was written. "A trending score
 * decays. A recent vote <b>and a recent visit</b> weigh more than an old one, <b>so a new build can reach
 * the front page</b>." The decay was right and the visits were not there at all.
 *
 * <p>The clause after the comma is the reason for the whole requirement and it is the half that was
 * missing. <b>A new build has no votes.</b> Nobody has been in it, so nobody has rated it, so it scores
 * nothing, so it is nowhere anybody would see it, so nobody goes in it. Trending built from votes alone is
 * a front page that can only be reached by builds that are already being seen, which is the thing a
 * trending order exists to prevent and the thing every rating board in this market does instead.
 *
 * <p>Visits are the only signal a build has in its first hour, and this plugin already stores when each
 * visitor was last on a plot. Nothing read it.
 *
 * <p>One half life for both, which is a decision rather than a shortcut. Two would be two settings an
 * operator has to keep in step, and the one they forget is the second one.
 *
 * <p>What a visit is worth beside a vote is theirs. A server where building is the point and one where
 * visiting is the point want different numbers and neither is ours to choose, so it is a setting, and
 * zero is one of the answers: that is a gallery which is a rating board, and an operator is allowed to
 * want one.
 */
final class AFrontPageANewBuildCanReachTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path SCORE = MAIN.resolve(Path.of("domain", "PlotScore.java"));

    private static final Path SOURCE = MAIN.resolve(Path.of("adapter", "outbound", "PlotScores.java"));

    private static final Path SORT = MAIN.resolve(Path.of("domain", "gallery", "GallerySort.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "config.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("a visit decays into the trending score the way a vote does")
    void avisitDecaysToo() throws IOException {
        String score = codeOf(SCORE).replaceAll("\\s+", " ");

        assertThat(score)
                .describedAs("a new build has no votes, so a front page built from votes alone can only"
                        + " be reached by builds that are already being seen")
                .contains("trending += visitWeight * Math.pow(0.5d, ageSeconds / halfLifeSeconds)");
        assertThat(score)
                .describedAs(
                        "one half life for both, or an operator keeps two numbers in step and" + " forgets the second")
                .doesNotContain("visitHalfLife");
    }

    @Test
    @DisplayName("the score is built from the visits this plugin already stores")
    void thescoreReadsTheVisits() throws IOException {
        String source = codeOf(SOURCE).replaceAll("\\s+", " ");

        // The store has kept when each visitor was last on a plot since it was written. Nothing read it,
        // which is why the missing half cost a reader rather than a schema.
        assertThat(source)
                .describedAs("the visits are read rather than counted again, and the weight comes from"
                        + " the operator's file rather than from here")
                .contains("visits.lastVisitsTo(plot)")
                .contains("rules.get().trendingVisitWeight()");
    }

    @Test
    @DisplayName("the trending order still sorts on the one number that holds both")
    void theorderReadsOneNumber() throws IOException {
        String sort = codeOf(SORT).replaceAll("\\s+", " ");

        // Folded into trending rather than added beside it. A second number in the comparator would be a
        // second thing every board, placeholder and tile has to know about, and the one that forgets
        // shows a different order from the gallery.
        assertThat(sort)
                .describedAs("one concept, one number, so the gallery and the boards cannot disagree")
                .contains("case TRENDING -> Comparator.comparingDouble( (GalleryCard card) ->"
                        + " card.score().trending()) .reversed();");
    }

    @Test
    @DisplayName("what a visit is worth is written in the operator's file, and zero is one of the answers")
    void theweightIsTheOperators() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);

        assertThat(shipped)
                .describedAs("no hardcoded value an operator would want to change, and this is one they"
                        + " would: a building server and a visiting server want different numbers")
                .contains("trending-visit-weight = 0.5");
        assertThat(codeOf(Path.of(
                        "src",
                        "main",
                        "java",
                        "com",
                        "uxplima",
                        "plots",
                        "adapter",
                        "outbound",
                        "PluginSettings.java")))
                .describedAs(
                        "and a negative one is refused rather than quietly making a visit count" + " against a plot")
                .contains("rating.trending-visit-weight cannot be");
    }
}
