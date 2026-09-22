package com.uxplima.plots.adapter.inbound.gui;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmlib.menu.property.EditableProperty;
import com.uxplima.uxmlib.menu.property.PropertyClick;
import org.jspecify.annotations.NullMarked;

/**
 * How every editor of this plugin draws the value under a button.
 *
 * <p>The menu engine draws a value it is not handed already painted by putting it through the editor's
 * value line under the name {@code value}, and {@code value} is a colour role of {@code theme.conf}. The
 * style pass eats a role when the catalogue loads, long before any value exists, so that name can never
 * reach the line and the number would simply not be there. The library says so in the log, which is how
 * this was found rather than shipped.
 *
 * <p>So the line is drawn here, under a name no role owns, and every button of every editor goes through
 * it. One line, one shape, and no button that reads differently from the nine beside it.
 *
 * <p>It is one class rather than a copy per editor because it is one rule about one collision. A second
 * copy would be a second answer to how a value is drawn, and the one nobody reads is the one that drifts.
 */
@NullMarked
public final class EditorValues {

    /** The name the value goes into the line under. Nothing in {@code theme.conf} owns it. */
    private static final String PLACEHOLDER = "shown";

    private final GuiText guiText;
    private final String valueLine;

    /**
     * @param valueLine the catalogue path of the line a value is drawn into, which each editor owns
     */
    public EditorValues(GuiText guiText, String valueLine) {
        this.guiText = Objects.requireNonNull(guiText, "guiText");
        this.valueLine = Objects.requireNonNull(valueLine, "valueLine");
    }

    /** A button whose current value is drawn by this editor's own line. */
    public EditableProperty shown(EditableProperty button) {
        return new Shown(Objects.requireNonNull(button, "button"));
    }

    /** A catalogue line, painted for one viewer. */
    public Component drawn(Player viewer, String key, Map<String, String> placeholders) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(placeholders, "placeholders");
        return guiText.text(viewer, key, placeholders);
    }

    /** The same line with nothing left of its markup, which is what a plain valued button wants. */
    public String word(Player viewer, String key, Map<String, String> placeholders) {
        return PlainTextComponentSerializer.plainText().serialize(drawn(viewer, key, placeholders));
    }

    /** {@link #shown}, as a class, because an anonymous one cannot carry the reason. */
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
            return Optional.of(drawn(viewer, valueLine, Map.of(PLACEHOLDER, button.valueLore(viewer))));
        }

        @Override
        public String action() {
            return button.action();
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
