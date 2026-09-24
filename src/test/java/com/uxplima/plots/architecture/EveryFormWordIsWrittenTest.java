package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.uxplima.uxmlib.menu.MenuKeys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every word the window engine draws on a Bedrock form for this plugin is written in every language.
 *
 * <p>Found with a Bedrock client on a scratch server. A shop row does one thing on a click and another on a right
 * click, and a form has no right click, so the engine asks which was meant. It asks in words it reads from this
 * plugin's language files, and none were there: the question and its buttons read as their keys, in every language.
 * The page buttons and a confirmation's yes and no are read the same way.
 */
final class EveryFormWordIsWrittenTest {

    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    /** The engine's words this plugin's windows can reach. It has no colour picker, so those are not among them. */
    private static final List<String> REACHED = List.of("gui.page.", "gui.confirm.", "gui.gesture.");

    @Test
    @DisplayName("each page, confirm and gesture word the engine reads is a line of every language file")
    void everyWordIsWritten() throws IOException, IllegalAccessException {
        List<String> keys = new ArrayList<>();
        for (Field field : MenuKeys.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.get(null) instanceof String key) {
                if (REACHED.stream().anyMatch(key::startsWith)) {
                    keys.add(key);
                }
            }
        }
        assertThat(keys)
                .describedAs("the engine names its gesture, page and confirm words; finding none is a broken read")
                .hasSizeGreaterThan(8);

        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(MESSAGES)) {
            for (Path language :
                    files.filter(path -> path.toString().endsWith(".conf")).toList()) {
                var root = HoconConfigurationLoader.builder()
                        .path(language)
                        .build()
                        .load();
                for (String key : keys) {
                    if (root.node((Object[]) key.split("\\.")).virtual()) {
                        missing.add(language.getFileName() + " " + key);
                    }
                }
            }
        }
        assertThat(missing).isEmpty();
    }
}
