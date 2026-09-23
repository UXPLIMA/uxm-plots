package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The doctor's world edits line tells the truth about which editor is guarded.
 *
 * <p>Under FastAsyncWorldEdit the boundary that holds an edit inside a plot is set aside by the editor itself,
 * and the line said the worlds held its edits all the same. An operator reads this line to learn whether their
 * plots are guarded.
 */
final class WorldEditSayingTest {

    @Test
    @DisplayName("WorldEdit is named with the worlds that hold its edits")
    void worldEditIsCounted() {
        assertThat(PluginHealth.worldEditSaying("WorldEdit", 2, 3))
                .isEqualTo("WorldEdit is here, and 2 of 3 worlds hold its edits inside a plot");
    }

    @Test
    @DisplayName("FastAsyncWorldEdit is named as not held yet, whatever the worlds say")
    void fastAsyncWorldEditIsNotClaimedAsHeld() {
        assertThat(PluginHealth.worldEditSaying("FastAsyncWorldEdit", 3, 3))
                .contains("does not let this plugin hold its edits")
                .doesNotContain("3 of 3");
    }
}
