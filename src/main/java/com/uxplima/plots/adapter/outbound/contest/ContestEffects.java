package com.uxplima.plots.adapter.outbound.contest;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import com.uxplima.plots.domain.contest.ContestPhase;
import org.spongepowered.configurate.ConfigurationNode;

public record ContestEffects(Map<ContestPhase, List<String>> byPhase) {

    public static final ContestEffects NOTHING = new ContestEffects(Map.of());

    public static final String BLOCK = "effects";

    public ContestEffects {
        Objects.requireNonNull(byPhase, "byPhase");
        byPhase = Map.copyOf(byPhase);
    }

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

    public List<String> on(ContestPhase phase) {
        Objects.requireNonNull(phase, "phase");
        return byPhase.getOrDefault(phase, List.of());
    }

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
