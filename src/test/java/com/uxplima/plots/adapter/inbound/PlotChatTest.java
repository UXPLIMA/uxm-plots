package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.PlotId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Who is talking to a plot rather than to the server.
 *
 * <p>The case worth writing down is the one that surprises people: the channel follows the player and not
 * the plot. Somebody in plot chat who walks next door is talking to the plot next door, and somebody who
 * walks onto a road is talking to the server again. Both are what "the people standing here" means, and
 * both are things a player works out after doing them once.
 */
final class PlotChatTest {

    private final UUID talker = UUID.randomUUID();
    private final UUID neighbour = UUID.randomUUID();
    private final UUID elsewhere = UUID.randomUUID();
    private final PlotId here = PlotId.of("creative", 1, 1);
    private final PlotId next = PlotId.of("creative", 2, 2);

    private final PlotChat chat = new PlotChat();
    private final Where standing = new Where();

    @Nested
    @DisplayName("the toggle")
    final class Toggle {

        @Test
        @DisplayName("turns on and off, and says which it did")
        void turnsOnAndOff() {
            assertThat(chat.toggle(talker)).isTrue();
            assertThat(chat.isTalkingToAPlot(talker)).isTrue();

            assertThat(chat.toggle(talker)).isFalse();
            assertThat(chat.isTalkingToAPlot(talker)).isFalse();
        }

        @Test
        @DisplayName("is forgotten when somebody leaves, so a restart puts everybody in the server's chat")
        void isForgottenOnQuit() {
            chat.toggle(talker);

            chat.forget(talker);

            assertThat(chat.isTalkingToAPlot(talker)).isFalse();
        }
    }

    @Nested
    @DisplayName("where a line goes")
    final class Routing {

        @Test
        @DisplayName("follows the player rather than the plot they turned it on in")
        void followsThePlayer() {
            standing.put(talker, here);
            chat.toggle(talker);

            assertThat(chat.plotOf(talker, standing)).contains(here);

            standing.put(talker, next);

            assertThat(chat.plotOf(talker, standing)).contains(next);
        }

        @Test
        @DisplayName("is nowhere when they walk off a plot, so the line goes to the server as usual")
        void fallsBackToTheServer() {
            standing.put(talker, here);
            chat.toggle(talker);
            standing.remove(talker);

            assertThat(chat.plotOf(talker, standing)).isEmpty();
        }

        @Test
        @DisplayName("is nowhere for somebody who never turned it on")
        void ignoresSomebodyNotInIt() {
            standing.put(talker, here);

            assertThat(chat.plotOf(talker, standing)).isEmpty();
        }

        @Test
        @DisplayName("reaches everybody standing in that plot and nobody standing elsewhere")
        void reachesThePlot() {
            standing.put(talker, here);
            standing.put(neighbour, here);
            standing.put(elsewhere, next);

            assertThat(chat.everybodyIn(here, standing)).containsExactlyInAnyOrder(talker, neighbour);
            assertThat(chat.everybodyIn(next, standing)).containsExactly(elsewhere);
        }
    }

    /**
     * The one line that says a channel is shut, and when it is said again.
     *
     * <p>Somebody typing into plot chat on a plot whose owner has shut it is talking to the whole server. They
     * were told once per session, so the second shut plot they walked into said nothing, and a line they
     * meant for the four people around them went to everybody online.
     */
    @Nested
    @DisplayName("the closed channel warning")
    final class Warning {

        @Test
        @DisplayName("is said once in a shut plot, not once a line")
        void onceAPlot() {
            assertThat(chat.tellOnceThatItIsClosed(talker, here)).isTrue();
            assertThat(chat.tellOnceThatItIsClosed(talker, here)).isFalse();
        }

        @Test
        @DisplayName("is said again in the next shut plot they walk into")
        void againInTheNextOne() {
            chat.tellOnceThatItIsClosed(talker, here);

            assertThat(chat.tellOnceThatItIsClosed(talker, next))
                    .describedAs("a different room with its door shut, and a line about to go to the whole server")
                    .isTrue();
        }

        @Test
        @DisplayName("is said again once they have talked in an open one in between")
        void againAfterAnOpenChannel() {
            chat.tellOnceThatItIsClosed(talker, here);
            chat.heardIn(talker);

            assertThat(chat.tellOnceThatItIsClosed(talker, here)).isTrue();
        }
    }

    /** Presence a test sets by hand, which is what the real tracker is: a map. */
    private static final class Where implements Standing {

        private final Map<UUID, PlotId> rows = new LinkedHashMap<>();

        void put(UUID player, PlotId plot) {
            rows.put(player, plot);
        }

        void remove(UUID player) {
            rows.remove(player);
        }

        @Override
        public long secondsIn(UUID player, PlotId plot) {
            return plot.equals(rows.get(player)) ? 60L : 0L;
        }

        @Override
        public Map<UUID, PlotId> everyone() {
            return Map.copyOf(rows);
        }

        @Override
        public Optional<PlotId> at(UUID player) {
            return Optional.ofNullable(rows.get(player));
        }
    }
}
