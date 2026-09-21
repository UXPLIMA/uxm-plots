package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Nothing that runs on the chat thread asks the server where anybody is.
 *
 * <p>A chat event arrives on a thread that owns no region. On Folia, reading a player's location there
 * throws "No currently ticking region", and reading another player's throws even on the thread that owns
 * the speaker. So a plot channel cannot work by asking where people are: it reads the presence tracker,
 * which is a map a move event already keeps, and the flags, which are a map too.
 *
 * <p>{@code AsyncLaneAsksNoRegionTest} holds this for work the scheduler's own async lane runs. It cannot
 * see this one, because a chat listener is not something this plugin scheduled: the server hands it a
 * thread and the rule is the same for reasons that have nothing to do with the scheduler.
 *
 * <p>The listener is small and it will grow. The first thing anybody adds to it is a check on where the
 * speaker is standing, written with {@code player.getLocation()} because that is how it is written
 * everywhere else in a plugin, and it will work perfectly on Paper and throw on the first Folia server.
 */
final class NoChatListenerAsksTheServerWhereSomebodyIsTest {

    private static final Path LISTENER = Path.of(
            "src",
            "main",
            "java",
            "com",
            "uxplima",
            "plots",
            "adapter",
            "inbound",
            "listener",
            "PlotChatListener.java");

    private static final Path CHANNEL =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "PlotChat.java");

    /** Every way of asking the server where somebody is or what they are holding. */
    private static final Pattern ASKS_A_REGION = Pattern.compile(
            "\\.(getLocation|getWorld|getChunk|getInventory|getEquipment|getNearbyEntities|getBlock)\\s*\\(");

    @Test
    @DisplayName("the chat listener never asks the server where anybody is")
    void thelistenerNeverAsksARegion() throws IOException {
        assertThat(found(LISTENER))
                .describedAs("A chat event arrives on a thread that owns no region, so this throws on Folia."
                        + " Read the presence tracker, which is the map a move event already keeps.")
                .isEmpty();
    }

    @Test
    @DisplayName("the channel itself never asks either, because the listener is not the only way in")
    void thechannelNeverAsksARegion() throws IOException {
        assertThat(found(CHANNEL))
                .describedAs("The channel answers the listener and the command alike, and one of those two"
                        + " threads owns no region.")
                .isEmpty();
    }

    @Test
    @DisplayName("the listener really reads the tracker, so a clean pass is not a listener that does nothing")
    void thelistenerReadsTheTracker() throws IOException {
        assertThat(Files.readString(LISTENER, StandardCharsets.UTF_8))
                .describedAs("a channel that never asks who is where is a channel nobody hears")
                .contains("chat.everybodyIn(");
    }

    private static List<String> found(Path file) throws IOException {
        List<String> asks = new ArrayList<>();
        Matcher calls = ASKS_A_REGION.matcher(Files.readString(file, StandardCharsets.UTF_8));
        while (calls.find()) {
            asks.add(file.getFileName() + " calls " + calls.group(1));
        }
        return asks;
    }
}
