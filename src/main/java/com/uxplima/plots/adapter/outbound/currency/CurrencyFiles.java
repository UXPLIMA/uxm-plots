package com.uxplima.plots.adapter.outbound.currency;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import org.bukkit.Material;
import org.bukkit.Server;

import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.uxmlib.condition.wallet.TreasuryWallet;
import com.uxplima.uxmlib.hook.economy.EconomyBridge;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Reads {@code currencies.conf}: what this server can be paid in.
 *
 * <p>Nothing in this plugin knows a currency. The file is the whole list, and a price anywhere else names
 * one of its ids. An operator adds a way to pay without anybody touching Java.
 *
 * <p>Every entry carries an {@code order}, because HOCON does not promise the order a block is written in
 * and a list of currencies that shuffles between restarts is a menu whose first tab moves. The lowest order
 * is the currency a price with no name is written in.
 *
 * <p>A currency whose backing is missing stays in the list as a {@link NotReadyCurrency}. It is not dropped:
 * the ids already in the database have to keep meaning something, and installing the plugin tomorrow must
 * not need the file edited again. The reason reaches the console once.
 *
 * <p>A file that is missing, unreadable or half wrong costs the currencies it describes and not the server.
 * A server has to start on the morning an operator edits this.
 */
public final class CurrencyFiles implements Currencies {

    /** Where the file lives, beside the configuration. */
    public static final String FILE = "currencies.conf";

    private static final String VAULT = "vault";
    private static final String ITEM = "item";
    private static final String EXPERIENCE = "experience";
    private static final String PLACEHOLDER = "placeholder";
    private static final String TREASURY = "treasury";

    /**
     * How long one Treasury call may take when the file says nothing, in milliseconds.
     *
     * <p>Two seconds is long enough for an economy on a database across a network and short enough that a
     * stalled one costs a purchase rather than a player waiting. The file may give a slow economy longer.
     */
    private static final long TREASURY_WAIT = 2_000L;

    /** What an entry with no order written on it is sorted at: after everything that named one. */
    private static final int LAST = Integer.MAX_VALUE;

    /** The map and the order, held together so a reader never sees half of a reload. */
    private record Snapshot(Map<CurrencyId, Currency> byId, List<Currency> inOrder) {}

    private final Path file;
    private final Server server;
    private final EconomyBridge economy;
    private final BiFunction<UUID, String, String> resolve;
    private final Consumer<String> console;
    private final Consumer<String> problems;

    private volatile Snapshot snapshot = new Snapshot(Map.of(), List.of());

    public CurrencyFiles(
            Path file,
            Server server,
            EconomyBridge economy,
            BiFunction<UUID, String, String> resolve,
            Consumer<String> console,
            Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.server = Objects.requireNonNull(server, "server");
        this.economy = Objects.requireNonNull(economy, "economy");
        this.resolve = Objects.requireNonNull(resolve, "resolve");
        this.console = Objects.requireNonNull(console, "console");
        this.problems = Objects.requireNonNull(problems, "problems");
        reload();
    }

    /** Read the file again, and replace the whole snapshot. */
    public void reload() {
        if (!Files.isRegularFile(file)) {
            problems.accept("there is no currency file at " + file + ", so nothing on this server has a price");
            snapshot = new Snapshot(Map.of(), List.of());
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            List<Ordered> read = new ArrayList<>();
            for (Map.Entry<Object, ? extends ConfigurationNode> written :
                    root.node("currencies").childrenMap().entrySet()) {
                readOne(String.valueOf(written.getKey()), written.getValue()).ifPresent(read::add);
            }
            read.sort(Comparator.comparingInt(Ordered::order)
                    .thenComparing(one -> one.currency().id()));

            Map<CurrencyId, Currency> byId = new LinkedHashMap<>();
            List<Currency> inOrder = new ArrayList<>();
            for (Ordered one : read) {
                if (byId.putIfAbsent(one.currency().id(), one.currency()) == null) {
                    inOrder.add(one.currency());
                }
            }
            snapshot = new Snapshot(Map.copyOf(byId), List.copyOf(inOrder));
        } catch (IOException unreadable) {
            problems.accept("the currency file could not be read: " + unreadable.getMessage());
        }
    }

    /**
     * What the operator declared, in the order they asked for.
     *
     * <p>Not on the port. Nothing above needs the whole list yet, and a port method nobody calls is a
     * promise with one half kept: the shop and the gallery's tip order will put it back when they need it.
     */
    public List<Currency> all() {
        return snapshot.inOrder();
    }

    @Override
    public Optional<Currency> find(CurrencyId id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(snapshot.byId().get(id));
    }

    @Override
    public Optional<Currency> preferred() {
        List<Currency> held = snapshot.inOrder();
        return held.isEmpty() ? Optional.empty() : Optional.of(held.get(0));
    }

    /** How many are declared, and how many of those can be used. The doctor reports both. */
    public int count() {
        return snapshot.inOrder().size();
    }

    public int ready() {
        return (int) snapshot.inOrder().stream().filter(Currency::isReady).count();
    }

    /** One currency and where the operator asked for it to sit. */
    private record Ordered(Currency currency, int order) {}

    private Optional<Ordered> readOne(String key, ConfigurationNode written) {
        Optional<CurrencyId> id = CurrencyId.parse(key);
        if (id.isEmpty()) {
            problems.accept("the currency file holds an entry whose name is not an id: " + key);
            return Optional.empty();
        }
        if (!written.node("enabled").getBoolean(true)) {
            // Turned off rather than deleted, which is what the file tells an operator to do. It is out of
            // the list and its id still means something to whatever is already in the database.
            return Optional.empty();
        }
        int order = written.node("order").getInt(LAST);
        return Optional.of(new Ordered(build(id.get(), written), order));
    }

    private Currency build(CurrencyId id, ConfigurationNode written) {
        String type = written.node("type").getString("").trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case VAULT -> vault(id);
            case ITEM -> item(id, written);
            case EXPERIENCE -> new ExperienceCurrency(id, server);
            case PLACEHOLDER -> placeholder(id, written);
            case TREASURY -> treasury(id, written);
            default -> notReady(id, "its type is '" + type + "', which this release does not know");
        };
    }

    private Currency vault(CurrencyId id) {
        if (!economy.isPresent()) {
            return notReady(id, "no Vault economy is installed");
        }
        return new VaultCurrency(id, economy, server);
    }

    private Currency item(CurrencyId id, ConfigurationNode written) {
        String named = written.node("material").getString("").trim().toUpperCase(Locale.ROOT);
        Material material = Material.matchMaterial(named);
        if (material == null || !material.isItem()) {
            return notReady(id, "'" + named + "' is not an item this server has");
        }
        return new ItemCurrency(id, material, server);
    }

    private Currency placeholder(CurrencyId id, ConfigurationNode written) {
        PlaceholderCurrency built = new PlaceholderCurrency(
                id,
                written.node("balance").getString(""),
                written.node("give").getString(""),
                written.node("take").getString(""),
                resolve,
                console);
        if (!built.isReady()) {
            return notReady(id, "it needs all three of balance, give and take written");
        }
        return built;
    }

    private Currency treasury(CurrencyId id, ConfigurationNode written) {
        if (server.getPluginManager().getPlugin(TreasuryWallet.PLUGIN) == null) {
            return notReady(id, "no Treasury economy is installed");
        }
        long waitFor = Math.max(1L, written.node("wait-millis").getLong(TREASURY_WAIT));
        return new TreasuryCurrency(
                id,
                TreasuryWallet.ofServer(java.time.Duration.ofMillis(waitFor), System.getLogger("uxmPlots")),
                server,
                written.node("treasury-currency").getString("").trim());
    }

    private Currency notReady(CurrencyId id, String why) {
        problems.accept("the currency '" + id + "' cannot be used: " + why);
        return new NotReadyCurrency(id, why);
    }
}
