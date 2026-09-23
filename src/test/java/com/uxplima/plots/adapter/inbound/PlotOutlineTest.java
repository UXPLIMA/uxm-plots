package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.scheduler.TaskHandle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

/**
 * A merged build's outline is drawn round every square it holds.
 *
 * <p>The outline drew the one square underfoot, and told the owner of four squares that they owned one.
 */
final class PlotOutlineTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId here = PlotId.of("creative", 0, 0);
    private final PlotId there = PlotId.of("creative", 1, 0);
    private final Map<PlotId, Set<PlotId>> merged = new java.util.HashMap<>();

    private final DirectScheduler scheduler = new DirectScheduler();
    private final Player player = Mockito.mock(Player.class);

    private PlotOutline outline;

    /** What the border is drawn with, which a test may change before it draws. */
    private String particle = "END_ROD";

    @BeforeEach
    void setUp() {
        World creative = Mockito.mock(World.class);
        Mockito.when(creative.getName()).thenReturn("creative");
        Mockito.when(player.getWorld()).thenReturn(creative);
        Mockito.when(player.isOnline()).thenReturn(true);
        outline = new PlotOutline(
                worlds(),
                scheduler,
                () -> new PluginSettings.Outline(particle, Duration.ofSeconds(1L), Duration.ofSeconds(1L)),
                square -> merged.getOrDefault(square, Set.of(square)));
    }

    @Test
    @DisplayName("a plot on its own is drawn round its own square and nowhere else")
    void aPlotAloneIsItsSquare() {
        assertThat(squaresDrawn()).containsExactly(0);
    }

    @Test
    @DisplayName("a merged build is drawn round every square, whichever one the owner stands on")
    void aMergeIsDrawnWhole() {
        Set<PlotId> both = Set.of(here, there);
        merged.put(here, both);
        merged.put(there, both);

        assertThat(squaresDrawn())
                .describedAs("both squares of the build carry a line, not only the one underfoot")
                .containsExactlyInAnyOrder(0, 1);
    }

    @Test
    @DisplayName("a merged build is drawn round its edge, and never across the road the merge opened")
    void aMergeIsDrawnRoundItsEdge() {
        Set<PlotId> both = Set.of(here, there);
        merged.put(here, both);
        merged.put(there, both);

        List<Location> points = pointsDrawn();

        assertThat(points)
                .describedAs("where the two squares face each other is inside the build")
                .noneMatch(point -> (point.getBlockX() == 7 || point.getBlockX() == 10)
                        && point.getBlockZ() > 0
                        && point.getBlockZ() < 7);
        assertThat(points)
                .describedAs("the road's two ends are the build's edge")
                .anyMatch(point -> point.getBlockX() == 8 && point.getBlockZ() == 0)
                .anyMatch(point -> point.getBlockX() == 9 && point.getBlockZ() == 7);
    }

    @Test
    @DisplayName("a border written as a particle that needs data is drawn with that data, not refused")
    void aDataParticleIsDrawnWithItsData() {
        particle = "dust #ff0000";

        outline.show(player, here);
        scheduler.timers.get(0).accept(Mockito.mock(TaskHandle.class));

        ArgumentCaptor<Object> data = ArgumentCaptor.forClass(Object.class);
        Mockito.verify(player, Mockito.atLeastOnce())
                .spawnParticle(
                        Mockito.eq(Particle.DUST),
                        Mockito.any(Location.class),
                        Mockito.eq(1),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        data.capture());
        assertThat(data.getValue())
                .describedAs("dust drawn with no colour is a particle the server refuses outright")
                .isInstanceOfSatisfying(
                        Particle.DustOptions.class,
                        dust -> assertThat(dust.getColor().asRGB()).isEqualTo(0xff0000));
    }

    /** Run one draw and hand back every point it lit. */
    private List<Location> pointsDrawn() {
        outline.show(player, here);
        scheduler.timers.get(0).accept(Mockito.mock(TaskHandle.class));
        ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        Mockito.verify(player, Mockito.atLeastOnce())
                .spawnParticle(
                        Mockito.eq(Particle.END_ROD),
                        at.capture(),
                        Mockito.eq(1),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.isNull());
        return at.getAllValues();
    }

    /** Run one draw and read which squares, by their grid column, had a point on their west edge. */
    private Set<Integer> squaresDrawn() {
        outline.show(player, here);
        scheduler.timers.get(0).accept(Mockito.mock(TaskHandle.class));

        ArgumentCaptor<Location> at = ArgumentCaptor.forClass(Location.class);
        Mockito.verify(player, Mockito.atLeastOnce())
                .spawnParticle(
                        Mockito.eq(Particle.END_ROD),
                        at.capture(),
                        Mockito.eq(1),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.eq(0.0d),
                        Mockito.isNull());
        Set<Integer> columns = new HashSet<>();
        for (Location point : at.getAllValues()) {
            SPEC.grid().plotAt(point.getBlockX(), point.getBlockZ()).ifPresent(square -> columns.add(square.x()));
        }
        return columns;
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
}
