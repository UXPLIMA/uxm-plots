package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.uxplima.plots.adapter.inbound.gui.ContestEditor;
import com.uxplima.plots.adapter.inbound.gui.WorldEditor;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every button an editor can draw has a slot to be drawn in.
 *
 * <p>The window draws a button only where its layout has a slot for it, and says nothing about the rest. So
 * a button added to the code and not to the slot list is a button nobody ever sees, in a window that looks
 * finished. The contest editor grew from eleven buttons to sixteen; the slot list growing with it is the
 * part nothing else checks.
 *
 * <p>Three things have to agree: how many buttons the code can add, the slots the code falls back on, and
 * the slots the shipped file lists. The file is what a new server copies, and a file shorter than the code
 * makes the console say so at every boot on a server nobody has touched.
 */
final class EveryEditorButtonHasASlotTest {

    private static final Path GUI =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "gui");
    private static final Path EDITORS = Path.of("src", "main", "resources", "editors");

    /** A button added to the list, however it is reached. */
    private static final Pattern ADDED = Pattern.compile("buttons\\s*\\.\\s*add\\s*\\(");

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ContestEditor", "WorldEditor"})
    void everyButtonHasASlot(String editor) throws IOException, ReflectiveOperationException {
        Class<?> type = editor.equals("ContestEditor") ? ContestEditor.class : WorldEditor.class;
        List<Integer> fallback = slotsOf(type);
        String name = (String) type.getField("EDITOR").get(null);
        List<Integer> shipped = shippedSlots(name);
        int buttons = buttonsIn(editor);

        assertThat(buttons)
                .describedAs("no button was found, which is a pattern that stopped matching rather than an"
                        + " editor with nothing to edit")
                .isPositive();
        assertThat(fallback)
                .describedAs(editor + " can add " + buttons + " buttons and its own layout has " + fallback.size()
                        + " slots, so the rest are never drawn")
                .hasSizeGreaterThanOrEqualTo(buttons);
        assertThat(shipped)
                .describedAs("editors/" + name + ".conf is what a new server copies, and it has to place the"
                        + " buttons the code falls back on, in the same slots")
                .isEqualTo(fallback);
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> slotsOf(Class<?> type) throws ReflectiveOperationException {
        Field slots = type.getDeclaredField("SLOTS");
        slots.setAccessible(true);
        return (List<Integer>) slots.get(null);
    }

    private static List<Integer> shippedSlots(String name) throws IOException {
        ConfigurationNode root = HoconConfigurationLoader.builder()
                .path(EDITORS.resolve(name + ".conf"))
                .build()
                .load();
        List<Integer> slots = new ArrayList<>();
        for (ConfigurationNode slot : root.node("property-slots").childrenList()) {
            slots.add(slot.getInt());
        }
        return slots;
    }

    private static int buttonsIn(String editor) throws IOException {
        String code = Files.readString(GUI.resolve(editor + ".java"), StandardCharsets.UTF_8);
        Matcher added = ADDED.matcher(code);
        int count = 0;
        while (added.find()) {
            count++;
        }
        return count;
    }
}
