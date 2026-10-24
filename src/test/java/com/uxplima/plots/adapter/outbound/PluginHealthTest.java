package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import com.uxplima.uxmlib.health.HealthResult;
import com.uxplima.uxmlib.health.HealthStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What the storage line of the doctor says, which is how an operator who moved off the file checks the move. */
final class PluginHealthTest {

    @Test
    @DisplayName("a database that answers is named: the backend, the place, the prefix and the schema it is on")
    void theStorageSaysWhereTheRowsAre() {
        HealthResult result = PluginHealth.storage(
                        () -> true, () -> "postgresql at db:5432/minecraft, prefix t_, schema v3")
                .check();

        assertThat(result.status()).isEqualTo(HealthStatus.OK);
        assertThat(result.message()).isEqualTo("postgresql at db:5432/minecraft, prefix t_, schema v3");
    }

    @Test
    @DisplayName("a database that does not answer fails, and is not asked where it is")
    void aStorageThatDoesNotAnswerFails() {
        HealthResult result = PluginHealth.storage(() -> false, () -> {
                    throw new AssertionError("a database that does not answer was asked where it is");
                })
                .check();

        assertThat(result.status()).isEqualTo(HealthStatus.FAIL);
    }
}
