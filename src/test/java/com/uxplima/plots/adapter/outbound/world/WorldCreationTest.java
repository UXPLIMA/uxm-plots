package com.uxplima.plots.adapter.outbound.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.generator.ChunkGenerator;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;

/**
 * A world file that asks for its world gets it, made by our generator, and nothing else is touched.
 *
 * <p>The plugin shipped a world file and never made the world. A bare install enabled cleanly, said nothing
 * and had no plot world, which read as a working plugin until somebody typed a claim.
 */
final class WorldCreationTest {

    private final Server server = mock(Server.class);
    private final ChunkGenerator generator = mock(ChunkGenerator.class);
    private final World made = mock(World.class);
    private final List<String> said = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    @TempDir
    Path folders;

    /** A world creator asks the running server for its keys, so there has to be one. */
    @BeforeEach
    void start() {
        MockBukkit.mock();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private WorldCreation creation() {
        return new WorldCreation(server, world -> Optional.of(generator), folders::resolve, said::add, problems::add);
    }

    @Test
    @DisplayName("a missing world that asks is created by our generator")
    void aMissingWorldIsCreated() {
        when(server.createWorld(any(WorldCreator.class))).thenReturn(made);

        List<String> created = creation().createMissing(List.of(Worlds.asking("creative")));

        ArgumentCaptor<WorldCreator> asked = ArgumentCaptor.forClass(WorldCreator.class);
        verify(server).createWorld(asked.capture());
        assertThat(asked.getValue().name()).isEqualTo("creative");
        assertThat(asked.getValue().generator())
                .describedAs("a world made by the server's own generator is vanilla terrain under a plot grid")
                .isSameAs(generator);
        assertThat(created).containsExactly("creative");
        assertThat(said).containsExactly("created the plot world creative");
        assertThat(problems).isEmpty();
    }

    @Test
    @DisplayName("a world made on an earlier start is loaded, and the log does not call it new")
    void aStandingWorldIsLoaded() throws IOException {
        Files.createDirectories(folders.resolve("creative"));
        when(server.createWorld(any(WorldCreator.class))).thenReturn(made);

        assertThat(creation().createMissing(List.of(Worlds.asking("creative"))))
                .describedAs("a standing world's shape was read on the way in, and reading it twice says"
                        + " every refusal twice")
                .isEmpty();
        verify(server).createWorld(any(WorldCreator.class));
        assertThat(said)
                .describedAs("a line saying created on every restart reads as a world being wiped and made again")
                .containsExactly("loaded the plot world creative");
    }

    @Test
    @DisplayName("a world that does not ask, or that the server already has, is left alone")
    void onlyAMissingWorldThatAsks() {
        when(server.getWorld("loaded")).thenReturn(made);
        List<PlotWorldSpec> worlds = List.of(Worlds.of("quiet"), Worlds.asking("loaded"));

        assertThat(creation().createMissing(worlds)).isEmpty();
        verify(server, never()).createWorld(any(WorldCreator.class));
    }

    @Test
    @DisplayName("ground the server cannot generate is not created as vanilla under our name")
    void noGeneratorNoWorld() {
        WorldCreation creation =
                new WorldCreation(server, world -> Optional.empty(), folders::resolve, said::add, problems::add);

        assertThat(creation.createMissing(List.of(Worlds.asking("creative")))).isEmpty();
        verify(server, never()).createWorld(any(WorldCreator.class));
        assertThat(problems).singleElement().asString().contains("creative");
    }

    @Test
    @DisplayName("a server that cannot create a world while it runs gets the way to do it by hand")
    void foliaIsToldHow() {
        when(server.createWorld(any(WorldCreator.class))).thenThrow(new UnsupportedOperationException());

        assertThat(creation().createMissing(List.of(Worlds.asking("creative")))).isEmpty();
        assertThat(problems).singleElement().asString().contains("creative", "bukkit.yml");
    }
}
