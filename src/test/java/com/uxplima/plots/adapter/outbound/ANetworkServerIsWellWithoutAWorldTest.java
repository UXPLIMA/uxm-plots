package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.uxplima.uxmlib.health.HealthStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A server in a network that holds no plot world of its own, and reaches one elsewhere, is well.
 *
 * <p>Two servers on one shared table, the second a hub with no world: its doctor failed on worlds, although the
 * network reached one, and warned that the shop sold things no world offered, although the world that offers them was
 * on the other server.
 */
final class ANetworkServerIsWellWithoutAWorldTest {

    @Test
    @DisplayName("no world here and one reachable elsewhere is well, and no world anywhere still fails")
    void worlds() {
        assertThat(PluginHealth.worlds(() -> 0, () -> 1).safely().status()).isEqualTo(HealthStatus.OK);
        assertThat(PluginHealth.worlds(() -> 0, () -> 1).safely().message()).contains("on the rest of the network");
        assertThat(PluginHealth.worlds(() -> 0, () -> 0).safely().status()).isEqualTo(HealthStatus.FAIL);
        assertThat(PluginHealth.worlds(() -> 2, () -> 3).safely().message()).isEqualTo("2 read");
    }

    @Test
    @DisplayName("a shop on a server whose worlds are elsewhere is selling for them, and says so")
    void shopOffers() {
        List<String> unknown = List.of("floor 'gold-veined'");

        assertThat(PluginHealth.shopOffers(() -> unknown, () -> true).safely().status())
                .isEqualTo(HealthStatus.OK);
        assertThat(PluginHealth.shopOffers(() -> unknown, () -> false).safely().status())
                .describedAs("a server with worlds of its own that do not offer it is still told")
                .isEqualTo(HealthStatus.WARN);
    }
}
