package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.safety.ItemRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every crash item rule has its own switch, ships off, and costs nothing when it is off.
 *
 * <p>Requirement twenty one, written out: "every one of these switches off on its own. A server that wants
 * none of it writes that." It is a promise about a plugin being installable, and it is the promise every
 * protection plugin in this market breaks. They ship one switch for the lot, or they ship it on, and the
 * first server that legitimately hands out unbreakable tools has to choose between that and the crash book
 * check.
 *
 * <p>Three things hold it and they are different failures.
 *
 * <p><b>A switch each.</b> One rule missing from the file is a rule nobody can turn off, and it will be
 * found by the operator who needs to.
 *
 * <p><b>Off in the shipped file.</b> A plugin that starts taking people's items the day it is installed is
 * a plugin that gets uninstalled the same day, whatever the items were.
 *
 * <p><b>Nothing measured when they are all off.</b> The check hangs off an inventory click, which is the
 * busiest event a creative server has. A server running none of this must pay one boolean, not a pass over
 * every stack's NBT.
 */
final class EverySafetyRuleSwitchesOffAloneTest {

    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    private static final Path LISTENER = Path.of(
            "src",
            "main",
            "java",
            "com",
            "uxplima",
            "plots",
            "adapter",
            "inbound",
            "listener",
            "CrashItemListener.java");

    private static final Path MEASURE =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "ItemMeasure.java");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("every rule has its own switch in the shipped file")
    void aswitchEach() throws IOException {
        String shipped = Files.readString(CONFIG, StandardCharsets.UTF_8);
        List<String> missing = new ArrayList<>();

        for (ItemRule rule : ItemRule.values()) {
            if (!shipped.contains(rule.id() + " = ")) {
                missing.add(rule.id());
            }
        }

        assertThat(missing)
                .describedAs("a rule with no line in the file is a rule nobody can turn off, and it will"
                        + " be found by the operator who needs to")
                .isEmpty();
    }

    @Test
    @DisplayName("every one of them ships off")
    void allShipOff() throws IOException {
        String shipped = Files.readString(CONFIG, StandardCharsets.UTF_8);
        List<String> on = new ArrayList<>();

        for (ItemRule rule : ItemRule.values()) {
            if (shipped.contains(rule.id() + " = true")) {
                on.add(rule.id());
            }
        }

        assertThat(on)
                .describedAs("a plugin that starts taking people's items the day it is installed is a"
                        + " plugin that gets uninstalled the same day, whatever the items were")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing is measured when they are all off")
    void nothingIsMeasuredWhenOff() throws IOException {
        String code = codeOf(LISTENER);
        int asks = code.indexOf("how.asksAnything()");
        int measures = code.indexOf("ItemMeasure.of(");

        assertThat(asks)
                .describedAs("the listener hangs off an inventory click, which is the busiest event a"
                        + " creative server has")
                .isNotNegative();
        assertThat(asks)
                .describedAs("a server running none of this pays one boolean, not a pass over every" + " stack's NBT")
                .isLessThan(measures);
    }

    @Test
    @DisplayName("nothing is read off a stack for a rule that is off")
    void nothingIsReadPerRule() throws IOException {
        String code = codeOf(MEASURE);
        List<String> unguarded = new ArrayList<>();

        // Each of the six things that costs a read is behind its own rule being asked. The stack size is
        // the seventh and it is free: it is a field on the stack rather than anything in its NBT.
        for (ItemRule rule : ItemRule.values()) {
            if (rule == ItemRule.ILLEGAL_STACK) {
                continue;
            }
            if (!code.contains("limits.asks(ItemRule." + rule.name() + ")")) {
                unguarded.add(rule.id());
            }
        }

        assertThat(unguarded)
                .describedAs("reading a book's pages, a potion's effects or a head's profile costs"
                        + " something, and a rule that is off must not be paid for")
                .isEmpty();
    }
}
