package com.uxplima.plots.adapter.outbound.contest;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import com.uxplima.plots.domain.contest.ContestPhase;
import org.spongepowered.configurate.ConfigurationNode;

/**
 * What a contest does to the server when it moves on.
 *
 * <p>Requirement forty eight says a contest file carries its effect lists, and the reason is that two
 * contests on one server are not the same event. The monthly build off wants a title, a horn and a line
 * in chat when entries open. The quiet weekly one wants a single line. A plugin with one set of words for
 * every contest makes the operator choose which of the two it is going to be wrong for.
 *
 * <p>One list per phase, keyed by the phase's own id, and every one of them off until the operator writes
 * it. Off is a real answer here: a server that announces a contest in Discord and says nothing in chat is
 * a server that decided that, not one that is missing a feature.
 *
 * <p>An adapter rather than a domain type, for the same reason the reward ladder is one. An effect line is
 * a thing this server does. The domain decides what phase a contest is in and has no opinion about horns.
 */
public record ContestEffects(Map<ContestPhase, List<String>> byPhase) {

    /** A contest that says nothing of its own, which is every contest until somebody writes a line. */
    public static final ContestEffects NOTHING = new ContestEffects(Map.of());

    /** What the block is called in the file. */
    public static final String BLOCK = "effects";

    public ContestEffects {
        Objects.requireNonNull(byPhase, "byPhase");
        byPhase = Map.copyOf(byPhase);
    }

    /**
     * Read the block, naming any phase we do not know.
     *
     * <p>A phase nobody can spell costs that list and never the contest. The file is otherwise a whole
     * contest, and refusing to run it over one misspelt key would take an event off a server.
     */
    public static ContestEffects read(ConfigurationNode root, String fileName, Consumer<String> problems) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(problems, "problems");

        ConfigurationNode written = root.node(BLOCK);
        if (written.virtual()) {
            return NOTHING;
        }
        Map<ContestPhase, List<String>> read = new EnumMap<>(ContestPhase.class);
        for (Map.Entry<Object, ? extends ConfigurationNode> named :
                written.childrenMap().entrySet()) {
            String key = String.valueOf(named.getKey());
            ContestPhase phase = ContestPhase.parse(key).orElse(null);
            if (phase == null) {
                problems.accept(fileName + " has an effect list for '" + key + "', which is not one of "
                        + java.util.Arrays.toString(ContestPhase.values()) + ", so nothing runs for it");
                continue;
            }
            List<String> lines = linesOf(named.getValue());
            if (!lines.isEmpty()) {
                read.put(phase, lines);
            }
        }
        return new ContestEffects(read);
    }

    /** What runs when a contest reaches {@code phase}, which is nothing until somebody writes it. */
    public List<String> on(ContestPhase phase) {
        Objects.requireNonNull(phase, "phase");
        return byPhase.getOrDefault(phase, List.of());
    }

    /** Whether anything at all is written here, which the doctor and a guard both want to know. */
    public boolean saysAnything() {
        return !byPhase.isEmpty();
    }

    private static List<String> linesOf(ConfigurationNode node) {
        List<String> lines = new ArrayList<>();
        for (ConfigurationNode line : node.childrenList()) {
            String written = line.getString("");
            if (!written.isBlank()) {
                lines.add(written);
            }
        }
        return List.copyOf(lines);
    }
}
