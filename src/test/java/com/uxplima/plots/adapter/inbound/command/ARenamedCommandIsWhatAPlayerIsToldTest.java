package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.PlotId;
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

/**
 * A player told what to type is told the name the server answers to.
 *
 * <p>An operator renamed {@code /plot} to {@code /arsa} and {@code session join} to {@code oturum katil}. The line
 * that invites guests into a build session used to spell {@code /plot session join} whatever the file said, so a
 * guest typed a command the server did not know. The replies now ask for each branch by its key and are given the
 * name the file holds.
 */
final class ARenamedCommandIsWhatAPlayerIsToldTest {

    private static final Map<String, String> RENAMED =
            Map.of("session-join", "/arsa oturum katil", "reset", "/arsa sifirla");

    private PlayerMock owner;
    private PlotReplies replies;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        owner = server.addPlayer();
        replies = new PlotReplies(
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new PlayerDirectory(server),
                (id, flag) -> false,
                plot -> false,
                NOPLogger.NOP_LOGGER,
                branch -> RENAMED.getOrDefault(branch, "/plot " + branch));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the session invitation names the command as the operator renamed it")
    void theSessionLineFollowsTheFile() {
        BuildSession opened = BuildSession.opened(
                PlotId.of("creative", 0, 0), owner.getUniqueId(), Instant.EPOCH, Duration.ofMinutes(30));

        replies.session(owner, new BuildSessions.Outcome.Opened(opened));

        List<String> said = read();
        assertThat(said).anyMatch(line -> line.contains("/arsa oturum katil"));
        assertThat(said).noneMatch(line -> line.contains("/plot session join"));
    }

    @Test
    @DisplayName("a confirmation asks the branch by its key and gets the renamed line")
    void aConfirmationFollowsTheFile() {
        assertThat(replies.commandLine("reset")).isEqualTo("/arsa sifirla");
    }

    private List<String> read() {
        List<String> lines = new ArrayList<>();
        for (String line = owner.nextMessage(); line != null; line = owner.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
