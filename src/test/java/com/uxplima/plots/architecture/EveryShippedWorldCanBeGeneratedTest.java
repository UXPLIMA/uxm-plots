package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import com.uxplima.plots.adapter.outbound.world.PlotWorldFiles;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.WorldLayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every world this plugin ships generates on a server that has installed nothing else.
 *
 * <p>A shipped world is not documentation. An operator installs the plugin, starts the server and walks
 * around inside the first thing this plugin made, and that walk is the first thing they learn about the
 * product. A material the platform renamed between two versions would leave them standing in a hole, and
 * the only sign of it would be one line in a log they read after something else went wrong.
 *
 * <p>The blocks are checked here because {@link Material} answers without a server. The biome is checked
 * for its shape only, because a biome comes out of a registry a running server owns, and a world whose
 * biome is wrong is refused by name when the world is created.
 */
final class EveryShippedWorldCanBeGeneratedTest {

    private static final Path WORLDS = Path.of("src", "main", "resources", "worlds");

    @Test
    @DisplayName("every shipped world file reads without a complaint")
    void everyShippedWorldReads() {
        List<String> problems = new ArrayList<>();

        PlotWorldFiles files = new PlotWorldFiles(WORLDS, problems::add);

        assertThat(problems)
                .describedAs("a shipped world an operator never edited must read cleanly")
                .isEmpty();
        assertThat(files.all())
                .describedAs("a first install with no world has a plugin whose every command refuses")
                .isNotEmpty();
    }

    @Test
    @DisplayName("every block a shipped world names is one this server has")
    void everyShippedBlockExists() {
        List<String> unknown = new ArrayList<>();

        for (PlotWorldSpec world : new PlotWorldFiles(WORLDS, problem -> {}).all()) {
            for (WorldLayer band : world.layers().bands()) {
                check(world, band.material(), unknown);
            }
            check(world, world.walls().body(), unknown);
            check(world, world.walls().unclaimedTop(), unknown);
            check(world, world.walls().claimedTop(), unknown);
            check(world, world.roadMaterial(), unknown);
        }

        assertThat(unknown)
                .describedAs("a name the server does not know generates air, and an operator finds out by"
                        + " falling through the floor of the world we shipped them")
                .isEmpty();
    }

    @Test
    @DisplayName("every biome a shipped world names is at least written as a key the server can read")
    void everyShippedBiomeIsAKey() {
        List<String> wrong = new ArrayList<>();

        for (PlotWorldSpec world : new PlotWorldFiles(WORLDS, problem -> {}).all()) {
            if (NamespacedKey.fromString(world.biome().toLowerCase(java.util.Locale.ROOT)) == null) {
                wrong.add(world.world() + " names the biome \"" + world.biome() + "\"");
            }
        }

        assertThat(wrong).isEmpty();
    }

    private static void check(PlotWorldSpec world, String material, List<String> unknown) {
        Material found = Material.matchMaterial(material);
        if (found == null) {
            unknown.add(world.world() + " names the block \"" + material + "\", which does not exist");
            return;
        }
        if (!found.isBlock()) {
            unknown.add(world.world() + " names \"" + material + "\", which is an item and not a block");
        }
    }
}
