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
 * A plot's sound is sent again while somebody stands there, and to nobody else, and it stops when they go.
 *
 * <p>Requirement thirty three offers an owner a disc <b>or a sound loop</b>. The plugin offered a disc: the
 * sound was sent the moment somebody arrived and never again. A disc runs for minutes and that is right for
 * a disc, but a cave hum is thirteen seconds long, so a plot with one on it was thirteen seconds of
 * ambience and then silence for as long as anybody stood there. The shipped catalogue's own comment said
 * "a disc or a sound loop" and had said so since the file was written.
 *
 * <p>Nobody reports that either. It plays. It just stops, and the owner assumes that is what the sound is.
 *
 * <p>Three things hold it and they are different in kind. The loop goes round only for somebody who has not
 * moved, because a player who walked onto another plot is being sent that plot's sound and a loop that
 * followed them would be two. The length comes from the entry rather than from the sender, because whether
 * a sound repeats is a fact about the sound. And it is sent to a player and never to a world, which is the
 * rule the whole feature rests on and which {@code NothingPersonalTouchesTheWorldTest} holds from the other
 * side.
 */
final class ASoundLoopFollowsThePlayerTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path FEELING = MAIN.resolve(Path.of("adapter", "inbound", "PlotFeeling.java"));

    private static final Path CATALOGUE = MAIN.resolve(Path.of("adapter", "outbound", "PersonalityCatalogue.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "catalogues", "personality.conf");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces, so a question is asked where it runs. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "there is no method matching '%s' any more, so this guard is reading"
                                + " something that is not there",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("the loop goes round only for somebody standing where they were")
    void theloopOnlyGoesRoundForSomebodyWhoStayed() throws IOException {
        String tick = bodyOf(codeOf(FEELING), "void tick(").replaceAll("\\s+", "");

        int stayed = tick.indexOf("already.personality().equals(wanted)");
        assertThat(stayed)
                .describedAs(
                        "this is the branch for somebody who has not moved and whose owner has" + " changed nothing")
                .isNotNegative();
        assertThat(tick.indexOf("loopIsDue("))
                .describedAs("a player who walked onto another plot is being sent that plot's sound. A"
                        + " loop that followed them out would be two sounds at once")
                .isGreaterThan(stayed)
                .isLessThan(tick.indexOf("takeBack("));
    }

    @Test
    @DisplayName("going round again writes down when it went, or it goes round every tick")
    void goingRoundIsWrittenDown() throws IOException {
        String tick = bodyOf(codeOf(FEELING), "void tick(").replaceAll("\\s+", "");

        int played = tick.indexOf("sendMusic(player,wanted)");
        assertThat(played).isNotNegative();
        // Before the branch ends, and not merely somewhere later in the method. The first draft of this
        // asked whether the clock was read anywhere after the replay, and the arrival path further down
        // reads it too: a break that took the write out passed.
        assertThat(tick.indexOf("clock.instant()", played))
                .describedAs("without writing the time down, the loop is due again on the very next tick"
                        + " and every tick after it, which is the same sound five times a second")
                .isNotNegative()
                .isLessThan(tick.indexOf("continue;", played));
    }

    @Test
    @DisplayName("whether a sound repeats is a fact about the sound, not about the sender")
    void thelengthBelongsToTheEntry() throws IOException {
        String body = bodyOf(codeOf(FEELING), "boolean loopIsDue(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a sender that decided for itself would have to know which sounds are discs,"
                        + " and the answer to that is a list nobody can keep")
                .contains("dueAgain(")
                .doesNotContain("Duration")
                .doesNotContain("isBefore(");
        assertThat(bodyOf(codeOf(CATALOGUE), "boolean dueAgain(").replaceAll("\\s+", ""))
                .describedAs("an entry with no length is never due again. Got this backwards and every"
                        + " disc on the server plays its first note over and over")
                .contains("loops()&&");
    }

    @Test
    @DisplayName("the sound stops when they leave, which is the same call that stops a disc")
    void itstopsWhenTheyLeave() throws IOException {
        String body = bodyOf(codeOf(FEELING), "void takeBack(").replaceAll("\\s+", "");

        assertThat(body)
                .describedAs("a loop nobody stopped is a sound that follows somebody across the server"
                        + " until they log out")
                .contains("player.stopSound(");
    }

    @Test
    @DisplayName("an hour and a sky are sent to a player and never set on the world")
    void theworldsOwnHourIsNeverTouched() throws IOException {
        String feeling = codeOf(FEELING).replaceAll("\\s+", "");

        // Requirement thirty five: time and weather are per plot, sent to the players inside it, and the
        // server's own never change. The false on setPlayerTime is the whole of the first half: a plot
        // set to noon is noon there all night rather than an offset that drifts with the world.
        assertThat(feeling)
                .describedAs("a plot that made it noon would be a plot that made it noon on the farm next"
                        + " door, and there is no undoing that for the people who were asleep")
                .contains("player.setPlayerTime(at,false)")
                .contains("player::setPlayerWeather");

        List<String> touched = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = codeOf(file).replaceAll("\\s+", "");
                for (String call : List.of(".setTime(", ".setStorm(", ".setThundering(", ".setFullTime(")) {
                    if (code.contains(call)) {
                        touched.add(file.getFileName() + " calls " + call);
                    }
                }
            }
        }

        assertThat(touched)
                .describedAs("the server's own time and weather are not this plugin's to change, and the"
                        + " call that would do it reads exactly like the one that does not")
                .isEmpty();
    }

    @Test
    @DisplayName("what is sent is asked apart from what is chosen, because a theme is chosen and sent to nobody")
    void whatIsSentIsItsOwnQuestion() throws IOException {
        String feeling = codeOf(FEELING).replaceAll("\\s+", "");

        // The fifth personality choice is the hologram theme, which changes the sign everybody outside the
        // plot reads and is sent to nobody inside it. Asking "has this plot chosen anything" here counted
        // every visitor to such a plot as being sent something, and sent them nothing.
        assertThat(feeling)
                .describedAs("a plot whose owner picked only a theme has chosen something and has nothing"
                        + " to send anybody, and the doctor's count is the only place that showed")
                .contains("!wanted.sendsAnything()")
                .doesNotContain("wanted.isPlain()");
    }

    @Test
    @DisplayName("the shipped catalogue shows an operator how to write one")
    void theshippedCatalogueShowsIt() throws IOException {
        String shipped = Files.readString(SHIPPED, StandardCharsets.UTF_8);

        assertThat(shipped.split("loop-seconds", -1).length - 1)
                .describedAs("explained once and used once. This file promised a disc or a sound loop"
                        + " before either existed, and an operator learns a setting from an example far"
                        + " sooner than from a paragraph about it")
                .isGreaterThanOrEqualTo(2);
    }
}
