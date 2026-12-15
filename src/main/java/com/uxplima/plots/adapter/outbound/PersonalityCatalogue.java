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

@NullMarked
public final class PersonalityCatalogue {

    public record Entry(
            String id,
            String word,
            String icon,
            String value,
            java.time.Duration loop,
            String permission,
            @org.jspecify.annotations.Nullable Money price) {

        public boolean loops() {
            return !loop.isZero() && !loop.isNegative();
        }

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

        public boolean freeToAll() {
            return permission.isBlank() && price == null;
        }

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
        load();
    }

    public void load() {
        Path file = dataFolder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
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
            loaded = Map.copyOf(read);
        } catch (IOException unreadable) {
            problems.accept(FILE + " could not be read: " + unreadable.getMessage());
        }
    }

    public List<Entry> of(Kind kind) {
        Objects.requireNonNull(kind, "kind");
        return loaded.getOrDefault(kind, List.of());
    }

    public Optional<Entry> find(Kind kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        return of(kind).stream()
                .filter(entry -> entry.id().equalsIgnoreCase(id))
                .findFirst();
    }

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
