package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.uxplima.uxmlib.health.HealthStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * FastAsyncWorldEdit's region rule is read, and the doctor warns while it refuses every edit in a plot world.
 *
 * <p>Found on a scratch server: with FastAsyncWorldEdit as it ships, a player's fill inside their own plot was refused
 * as "No allowed region", nobody told the player, and the doctor said the plot worlds held its edits.
 */
final class FastAsyncWorldEditSettingsTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("the switch is read from its config.yml, and a missing file reads as the shipped on")
    void theSwitchIsRead() throws IOException {
        assertThat(FastAsyncWorldEditSettings.restrictsToRegions(folder)).isTrue();

        Files.writeString(folder.resolve("config.yml"), "region-restrictions: false\n");
        assertThat(FastAsyncWorldEditSettings.restrictsToRegions(folder)).isFalse();

        Files.writeString(folder.resolve("config.yml"), "region-restrictions: true\n");
        assertThat(FastAsyncWorldEditSettings.restrictsToRegions(folder)).isTrue();
    }

    @Test
    @DisplayName("the doctor warns and names the switch while every edit is refused")
    void theDoctorWarns() {
        var refused = PluginHealth.worldEdits(() -> "FastAsyncWorldEdit is here", () -> true)
                .safely();

        assertThat(refused.status()).isEqualTo(HealthStatus.WARN);
        assertThat(refused.message()).contains("region-restrictions");
        assertThat(PluginHealth.worldEdits(() -> "FastAsyncWorldEdit is here", () -> false)
                        .safely()
                        .status())
                .isEqualTo(HealthStatus.OK);
    }
}
