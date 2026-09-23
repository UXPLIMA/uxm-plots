package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * An auto claim from outside every plot world goes to one, rather than telling a new player there are no plots.
 *
 * <p>Found by a player joining a scratch server: the lobby is where everybody starts, and the one command meant
 * for them answered that this world has no plots.
 */
final class AutoWorldTest {

    private final PlotWorldSpec beginners = Worlds.of("beginners");
    private final PlotWorldSpec builders = Worlds.of("builders");
    private final List<PlotWorldSpec> all = List.of(beginners, builders);

    @Test
    @DisplayName("a player in a plot world claims in it, whatever the setting names")
    void thePlayersOwnWorldFirst() {
        assertThat(AutoWorld.choose(Optional.of(builders), all, "beginners")).containsSame(builders);
    }

    @Test
    @DisplayName("a player in no plot world goes to the one the operator named")
    void theNamedWorldFromTheLobby() {
        assertThat(AutoWorld.choose(Optional.empty(), all, "builders")).containsSame(builders);
    }

    @Test
    @DisplayName("with none named, or a name that is no plot world, the first plot world")
    void theFirstWorldOtherwise() {
        assertThat(AutoWorld.choose(Optional.empty(), all, "")).containsSame(beginners);
        assertThat(AutoWorld.choose(Optional.empty(), all, "lobby")).containsSame(beginners);
    }

    @Test
    @DisplayName("a server with no plot world at all still has nowhere to send anybody")
    void noWorldNoPlot() {
        assertThat(AutoWorld.choose(Optional.empty(), List.of(), "")).isEmpty();
    }
}
