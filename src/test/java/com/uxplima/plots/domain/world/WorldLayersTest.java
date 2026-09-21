package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The generator asks {@link WorldLayers#materialAt(int)} once per block in the column, so the boundaries
 * between two bands are the cases that matter: an off by one there puts bedrock where the grass should be
 * and it is invisible until somebody digs.
 */
final class WorldLayersTest {

    private final WorldLayers layers = new WorldLayers(
            -64, List.of(new WorldLayer("BEDROCK", 1), new WorldLayer("DIRT", 2), new WorldLayer("GRASS_BLOCK", 1)));

    @Test
    @DisplayName("the bands stack from the bottom, in the order they were written")
    void thebandsStackFromTheBottom() {
        assertThat(layers.materialAt(-64)).contains("BEDROCK");
        assertThat(layers.materialAt(-63)).contains("DIRT");
        assertThat(layers.materialAt(-62)).contains("DIRT");
        assertThat(layers.materialAt(-61)).contains("GRASS_BLOCK");
    }

    @Test
    @DisplayName("above the ground and below the world are both air")
    void outsideTheGroundIsAir() {
        assertThat(layers.materialAt(-60)).isEmpty();
        assertThat(layers.materialAt(-65)).isEmpty();
        assertThat(layers.materialAt(200)).isEmpty();
    }

    @Test
    @DisplayName("the heights add up, so a band added raises the world rather than leaving a hole")
    void theHeightsAddUp() {
        assertThat(layers.height()).isEqualTo(4);
        assertThat(layers.topY()).isEqualTo(-61);
        assertThat(layers.walkableY()).isEqualTo(-60);
        assertThat(layers.surfaceMaterial()).isEqualTo("GRASS_BLOCK");
    }

    @Test
    @DisplayName("every height between the bottom and the top answers with something")
    void everyHeightIsCovered() {
        for (int y = layers.bottomY(); y <= layers.topY(); y++) {
            assertThat(layers.materialAt(y)).describedAs("y " + y).isPresent();
        }
    }

    @Test
    @DisplayName("a world of one band still answers")
    void oneBandIsAWorld() {
        WorldLayers thin = new WorldLayers(0, List.of(new WorldLayer("STONE", 1)));
        assertThat(thin.materialAt(0)).contains("STONE");
        assertThat(thin.topY()).isZero();
        assertThat(thin.walkableY()).isEqualTo(1);
    }

    @Test
    @DisplayName("a world made of nothing is refused")
    void noBandsIsRefused() {
        assertThatThrownBy(() -> new WorldLayers(0, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a band of no thickness and a band with no material are both refused")
    void anEmptyBandIsRefused() {
        assertThatThrownBy(() -> new WorldLayer("STONE", 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WorldLayer("  ", 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the bands cannot be changed through the list they were built from")
    void thebandsAreCopied() {
        List<WorldLayer> mutable = new java.util.ArrayList<>(List.of(new WorldLayer("STONE", 1)));
        WorldLayers built = new WorldLayers(0, mutable);
        mutable.clear();
        assertThat(built.materialAt(0)).contains("STONE");
    }
}
