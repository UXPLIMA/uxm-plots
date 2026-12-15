package com.uxplima.plots.adapter.inbound.gui;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmlib.gui.style.Lore;
import com.uxplima.uxmlib.menu.property.EditableProperty;
import com.uxplima.uxmlib.menu.property.NumberProperty;
import com.uxplima.uxmlib.menu.property.PropertyClick;
import com.uxplima.uxmlib.menu.property.TextProperty;
import com.uxplima.uxmlib.text.style.Theme;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class EditorValues {

    private static final String DESCRIPTION = "menu.lore.description";

    private static final String DETAILS = "menu.lore.details";

    private static final String NOW = "menu.editor.now";

    private static final String UNSET = "menu.editor.unset";
    private static final String TYPE = "menu.editor.type";
    private static final String STEP = "menu.editor.step";
    private static final String NEXT = "menu.editor.next";

    private final GuiText guiText;
    private final Supplier<Theme> theme;
    private final String section;

    public EditorValues(GuiText guiText, Supplier<Theme> theme, String section) {
        this.guiText = Objects.requireNonNull(guiText, "guiText");
        this.theme = Objects.requireNonNull(theme, "theme");
        this.section = Objects.requireNonNull(section, "section");
    }

    public EditableProperty shown(EditableProperty button) {
        return new Shown(Objects.requireNonNull(button, "button"));
    }

    public Component drawn(Player viewer, String key, Map<String, String> placeholders) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(placeholders, "placeholders");
        return guiText.text(viewer, key, placeholders);
    }

    public String word(Player viewer, String key, Map<String, String> placeholders) {
        return PlainTextComponentSerializer.plainText().serialize(drawn(viewer, key, placeholders));
    }

    private final class Shown implements EditableProperty {

        private final EditableProperty button;

        private Shown(EditableProperty button) {
            this.button = button;
        }

        @Override
        public String label() {
            return button.label();
        }

        @Override
        public String valueLore(Player viewer) {
            return button.valueLore(viewer);
        }

        @Override
        public Optional<Component> drawnValue(Player viewer) {
            String shown = button.valueLore(viewer);
            Component value = shown.isBlank() ? guiText.text(viewer, UNSET) : Component.text(shown);
            Lore lore = Lore.of(theme.get())
                    .crumb(guiText.text(viewer, section + ".crumb"))
                    .description(guiText.text(viewer, DESCRIPTION), guiText.text(viewer, about()))
                    .details(guiText.text(viewer, DETAILS))
                    .row(guiText.text(viewer, NOW), value)
                    .action(guiText.text(viewer, action()));
            return Optional.of(lore.build());
        }

        private String about() {
            String label = button.label();
            String own = label.startsWith(section + ".") ? label.substring(section.length() + 1) : label;
            return section + ".about." + own;
        }

        @Override
        public String action() {
            if (!button.action().isEmpty()) {
                return button.action();
            }
            if (button instanceof NumberProperty) {
                return STEP;
            }
            return button instanceof TextProperty ? TYPE : NEXT;
        }

        @Override
        public Material icon() {
            return button.icon();
        }

        @Override
        public void onClick(PropertyClick click) {
            button.onClick(click);
        }
    }
}
