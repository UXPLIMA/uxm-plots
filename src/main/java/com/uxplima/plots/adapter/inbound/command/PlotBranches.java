package com.uxplima.plots.adapter.inbound.command;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import org.jspecify.annotations.NullMarked;

/**
 * Every branch of {@code /plot} and {@code /contest}, as the commands declare them: the key
 * {@code commands.conf} reads one under, the words it falls back to, and the node it asks for.
 *
 * <p>A window that offers what a branch does has to ask what the branch asks. Read off the commands' own
 * annotations rather than copied into a table, so a branch whose node changes is a button whose node changes
 * the same day, and a button can never be handed to a player the command would refuse.
 *
 * <p>A branch of {@code /plot} is named by its key, {@code claim}. A branch of {@code /contest} is named
 * {@code contest.hall}, and the bare {@code contest} is the command with nothing after it.
 */
@NullMarked
public final class PlotBranches {

    /**
     * One branch.
     *
     * @param root the key of the command it belongs to, {@code plot} or {@code contest}
     * @param key what {@code commands.conf} names it under, such as {@code slots-buy}; blank for the command
     *     itself
     * @param fallbackName the words a player types when the file renames nothing, such as {@code slots buy}
     * @param permission the node it asks for, blank when it asks none
     */
    public record Branch(String root, String key, String fallbackName, String permission) {}

    private final Map<String, Branch> byName;

    private PlotBranches(Map<String, Branch> byName) {
        this.byName = Map.copyOf(byName);
    }

    /** Read every branch the two commands declare. */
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

    /** The branch a file names, if a command has one by that name. */
    public Optional<Branch> find(String name) {
        return Optional.ofNullable(byName.get(name));
    }
}
