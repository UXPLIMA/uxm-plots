package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Announcements;
import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.adapter.outbound.contest.ContestEffects;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.testing.DirectScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A contest moving on is still played to the server when telling a channel about it fails.
 *
 * <p>The phase is marked as seen before anything is said, so a moment a pass does not reach is a moment nobody
 * hears. A webhook that threw lost the contest's own fanfare for good, and every contest after it waited.
 */
final class ContestWatchTest {

    private final List<String> played = new ArrayList<>();

    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a channel that throws leaves the fanfare played, and the next contest still heard")
    void aFailedAnnouncementStillPlays() {
        ContestSpec first = contest("first");
        ContestSpec second = contest("second");
        Announcements channel = Mockito.mock(Announcements.class);
        Mockito.doThrow(new IllegalStateException("the webhook address is not a web address"))
                .when(channel)
                .say(Mockito.any(), Mockito.any());
        Effects effects = Mockito.mock(Effects.class);
        Mockito.when(effects.run(Mockito.any(Player.class), Mockito.anyList(), Mockito.anyMap()))
                .thenAnswer(asked -> played.add(String.valueOf(((Map<?, ?>) asked.getArgument(2)).get("contest"))));
        ContestWatch watch = new ContestWatch(
                () -> List.of(first, second),
                Mockito.mock(ContestEntryRepository.class),
                channel,
                id -> new ContestEffects(Map.of(ContestPhase.BUILDING, List.of("[message] Building has begun"))),
                effects,
                new DirectScheduler(),
                server,
                Clock.fixed(Instant.parse("2026-10-01T18:00:00Z"), ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER);

        watch.sweep();
        watch.sweep();

        assertThat(played)
                .describedAs("both contests' fanfares, although telling the channel threw for each of them")
                .containsExactly("first", "second");
    }

    /** A contest announced on the first look and building on the second. */
    private static ContestSpec contest(String id) {
        ContestSpec contest = Mockito.mock(ContestSpec.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(contest.id()).thenReturn(id);
        Mockito.when(contest.name()).thenReturn(id);
        Mockito.when(contest.themeAt(Mockito.any())).thenReturn("A lighthouse");
        Mockito.when(contest.phaseAt(Mockito.any())).thenReturn(ContestPhase.ANNOUNCED, ContestPhase.BUILDING);
        return contest;
    }
}
