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
 * Arriving on a plot is one rule, and one place answers it.
 *
 * <p>A plot can be closed three ways: its owner turns the entry flag off, its owner sets the visit policy
 * to trusted or closed, or its owner bans somebody. Every one of those was decided by the visit command
 * alone, so every one of them had the same three ways round it: walk in over the wall, throw an ender
 * pearl over it, or eat a chorus fruit through it.
 *
 * <p>That is the shape of the defect and it is why this is one rule rather than three. A rule split over
 * four doors is a rule that is wrong at whichever door somebody forgot, and the door somebody forgets is
 * always the one nobody uses on purpose: a pearl is not how you visit a plot, it is how you get into one
 * that will not let you visit.
 *
 * <p>So a step and a teleport ask the same question of the same method, the method asks all three ways a
 * plot can be closed, and nothing else in the plugin turns anybody back at a boundary.
 */
final class ArrivingIsOneRuleTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The one place. */
    private static final Path ARRIVING = MAIN.resolve(Path.of("adapter", "inbound", "listener", "EntryListener.java"));

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method's body, cut out by counting braces. */
    private static String bodyOf(String code, String signature) {
        String tight = code.replaceAll("\\s+", "");
        int at = tight.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        int open = tight.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < tight.length(); index++) {
            char character = tight.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return tight.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    @Test
    @DisplayName("a step and a teleport ask the same method")
    void bothDoorsAskTheSameQuestion() throws IOException {
        String code = codeOf(ARRIVING).replaceAll("\\s+", "");

        assertThat(code)
                .describedAs("a pearl is not how you visit a plot, it is how you get into one that will"
                        + " not let you visit. A rule that watched only the walking would watch the one"
                        + " way in that already asked")
                .contains("publicvoidonMove(PlayerMoveEventevent)")
                .contains("publicvoidonTeleport(PlayerTeleportEventevent)");

        int moved = code.indexOf("publicvoidonMove(");
        int teleported = code.indexOf("publicvoidonTeleport(");

        assertThat(code.substring(moved, teleported))
                .describedAs("both call the one method rather than each deciding for itself")
                .contains("stoppedAtTheWall(");
        assertThat(code.substring(teleported)).contains("stoppedAtTheWall(");
    }

    @Test
    @DisplayName("no teleport cause is named, so a cause the server renames cannot open a door")
    void nocauseIsNamed() throws IOException {
        String code = codeOf(ARRIVING);

        assertThat(code)
                .describedAs("Minecraft renamed the chorus fruit's own cause and deprecated the old one."
                        + " A rule written against a list of causes is a rule with a hole in it the day"
                        + " the list changes, and nothing would say which hole")
                .doesNotContain("TeleportCause")
                .doesNotContain("ENDER_PEARL")
                .doesNotContain("CHORUS_FRUIT");
    }

    @Test
    @DisplayName("the rule asks all three ways a plot can be closed")
    void theruleAsksAllThree() throws IOException {
        String body = bodyOf(codeOf(ARRIVING), "privatebooleanstoppedAtTheWall(");

        assertThat(body)
                .describedAs("the flag is the owner saying not yet, the policy is the owner saying not"
                        + " you, and the ban is inside the policy. A rule that asked two of the three"
                        + " would be a plot that is closed except one way")
                .contains("PlotFlag.ENTRY")
                .contains("admits(player.getUniqueId())");
        assertThat(body)
                .describedAs("and the owner, their crew and the bypass are excused before any of it")
                .contains("mayBuild.here(player,to)");

        int excused = body.indexOf("mayBuild.here(player,to)");
        int refused = body.indexOf("PlotFlag.ENTRY");

        assertThat(excused)
                .describedAs("asked after the refusal, the owner of a closed plot is refused their own" + " build")
                .isLessThan(refused);
    }

    @Test
    @DisplayName("nothing else in the plugin turns somebody back at a boundary")
    void oneplaceTurnsThemBack() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(ARRIVING)) {
                    continue;
                }
                String code = codeOf(file).replaceAll("\\s+", "");
                if (code.contains("onMove(PlayerMoveEventevent)") && code.contains("setCancelled(true)")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("a second listener that cancels a move is a second rule about who may be"
                        + " where, and the one nobody reads is the one that disagrees")
                .isEmpty();
    }
}
