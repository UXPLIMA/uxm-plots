package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.TrustGrade;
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
 * What a member may do is written in the reader's words, in the trust reply and on the info page.
 *
 * <p>Trusting somebody replied "Reporter may now build/interact here": the keys a command takes, joined with a
 * slash, in every language. The info page wrote each member's grades the same way. The members window already used
 * the words; these two lines did not.
 */
final class TrustIsWrittenInWordsTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private PlayerMock owner;
    private PlayerMock member;
    private PlotReplies replies;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        owner = server.addPlayer();
        member = server.addPlayer("Member");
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
    @DisplayName("the trust reply names the grades in the reader's words")
    void theReplyIsInWords() {
        Plot plot = Plot.claimedBy(PlotId.of("creative", 0, 0), owner.getUniqueId(), Instant.EPOCH);

        replies.granted(
                owner,
                new GrantTrust.Outcome.Granted(
                        plot, member.getUniqueId(), Set.of(TrustGrade.BUILD, TrustGrade.INTERACT)));

        assertThat(read())
                .singleElement()
                .asString()
                .contains("inşa", "etkileşim")
                .doesNotContain("build", "interact", "/");
    }

    @Test
    @DisplayName("the info page names each member's grades in the reader's words")
    void theInfoPageIsInWords() {
        Plot plot = Plot.claimedBy(PlotId.of("creative", 0, 0), owner.getUniqueId(), Instant.EPOCH)
                .withMember(member.getUniqueId(), Set.of(TrustGrade.BUILD));

        replies.info(owner, plot, PlotScore.of(0, 0.0d, 0.0d));

        assertThat(read()).anyMatch(line -> line.contains("Member (inşa)")).noneMatch(line -> line.contains("(build)"));
    }

    private List<String> read() {
        List<String> lines = new ArrayList<>();
        for (String line = owner.nextMessage(); line != null; line = owner.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
