package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Offer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

@NullMarked
public final class ShopCatalogue implements Shelves {

    private static final String FILE = "catalogues/shop.conf";

    private final Path dataFolder;
    private final Consumer<String> problems;

    private volatile Map<String, List<Offer>> loaded = Map.of();

    public ShopCatalogue(Path dataFolder, Consumer<String> problems) {
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.problems = Objects.requireNonNull(problems, "problems");
        load();
    }

    public void load() {
        Path file = dataFolder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            loaded = Map.of();
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            Map<String, List<Offer>> read = new java.util.TreeMap<>();
            for (Map.Entry<Object, ? extends ConfigurationNode> shelf :
                    root.childrenMap().entrySet()) {
                String kind = String.valueOf(shelf.getKey()).toLowerCase(Locale.ROOT);
                read.put(kind, offersOf(shelf.getValue(), kind));
            }
            loaded = java.util.Collections.unmodifiableMap(read);
        } catch (IOException unreadable) {
            problems.accept(FILE + " could not be read: " + unreadable.getMessage());
        }
    }

    @Override
    public List<String> kinds() {
        return List.copyOf(loaded.keySet());
    }

    @Override
    public List<Offer> of(String kind) {
        Objects.requireNonNull(kind, "kind");
        return loaded.getOrDefault(kind.toLowerCase(Locale.ROOT), List.of());
    }

    @Override
    public Optional<Offer> find(String kind, String id) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        for (Offer offer : of(kind)) {
            if (offer.id().equalsIgnoreCase(id.trim())) {
                return Optional.of(offer);
            }
        }
        return Optional.empty();
    }

    private List<Offer> offersOf(ConfigurationNode shelf, String kind) {
        List<Offer> found = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> written :
                shelf.childrenMap().entrySet()) {
            String id = String.valueOf(written.getKey());
            ConfigurationNode node = written.getValue();
            found.add(new Offer(
                    kind,
                    id,
                    node.node("word").getString(id),
                    node.node("icon").getString("PAPER"),
                    node.node("permission").getString(""),
                    priceOf(node, kind, id)));
        }
        found.sort(java.util.Comparator.comparing(Offer::id));
        return List.copyOf(found);
    }

    private @Nullable Money priceOf(ConfigurationNode node, String kind, String id) {
        ConfigurationNode written = node.node("price");
        if (written.virtual()) {
            return null;
        }
        String currency = written.node("currency").getString("");
        double amount = written.node("amount").getDouble(0.0d);
        if (currency.isBlank() || amount <= 0.0d) {
            problems.accept(FILE + " puts a price on " + kind + " '" + id + "' with no currency or no"
                    + " amount, so it is not for sale");
            return null;
        }
        return CurrencyId.parse(currency)
                .map(named -> new Money(named, BigDecimal.valueOf(amount)))
                .orElse(null);
    }
}
