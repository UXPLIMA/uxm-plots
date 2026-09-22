package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A floor is a list of materials with weights, and the weight is slots.
 *
 * <p>The design decision worth a test is the last one. A weight could have been a chance, and a floor laid
 * by chance would be different every time it was applied: an owner who laid the same floor on two plots
 * would get two different floors, and one who laid it twice on one plot to fix a corner would get a third.
 * Weights as slots keep the whole thing decided by position, which is what the plan that lays it has always
 * assumed, and it is why the plan needed no change to learn about weights.
 */
final class FloorPatternTest {

    private static FloorPattern of(FloorPattern.Weighted... parts) {
        return new FloorPattern("test", List.of(parts), 1, "");
    }

    @Test
    @DisplayName("a weight is how many of the repeating slots a material takes")
    void aweightIsSlots() {
        FloorPattern veined =
                of(new FloorPattern.Weighted("smooth_stone", 3), new FloorPattern.Weighted("gold_block", 1));

        assertThat(veined.sequence())
                .describedAs("three parts stone to one part gold is four slots, three of them stone")
                .containsExactly("smooth_stone", "smooth_stone", "smooth_stone", "gold_block");
    }

    @Test
    @DisplayName("the same pattern lays the same way every time it is asked")
    void thesameEveryTime() {
        FloorPattern mixed = of(new FloorPattern.Weighted("stone", 2), new FloorPattern.Weighted("andesite", 1));

        assertThat(mixed.sequence())
                .describedAs("a floor decided by a dice roll would be a different floor on every plot it"
                        + " was laid on, and a different one again the second time somebody fixed a corner")
                .isEqualTo(mixed.sequence());
    }

    @Test
    @DisplayName("two materials of one weight each alternate, which is the chequerboard everybody asks for")
    void onetoOneAlternates() {
        FloorPattern chequer =
                of(new FloorPattern.Weighted("white_concrete", 1), new FloorPattern.Weighted("light_gray_concrete", 1));

        assertThat(chequer.sequence()).containsExactly("white_concrete", "light_gray_concrete");
    }

    @Test
    @DisplayName("a material that fills no slot is not part of the floor")
    void aweightBelowOneIsRefused() {
        assertThatThrownBy(() -> new FloorPattern.Weighted("stone", 0))
                .describedAs("a weight of zero would silently drop a material the operator wrote down,"
                        + " and the floor they got would be missing a colour with nothing to say why")
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a floor naming no material is refused rather than laid as nothing")
    void anemptyFloorIsRefused() {
        assertThatThrownBy(() -> new FloorPattern("empty", List.of(), 1, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a square is at least one block wide")
    void atileBelowOneIsRefused() {
        assertThatThrownBy(() -> new FloorPattern("thin", List.of(new FloorPattern.Weighted("stone", 1)), 0, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a floor with no node is one every owner in the world has")
    void ablankNodeIsFreeToAll() {
        assertThat(of(new FloorPattern.Weighted("stone", 1)).freeToAll()).isTrue();
        assertThat(new FloorPattern("gold", List.of(new FloorPattern.Weighted("gold_block", 1)), 1, "a.node")
                        .freeToAll())
                .isFalse();
    }

    @Test
    @DisplayName("a name is matched however it was typed, because a player types what they read")
    void anameIsLowered() {
        assertThat(new FloorPattern("Gold-Veined", List.of(new FloorPattern.Weighted("gold_block", 1)), 1, "").id())
                .isEqualTo("gold-veined");
    }
}
