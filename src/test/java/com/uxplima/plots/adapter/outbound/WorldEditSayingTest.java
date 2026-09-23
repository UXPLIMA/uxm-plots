package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The doctor's world edits line tells the truth about which editor is guarded.
 *
 * <p>Under FastAsyncWorldEdit the boundary that holds an edit inside a plot was set aside by the editor itself,
 * and the line said the worlds held its edits all the same. The library now holds that editor's edits from
 * inside its own queue, so the line counts its worlds the way it counts WorldEdit's, and it may only say so
 * while the library it is built on carries that guard. An operator reads this line to learn whether their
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
    @DisplayName("FastAsyncWorldEdit is counted the same way, now that its edits are held")
    void fastAsyncWorldEditIsCounted() {
        assertThat(PluginHealth.worldEditSaying("FastAsyncWorldEdit", 3, 3))
                .isEqualTo("FastAsyncWorldEdit is here, and 3 of 3 worlds hold its edits inside a plot");
    }

    @Test
    @DisplayName("the library this plugin is built on carries the guard that holds FastAsyncWorldEdit")
    void theLibraryHoldsFastAsyncWorldEdit() {
        // The line above is only true on a library that guards that editor. One pinned below it would find
        // WorldEdit's guard under FastAsyncWorldEdit's name and guard nothing while this line said otherwise.
        // Looked up as a file rather than loaded: the class names FastAsyncWorldEdit's own types, which only a
        // server running that editor has.
        assertThat(WorldEditSayingTest.class
                        .getClassLoader()
                        .getResource("com/uxplima/uxmlib/hook/edit/FaweEditGuard.class"))
                .describedAs("uxmLib 0.114.0 or later, which holds a FastAsyncWorldEdit edit chunk by chunk")
                .isNotNull();
    }
}
