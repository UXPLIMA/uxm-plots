package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;

import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/**
 * A world's folder is where the server of today keeps it, not where the servers before 26 did.
 *
 * <p>The old answer was the world container plus the name. On 26 that folder never exists, so the shape record
 * and the pre-generation mark were never written, and nothing said so.
 */
final class WorldFoldersTest {

    private static final Path LEVEL = Path.of("/srv", "world");

    private final Server server = mock(Server.class);

    /** The server names a world's key from the main level's name, so there has to be one. */
    @BeforeEach
    void start() {
        MockBukkit.mock();
        when(server.getLevelDirectory()).thenReturn(LEVEL);
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a world not loaded yet lives under the main level's dimensions, by its key")
    void aNewWorldIsUnderTheLevel() {
        WorldFolders folders = WorldFolders.forServer(server);

        assertThat(folders.of("creative")).isEqualTo(LEVEL.resolve(Path.of("dimensions", "minecraft", "creative")));
        assertThat(folders.of("Big Plots"))
                .describedAs("the key is the name in lower case with spaces as underscores, and so is the folder")
                .isEqualTo(LEVEL.resolve(Path.of("dimensions", "minecraft", "big_plots")));
    }

    @Test
    @DisplayName("a loaded world is found by its own key, which another plugin may have named apart from it")
    void aLoadedWorldAnswersForItself() {
        World loaded = mock(World.class);
        when(loaded.getKey()).thenReturn(new NamespacedKey("builders", "plots"));
        when(server.getWorld("creative")).thenReturn(loaded);

        assertThat(WorldFolders.forServer(server).of("creative"))
                .isEqualTo(LEVEL.resolve(Path.of("dimensions", "builders", "plots")));
    }
}
