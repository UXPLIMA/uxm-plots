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

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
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
     * @param loop how long between plays, or zero for something played once. A disc runs for minutes and
     *     is played once; a sound loop is two seconds long and falls silent unless something sends it
     *     again. Only the music list reads it
     * @param permission who may use it, empty when everybody may
     * @param price what it costs to unlock, or nothing when it is not for sale. Bought once and used on
     *     every plot the buyer will ever hold
     */
    public record Entry(
            String id,
            String word,
            String icon,
            String value,
            java.time.Duration loop,
            String permission,
            @org.jspecify.annotations.Nullable Money price) {

        /** Whether this is something sent again while somebody stands there, rather than played once. */
        public boolean loops() {
            return !loop.isZero() && !loop.isNegative();
        }

        /**
         * Whether a sound sent at {@code playedAt} has run out by {@code now}.
         *
         * <p>Here rather than where it is sent, because it is a fact about the entry and not about the
         * player. An entry with no length is never due again, which is what makes a disc a disc: it runs
         * for minutes, and sending it again every few seconds is a plot where the first note plays over
         * and over and the tune never arrives.
         */
        public boolean dueAgain(java.time.Instant playedAt, java.time.Instant now) {
            Objects.requireNonNull(playedAt, "playedAt");
            Objects.requireNonNull(now, "now");
            return loops() && !now.isBefore(playedAt.plus(loop));
        }

        public Entry {
            Objects.requireNonNull(loop, "loop");
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(word, "word");
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(permission, "permission");
            if (id.isBlank()) {
                throw new IllegalArgumentException("an entry with no id is an entry nobody can choose");
            }
        }

        /**
         * Whether this entry is free to everybody.
         *
         * <p>A file that named no node and no price. Either of them makes it something a player has to
         * come by, and the two are different ways of coming by it rather than two halves of one gate: an
         * operator may grant a disc to a rank and also sell it to everybody else.
         */
        public boolean freeToAll() {
            return permission.isBlank() && price == null;
        }

        /** What it costs, when it is for sale at all. */
        public java.util.Optional<Money> costs() {
            return java.util.Optional.ofNullable(price);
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
                    java.time.Duration.ofSeconds(
                            Math.max(0L, node.node("loop-seconds").getLong(0L))),
                    node.node("permission").getString(""),
                    priceOf(node, kind, id)));
        }
        return List.copyOf(found);
    }

    /**
     * What an entry costs, or nothing when it is not for sale.
     *
     * <p>A price naming a currency this server does not have is read as written. Whether it can be paid is
     * the currency's own question and it is asked at the till, where there is somebody to tell.
     */
    private @org.jspecify.annotations.Nullable Money priceOf(ConfigurationNode node, Kind kind, String id) {
        ConfigurationNode written = node.node("price");
        if (written.virtual()) {
            return null;
        }
        String currency = written.node("currency").getString("");
        double amount = written.node("amount").getDouble(0.0d);
        if (currency.isBlank() || amount <= 0.0d) {
            problems.accept(FILE + " puts a price on " + kind.id() + " '" + id + "' with no currency or no"
                    + " amount, so it is not for sale");
            return null;
        }
        return CurrencyId.parse(currency)
                .map(named -> new Money(named, java.math.BigDecimal.valueOf(amount)))
                .orElse(null);
    }

    private static Map<Kind, List<Entry>> emptyLists() {
        Map<Kind, List<Entry>> empty = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) {
            empty.put(kind, List.of());
        }
        return Map.copyOf(empty);
    }
}
