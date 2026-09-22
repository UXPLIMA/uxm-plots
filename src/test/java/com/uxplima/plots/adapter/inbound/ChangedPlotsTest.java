package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What the timer photographs, and what it does not.
 *
 * <p>The first case carries the whole design. A plot built on four hundred times between two sweeps is one
 * picture, because the answer to "what changed" is a set. Anything that counted instead would photograph a
 * busy plot four hundred times and write four hundred files, three hundred and ninety nine of which are of
 * a build nobody ever saw.
 */
final class ChangedPlotsTest {

    private static final PlotId ONE = PlotId.of("creative", 0, 0);
    private static final PlotId TWO = PlotId.of("creative", 1, 0);
    private static final PlotId THREE = PlotId.of("creative", 2, 0);

    private boolean on = true;
    private final ChangedPlots changed = new ChangedPlots(() -> on);

    @Test
    @DisplayName("a plot built on four hundred times is one picture")
    void manychangesAreOnePicture() {
        for (int block = 0; block < 400; block++) {
            changed.changed(ONE);
        }

        assertThat(changed.take(10)).containsExactly(ONE);
    }

    @Test
    @DisplayName("nothing is remembered while the timer is switched off")
    void nothingIsRememberedWhileOff() {
        on = false;

        changed.changed(ONE);

        assertThat(changed.waiting())
                .describedAs("an operator who wants none of this pays no memory for it, and a set that"
                        + " grew for weeks with nobody draining it would be a leak on a server that had"
                        + " asked for nothing")
                .isZero();
    }

    @Test
    @DisplayName("a sweep takes its share and the rest wait for the next one")
    void therestWaitForTheNextSweep() {
        changed.changed(ONE);
        changed.changed(TWO);
        changed.changed(THREE);

        List<PlotId> first = changed.take(2);

        assertThat(first).hasSize(2);
        assertThat(changed.waiting()).isEqualTo(1);
        assertThat(changed.take(2)).hasSize(1).doesNotContainAnyElementsOf(first);
    }

    @Test
    @DisplayName("what a sweep took is forgotten, so it is not photographed again for nothing")
    void whatWasTakenIsForgotten() {
        changed.changed(ONE);

        changed.take(10);

        assertThat(changed.take(10))
                .describedAs("a plot nobody has touched since its last picture would otherwise be read"
                        + " block by block on every sweep, writing the same file every time")
                .isEmpty();
    }

    @Test
    @DisplayName("a sweep with no room takes nothing rather than everything")
    void nolimitMeansNothing() {
        changed.changed(ONE);

        assertThat(changed.take(0)).isEmpty();
        assertThat(changed.waiting()).isEqualTo(1);
    }

    @Test
    @DisplayName("forgetting everything is what a reload that switched it off does")
    void forgettingClearsIt() {
        changed.changed(ONE);
        changed.changed(TWO);

        changed.forgetAll();

        assertThat(changed.waiting()).isZero();
    }
}
