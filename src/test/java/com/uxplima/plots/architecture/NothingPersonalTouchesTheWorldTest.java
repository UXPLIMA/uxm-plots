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
 * A plot's personality is sent to the people standing in it, and never done to the world.
 *
 * <p>This is the whole of what makes the feature safe to have. A plot set to midnight in a thunderstorm is
 * midnight and thunder for whoever is standing in it, and dry noon one square outside. The moment any of it
 * reaches the world it is no longer a plot's personality: it is a plot raining on the farm next door, and
 * with two plots disagreeing there is no right answer to fall back to.
 *
 * <p>Three doors, and each of them is one call away.
 *
 * <p>{@code World.setTime} and {@code World.setStorm} are the obvious two. They sit one autocomplete entry
 * from {@code Player.setPlayerTime} and {@code Player.setPlayerWeather}, they are shorter to type, and they
 * work perfectly on a test server with one plot on it.
 *
 * <p>The third is the boundary. Every competitor in this market draws a plot's edge by putting a fence or a
 * wool line down, and every one of them eventually leaves it behind: the server stops mid-draw, the player
 * logs out, the plot is reset while the line is up. The builder finds a ring of wool through their house
 * and there is nothing in the plugin that knows it put it there.
 */
final class NothingPersonalTouchesTheWorldTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The three classes that make a plot feel like itself. Everything personal is in one of them. */
    private static final List<Path> PERSONAL = List.of(
            MAIN.resolve(Path.of("adapter", "inbound", "PlotFeeling.java")),
            MAIN.resolve(Path.of("adapter", "inbound", "PlotOutline.java")),
            MAIN.resolve(Path.of("application", "SetPersonality.java")));

    /** What a world lets somebody do to everybody at once. */
    private static final List<String> DONE_TO_THE_WORLD =
            List.of("setTime(", "setFullTime(", "setStorm(", "setThundering(", "setClearWeatherDuration(");

    /** What puts a block down. A boundary drawn in blocks is a boundary somebody has to dig out. */
    private static final List<String> PUTS_A_BLOCK_DOWN =
            List.of("setBlockData(", "setType(", "getBlockAt(", "BlockPlan", "PlotOperations");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("nothing personal changes the world's own hour or sky")
    void thehourAndTheSkyAreSent() throws IOException {
        List<String> found = new ArrayList<>();

        for (Path file : PERSONAL) {
            String code = codeOf(file);
            for (String call : DONE_TO_THE_WORLD) {
                if (code.contains(call)) {
                    found.add(file.getFileName() + ": " + call);
                }
            }
        }

        assertThat(found)
                .describedAs("these sit one autocomplete entry from the per-player calls, they are shorter"
                        + " to type, and they work perfectly on a test server with one plot on it. On a"
                        + " real one they are a plot raining on the farm next door.")
                .isEmpty();
    }

    @Test
    @DisplayName("the hour and the sky really are sent to a player")
    void theyaresentToAPlayer() throws IOException {
        String code = codeOf(PERSONAL.get(0));

        assertThat(code)
                .describedAs("if these went, the test above would pass by the feature not existing, which"
                        + " is the way a guard dies quietly")
                // Bare names rather than "player.", because a method reference is written
                // "player::setPlayerWeather" and a guard that missed that would fail correct code.
                .contains("setPlayerTime(")
                .contains("setPlayerWeather")
                .contains("resetPlayerTime()")
                .contains("resetPlayerWeather()");
        assertThat(code)
                .describedAs("the player's own hour, which does not move with the world's. A plot set to"
                        + " noon is noon there all night.")
                .contains("setPlayerTime(at, false)");
    }

    @Test
    @DisplayName("the boundary places no block")
    void theboundaryIsParticles() throws IOException {
        String code = codeOf(PERSONAL.get(1));
        List<String> found = new ArrayList<>();

        for (String call : PUTS_A_BLOCK_DOWN) {
            if (code.contains(call)) {
                found.add(call);
            }
        }

        assertThat(found)
                .describedAs("every competitor draws this in blocks and every one of them eventually leaves"
                        + " a ring of wool through somebody's house. A particle that was never drawn is a"
                        + " particle nobody misses.")
                .isEmpty();
        assertThat(code)
                .describedAs("drawn for the one player who asked. A particle spawned in the world is drawn"
                        + " for everybody who can see that spot, and somebody checking where their plot"
                        + " ends has not asked to light the neighbourhood up.")
                .contains("Particles.spawn(player,");
    }

    @Test
    @DisplayName("nothing else in the plugin sends a player their own hour or sky")
    void onlyOneClassSendsIt() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(PERSONAL.get(0))) {
                    continue;
                }
                String code = codeOf(file);
                if (code.contains("setPlayerTime(") || code.contains("setPlayerWeather(")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("one class sends it and one class takes it back. A second place that set"
                        + " somebody's hour would be an hour nothing resets, and the player carries it out"
                        + " of the plot and into the rest of the server.")
                .isEmpty();
    }
}
