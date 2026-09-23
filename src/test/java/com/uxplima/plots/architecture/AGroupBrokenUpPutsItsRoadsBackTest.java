package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A merged group broken up because its plot changed hands puts its roads back, as an unmerge does.
 *
 * <p>A sale, a hand-over by staff and a release all break the group up before the plot moves, and they did
 * it by the rows alone. The roads the merge opened stayed open between plots that now belong to different
 * people or to nobody: no road and no wall between them, and ground the protection reads as a road again.
 * {@code PlotMergesTest} holds what putting the roads back writes; this holds that the transfer path asks.
 */
final class AGroupBrokenUpPutsItsRoadsBackTest {

    private static final Path ROOT =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "bootstrap", "PluginModule.java");

    @Test
    @DisplayName("breaking a group up for a transfer puts the roads back once the rows are gone")
    void theRoadsGoBack() throws IOException {
        String code = Files.readString(ROOT, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
        int start = code.indexOf("private void breakUpTheGroup(");
        assertThat(start)
                .describedAs("the transfer seam was renamed, and this guard reads nothing")
                .isNotNegative();
        String body = code.substring(start, code.indexOf("\n    }\n", start)).replaceAll("\\s+", "");

        assertThat(body.indexOf("PlotMerges.putTheRoadsBack("))
                .describedAs("the rows alone leave an open road between two people's plots")
                .isGreaterThan(body.indexOf(".unmerge(owner,plot)"));
        assertThat(body)
                .describedAs("and only for the plots that were in the group, which the unmerge says")
                .contains("instanceofcom.uxplima.plots.application.MergePlots.Outcome.Partedwere")
                // The call as it stands. Asking only that the group's plots were named somewhere passed a
                // break that handed the helper one plot, which has no road next to itself to put back.
                .contains("PlotMerges.putTheRoadsBack(built,were.were(),world,")
                // Each wall painted as its own plot stands once the group is gone, read off the store the plots
                // were just written to: a released plot painted as held reads as taken on its road.
                .contains("square->held.find(square).isPresent()));");
    }
}
