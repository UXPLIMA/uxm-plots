package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.WeatherType;

import com.uxplima.plots.adapter.outbound.PersonalityCatalogue;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.personality.Personality;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.helpers.NOPLogger;

/**
 * A plot's hour and sky are the visitor's while they stand in it, and theirs again once they leave.
 *
 * <p>Requirement thirty five says the server's own time and weather never change, and they never did. What
 * could go wrong was the other half: what was taken back on leaving was worked out again from the catalogue,
 * not from what had been sent. An operator who took an hour off the list while somebody stood in a plot set
 * to it left that player at noon everywhere they went, until they logged out, because the catalogue no
 * longer knew there was anything to take back.
 */
final class PlotFeelingTest {

    private static final String CATALOGUE = """
            time { noon { value = "6000", word = "Noon", icon = "YELLOW_STAINED_GLASS" } }
            weather { storm { value = "storm", word = "Storm", icon = "LIGHTNING_ROD" } }
            """;

    @TempDir
    Path folder;

    private final PlotId plot = PlotId.of("creative", 1, 2);
    private final Map<UUID, PlotId> where = new HashMap<>();
    private final Map<PlotId, Plot> rows = new LinkedHashMap<>();

    private ServerMock server;
    private PlayerMock visitor;
    private PersonalityCatalogue catalogue;
    private PlotFeeling feeling;

    @BeforeEach
    void setUp() throws IOException {
        server = MockBukkit.mock();
        visitor = server.addPlayer();
        write(CATALOGUE);
        catalogue = new PersonalityCatalogue(folder, problem -> {});
        rows.put(
                plot,
                Plot.claimedBy(plot, UUID.randomUUID(), Instant.EPOCH)
                        .withPersonality(
                                Personality.PLAIN.with(Kind.TIME, "noon").with(Kind.WEATHER, "storm")));
        feeling = new PlotFeeling(
                server,
                standing(),
                plots(),
                catalogue,
                () -> 0,
                Clock.fixed(Instant.parse("2026-09-22T12:00:00Z"), ZoneOffset.UTC),
                NOPLogger.NOP_LOGGER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the hour and the sky are sent on the way in and taken back on the way out")
    void inAndOut() {
        where.put(visitor.getUniqueId(), plot);
        feeling.tick();

        assertThat(visitor.isPlayerTimeRelative()).isFalse();
        assertThat(visitor.getPlayerWeather()).isEqualTo(WeatherType.DOWNFALL);

        where.remove(visitor.getUniqueId());
        feeling.tick();

        assertThat(visitor.isPlayerTimeRelative()).isTrue();
        assertThat(visitor.getPlayerWeather()).isNull();
    }

    @Test
    @DisplayName("what was sent is taken back even when the catalogue no longer offers it")
    void takenBackAfterTheCatalogueChanged() throws IOException {
        where.put(visitor.getUniqueId(), plot);
        feeling.tick();

        write("");
        catalogue.load();
        where.remove(visitor.getUniqueId());
        feeling.tick();

        assertThat(visitor.isPlayerTimeRelative())
                .describedAs("the operator took noon off the list, and the visitor who walked out is not at noon"
                        + " for the rest of their session")
                .isTrue();
        assertThat(visitor.getPlayerWeather()).isNull();
    }

    @Test
    @DisplayName("nothing is taken back that this plugin did not send")
    void leavesOtherOverridesAlone() {
        // A plot that sends a sky and no hour, walked into by somebody whose hour another plugin set. Leaving
        // takes the sky back, and the hour stays where the other plugin put it.
        PlotId stormy = PlotId.of("creative", 9, 9);
        rows.put(
                stormy,
                Plot.claimedBy(stormy, UUID.randomUUID(), Instant.EPOCH)
                        .withPersonality(Personality.PLAIN.with(Kind.WEATHER, "storm")));
        visitor.setPlayerTime(18000, false);
        where.put(visitor.getUniqueId(), stormy);
        feeling.tick();
        where.remove(visitor.getUniqueId());
        feeling.tick();

        assertThat(visitor.getPlayerWeather()).isNull();
        assertThat(visitor.isPlayerTimeRelative())
                .describedAs("this plot sent no hour, so walking off it resets none")
                .isFalse();
    }

    private void write(String text) throws IOException {
        Path file = folder.resolve("catalogues").resolve("personality.conf");
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private Standing standing() {
        return new Standing() {
            @Override
            public long secondsIn(UUID player, PlotId in) {
                return 0;
            }

            @Override
            public Map<UUID, PlotId> everyone() {
                return Map.copyOf(where);
            }

            @Override
            public Optional<PlotId> at(UUID player) {
                return Optional.ofNullable(where.get(player));
            }
        };
    }

    private PlotRepository plots() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.ofNullable(rows.get(id));
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.copyOf(rows.values());
            }

            @Override
            public List<Plot> ownedBy(UUID ownerId) {
                return List.of();
            }

            @Override
            public int countIn(UUID ownerId, String world) {
                return 0;
            }

            @Override
            public int countEverywhere(UUID ownerId) {
                return 0;
            }

            @Override
            public void save(Plot saved) {
                rows.put(saved.id(), saved);
            }

            @Override
            public void delete(PlotId id) {
                rows.remove(id);
            }
        };
    }
}
