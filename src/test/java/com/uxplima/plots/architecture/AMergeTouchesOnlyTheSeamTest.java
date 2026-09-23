package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A merge and an unmerge write the strip between two plots and nothing of either plot.
 *
 * <p>The plan that opens a seam writes air above the ground over everything it is handed, and the one that
 * closes it repaints everything up to the wall top. Both were handed the whole of both plots: a merge
 * flattened two builds, and an unmerge relaid two floors. The strip is worked out by the grid, where it is
 * tested; this holds the one place that hands it to the plans to that answer.
 */
final class AMergeTouchesOnlyTheSeamTest {

    private static final Path OPERATIONS = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "outbound", "work", "PlotOperations.java");

    @Test
    @DisplayName("both plans are handed the grid's strip, and nothing works out a wider one")
    void theStripIsTheGrids() throws IOException {
        String packed = Files.readString(OPERATIONS, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("\\s+", "")
                // Either spelling of the plan's name, imported or written out.
                .replace("com.uxplima.plots.domain.work.", "");

        assertThat(packed)
                .describedAs("opening the seam writes air over what it is given")
                .contains("newMergePlan(newPlotTerrain(world),seamBetween(plot,neighbour,world),")
                .describedAs("closing it repaints up to the wall top over what it is given")
                .contains("PlotBoundsseam=seamBetween(plot,neighbour,world);")
                .contains("newSeamPlan(newPlotTerrain(world),seam,claimed)");
        assertThat(packed)
                .describedAs("and the strip is the grid's, which stops at the wall facing the road")
                .contains("privatestaticPlotBoundsseamBetween(PlotIdplot,PlotIdneighbour,PlotWorldSpecworld){"
                        + "returnworld.grid().seamBetween(plot.coordinates(),neighbour.coordinates());}");
        assertThat(packed.split(
                        java.util.regex.Pattern.quote(
                                "Optional<PlotBounds>crossing=world.grid().crossingAfter(corner.coordinates());"),
                        -1))
                .describedAs("the crossing in the middle of a square of four is opened and closed over the grid's"
                        + " square of road, by both plans, and nothing wider")
                .hasSize(3);
        assertThat(packed)
                .describedAs("after a merged reset only the two walls are written, never the road, which no"
                        + " picture covers")
                .contains("for(PlotBoundswall:world.grid().wallsFacing(plot.coordinates(),neighbour.coordinates())){"
                        + "MergePlanplan=newMergePlan(newPlotTerrain(world),wall,");
        assertThat(packed)
                .contains("newMergePlan(newPlotTerrain(world),crossing.get(),")
                .contains("newSeamPlan(newPlotTerrain(world),crossing.get(),claimed)");
    }
}
