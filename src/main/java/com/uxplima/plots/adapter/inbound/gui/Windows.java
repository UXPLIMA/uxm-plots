package com.uxplima.plots.adapter.inbound.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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

    /**
     * The windows each player walked through to reach the one in front of them, oldest first.
     *
     * <p>The engine keeps a history of its own, but it reopens a window without its subject, and nearly every
     * window here is about one plot. So the way back is kept here, plot and all.
     */
    private final Map<UUID, Deque<Opened>> trails = new ConcurrentHashMap<>();

    /** One window on the way back: which file, and what it was about. */
    private record Opened(String id, @Nullable Object subject) {}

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

    /**
     * Open a window on a subject, or say in chat that the file is gone.
     *
     * <p>Opened from another window of this plugin, it goes on that window's way back, so its back button
     * returns there. Opened from anywhere else, a command or a sign, it starts a new way back. A window already
     * on the way is returned to rather than stacked twice, which is what a member's page does when it goes back
     * to the list after a change.
     */
    public void open(Player viewer, String id, @Nullable Object subject) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(id, "id");
        if (menus.registeredSpec(id).isEmpty()) {
            messages.send(viewer, Keys.MENU_MISSING, Text.placeholder("menu", id));
            return;
        }
        Deque<Opened> trail = trails.computeIfAbsent(viewer.getUniqueId(), key -> new ArrayDeque<>());
        boolean fromOneOfOurs = menus.currentMenu(viewer.getUniqueId())
                .filter(open -> registered.contains(open.specId()))
                .isPresent();
        if (!fromOneOfOurs) {
            trail.clear();
        }
        while (trail.stream().anyMatch(opened -> opened.id().equals(id))) {
            trail.pollLast();
        }
        trail.addLast(new Opened(id, subject));
        menus.open(viewer, id, subject);
    }

    /** Whether the window in front of this player has one behind it to go back to. */
    public boolean hasBack(Player viewer) {
        Deque<Opened> trail = trails.get(viewer.getUniqueId());
        return trail != null && trail.size() > 1;
    }

    /** Go back to the window this player came from, or close the window when there is none. */
    public void back(Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        Deque<Opened> trail = trails.get(viewer.getUniqueId());
        if (trail == null || trail.size() < 2) {
            viewer.closeInventory();
            return;
        }
        trail.pollLast();
        Opened previous = Objects.requireNonNull(trail.peekLast());
        if (menus.registeredSpec(previous.id()).isEmpty()) {
            trail.clear();
            viewer.closeInventory();
            return;
        }
        menus.open(viewer, previous.id(), previous.subject());
    }

    /** Forget a player's way back, when they leave. */
    public void forget(UUID player) {
        trails.remove(Objects.requireNonNull(player, "player"));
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
