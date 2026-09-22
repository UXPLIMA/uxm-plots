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

/**
 * Reads {@code catalogues/tags.conf}: which words a plot may wear, and in what order.
 *
 * <p>Nothing in this plugin knows a tag. The file is the whole list, so an operator adds one, renames one,
 * reorders them or takes one out without anybody touching Java, and a server that builds spaceships is not
 * stuck offering a tag called {@code medieval}.
 *
 * <p>A tag taken out of the file stops being offered and the plots already wearing it keep their rows. An
 * operator who removes a tag for a month has not asked to erase what every builder wrote, and putting it
 * back finds them all again. That is why nothing here ever deletes.
 *
 * <p>The list is kept as a list. The order an operator wrote is the order a player reads, and a map would
 * hand its entries back in whatever order it felt like, which is a gallery that shuffles between restarts.
 */
@NullMarked
public final class TagCatalogue {

    /** What a plot may wear at once when the file says nothing: enough to describe a build, not enough to shout. */
    public static final int DEFAULT_MAX_PER_PLOT = 4;

    /**
     * The word the shop and the unlock store call a tag badge.
     *
     * <p>Requirement seventy one's seventh shelf. A kind is a word in both files and in the store, so a
     * tag is sold the way a floor is: an operator writes a {@code tag} block in the shop's catalogue and
     * the entries under it name the ids written here.
     */
    public static final String KIND = "tag";

    /**
     * One word, as the file writes it.
     *
     * @param tag the id, which is what is stored and what is typed
     * @param word what a player reads: written as it stands, or {@code @some.key} to take it from the catalogue
     * @param icon the block the gallery draws it with
     * @param permission who may put it on a plot, empty when everybody may
     */
    public record Entry(PlotTag tag, String word, String icon, String permission) {

        public Entry {
            Objects.requireNonNull(tag, "tag");
            Objects.requireNonNull(word, "word");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(permission, "permission");
        }

        /** Whether this tag is free to everybody, which is a file that named no node. */
        public boolean freeToAll() {
            return permission.isBlank();
        }
    }

    /** The file and its limit held together, so a reader never sees half of a reload. */
    private record Snapshot(List<Entry> inOrder, Map<PlotTag, Entry> byTag, int maxPerPlot) {}

    private final Path file;
    private final Consumer<String> problems;

    private volatile Snapshot snapshot = new Snapshot(List.of(), Map.of(), DEFAULT_MAX_PER_PLOT);

    public TagCatalogue(Path file, Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.problems = Objects.requireNonNull(problems, "problems");
        reload();
    }

    /** Read the file again, and replace the whole snapshot. */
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
                    // A file that names one id twice is an operator mid edit. The first wins and the second
                    // is reported, because silently taking the last would change which icon they see.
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

    /** Every tag the operator offers, in the order they wrote them. */
    public List<Entry> all() {
        return snapshot.inOrder();
    }

    /** What the file says about one tag, when it says anything. */
    public Optional<Entry> find(PlotTag tag) {
        Objects.requireNonNull(tag, "tag");
        return Optional.ofNullable(snapshot.byTag().get(tag));
    }

    /** How many a plot may wear at once. */
    public int maxPerPlot() {
        return snapshot.maxPerPlot();
    }

    /** How many are offered, which is what the doctor reports. */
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
                // With no word written, the id is the word. A tag called work-in-progress reads badly and
                // reads, which beats an entry that draws an empty line while the operator works out why.
                written.node("word").getString(id),
                written.node("icon").getString("PAPER"),
                written.node("permission").getString("")));
    }
}
