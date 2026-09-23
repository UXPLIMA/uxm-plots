package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Where a contest stands: its phase and what is left of it, or its phase alone once it is over.
 *
 * <p>A contest closed for good read "kapandı, 0sn kaldı" in the list, on the info page and in the window, and a free
 * contest's entry line ended in the space where a fee would have gone.
 */
final class ContestStandingTest {

    private static final Instant NOW = Instant.parse("2026-09-22T12:00:00Z");

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private PlayerMock reader;
    private Messages turkish;

    @BeforeEach
    void setUp() throws IOException {
        reader = MockBukkit.mock().addPlayer();
        turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                HoconConfigurationLoader.builder()
                                        .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** A contest announced {@code ago} before now, building for a day, locked for twelve hours, judged for two days. */
    private static ContestSpec contest(Duration ago) {
        return new ContestSpec(
                "autumn",
                "The autumn",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        NOW.minus(ago), Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }

    /** The words alone. The catalogue here is not styled, so its roles come back as written and are taken off. */
    private static String plain(String miniMessage) {
        return PlainTextComponentSerializer.plainText()
                .serialize(MiniMessage.miniMessage().deserialize(miniMessage))
                .replaceAll("<[a-z]+>", "");
    }

    @Test
    @DisplayName("a running contest says its phase and what is left of it")
    void aRunningContestCountsDown() {
        assertThat(plain(ContestStanding.of(contest(Duration.ofHours(1)), NOW, turkish, reader)))
                .startsWith("inşa ediliyor, ")
                .endsWith(" kaldı");
    }

    @Test
    @DisplayName("a contest over for good says only that it is over")
    void aClosedContestHasNothingLeft() {
        assertThat(plain(ContestStanding.of(contest(Duration.ofDays(30)), NOW, turkish, reader)))
                .isEqualTo("kapandı");
    }

    @Test
    @DisplayName("a window takes the words alone, since it would show colours as their codes")
    void aWindowTakesTheWords() throws org.spongepowered.configurate.serialize.SerializationException {
        // A catalogue as a server has it once styled: the line carries a real colour.
        org.spongepowered.configurate.ConfigurationNode styled =
                org.spongepowered.configurate.BasicConfigurationNode.root();
        styled.node("contest-phase", "closed").set("kapandı");
        styled.node("contest", "standing", "over").set("<#ffe66d><phase>");
        Messages coloured = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(TURKISH, styled), TURKISH), LocaleSource.ofDefault(TURKISH));

        assertThat(ContestStanding.of(contest(Duration.ofDays(30)), NOW, coloured, reader))
                .describedAs("a chat line keeps its colour")
                .contains("kapandı")
                .isNotEqualTo("kapandı");
        assertThat(ContestStanding.words(contest(Duration.ofDays(30)), NOW, coloured, reader))
                .describedAs("a window printed the colour as its code, <#FFE66D>kapandı")
                .isEqualTo("kapandı");
    }

    @Test
    @DisplayName("a free contest's entry line ends where its words end")
    void aFreeEntryHasNoGap() {
        String entry = PlainTextComponentSerializer.plainText()
                .serialize(turkish.render(reader, Keys.CONTEST_INFO_ENTRY, Text.placeholder("mode", "kendi plotu")));

        assertThat(entry).endsWith("kendi plotu");
    }
}
