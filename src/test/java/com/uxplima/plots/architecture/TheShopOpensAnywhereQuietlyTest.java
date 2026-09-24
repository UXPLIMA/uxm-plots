package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The shop opens anywhere, and says nothing about the plot a player is not standing on.
 *
 * <p>Found by a Bedrock player in a lobby: {@code /plot shop} opened the shop with "there are no plots in this world"
 * above it, because it asked for the plot underfoot the way a command that needs one asks, refusal and all.
 */
final class TheShopOpensAnywhereQuietlyTest {

    private static final Path COMMAND = Path.of(
            "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "command", "PlotCommand.java");

    @Test
    @DisplayName("the shop asks for the plot underfoot without a refusal")
    void theShopAsksQuietly() throws IOException {
        String code = Files.readString(COMMAND, StandardCharsets.UTF_8);
        int at = code.indexOf("public void shop(Sender sender");
        assertThat(at).isNotNegative();
        String shop = code.substring(at, code.indexOf("\n    }\n", at));

        assertThat(shop).contains("plotStoodIn(").doesNotContain("plotUnder(");
    }
}
