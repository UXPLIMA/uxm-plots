package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.domain.personality.Kind;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Reads {@code catalogues/personality.conf}: what an owner may make their plot sound and look like.
 *
 * <p>Nothing in this plugin knows a disc, a particle or an hour. The file is the whole list, in four
 * sections, and an operator who runs a server about spaceships offers spaceship sounds without anybody
 * touching Java.
 *
 * <p>An entry taken out of the file stops being offered, and the plots already playing it quietly stop.
 * Their rows are left alone, so putting the entry back finds them all again: an operator who took a disc
 * off the list for a month has not asked to forget who liked it.
 *
 * <p>Each section is a list rather than a map, for the same reason the tag catalogue is: the order an
 * operator wrote is the order a player reads them in, and a map hands its entries back in whatever order it
 * feels like, which is a menu that shuffles between restarts.
 */
@NullMarked
public final class PersonalityCatalogue {

    /**
     * One thing an owner may choose, as the file writes it.
     *
     * @param id what is stored and what is typed
     * @param word what a player reads: written as it stands, or {@code @some.key} to take it from the
     *     message catalogue
     * @param icon the block a menu draws it with
     * @param value what it means to the server: a sound name, a particle name, a number of ticks, or one
     *     of clear, rain and storm. Read by whatever sends it and never by this class
     * @param permission who may use it, empty when everybody may
     */
    public record Entry(String id, String word, String icon, String value, String permission) {

        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(word, "word");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(permission, "permission");
            if (id.isBlank()) {
                throw new IllegalArgumentException("an entry with no id is an entry nobody can choose");
            }
        }

        /** Whether this entry is free to everybody, which is a file that named no node. */
        public boolean freeToAll() {
            return permission.isBlank();
        }
    }

    private static final String FILE = "catalogues/personality.conf";

    private final Path dataFolder;
    private final Consumer<String> problems;

    private volatile Map<Kind, List<Entry>> loaded = emptyLists();

    public PersonalityCatalogue(Path dataFolder, Consumer<String> problems) {
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.problems = Objects.requireNonNull(problems, "problems");
        // Read in the constructor, the way the tag catalogue is, so nothing anywhere has to remember to.
        load();
    }

    /** Read the file again, replacing the whole catalogue in one go. */
    public void load() {
        Path file = dataFolder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            // No file is not a defect. It is a server that wants none of this, which the brief says every
            // one of these has to be able to be.
            loaded = emptyLists();
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            Map<Kind, List<Entry>> read = new EnumMap<>(Kind.class);
            for (Kind kind : Kind.values()) {
                read.put(kind, entriesOf(root.node(kind.id()), kind));
            }
            // Swapped whole rather than edited. A reader halfway through a half written catalogue would see
            // a plot playing one thing and offering another.
            loaded = Map.copyOf(read);
        } catch (IOException unreadable) {
            problems.accept(FILE + " could not be read: " + unreadable.getMessage());
        }
    }

    /** Everything on offer of one kind, in the order the operator wrote them. */
    public List<Entry> of(Kind kind) {
        Objects.requireNonNull(kind, "kind");
        return loaded.getOrDefault(kind, List.of());
    }

    /** One entry by its id, or empty when the operator does not offer it. */
    public Optional<Entry> find(Kind kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        return of(kind).stream()
                .filter(entry -> entry.id().equalsIgnoreCase(id))
                .findFirst();
    }

    /** How many entries are on offer altogether, which the doctor reports. */
    public int size() {
        int count = 0;
        for (List<Entry> entries : loaded.values()) {
            count += entries.size();
        }
        return count;
    }

    private List<Entry> entriesOf(ConfigurationNode section, Kind kind) {
        List<Entry> found = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> written :
                section.childrenMap().entrySet()) {
            String id = String.valueOf(written.getKey());
            ConfigurationNode node = written.getValue();
            String value = node.node("value").getString("");
            if (value.isBlank()) {
                problems.accept(FILE + " offers " + kind.id() + " '" + id + "' and says nothing about what it"
                        + " is, so it is not offered");
                continue;
            }
            found.add(new Entry(
                    id,
                    node.node("word").getString(id),
                    node.node("icon").getString("PAPER"),
                    value,
                    node.node("permission").getString("")));
        }
        return List.copyOf(found);
    }

    private static Map<Kind, List<Entry>> emptyLists() {
        Map<Kind, List<Entry>> empty = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) {
            empty.put(kind, List.of());
        }
        return Map.copyOf(empty);
    }
}
