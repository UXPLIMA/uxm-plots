package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.adapter.outbound.SignFile;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.hologram.Hologram;
import com.uxplima.uxmlib.hologram.HologramManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;

/**
 * A plot's sign wears the theme its owner chose, from the moment they choose it.
 *
 * <p>Requirement seventy one sells hologram themes and requirement thirty two puts the sign over the plot. The
 * theme is part of how a sign is built and not of its text, and the sweep only redrew the text: an owner who
 * bought a theme and chose it saw the old one until everybody walked away, and a plot sold kept the seller's.
 */
final class PlotSignsTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final Map<PlotId, Plot> rows = new LinkedHashMap<>();

    /** Squares that belong to a merge, and the root each answers with. */
    private final Map<PlotId, PlotId> merged = new LinkedHashMap<>();

    private final HologramManager holograms = Mockito.mock(HologramManager.class);
    private final List<Hologram> spawned = new java.util.ArrayList<>();

    private PlotSigns signs;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        World creative = server.addSimpleWorld("creative");
        server.addPlayer().teleport(new Location(creative, 3.5d, 64.0d, 3.5d));
        rows.put(plot, Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH));

        SignFile file = Mockito.mock(SignFile.class);
        Mockito.when(file.enabled()).thenReturn(true);
        Mockito.when(file.height()).thenReturn(2.0d);
        Mockito.when(file.linesFor(Mockito.any())).thenReturn(List.of(Component.text("a build")));
        Mockito.when(file.linesFor(Mockito.any(), Mockito.any())).thenReturn(List.of(Component.text("a build")));
        Mockito.when(file.appearanceOf(Mockito.any())).thenReturn(Mockito.mock(SignFile.Look.class));
        PlotWords words = Mockito.mock(PlotWords.class);
        Mockito.when(words.all(Mockito.any())).thenReturn(Map.of());
        Mockito.when(holograms.spawn(Mockito.any(com.uxplima.uxmlib.hologram.Holograms.Builder.class), Mockito.any()))
                .thenAnswer(asked -> {
                    Hologram made = Mockito.mock(Hologram.class);
                    org.bukkit.entity.TextDisplay shown = Mockito.mock(org.bukkit.entity.TextDisplay.class);
                    Mockito.when(shown.getTrackedBy()).thenReturn(java.util.Set.of());
                    Mockito.when(made.entity()).thenReturn(shown);
                    spawned.add(made);
                    return made;
                });

        signs = new PlotSigns(
                server,
                holograms,
                plots(),
                worlds(),
                words,
                file,
                () -> 1,
                (viewer, line) -> line,
                com.uxplima.uxmlib.packet.display.ViewerText.live(
                        Mockito.mock(com.uxplima.uxmlib.scheduler.Scheduler.class)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a sign is redrawn in place while its theme stays the same")
    void theSameThemeIsRedrawn() {
        signs.sweep();
        signs.sweep();

        assertThat(spawned)
                .describedAs("put up once and redrawn after, so it never flickers")
                .hasSize(1);
        Mockito.verify(spawned.get(0)).setText(Mockito.any());
    }

    @Test
    @DisplayName("a merged build wears one sign, over its root, however many squares it covers")
    void aMergeWearsOneSign() {
        // The plot store answers every member of a merge with the root's plot, as the merged view does.
        PlotId member = PlotId.of("creative", 1, 0);
        merged.put(member, plot);

        signs.sweep();

        assertThat(spawned)
                .describedAs("two squares of one build are one build, and one sign hangs over it")
                .hasSize(1);
    }

    @Test
    @DisplayName("a sign is put up again in the new theme the moment the owner chooses one")
    void aNewThemeIsWorn() {
        signs.sweep();
        Plot before = java.util.Objects.requireNonNull(rows.get(plot));
        rows.put(plot, before.withPersonality(before.personality().with(Kind.HOLOGRAM, "gold")));

        signs.sweep();

        assertThat(spawned)
                .describedAs("the old sign comes down and one in the new theme goes up")
                .hasSize(2);
        Mockito.verify(spawned.get(0)).remove();
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }

    private PlotRepository plots() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.ofNullable(rows.get(merged.getOrDefault(id, id)));
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.copyOf(rows.values());
            }

            @Override
            public List<Plot> ownedBy(UUID ownerId) {
                return List.of();
            }

            @Override
            public int countIn(UUID ownerId, String world) {
                return 0;
            }

            @Override
            public int countEverywhere(UUID ownerId) {
                return 0;
            }

            @Override
            public void save(Plot saved) {
                rows.put(saved.id(), saved);
            }

            @Override
            public void delete(PlotId id) {
                rows.remove(id);
            }
        };
    }
}
