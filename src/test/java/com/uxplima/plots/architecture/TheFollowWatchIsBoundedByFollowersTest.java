package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The level watch walks the social graph, never the world.
 *
 * <p>A plot level is worked out from votes, visits, tips and contest places rather than stored, which is
 * the rule everywhere in this plugin and the reason nothing here goes stale. It has one cost: there is no
 * moment when a level changes, so nothing can be subscribed to and somebody has to look.
 *
 * <p>What that somebody looks at is the whole question. Every plot on the server is a sweep the size of the
 * world, and it works perfectly until the server has fifty thousand plots, at which point a timer that
 * nobody remembers writing reads every plot's votes, visits, tips and places every five minutes. The
 * builders somebody actually follows is a sweep the size of the social graph: forty builders on a server
 * with fifty thousand plots is forty builders' plots.
 *
 * <p>The two calls look almost the same at the call site, which is why this is a guard and not a comment.
 *
 * <p>What each plot was at is held in memory and seeded silently, so a restart announces nothing. That is
 * checked here too: a seed that told everybody would announce every level on the server to every follower
 * every time the server came back.
 */
final class TheFollowWatchIsBoundedByFollowersTest {

    private static final Path WATCH =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "FollowNotices.java");

    private String watch() throws IOException {
        return Files.readString(WATCH, StandardCharsets.UTF_8);
    }

    /** What the method actually does, cut out so a mention elsewhere in the file cannot pass it. */
    private String watchLevels() throws IOException {
        String source = watch();
        int start = source.indexOf("public void watchLevels()");
        assertThat(start)
                .describedAs("the watch has been renamed or removed, and this guard now proves nothing")
                .isNotNegative();
        int end = source.indexOf("\n    }", start);
        return source.substring(start, end);
    }

    @Test
    @DisplayName("the watch walks the builders people follow")
    void thewatchWalksTheFollowed() throws IOException {
        assertThat(watchLevels())
                .describedAs("this is the whole reason the watch is affordable: it has to iterate"
                        + " everybodyFollowed, which is the size of the friend list")
                .contains("everybodyFollowed()");
    }

    @Test
    @DisplayName("the watch never walks every plot on the server")
    void thewatchNeverWalksTheWorld() throws IOException {
        assertThat(watchLevels())
                .describedAs("walking every plot on the server every few minutes to work out a level each"
                        + " time is a sweep the size of the world. It passes every test on a server with"
                        + " nine plots and takes down the one with fifty thousand.")
                .doesNotContain("plots.all()");
    }

    @Test
    @DisplayName("the first pass tells nobody, so a restart announces nothing")
    void thefirstPassIsSilent() throws IOException {
        String source = watchLevels();

        assertThat(source)
                .describedAs("a watch that starts with an empty memory and no seeding flag would read every"
                        + " level as new, so coming back from a restart would announce every plot on the"
                        + " server to everybody who follows its builder")
                .contains("boolean seeding = lastSeen.isEmpty()")
                .contains("if (seeding");
    }

    @Test
    @DisplayName("a level going down is not news")
    void adropIsNotNews() throws IOException {
        assertThat(watchLevels())
                .describedAs("a plot loses points when a rating is changed or a contest place is recounted."
                        + " Only a climb is worth telling somebody about, so the comparison is one way.")
                .contains("now <= before");
    }
}
