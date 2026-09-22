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
 * A world may change somebody's game mode. Nothing in this plugin may change what they are carrying.
 *
 * <p>This is not a hypothetical. Every plugin that has ever forced a game mode has been asked, within a
 * week, to clear the inventory with it: a creative world where players carry survival gear looks wrong, and
 * emptying a hand is four lines. Those four lines are the start of an inventory manager, and a half built
 * inventory manager is how somebody loses what they were carrying with nothing to give it back. There is no
 * undo for a cleared inventory and no log that says what was in it.
 *
 * <p>The brief says so in those words, and the reason it says so is that doing nothing is a coherent
 * answer. A creative world that hands out blocks is a thing every operator already knows how to run. Half
 * of an inventory manager is a support thread that never ends.
 *
 * <p>So this fence has two halves. The switch touches no inventory, and it is the only place in the plugin
 * that switches a mode at all: a second switch somewhere else is a second place that could grow the four
 * lines, and it would be the one nobody reads.
 *
 * <p>Requirement five: a world may force a game mode, and forcing one is all it may do.
 */
final class NoGameModeChangeTouchesAnInventoryTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    /** The one class that changes anybody's game mode. */
    private static final Path SWITCH = MAIN.resolve(Path.of("adapter", "inbound", "GameModes.java"));

    /**
     * Every way of reaching what somebody is carrying.
     *
     * <p>The ender chest is on the list on purpose. It is the one people forget is an inventory, and it is
     * the one whose contents a player would least expect a plot plugin to have an opinion about.
     */
    private static final List<String> CARRIED = List.of(
            "getInventory",
            "PlayerInventory",
            "Inventory",
            "ItemStack",
            "setItem",
            "addItem",
            "removeItem",
            "getEnderChest",
            "setItemInHand",
            "getEquipment");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("the switch never reaches what somebody is carrying")
    void itTouchesNoInventory() throws IOException {
        String code = codeOf(SWITCH);
        List<String> found = new ArrayList<>();

        for (String reaching : CARRIED) {
            if (code.contains(reaching)) {
                found.add(reaching);
            }
        }

        assertThat(found)
                .describedAs("there is no undo for a cleared inventory and no log that says what was in"
                        + " it. Splitting an inventory per world is its own product, and this plugin does"
                        + " none of it rather than half of it")
                .isEmpty();
    }

    @Test
    @DisplayName("one place in the plugin changes a game mode")
    void oneplaceSwitches() throws IOException {
        List<String> elsewhere = new ArrayList<>();

        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(SWITCH)) {
                    continue;
                }
                if (codeOf(file).contains("setGameMode(")) {
                    elsewhere.add(file.getFileName().toString());
                }
            }
        }

        assertThat(elsewhere)
                .describedAs("a second switch is a second place that could grow the four lines that empty"
                        + " a hand, and it would be the one nobody reads")
                .isEmpty();
    }

    @Test
    @DisplayName("nobody is switched before being asked whether they are excused, and the answer is acted on")
    void theexcuseComesFirst() throws IOException {
        // One method's body and not the file. The switch itself lives in a helper below this method, so
        // comparing positions across the whole file compares two methods and answers a question nobody
        // asked: this guard passed a break that asked after switching, exactly the way the shop guard
        // once did. See docs/notes/2026-09-22-a-formatter-can-pass-a-guard.md.
        String body = bodyOf(codeOf(SWITCH), "publicvoidarrived(");

        int asked = body.indexOf("hasPermission(KEEP)");
        int acted = body.indexOf("put(player,");

        assertThat(asked)
                .describedAs("staff set a mode for a reason, and a plugin that took it away on the way"
                        + " through a door would be a plugin they turn off")
                .isNotNegative();
        assertThat(acted).isNotNegative();
        assertThat(asked)
                .describedAs("the question has to be asked before the answer can matter. Asking after"
                        + " switching is a plugin that changes their mode and then decides not to")
                .isLessThan(acted);
        assertThat(body.substring(asked, acted))
                .describedAs("and the answer has to do something. A version that asks, logs it and goes"
                        + " ahead anyway is what somebody writes while keeping the diagnostics and"
                        + " removing a rule they think is in the way")
                .contains("return;");
    }

    /**
     * One method's body, cut out by counting braces.
     *
     * <p>A whole file is the wrong thing to search for an ordering. Two calls in two different methods
     * are in whatever order somebody declared the methods in, which is not an order anything runs in.
     */
    private static String bodyOf(String code, String signature) {
        String tight = code.replaceAll("\\s+", "");
        int at = tight.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "the guard is looking for '%s' and it is not there any more, so it guards"
                                + " nothing. Point it at the method this was renamed to",
                        signature)
                .isNotNegative();
        int open = tight.indexOf('{', at + signature.length());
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
    @DisplayName("the switch really switches, so a clean pass is not a plugin that forces nothing")
    void itreallySwitches() throws IOException {
        String code = codeOf(SWITCH);

        assertThat(code)
                .describedAs("if this went, every test above would pass by nothing ever changing anybody's"
                        + " mode, which is how a guard dies quietly")
                .contains("setGameMode(")
                .contains("KEEP")
                .contains("getDefaultGameMode()");
    }
}
