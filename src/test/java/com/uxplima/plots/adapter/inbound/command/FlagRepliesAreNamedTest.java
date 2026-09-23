package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.SetFlag;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.helpers.NOPLogger;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * A flag in chat is named in the reader's language, and the list still says which word the command takes.
 *
 * <p>The window named its flags already. The chat list, and the replies to setting one, printed the key: a
 * Turkish player typed {@code /plot flags} and read "fall-damage" and "hostile-damage" in a list otherwise in
 * Turkish. Found by a bot on a scratch server.
 */
final class FlagRepliesAreNamedTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");
    private static final PlotWorldSpec WORLD = Worlds.of("creative");

    private final Plot plot = Plot.claimedBy(PlotId.of("creative", 0, 0), UUID.randomUUID(), Instant.EPOCH);

    private PlayerMock reader;
    private PlotReplies replies;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        reader = server.addPlayer();
        replies = new PlotReplies(
                new Messages(
                        MessageCatalogLoader.fromNodes(
                                Map.of(
                                        TURKISH,
                                        HoconConfigurationLoader.builder()
                                                .path(Path.of(
                                                        "src", "main", "resources", "messages", "messages_tr.conf"))
                                                .build()
                                                .load()),
                                TURKISH),
                        LocaleSource.ofDefault(TURKISH)),
                new PlayerDirectory(server),
                (id, flag) -> false,
                id -> false,
                NOPLogger.NOP_LOGGER,
                branch -> "/plot " + branch);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the list names each flag, and keeps the key a command takes beside it")
    void theListNamesEachFlag() {
        replies.flags(reader, Optional.of(plot), WORLD);

        assertThat(read())
                .anyMatch(line -> line.contains("düşme hasarı") && line.contains("fall-damage"))
                .noneMatch(line -> line.contains("fall-damage") && !line.contains("düşme hasarı"));
    }

    @Test
    @DisplayName("setting a flag, or being refused one, names it too")
    void theRepliesNameIt() {
        replies.flagSet(reader, new SetFlag.Outcome.Set(plot, PlotFlag.FALL_DAMAGE, Boolean.TRUE), WORLD);
        replies.flagSet(reader, new SetFlag.Outcome.Locked(plot, PlotFlag.FALL_DAMAGE), WORLD);

        assertThat(read()).hasSize(2).allMatch(line -> line.contains("düşme hasarı") && !line.contains("fall-damage"));
    }

    private List<String> read() {
        List<String> lines = new ArrayList<>();
        for (String line = reader.nextMessage(); line != null; line = reader.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
