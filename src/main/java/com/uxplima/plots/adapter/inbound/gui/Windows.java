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

public final class Windows {

    private final Menus menus;
    private final Messages messages;
    private final Path dataFolder;
    private final Log log;
    private final List<String> registered = new ArrayList<>();

    private final Map<UUID, Deque<Opened>> trails = new ConcurrentHashMap<>();

    private record Opened(String id, @Nullable Object subject) {}

    public Windows(Menus menus, Messages messages, Path dataFolder, Log log) {
        this.menus = Objects.requireNonNull(menus, "menus");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.log = Objects.requireNonNull(log, "log");
    }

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

    public boolean hasBack(Player viewer) {
        Deque<Opened> trail = trails.get(viewer.getUniqueId());
        return trail != null && trail.size() > 1;
    }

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

    public void forget(UUID player) {
        trails.remove(Objects.requireNonNull(player, "player"));
    }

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

    public List<MenuSpec> specs() {
        List<MenuSpec> found = new ArrayList<>();
        for (String id : registered) {
            menus.registeredSpec(id).ifPresent(found::add);
        }
        return List.copyOf(found);
    }

    public int count() {
        return registered.size();
    }
}
