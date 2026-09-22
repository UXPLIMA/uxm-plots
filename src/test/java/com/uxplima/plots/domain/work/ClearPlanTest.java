package com.uxplima.plots.domain.work;

import static org.assertj.core.api.Assertions.assertThat;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Taking a build down without taking the ground with it.
 *
 * <p>The whole of this test is the one difference between a clear and a reset, because without that
 * difference there is no reason for the second verb to exist. A reset writes the plot back to what the
 * generator would have made, ground and walls included. A clear leaves the ground alone, and that stopped
 * being a nicety the moment an owner could choose their own floor: somebody who paid for one and wants to
 * start their build again should not have to buy it twice.
 *
 * <p>The world is the small one: plots of eight with roads of two, four bands from bedrock up to grass, so
 * the ground is at -61 and the top of the wall is at -60. Plot (0, 0) runs from 0 to 7.
 */
final class ClearPlanTest {

    private static final PlotWorldSpec WORLD = Worlds.small("creative");

    /** The ground, which is the block a player stands on top of. */
    private static final int GROUND = -61;

    private static final PlotBounds BOUNDS =
            WORLD.grid().bounds(PlotId.of("creative", 0, 0).coordinates());

    private final ClearPlan plan = new ClearPlan(new PlotTerrain(WORLD), BOUNDS, 320);

    @Test
    @DisplayName("the ground is left exactly as the owner laid it")
    void thegroundIsLeftAlone() {
        assertThat(plan.materialAt(3, GROUND, 3))
                .describedAs("an empty answer is what leaves a block standing. Somebody who paid for a"
                        + " floor and cleared their plot to start again must not be made to buy it twice")
                .isEmpty();
    }

    @Test
    @DisplayName("everything standing on the plot comes down")
    void thebuildComesDown() {
        assertThat(plan.materialAt(3, GROUND + 1, 3)).contains("AIR");
        assertThat(plan.materialAt(3, 200, 3))
                .describedAs("a build goes up, so a clear that stopped at head height would leave a tower")
                .contains("AIR");
    }

    @Test
    @DisplayName("a hole dug under the plot is filled back in")
    void aholeIsFilled() {
        assertThat(plan.materialAt(3, GROUND - 1, 3))
                .describedAs("a mine goes down. A plot cleared only above the ground is a plot with a"
                        + " hole in it, which is not a plot anybody would call clear")
                .contains("DIRT");
        assertThat(plan.materialAt(3, -64, 3)).contains("BEDROCK");
    }

    @Test
    @DisplayName("the wall around the plot is not touched")
    void thewallIsLeftStanding() {
        assertThat(BOUNDS.isEdge(0, 3))
                .describedAs("the test is worth nothing if this is not actually the ring")
                .isTrue();

        assertThat(plan.materialAt(0, GROUND, 3)).isEmpty();
        assertThat(plan.materialAt(0, GROUND + 1, 3))
                .describedAs("a wall belongs to the world and not to the build, and the block on top of"
                        + " it is the mark that says the plot is taken. Repainting it here would undo that")
                .isEmpty();
    }

    @Test
    @DisplayName("the road outside the plot is not touched")
    void theroadIsLeftAlone() {
        assertThat(plan.materialAt(8, GROUND, 8)).isEmpty();
        assertThat(plan.materialAt(8, GROUND + 4, 8)).isEmpty();
    }

    @Test
    @DisplayName("a reset writes the ground and a clear does not, which is the only reason both exist")
    void aresetIsTheOtherVerb() {
        ResetPlan reset = new ResetPlan(new PlotTerrain(WORLD), true, 320);

        assertThat(reset.materialAt(3, GROUND, 3))
                .describedAs("if a reset stopped writing the ground, the two verbs would do the same"
                        + " thing and one of them would be a lie in the help text")
                .contains("GRASS_BLOCK");
        assertThat(plan.materialAt(3, GROUND, 3)).isEmpty();
    }
}
