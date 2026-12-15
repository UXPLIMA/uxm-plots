package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.domain.PlotTag;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

@NullMarked
public final class TagCatalogue {

    public static final int DEFAULT_MAX_PER_PLOT = 4;

    public static final String KIND = "tag";

    public record Entry(PlotTag tag, String word, String icon, String permission) {

        public Entry {
            Objects.requireNonNull(tag, "tag");
            Objects.requireNonNull(word, "word");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(permission, "permission");
        }

        public boolean freeToAll() {
            return permission.isBlank();
        }
    }

    private record Snapshot(List<Entry> inOrder, Map<PlotTag, Entry> byTag, int maxPerPlot) {}

    private final Path file;
    private final Consumer<String> problems;

    private volatile Snapshot snapshot = new Snapshot(List.of(), Map.of(), DEFAULT_MAX_PER_PLOT);

    public TagCatalogue(Path file, Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.problems = Objects.requireNonNull(problems, "problems");
        reload();
    }

    public void reload() {
        if (!Files.isRegularFile(file)) {
            problems.accept("there is no tag catalogue at " + file + ", so no plot can say what it is");
            snapshot = new Snapshot(List.of(), Map.of(), DEFAULT_MAX_PER_PLOT);
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            List<Entry> read = new ArrayList<>();
            Map<PlotTag, Entry> byTag = new LinkedHashMap<>();
            for (ConfigurationNode written : root.node("tags").childrenList()) {
                readOne(written).ifPresent(entry -> {
                    if (byTag.putIfAbsent(entry.tag(), entry) == null) {
                        read.add(entry);
                    } else {
                        problems.accept("the tag catalogue names " + entry.tag() + " twice, and the second is ignored");
                    }
                });
            }
            snapshot = new Snapshot(
                    List.copyOf(read),
                    Map.copyOf(byTag),
                    root.node("max-per-plot").getInt(DEFAULT_MAX_PER_PLOT));
        } catch (IOException unreadable) {
            problems.accept("the tag catalogue could not be read: " + unreadable.getMessage());
        }
    }

    public List<Entry> all() {
        return snapshot.inOrder();
    }

    public Optional<Entry> find(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        return Optional.ofNullable(snapshot.byTag().get(tag));
    }

    public int maxPerPlot() {
        return snapshot.maxPerPlot();
    }

    public int count() {
        return snapshot.inOrder().size();
    }

    private Optional<Entry> readOne(ConfigurationNode written) {
        String id = written.node("id").getString("");
        Optional<PlotTag> tag = PlotTag.parse(id);
        if (tag.isEmpty()) {
            problems.accept("the tag catalogue holds an entry whose id is not a tag: " + id);
            return Optional.empty();
        }
        return Optional.of(new Entry(
                tag.get(),
                written.node("word").getString(id),
                written.node("icon").getString("PAPER"),
                written.node("permission").getString("")));
    }
}
