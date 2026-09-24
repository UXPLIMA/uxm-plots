package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The ground FastAsyncWorldEdit is told a player may edit.
 *
 * <p>With its shipped {@code region-restrictions} it refuses an edit outside every region a plugin named, and this
 * plugin named none: no player could edit in a plot world at all. The grid is a plot of eight with a road of two, so
 * plot (0, 0) runs from 0 to 7, the road is 8 and 9, and plot (1, 0) starts at 10.
 */
final class EditRegionsTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private static final UUID OWNER = UUID.nameUUIDFromBytes("owner".getBytes(StandardCharsets.UTF_8));

    private static final UUID GUEST = UUID.nameUUIDFromBytes("guest".getBytes(StandardCharsets.UTF_8));

    /** A player who holds no node at all. */
    private static boolean holdsNothing(String node) {
        return false;
    }

    private static final PlotBounds FIRST = new PlotBounds(0, 0, 7, 7);

    private final Set<PlotId> judged = new HashSet<>();

    private EditRegions regions(Plot... claimed) {
        OneWorld worlds = new OneWorld(SPEC);
        return new EditRegions(
                new PlotLocations(worlds), worlds, new These(List.of(claimed)), judged::contains, Set::of);
    }

    @Test
    @DisplayName("the owner standing in their plot is given the plot, floor to sky")
    void theOwnerIsGivenTheirPlot() {
        assertThat(regions(plot(0, 0)).editable(OWNER, "creative", 3, 3, false, EditRegionsTest::holdsNothing))
                .containsExactly(FIRST);
    }

    @Test
    @DisplayName("a road, unclaimed ground and somebody else's plot give nothing")
    void nowhereElse() {
        EditRegions regions = regions(plot(0, 0));

        assertThat(regions.editable(OWNER, "creative", 8, 3, false, EditRegionsTest::holdsNothing))
                .isEmpty();
        assertThat(regions.editable(OWNER, "creative", 13, 3, false, EditRegionsTest::holdsNothing))
                .describedAs("an edit over empty ground is the cheapest way to take a hundred plots")
                .isEmpty();
        assertThat(regions.editable(GUEST, "creative", 3, 3, false, EditRegionsTest::holdsNothing))
                .isEmpty();
    }

    @Test
    @DisplayName("a player trusted to build is given it, unless the editor asks for owners only")
    void aMemberIsGivenItInMemberMode() {
        EditRegions regions = regions(plot(0, 0).withMember(GUEST, Set.of(TrustGrade.BUILD)));

        assertThat(regions.editable(GUEST, "creative", 3, 3, false, EditRegionsTest::holdsNothing))
                .containsExactly(FIRST);
        assertThat(regions.editable(GUEST, "creative", 3, 3, true, EditRegionsTest::holdsNothing))
                .describedAs("FastAsyncWorldEdit's owner mode is the operator's choice, and it means owners")
                .isEmpty();
    }

    @Test
    @DisplayName("an entry being judged gives nothing, even to its owner")
    void aJudgedEntryGivesNothing() {
        EditRegions regions = regions(plot(0, 0));
        judged.add(PlotId.of("creative", 0, 0));

        assertThat(regions.editable(OWNER, "creative", 3, 3, false, EditRegionsTest::holdsNothing))
                .isEmpty();
    }

    @Test
    @DisplayName("a world this plugin does not run is not claimed")
    void anotherWorldIsLeftAlone() {
        assertThat(regions(plot(0, 0)).editable(OWNER, "world", 3, 3, false, node -> true))
                .describedAs("a region named here would be a claim over ground somebody else's rule decides")
                .isEmpty();
    }

    @Test
    @DisplayName("staff are given the whole world, as the boundary lets them past")
    void staffAreGivenEverything() {
        assertThat(regions().editable(GUEST, "creative", 8, 3, false, PlotAccess.BYPASS::equals))
                .containsExactly(EditRegions.EVERYWHERE);
    }

    @Test
    @DisplayName("a merged build is given every piece, the road its merge opened included")
    void aMergedBuildIsGivenEveryPiece() {
        PlotId left = PlotId.of("creative", 0, 0);
        PlotId right = PlotId.of("creative", 1, 0);
        OneWorld worlds = new OneWorld(SPEC);
        EditRegions regions = new EditRegions(
                new PlotLocations(worlds, (one, other) -> true),
                worlds,
                new These(List.of(plot(0, 0), plot(1, 0))),
                judged::contains,
                square -> Set.of(left, right));

        List<PlotBounds> fromThePlot = regions.editable(OWNER, "creative", 3, 3, false, EditRegionsTest::holdsNothing);
        assertThat(fromThePlot)
                .containsExactlyInAnyOrder(FIRST, new PlotBounds(10, 0, 17, 7), new PlotBounds(8, 0, 9, 7));
        assertThat(regions.editable(OWNER, "creative", 8, 3, false, EditRegionsTest::holdsNothing))
                .describedAs("standing on the road the merge opened is standing in the build")
                .containsExactlyInAnyOrderElementsOf(fromThePlot);
    }

    private static Plot plot(int x, int z) {
        return Plot.claimedBy(new PlotId("creative", new PlotCoordinates(x, z)), OWNER, Instant.EPOCH);
    }

    /** One plot world and nothing else. */
    private record OneWorld(PlotWorldSpec spec) implements PlotWorlds {

        @Override
        public Optional<PlotWorldSpec> find(String world) {
            return spec.world().equals(world) ? Optional.of(spec) : Optional.empty();
        }

        @Override
        public List<PlotWorldSpec> all() {
            return List.of(spec);
        }
    }

    /** The plots this test claimed. */
    private record These(List<Plot> claimed) implements PlotRepository {

        @Override
        public Optional<Plot> find(PlotId id) {
            return claimed.stream().filter(one -> one.id().equals(id)).findFirst();
        }

        @Override
        public void save(Plot plot) {
            throw new UnsupportedOperationException("a region reads and never writes");
        }

        @Override
        public void delete(PlotId id) {
            throw new UnsupportedOperationException("a region reads and never writes");
        }

        @Override
        public List<Plot> named(String name) {
            return List.of();
        }

        @Override
        public List<Plot> all() {
            return claimed;
        }

        @Override
        public List<Plot> ownedBy(UUID owner) {
            return claimed.stream().filter(one -> one.isOwner(owner)).toList();
        }

        @Override
        public int countEverywhere(UUID owner) {
            return ownedBy(owner).size();
        }

        @Override
        public int countIn(UUID owner, String world) {
            return (int) ownedBy(owner).stream()
                    .filter(one -> one.id().world().equals(world))
                    .count();
        }
    }
}
