package com.uxplima.plots.adapter.inbound.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.common.Log;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpecs;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.Nullable;

/**
 * The window files, read and opened.
 *
 * <p>A window is a file under {@code menus/}, written out from the jar on every start where it is missing. An
 * operator who deletes one and reloads takes the window away until the next start writes it back, rather than
 * breaking it: the plugin forgets it, and the command that opens it answers in chat instead of throwing. A
 * window is switched off for good by switching off the command that opens it.
 *
 * <p>Opening one here is also what makes this plugin work for a Bedrock player. The engine holds the
 * detector and the screen, so a window opened on somebody playing on a phone is drawn as a native form and
 * not as a chest they cannot use properly. Nothing in this plugin asks whether a viewer is on Bedrock.
 */
public final class Windows {

    private final Menus menus;
    private final Messages messages;
    private final Path dataFolder;
    private final Log log;
    private final List<String> registered = new ArrayList<>();

    public Windows(Menus menus, Messages messages, Path dataFolder, Log log) {
        this.menus = Objects.requireNonNull(menus, "menus");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.log = Objects.requireNonNull(log, "log");
    }

    /** Read one window from {@code menus/<id>.conf}, or forget it when the file is gone. */
    public void read(String id, int rows) {
        Objects.requireNonNull(id, "id");
        String resource = "menus/" + id + ".conf";
        if (!Files.isRegularFile(dataFolder.resolve(resource))) {
            menus.unregisterSpec(id);
            registered.remove(id);
            return;
        }
        menus.registerSpec(id, MenuSpecs.loadOrBundled(resource, dataFolder, rows, log));
        if (!registered.contains(id)) {
            registered.add(id);
        }
    }

    /** Open a window on a subject, or say in chat that the file is gone. */
    public void open(Player viewer, String id, @Nullable Object subject) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(id, "id");
        if (menus.registeredSpec(id).isEmpty()) {
            messages.send(viewer, Keys.MENU_MISSING, Text.placeholder("menu", id));
            return;
        }
        menus.open(viewer, id, subject);
    }

    /**
     * The items of {@code spec} that sit in a slot one of its lists is paged through, by name.
     *
     * <p>A page turn writes over its own slots, so a button in one of them is a button a player loses on the
     * second page. A window is a file and a file is edited while the server runs, so this is reported rather
     * than refused: an operator who moved a button gets the reason in the console and keeps a server that
     * starts.
     */
    public static List<String> overwritten(MenuSpec spec) {
        Objects.requireNonNull(spec, "spec");
        Set<Integer> paged = new LinkedHashSet<>();
        spec.items().values().stream()
                .filter(item -> item.list().isPresent())
                .forEach(item -> paged.addAll(item.slots().slots()));
        List<String> found = new ArrayList<>();
        spec.items().forEach((name, item) -> {
            if (item.list().isEmpty()
                    && item.priority() > 1
                    && !shownOnlyWithNothingToPage(item)
                    && item.slots().slots().stream().anyMatch(paged::contains)) {
                found.add(name);
            }
        });
        return List.copyOf(found);
    }

    /**
     * Whether a tile is drawn only while its list has nothing to page, which no page turn can then write over.
     *
     * <p>Every list window draws a tile in the middle of the list saying there is nothing in it, and it said so in
     * the startup log nine times as a button a page turn writes over. It is shown under a condition that says the
     * list is empty, switched off or has none, which this plugin names ending in {@code -empty}, {@code -off} or
     * {@code -none}; a tile shown under any other condition, or none, is still one a page can bury.
     */
    private static boolean shownOnlyWithNothingToPage(com.uxplima.uxmlib.menu.spec.MenuItemSpec item) {
        List<com.uxplima.uxmlib.menu.spec.Requirement> view = item.view().requirements();
        return !view.isEmpty()
                && view.stream()
                        .allMatch(requirement -> !requirement.inverted()
                                && NOTHING_TO_PAGE
                                        .matcher(requirement.condition().id())
                                        .find());
    }

    private static final java.util.regex.Pattern NOTHING_TO_PAGE =
            java.util.regex.Pattern.compile("-(empty|off|none)$");

    /** Every window this plugin registered, for the check that every name a file writes is answered. */
    public List<MenuSpec> specs() {
        List<MenuSpec> found = new ArrayList<>();
        for (String id : registered) {
            menus.registeredSpec(id).ifPresent(found::add);
        }
        return List.copyOf(found);
    }

    /** How many windows were read, which the doctor reports. */
    public int count() {
        return registered.size();
    }
}
