package com.uxplima.plots.adapter.inbound.command;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.MergePlots;
import com.uxplima.plots.application.port.MergeRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * The fourth plot of a square opens the crossing in the middle, and parting the square puts it back.
 *
 * <p>Each seam runs the length of the two plots either side of it and stops at their corners, so a merge of
 * four in a square opened four seams and left a square of road standing in the middle of the build.
 */
final class PlotMergesTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final UUID owner = UUID.randomUUID();
    private final PlotId northWest = PlotId.of("creative", 0, 0);
    private final PlotId northEast = PlotId.of("creative", 1, 0);
    private final PlotId southWest = PlotId.of("creative", 0, 1);
    private final PlotId southEast = PlotId.of("creative", 1, 1);

    private final Map<PlotId, Merged> groups = new java.util.HashMap<>();
    private final PlotOperations operations = Mockito.mock(PlotOperations.class);
    private final Player player = Mockito.mock(Player.class);

    private PlotMerges merges;

    @BeforeEach
    void setUp() {
        Mockito.when(player.getUniqueId()).thenReturn(owner);
        Mockito.when(player.locale()).thenReturn(Locale.ENGLISH);
        Merged three = new Merged(northWest, java.util.Set.of(northWest, northEast, southWest));
        three.members().forEach(member -> groups.put(member, three));
        merges = new PlotMerges(
                new MergePlots(plots(), store()),
                operations,
                worlds(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                who -> 4,
                plot -> false);
    }

    @Test
    @DisplayName("the plot that closes a square in opens its crossing, once")
    void theFourthOpensTheCrossing() {
        merges.merge(player, northEast, "south");

        Mockito.verify(operations)
                .openTheSeam(Mockito.eq(northEast), Mockito.eq(southEast), Mockito.any(), Mockito.any());
        Mockito.verify(operations, Mockito.times(1))
                .openTheCrossing(Mockito.eq(northWest), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("parting the square puts the road back in its crossing as well as its seams")
    void partingClosesTheCrossing() {
        merges.merge(player, northEast, "south");

        merges.unmerge(player, southEast);

        Mockito.verify(operations, Mockito.times(4))
                .closeTheSeam(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyBoolean(), Mockito.any());
        Mockito.verify(operations)
                .closeTheCrossing(Mockito.eq(northWest), Mockito.any(), Mockito.anyBoolean(), Mockito.any());
    }

    private MergeRepository store() {
        return new MergeRepository() {
            @Override
            public Optional<Merged> groupHolding(PlotId plot) {
                return Optional.ofNullable(groups.get(plot));
            }

            @Override
            public void save(Merged merged) {
                merged.members().forEach(member -> groups.put(member, merged));
            }

            @Override
            public void remove(PlotId root) {
                groups.values().removeIf(group -> group.root().equals(root));
            }
        };
    }

    private PlotRepository plots() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.of(Plot.claimedBy(id, owner, Instant.EPOCH));
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.of();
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
            public void save(Plot plot) {}

            @Override
            public void delete(PlotId id) {}
        };
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }
}
