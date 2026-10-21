package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.adapter.outbound.SignFile;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.packet.display.FakeHologramPackets;
import com.uxplima.uxmlib.packet.display.FakeRegionScheduler;
import com.uxplima.uxmlib.packet.display.HologramProbe;
import com.uxplima.uxmlib.packet.display.PacketLine;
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

    /** What the plot is called, which the sign says; a test renames it to see a redraw. */
    private final AtomicReference<String> name = new AtomicReference<>("a build");

    private final FakeHologramPackets packets = new FakeHologramPackets();
    private final FakeRegionScheduler scheduler = new FakeRegionScheduler();

    private Player reader;
    private PlotSigns signs;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        World creative = server.addSimpleWorld("creative");
        reader = server.addPlayer();
        // Standing on the plot's ground, near enough to the sign over its entrance to be sent it.
        reader.teleport(new Location(creative, 3.5d, SPEC.layers().walkableY(), 3.5d));
        rows.put(plot, Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH));

        SignFile file = Mockito.mock(SignFile.class);
        Mockito.when(file.enabled()).thenReturn(true);
        Mockito.when(file.height()).thenReturn(2.0d);
        Mockito.when(file.linesFor(Mockito.any(), Mockito.any()))
                .thenAnswer(asked -> List.of(Component.text(((Map<?, ?>) asked.getArgument(0)).get("name") + "")));
        Mockito.when(file.appearanceOf(Mockito.any())).thenReturn(look(Display.Billboard.CENTER));
        Mockito.when(file.appearanceOf("gold")).thenReturn(look(Display.Billboard.FIXED));
        PlotWords words = Mockito.mock(PlotWords.class);
        Mockito.when(words.all(Mockito.any())).thenAnswer(asked -> Map.of("name", name.get()));

        signs = new PlotSigns(
                server, scheduler, packets, plots(), worlds(), words, file, () -> 1, (viewer, line) -> line);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a sign is redrawn in place while its theme stays the same")
    void theSameThemeIsRedrawn() {
        signs.sweep();
        scheduler.firstFrame();
        name.set("renamed");
        signs.sweep();
        scheduler.tick();

        assertThat(spawnsSentTo(reader))
                .describedAs("put up once and redrawn after, so it never flickers")
                .isEqualTo(1);
        assertThat(textHeldBy(reader)).isEqualTo("renamed");
        assertThat(signs.standing()).isEqualTo(1);
    }

    @Test
    @DisplayName("a merged build wears one sign, over its root, however many squares it covers")
    void aMergeWearsOneSign() {
        // The plot store answers every member of a merge with the root's plot, as the merged view does.
        PlotId member = PlotId.of("creative", 1, 0);
        merged.put(member, plot);

        signs.sweep();

        assertThat(signs.standing())
                .describedAs("two squares of one build are one build, and one sign hangs over it")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("a sign is put up again in the new theme the moment the owner chooses one")
    void aNewThemeIsWorn() {
        signs.sweep();
        scheduler.firstFrame();
        Plot before = java.util.Objects.requireNonNull(rows.get(plot));
        rows.put(plot, before.withPersonality(before.personality().with(Kind.HOLOGRAM, "gold")));

        signs.sweep();
        scheduler.firstFrame();

        assertThat(spawnsSentTo(reader))
                .describedAs("the old sign comes down and one in the new theme goes up")
                .isEqualTo(2);
        assertThat(new HologramProbe(packets).heldBy(reader))
                .describedAs("and the reader holds the new one only")
                .hasSize(1);
        assertThat(signs.standing()).isEqualTo(1);
    }

    @Test
    @DisplayName("taking everything down takes every sign out of the clients that hold it")
    void takingEverythingDownEmptiesTheClients() {
        signs.sweep();
        scheduler.firstFrame();

        signs.takeEverythingDown();

        assertThat(new HologramProbe(packets).heldBy(reader)).isEmpty();
        assertThat(signs.standing()).isZero();
    }

    private String textHeldBy(Player viewer) {
        List<PacketLine> held = new HologramProbe(packets).heldBy(viewer);
        assertThat(held).hasSize(1);
        return PlainTextComponentSerializer.plainText().serialize(((PacketLine.Text) held.get(0)).text());
    }

    /** How many times a display was spawned in this viewer's client, across every frame it was sent. */
    private long spawnsSentTo(Player viewer) {
        return packets.packetsFor(viewer).stream()
                .flatMap(packet -> packet instanceof FakeHologramPackets.Bundle bundle
                        ? bundle.packets().stream()
                        : java.util.stream.Stream.of(packet))
                .filter(packet -> packet instanceof FakeHologramPackets.Spawn)
                .count();
    }

    /** A look that differs from another only in the way it turns. */
    private static SignFile.Look look(Display.Billboard billboard) {
        return new SignFile.Look(
                billboard, false, true, 200, 1.0f, 1.0f, null, null, null, null, null, null, null, null, null, null,
                0.0f, 0.0f, 0.0f, 0.0f, 0.0f);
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
