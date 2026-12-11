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

    /** The words over a tile's blocks, the same in every window. */
    private static final String DESCRIPTION = "menu.lore.description";

    private static final String DETAILS = "menu.lore.details";

    /** The words every editor shares: the label over the value, an empty value, and the click lines. */
    private static final String NOW = "menu.editor.now";

    private static final String UNSET = "menu.editor.unset";
    private static final String TYPE = "menu.editor.type";
    private static final String STEP = "menu.editor.step";
    private static final String NEXT = "menu.editor.next";

    private final GuiText guiText;
    private final Supplier<Theme> theme;
    private final String section;

    /**
     * @param section the catalogue section the editor's words live under, such as {@code contest.editor}: its
     *     {@code crumb}, and an {@code about.<setting>} line that says what each setting does
     */
    public EditorValues(GuiText guiText, Supplier<Theme> theme, String section) {
        this.guiText = Objects.requireNonNull(guiText, "guiText");
        this.theme = Objects.requireNonNull(theme, "theme");
        this.section = Objects.requireNonNull(section, "section");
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

        /**
         * Everything under the setting's title, laid out as every other tile is: what kind of setting it is, what
         * it does, what it is now, and what a click does.
         *
         * <p>It was one line, "now" and the value, which told an operator nothing about a setting whose name did
         * not already say it, and an empty value read as "now" and nothing.
         */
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

        /** The line that says what this setting does: {@code about.<setting>} under the editor's section. */
        private String about() {
            String label = button.label();
            String own = label.startsWith(section + ".") ? label.substring(section.length() + 1) : label;
            return section + ".about." + own;
        }

        /** The property's own click line where it names one, and otherwise the one its kind of click needs. */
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
