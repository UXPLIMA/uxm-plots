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

/**
 * What an operator sells that is not a disc.
 *
 * <p>A floor, a wall, a border and the ground under them are described in a world's own file: what
 * materials, in what weave, behind which node. <b>What one costs is not there on purpose.</b> What
 * something costs belongs where things are sold, and a price in a world file would be the same floor
 * priced twice the day an operator makes a second world.
 *
 * <p>So this is the price list, and the shop reads it the same way it reads the discs. A kind here is a
 * word and this class knows none of them: the block names are the operator's and they have to match the
 * namespace the rest of the plugin writes an unlock under, which is why the doctor reads them back.
 *
 * <p><b>Everything comes back by name.</b> HOCON hands its children back in a hash's order rather than a
 * file's, so there is no such thing here as the order somebody typed. A name is an order an operator
 * can predict; a hash is an order that changes when they rename something else.
 *
 * <p>No file is not a defect. It is a server that sells nothing but discs, which is every server until an
 * operator writes one.
 */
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

    /** Read the file again, replacing the whole list in one go. */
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
            // Swapped whole rather than edited, so nobody reads a half written price list. Wrapped
            // rather than copied, because Map.copyOf loses the order this one has just put them in.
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

    /**
     * One shelf, by name.
     *
     * <p><b>By name and not in the order the file writes them.</b> HOCON hands its children back in the
     * order a hash put them in, not the order somebody typed them: this was written claiming file order
     * and the first test of it came back with the two blocks the wrong way round. A name is an order an
     * operator can predict and a hash is not, so the shop sorts and says so.
     */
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

    /**
     * What an offer costs, or nothing when it is not for sale.
     *
     * <p>An entry here with no price is still worth having: it is the operator saying this exists and is
     * granted by a node, which is one of the two ways of coming by a thing.
     */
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
