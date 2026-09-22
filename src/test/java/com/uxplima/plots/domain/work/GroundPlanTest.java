package com.uxplima.plots.domain.work;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What a plot is made of under its floor.
 *
 * <p>The world is the small one: plots of eight with roads of two, four bands from bedrock at -64 up to
 * grass at -61. So the floor is -61, the bottom of the world is -64, and everything this plan writes is
 * -63 and -62.
 *
 * <p>Two of these are about what the plan refuses to touch, and both are worth their lines. The floor is
 * the owner's own and a fill that wrote over it would undo the thing they laid a moment earlier. The bottom
 * course is the floor of the world rather than of the plot, and a diggable one is a hole into nothing:
 * nobody notices it is missing until somebody falls out of the world.
 */
final class GroundPlanTest {

    private static final PlotWorldSpec WORLD = Worlds.small("creative");

    private static final PlotBounds BOUNDS =
            WORLD.grid().bounds(PlotId.of("creative", 0, 0).coordinates());

    private final GroundPlan plan = new GroundPlan(BOUNDS, -64, -61, List.of("SANDSTONE"), 1);

    @Test
    @DisplayName("fills what is between the bottom of the world and the floor")
    void itfillsTheBody() {
        assertThat(plan.materialAt(3, -63, 3)).contains("SANDSTONE");
        assertThat(plan.materialAt(3, -62, 3)).contains("SANDSTONE");
        assertThat(plan.lowestY()).isEqualTo(-63);
        assertThat(plan.highestY()).isEqualTo(-62);
    }

    @Test
    @DisplayName("never writes the bottom course of the world")
    void thebottomIsNeverWritten() {
        assertThat(plan.materialAt(3, -64, 3))
                .describedAs("it is the floor of the world rather than of the plot, and a diggable one"
                        + " is a hole into nothing")
                .isEmpty();
    }

    @Test
    @DisplayName("never writes the floor, which the owner laid themselves")
    void thefloorIsLeftAlone() {
        assertThat(plan.materialAt(3, -61, 3))
                .describedAs("a fill that wrote the surface would undo the floor they laid a moment"
                        + " earlier, and they would have no idea which of the two verbs did it")
                .isEmpty();
    }

    @Test
    @DisplayName("stops at the ring and at the road")
    void itstopsAtTheEdge() {
        assertThat(plan.materialAt(0, -62, 3)).isEmpty();
        assertThat(plan.materialAt(8, -62, 8)).isEmpty();
    }

    @Test
    @DisplayName("carries a pattern, the same way every other face does")
    void itcarriesAPattern() {
        GroundPlan mixed = new GroundPlan(BOUNDS, -64, -61, List.of("STONE", "ANDESITE"), 1);

        assertThat(mixed.materialAt(1, -62, 1)).contains("STONE");
        assertThat(mixed.materialAt(1, -62, 2)).contains("ANDESITE");
    }

    @Test
    @DisplayName("a world whose floor is its bottom has no ground to set")
    void aworldWithNoBodyIsRefused() {
        assertThatThrownBy(() -> new GroundPlan(BOUNDS, -64, -64, List.of("STONE"), 1))
                .describedAs("writing nothing would be quieter than saying so, and an owner who typed"
                        + " the verb would watch it report zero blocks with no reason given")
                .isInstanceOf(IllegalArgumentException.class);
    }
}
