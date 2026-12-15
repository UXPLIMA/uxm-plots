package com.uxplima.plots.adapter.inbound.command;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotBranches {

    public record Branch(String root, String key, String fallbackName, String permission) {}

    private final Map<String, Branch> byName;

    private PlotBranches(Map<String, Branch> byName) {
        this.byName = Map.copyOf(byName);
    }

    public static PlotBranches read() {
        Map<String, Branch> found = new TreeMap<>();
        readInto(found, PlotCommand.class, PlotCommand.KEY, "");
        readInto(found, ContestCommand.class, ContestCommand.KEY, ContestCommand.KEY + ".");
        return new PlotBranches(found);
    }

    private static void readInto(Map<String, Branch> found, Class<?> command, String root, String prefix) {
        for (Method method : command.getDeclaredMethods()) {
            Permission node = method.getAnnotation(Permission.class);
            String permission = node == null ? "" : node.value();
            FromConfig branch = method.getAnnotation(FromConfig.class);
            if (branch != null) {
                String fallback = branch.fallbackName().isBlank() ? branch.value() : branch.fallbackName();
                found.put(prefix + branch.value(), new Branch(root, branch.value(), fallback, permission));
                continue;
            }
            Subcommand bare = method.getAnnotation(Subcommand.class);
            if (bare != null && bare.value().isEmpty() && !prefix.isEmpty()) {
                found.put(root, new Branch(root, "", "", permission));
            }
        }
    }

    public Optional<Branch> find(String name) {
        return Optional.ofNullable(byName.get(name));
    }
}
