package com.uxplima.plots.domain.across;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A note left for somebody crossing servers.
 *
 * <p>The case that matters is the old one. A transfer that fails, a proxy that refuses and somebody who
 * closes the game on the way all leave a note behind, and a note that never went stale would put them on
 * somebody else's plot the next time they happened to log in, weeks later, with no idea why. Nothing else
 * in the plugin would look wrong: the note is doing exactly what it was written to do.
 */
final class HandoffTest {

    private static final Instant MADE = Instant.parse("2026-09-22T12:00:00Z");
    private static final PlotId PLOT = PlotId.of("creative", 3, 4);
    private static final Duration WITHIN = Duration.ofSeconds(60);

    private static Handoff note() {
        return new Handoff(UUID.randomUUID(), PLOT, MADE);
    }

    @Test
    @DisplayName("is meant while the transfer is still happening")
    void stillMeant() {
        assertThat(note().stillMeantAt(MADE.plusSeconds(2), WITHIN)).isTrue();
    }

    @Test
    @DisplayName("is meant right up to the moment it runs out")
    void ontheBoundary() {
        assertThat(note().stillMeantAt(MADE.plus(WITHIN), WITHIN))
                .describedAs(
                        "a transfer that took exactly as long as the operator allowed is a transfer" + " that worked")
                .isTrue();
    }

    @Test
    @DisplayName("is not meant a second later")
    void justAfter() {
        assertThat(note().stillMeantAt(MADE.plus(WITHIN).plusSeconds(1), WITHIN))
                .isFalse();
    }

    @Test
    @DisplayName("is not meant a week later, which is the one that matters")
    void aweekLater() {
        // Somebody whose transfer failed and who logs in next Tuesday. Without this they arrive on a
        // plot they did not ask for, and nothing anywhere looks wrong.
        assertThat(note().stillMeantAt(MADE.plus(Duration.ofDays(7)), WITHIN)).isFalse();
    }

    @Test
    @DisplayName("is measured from when it was written, not from when they arrive")
    void fromTheWriting() {
        // The one thing that is certainly true is when the button was pressed. When they arrive is a
        // question about a clock on another machine.
        Handoff old = new Handoff(UUID.randomUUID(), PLOT, MADE.minus(Duration.ofHours(1)));

        assertThat(old.stillMeantAt(MADE, WITHIN)).isFalse();
    }
}
