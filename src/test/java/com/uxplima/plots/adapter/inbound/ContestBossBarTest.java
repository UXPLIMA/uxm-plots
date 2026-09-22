package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.kyori.adventure.bossbar.BossBar;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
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

/**
 * A contest's bar is on the screens of the people it is shown to, and on nobody else's.
 *
 * <p>Requirement fifty one says a boss bar counts the current phase down. A bar is one object per contest and
 * language, shared by everybody who reads it, and it used to be taken off screens only when nobody at all
 * was owed it any more. So a player who stopped being owed it while somebody else still was kept it: an
 * entrant who withdrew went on watching a countdown for a contest they had left, for as long as one other
 * entrant in their language stayed in.
 */
final class ContestBossBarTest {

    private static final Instant OPENS = Instant.parse("2026-10-05T18:00:00Z");

    private final List<ContestEntry> entries = new ArrayList<>();

    private ServerMock server;
    private PlayerMock leaving;
    private PlayerMock staying;
    private ContestBossBar bars;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        leaving = server.addPlayer();
        staying = server.addPlayer();
        entries.add(ContestEntry.alone("build-off", PlotId.of("creative", 1, 1), leaving.getUniqueId(), OPENS));
        entries.add(ContestEntry.alone("build-off", PlotId.of("creative", 2, 2), staying.getUniqueId(), OPENS));
        bars = new ContestBossBar(
                server,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                store(),
                () -> List.of(contest()),
                world -> true,
                () -> new PluginSettings.Bars(
                        true,
                        ContestBossBar.ShownTo.ENTRANTS,
                        Set.of(ContestPhase.BUILDING),
                        BossBar.Color.YELLOW,
                        BossBar.Overlay.PROGRESS),
                Clock.fixed(OPENS.plus(Duration.ofHours(1)), ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("every entrant sees the bar")
    void entrantsSeeIt() {
        bars.tick();

        assertThat(leaving.activeBossBars()).hasSize(1);
        assertThat(staying.activeBossBars()).hasSize(1);
    }

    @Test
    @DisplayName("an entrant who leaves loses the bar while another entrant keeps it")
    void aLeaverLosesIt() {
        bars.tick();
        entries.removeIf(entry -> entry.isBuiltBy(leaving.getUniqueId()));
        bars.tick();

        assertThat(leaving.activeBossBars())
                .describedAs("they left the contest, and somebody else still being in it is not a reason to"
                        + " go on counting it down on their screen")
                .isEmpty();
        assertThat(staying.activeBossBars()).hasSize(1);
    }

    @Test
    @DisplayName("the bar goes from every screen when nobody is owed it")
    void nobodyKeepsIt() {
        bars.tick();
        entries.clear();
        bars.tick();

        assertThat(leaving.activeBossBars()).isEmpty();
        assertThat(staying.activeBossBars()).isEmpty();
    }

    private ContestEntryRepository store() {
        return new ContestEntryRepository() {
            @Override
            public List<ContestEntry> of(String contest) {
                return entries.stream()
                        .filter(entry -> entry.contest().equals(contest))
                        .toList();
            }

            @Override
            public Optional<ContestEntry> entryOf(String contest, UUID player) {
                return of(contest).stream()
                        .filter(entry -> entry.isBuiltBy(player))
                        .findFirst();
            }

            @Override
            public Optional<ContestEntry> entryOn(PlotId plot) {
                return entries.stream()
                        .filter(entry -> entry.plot().equals(plot))
                        .findFirst();
            }

            @Override
            public void save(ContestEntry entry) {
                entries.add(entry);
            }

            @Override
            public void remove(String contest, PlotId plot) {
                entries.removeIf(
                        entry -> entry.contest().equals(contest) && entry.plot().equals(plot));
            }

            @Override
            public void forget(String contest) {
                entries.removeIf(entry -> entry.contest().equals(contest));
            }
        };
    }

    private static ContestSpec contest() {
        return new ContestSpec(
                "build-off",
                "The Build Off",
                "A lighthouse",
                "",
                false,
                false,
                EntryMode.OWN_PLOT,
                null,
                null,
                0,
                new ContestSchedule(
                        OPENS, Duration.ofHours(24), Duration.ofHours(12), Duration.ofHours(48), Repeat.ONCE),
                new Judging(1.0d, 0.0d, Duration.ofSeconds(60), "", Set.of(), List.of()));
    }
}
