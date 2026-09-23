package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.RequireOwner;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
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
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * The gate in front of every verb that rewrites a plot's blocks for its owner.
 *
 * <p>Reset, a picture, putting a picture back, a template and a floor all come through here from a command and
 * from a button. What it refuses was held only by reading its text; this holds what it does: a plot already
 * being rewritten, an entry being judged, somebody else's plot, and ground nobody owns are all turned away,
 * and the owner of a quiet plot is let through.
 */
final class OwnerGateTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final PlotOperations operations = Mockito.mock(PlotOperations.class);
    private final ContestFreeze freeze = Mockito.mock(ContestFreeze.class);
    private final List<PlotId> ran = new ArrayList<>();

    private PlayerMock owner;
    private PlayerMock stranger;
    private OwnerGate gate;

    @BeforeEach
    void setUp() {
        owner = MockBukkit.mock().addPlayer();
        stranger = MockBukkit.getMock().addPlayer();
        Plot claimed = Plot.claimedBy(plot, owner.getUniqueId(), Instant.EPOCH);
        gate = new OwnerGate(
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new RequireOwner(only(claimed)),
                operations,
                worlds(),
                freeze);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the owner of a quiet plot is let through, with the plot and its world")
    void theOwnerGoesThrough() {
        gate.run(owner, plot, (who, where, world) -> ran.add(where));

        assertThat(ran).containsExactly(plot);
    }

    @Test
    @DisplayName("somebody else's plot, and ground nobody owns, are turned away")
    void othersAreTurnedAway() {
        gate.run(stranger, plot, (who, where, world) -> ran.add(where));
        gate.run(owner, PlotId.of("creative", 4, 4), (who, where, world) -> ran.add(where));

        assertThat(ran).isEmpty();
    }

    @Test
    @DisplayName("a plot already being rewritten, and an entry being judged, turn the owner away too")
    void busyAndJudgedTurnTheOwnerAway() {
        Mockito.when(operations.isBusy(plot)).thenReturn(true);
        gate.run(owner, plot, (who, where, world) -> ran.add(where));

        Mockito.when(operations.isBusy(plot)).thenReturn(false);
        Mockito.when(freeze.isFrozen(plot)).thenReturn(true);
        gate.run(owner, plot, (who, where, world) -> ran.add(where));

        assertThat(ran)
                .describedAs("a second rewrite queued behind the first, and a build repaired while people vote on"
                        + " it, are the two things this gate is for")
                .isEmpty();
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

    private static PlotRepository only(Plot claimed) {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return claimed.id().equals(id) ? Optional.of(claimed) : Optional.empty();
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.of(claimed);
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
}
