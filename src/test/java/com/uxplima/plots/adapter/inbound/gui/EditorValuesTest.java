package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmlib.menu.property.EditableProperty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * An editor button's value is drawn through the editor's own line, under a name no colour role owns.
 *
 * <p>{@code value} is a colour role in {@code theme.conf}, and the style pass eats a role when the catalogue loads,
 * long before any value exists. A line that took the number under that name drew the button with no number at
 * all. So the number goes in as {@code shown}, and every shipped language's value line has to ask for it by that
 * name, or that language's editor buttons are blank.
 */
final class EditorValuesTest {

    private static final Path MESSAGES = Path.of("src", "main", "resources", "messages");

    @Test
    @DisplayName("a button's value is drawn through the editor's line under the name shown, and the rest delegates")
    void theValueGoesThroughTheLine() {
        List<String> asked = new ArrayList<>();
        GuiText text = new GuiText() {
            @Override
            public Component text(Player viewer, String key, Map<String, String> placeholders) {
                asked.add(key + " " + placeholders);
                return Component.text(placeholders.getOrDefault("shown", ""));
            }

            @Override
            public Component render(String raw) {
                return Component.text(raw);
            }
        };
        EditableProperty button = Mockito.mock(EditableProperty.class);
        Mockito.when(button.valueLore(Mockito.any())).thenReturn("32");
        Mockito.when(button.label()).thenReturn("Plot size");
        Mockito.when(button.icon()).thenReturn(Material.GRASS_BLOCK);
        Player viewer = Mockito.mock(Player.class);

        EditableProperty shown = new EditorValues(text, "world.editor.value").shown(button);

        assertThat(shown.drawnValue(viewer)).contains(Component.text("32"));
        assertThat(asked).containsExactly("world.editor.value {shown=32}");
        assertThat(shown.label()).isEqualTo("Plot size");
        assertThat(shown.icon()).isEqualTo(Material.GRASS_BLOCK);
    }

    @Test
    @DisplayName("every shipped language's editor value lines ask for the value by the name it is given")
    void everyLanguageAsksForShown() throws IOException {
        List<String> blank = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> listed = Files.list(MESSAGES)) {
            files = listed.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList();
        }
        for (Path file : files) {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            for (Keys line : List.of(Keys.CONTEST_EDITOR_VALUE, Keys.WORLD_EDITOR_VALUE)) {
                String written = root.node((Object[]) line.path().split("\\.")).getString("");
                if (!written.contains("<shown>")) {
                    blank.add(file.getFileName() + " -> " + line.path());
                }
            }
        }

        assertThat(files).isNotEmpty();
        assertThat(blank)
                .describedAs("a value line without <shown> draws its buttons with no number")
                .isEmpty();
    }
}
