package com.uxplima.plots.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.bukkit.plugin.java.JavaPlugin;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

/**
 * The plugin enables on a server, which is the one thing every other test here takes for granted.
 *
 * <p>It did not. Nearly two thousand tests passed while the plugin failed to enable on a real server, because
 * none of them ran the wiring whole: a timer read the snapshot runner before the commands built it, three
 * blocks read the words, the boards and the wall marker the same way, the boards read cards built after them,
 * the edit guard loaded WorldEdit on a server without it, and two windows registered one name twice. Each threw
 * on the first boot, and each was found only by booting. This wires the whole graph on a mock server, which is
 * the cheapest place that sees any of them.
 */
final class ThePluginEnablesTest {

    @TempDir
    Path worlds;

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the plugin enables")
    void itEnables() throws ReflectiveOperationException {
        MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        PluginModule module = new PluginModule(plugin);

        // Not shut down here: the mock cannot cancel a task, and unmocking the server takes every task with it.
        assertThatCode(module::wire).doesNotThrowAnyException();
    }

    @Test
    @DisplayName(
            "every window the jar ships is on disk once the plugin is up, because that is the only place one is read")
    void everyWindowIsWrittenOut() throws ReflectiveOperationException, IOException {
        MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        new PluginModule(plugin);

        List<String> shipped;
        try (Stream<Path> files = Files.list(Path.of("src", "main", "resources", "menus"))) {
            shipped = files.map(file -> file.getFileName().toString()).sorted().toList();
        }
        Path written = plugin.getDataFolder().toPath().resolve("menus");

        assertThat(shipped).isNotEmpty();
        assertThat(plugin.getDataFolder().toPath().resolve("text-input.conf"))
                .describedAs("how each prompt asks is the operator's to change, so the file has to be there to read")
                .isRegularFile();
        assertThat(shipped)
                .describedAs("a window is read only from the data folder, so one never written out answered"
                        + " \"the window has no file\" on every real server while every test passed")
                .allMatch(window -> Files.isRegularFile(written.resolve(window)));
    }

    @Test
    @DisplayName("an example the operator deleted stays deleted on the next start, and a deleted window comes back")
    void aDeletedExampleStaysDeleted() throws ReflectiveOperationException, IOException {
        MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        new PluginModule(plugin);
        Path folder = plugin.getDataFolder().toPath();
        Path contest = folder.resolve("contests").resolve("example.conf");
        Path catalogue = folder.resolve("catalogues").resolve("personality.conf");
        Path window = folder.resolve("menus").resolve("hall.conf");
        assertThat(contest)
                .describedAs("a first install has an example to read")
                .isRegularFile();
        Files.delete(contest);
        Files.delete(catalogue);
        Files.delete(window);

        new PluginModule(plugin);

        // Every start put the examples back, so a deleted example contest returned, a catalogue deleted to offer
        // nothing was offered again, and a network server that holds no plot world was handed one.
        assertThat(contest).doesNotExist();
        assertThat(catalogue).doesNotExist();
        assertThat(window)
                .describedAs("a window is only ever read from the folder, so a missing one is written back")
                .isRegularFile();
    }

    @Test
    @DisplayName("every name a shipped window writes is answered, and no button is buried by a page turn")
    void everyWindowNameIsAnswered() throws ReflectiveOperationException {
        MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        PluginModule module = new PluginModule(plugin);
        module.wire();

        assertThat(module.buriedByAPage())
                .describedAs("the shop's six ground and edge tabs sat inside the shelf's slots, so its second page"
                        + " would have been drawn over them")
                .isEmpty();
        assertThat(module.unansweredInWindows())
                .describedAs("the shop's tabs, the gallery's sort and search, the hall's filters and the board's"
                        + " tabs named list controls nothing answered, and the log said so where nobody read it")
                .isEmpty();
    }

    @Test
    @DisplayName("the window engine can draw an editor, because the world and contest editors open through it")
    void theEngineDrawsEditors() throws ReflectiveOperationException {
        MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        PluginModule module = new PluginModule(plugin);
        module.wire();

        // Both fields are private, so they are read by name; a rename fails here loudly rather than passing.
        Field engineField = PluginModule.class.getDeclaredField("menus");
        engineField.setAccessible(true);
        Object engine = engineField.get(module);
        assertThat(engine).isNotNull();
        Field renderer = engine.getClass().getDeclaredField("editorRenderer");
        renderer.setAccessible(true);

        assertThat(renderer.get(engine))
                .describedAs("an engine built without one throws \"wired without editor support\" the moment"
                        + " /uxmplots world or /contest edit is typed, which is what a real server did")
                .isNotNull();
    }

    @Test
    @DisplayName("a reload reads again what an operator edits while the server runs, a catalogue and a window alike")
    void aReloadReadsTheFilesAgain() throws ReflectiveOperationException, IOException {
        MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        PluginModule module = new PluginModule(plugin);
        module.wire();
        Path folder = plugin.getDataFolder().toPath();
        Path catalogue = folder.resolve("catalogues").resolve("personality.conf");
        String written = Files.readString(catalogue);
        assertThat(written).contains("word = \"@catalogue.music.cat\"");
        Files.writeString(catalogue, written.replace("word = \"@catalogue.music.cat\"", "word = \"Kitten\""));
        Files.delete(folder.resolve("menus").resolve("hall.conf"));

        // The way /uxmplots reload asks, and the only way: the command reloads the settings and nothing else.
        Field settingsField = PluginModule.class.getDeclaredField("settings");
        settingsField.setAccessible(true);
        ((com.uxplima.plots.adapter.outbound.PluginSettings) settingsField.get(module)).reload();

        Field feelingsField = PluginModule.class.getDeclaredField("feelings");
        feelingsField.setAccessible(true);
        com.uxplima.plots.adapter.outbound.PersonalityCatalogue feelings =
                (com.uxplima.plots.adapter.outbound.PersonalityCatalogue) feelingsField.get(module);
        assertThat(feelings.find(com.uxplima.plots.domain.personality.Kind.MUSIC, "cat")
                        .map(com.uxplima.plots.adapter.outbound.PersonalityCatalogue.Entry::word))
                .describedAs("the reload said the configuration was loaded again and a disc kept its old word"
                        + " until the next restart")
                .contains("Kitten");
        Field engineField = PluginModule.class.getDeclaredField("menus");
        engineField.setAccessible(true);
        assertThat(((com.uxplima.uxmlib.menu.Menus) engineField.get(module)).registeredSpec("hall"))
                .describedAs("a window whose file is gone is forgotten on reload, as the window class promises")
                .isEmpty();
    }

    @Test
    @DisplayName("a shelf tab of the shop turns the shelf to that shelf")
    void aShopTabTurnsTheShelf() throws ReflectiveOperationException {
        ServerMock server = MockBukkit.mock(new WithWorlds(worlds.toFile()));
        JavaPlugin plugin = MockBukkit.createMockPlugin("uxmPlots");
        stillEnabling(plugin);
        PluginModule module = new PluginModule(plugin);
        module.wire();
        // Enabled, as a server has it once onEnable returns; the scheduler drops a task for a disabled plugin.
        Field enabled = JavaPlugin.class.getDeclaredField("isEnabled");
        enabled.setAccessible(true);
        enabled.setBoolean(plugin, true);
        org.mockbukkit.mockbukkit.entity.PlayerMock shopper = server.addPlayer();
        Field shopField = PluginModule.class.getDeclaredField("shopWindow");
        shopField.setAccessible(true);
        ((com.uxplima.plots.adapter.inbound.gui.ShopMenu) shopField.get(module)).open(shopper, null);
        waitFor(server, shopper, org.bukkit.Material.SCULK);
        assertThat(showing(shopper, org.bukkit.Material.SCULK))
                .describedAs("the shop opens on its first shelf")
                .isTrue();

        // The floor tab of the shipped window, pressed the way a player presses it.
        server.getPluginManager()
                .callEvent(new org.bukkit.event.inventory.InventoryClickEvent(
                        shopper.getOpenInventory(),
                        org.bukkit.event.inventory.InventoryType.SlotType.CONTAINER,
                        38,
                        org.bukkit.event.inventory.ClickType.LEFT,
                        org.bukkit.event.inventory.InventoryAction.PICKUP_ALL));
        waitFor(server, shopper, org.bukkit.Material.GOLD_BLOCK);

        assertThat(showing(shopper, org.bukkit.Material.GOLD_BLOCK))
                .describedAs("the listener was built without the paged lists, so every tab, sort and search of a"
                        + " paged window was a click that did nothing")
                .isTrue();
    }

    /**
     * Tick until the viewer's window shows {@code material} first, or give up.
     *
     * <p>An open and a re-query each go off the region thread and come back, which on the mock takes a varying
     * handful of ticks, and a busy machine takes longer still.
     */
    private static void waitFor(
            ServerMock server, org.mockbukkit.mockbukkit.entity.PlayerMock viewer, org.bukkit.Material material) {
        // Bounded by the clock rather than by a count of ticks: a tick costs nothing, so on a loaded machine two
        // hundred of them ran out before the async lane had even started.
        long until = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(20);
        while (!showing(viewer, material) && System.nanoTime() < until) {
            server.getScheduler().performTicks(1);
            server.getScheduler().waitAsyncTasksFinished();
            java.util.concurrent.locks.LockSupport.parkNanos(java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(10));
        }
    }

    /** Whether the first slot of the viewer's open window holds {@code material}. */
    private static boolean showing(org.mockbukkit.mockbukkit.entity.PlayerMock viewer, org.bukkit.Material material) {
        org.bukkit.inventory.Inventory top = viewer.getOpenInventory().getTopInventory();
        org.bukkit.inventory.ItemStack first = top == null ? null : top.getItem(0);
        return first != null && first.getType() == material;
    }

    /**
     * Put the plugin back where a server has it during {@code onEnable}, when commands may still be registered.
     *
     * <p>The mock hands back a plugin that has finished enabling, and a finished plugin may not register a
     * command. A real server lets one register while it enables, which is when this plugin does. The flag is
     * the server's own and private, so it is set by name; if Paper renames it this fails loudly rather than
     * passing a test that no longer reaches the commands.
     */
    private static void stillEnabling(JavaPlugin plugin) throws ReflectiveOperationException {
        Field allowed = JavaPlugin.class.getDeclaredField("allowsLifecycleRegistration");
        allowed.setAccessible(true);
        allowed.setBoolean(plugin, true);
    }

    /** A server that says where its worlds live, which the mock leaves unanswered both ways it can be asked. */
    @SuppressWarnings("unchecked") // the mock's own ban list signature, which this class does not touch
    private static final class WithWorlds extends ServerMock {

        private final File container;

        WithWorlds(File container) {
            this.container = container;
        }

        @Override
        public File getWorldContainer() {
            return container;
        }

        /** The main level, inside which a server on 26 keeps every other world. */
        @Override
        public Path getLevelDirectory() {
            return container.toPath().resolve("world");
        }
    }
}
