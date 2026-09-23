package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.hook.edit.EditBoundary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Holding a world editor's edit inside the plot the player may build on.
 *
 * <p>Every other protection this plugin has is a Bukkit listener, and not one of them sees a {@code //set}.
 * A plugin that guards its plots with block listeners alone is a plugin one command walks straight through,
 * and the first player to notice owns every build on the server.
 *
 * <p>The grid here is a plot of eight with a road of two, so plot (0, 0) runs from 0 to 7, the road is 8
 * and 9, and plot (1, 0) starts at 10. Every coordinate below can be counted by hand.
 */
final class EditBoundariesTest {

    private static final PlotWorldSpec SPEC = Worlds.small("creative");

    private static final UUID OWNER = UUID.nameUUIDFromBytes("owner".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    private static final UUID GUEST = UUID.nameUUIDFromBytes("guest".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    private final List<UUID> told = new ArrayList<>();

    /** The forbidden list, as the operator writes it. */
    private final List<String> forbidden = List.of("COMMAND_BLOCK", "SPAWNER", "COMMAND_BLOCK_MINECART");

    /** The plots being judged, which a test sets to freeze one. */
    private final java.util.Set<PlotId> judged = new java.util.HashSet<>();

    private EditBoundaries boundaries(Plot... claimed) {
        return new EditBoundaries(
                new OneWorld(SPEC),
                new These(List.of(claimed)),
                edit -> told.add(edit.player()),
                judged::contains,
                () -> forbidden);
    }

    @Test
    @DisplayName("the owner may edit inside their own plot")
    void theOwnerMayEditTheirOwn() {
        EditBoundaries boundaries = boundaries(plot(0, 0));

        assertThat(boundaries.mayChange(edit(OWNER, "creative", false), 3, 64, 3))
                .isTrue();
    }

    @Test
    @DisplayName("an edit may not write a forbidden block, even in the owner's own plot")
    void aForbiddenBlockIsNotWritten() {
        EditBoundaries boundaries = boundaries(plot(0, 0));

        assertThat(boundaries.mayWrite(edit(OWNER, "creative", false), 3, 64, 3, "minecraft:command_block"))
                .describedAs("the list a block put down by hand is read against, now asked of an edit too")
                .isFalse();
        assertThat(boundaries.mayWrite(edit(OWNER, "creative", false), 3, 64, 3, "minecraft:stone"))
                .isTrue();
    }

    @Test
    @DisplayName("an edit may not make a forbidden entity, and staff may")
    void aForbiddenEntityIsNotMade() {
        EditBoundaries boundaries = boundaries(plot(0, 0));

        assertThat(boundaries.mayCreate(edit(OWNER, "creative", false), 3, 64, 3, "minecraft:command_block_minecart"))
                .isFalse();
        assertThat(boundaries.mayCreate(edit(OWNER, "creative", true), 3, 64, 3, "minecraft:command_block_minecart"))
                .describedAs("the bypass lets staff past the list, as it does for a block put down by hand")
                .isTrue();
    }

    @Test
    @DisplayName("the owner may not edit their own plot while it is being judged")
    void aJudgedEntryIsFrozenToEditsToo() {
        EditBoundaries boundaries = boundaries(plot(0, 0));
        judged.add(PlotId.of("creative", 0, 0));

        assertThat(boundaries.mayChange(edit(OWNER, "creative", false), 3, 64, 3))
                .describedAs("a fill over an entry while people vote on it is the repair the freeze forbids")
                .isFalse();
    }

    @Test
    @DisplayName("the same edit stops at the wall, so a fill over the boundary writes only the inside")
    void ittopsAtTheWall() {
        EditBoundaries boundaries = boundaries(plot(0, 0));

        assertThat(boundaries.mayChange(edit(OWNER, "creative", false), 7, 64, 3))
                .describedAs("block seven is the last of the plot")
                .isTrue();
        assertThat(boundaries.mayChange(edit(OWNER, "creative", false), 8, 64, 3))
                .describedAs("block eight is the road, and nobody builds on a road by hand either")
                .isFalse();
        assertThat(boundaries.mayChange(edit(OWNER, "creative", false), 12, 64, 3))
                .describedAs("block twelve is the next plot, which is not theirs")
                .isFalse();
    }

    @Test
    @DisplayName("an edit over unclaimed ground writes nothing")
    void unclaimedGroundIsNotEditable() {
        EditBoundaries boundaries = boundaries();

        assertThat(boundaries.mayChange(edit(GUEST, "creative", false), 3, 64, 3))
                .describedAs("an edit over empty ground is the cheapest way there is to take a hundred"
                        + " plots nobody has claimed yet")
                .isFalse();
    }

    @Test
    @DisplayName("a trusted builder may edit, and somebody who is only a guest may not")
    void trustDecidesIt() {
        Plot shared = plot(0, 0).withMember(GUEST, Set.of(TrustGrade.BUILD));
        EditBoundaries boundaries = boundaries(shared);

        assertThat(boundaries.mayChange(edit(GUEST, "creative", false), 3, 64, 3))
                .isTrue();

        EditBoundaries alone = boundaries(plot(0, 0));

        assertThat(alone.mayChange(edit(GUEST, "creative", false), 3, 64, 3)).isFalse();
    }

    @Test
    @DisplayName("the bypass node is asked, and it is asked of the editor rather than of the server")
    void thebypassExcusesThem() {
        EditBoundaries boundaries = boundaries(plot(0, 0));

        assertThat(boundaries.mayChange(edit(GUEST, "creative", true), 3, 64, 3))
                .describedAs("staff fix worlds, and the answer comes off the edit because the rule runs on"
                        + " the editor's own thread where nothing may touch the server")
                .isTrue();
    }

    @Test
    @DisplayName("a world this plugin does not run is left entirely alone")
    void anotherWorldIsLeftAlone() {
        EditBoundaries boundaries = boundaries();

        assertThat(boundaries.mayChange(edit(GUEST, "survival", false), 3, 64, 3))
                .isTrue();
    }

    @Test
    @DisplayName("a world whose operator turned the guard off is left alone too")
    void aworldThatSaysNoIsLeftAlone() {
        PlotWorldSpec unguarded = new PlotWorldSpec(
                SPEC.world(),
                SPEC.grid(),
                SPEC.layers(),
                SPEC.walls(),
                SPEC.roadMaterial(),
                SPEC.biome(),
                SPEC.maxPlotsPerPlayer(),
                SPEC.flagDefaults(),
                SPEC.lockedFlags(),
                SPEC.entities(),
                SPEC.price(),
                SPEC.starterTemplate(),
                SPEC.gameMode(),
                SPEC.pregen(),
                false,
                SPEC.visitPolicy(),
                java.util.Map.of(),
                java.util.List.of(),
                false);
        EditBoundaries boundaries = new EditBoundaries(
                new OneWorld(unguarded),
                new These(List.of()),
                edit -> told.add(edit.player()),
                judged::contains,
                () -> forbidden);

        assertThat(boundaries.mayChange(edit(GUEST, "creative", false), 3, 64, 3))
                .describedAs("a server that runs its own arrangement asked for it, and this is where they" + " say so")
                .isTrue();
    }

    @Test
    @DisplayName("being cut short is passed on once, for the whole edit")
    void thecallerIsToldOnce() {
        EditBoundaries boundaries = boundaries(plot(0, 0));

        boundaries.refused(edit(GUEST, "creative", false));

        assertThat(told)
                .describedAs("who says it and how often is the library's to count; this only has to pass" + " it on")
                .containsExactly(GUEST);
    }

    @Test
    @DisplayName("the road a merge opened is the build's, so its owner may edit across it and a guest may not")
    void theSeamOfAMergeIsTheBuilds() {
        PlotId west = new PlotId("creative", new PlotCoordinates(0, 0));
        PlotId east = new PlotId("creative", new PlotCoordinates(1, 0));
        EditBoundaries merged = new EditBoundaries(
                new PlotLocations(
                        new OneWorld(SPEC), (one, other) -> Set.of(west, east).containsAll(Set.of(one, other))),
                new OneWorld(SPEC),
                new These(List.of(plot(0, 0), plot(1, 0))),
                edit -> told.add(edit.player()),
                judged::contains,
                () -> forbidden);

        assertThat(merged.mayChange(edit(OWNER, "creative", false), 8, 64, 3))
                .describedAs("a house built across the seam is what a merge is for")
                .isTrue();
        assertThat(merged.mayChange(edit(GUEST, "creative", false), 8, 64, 3)).isFalse();
        assertThat(boundaries(plot(0, 0), plot(1, 0)).mayChange(edit(OWNER, "creative", false), 8, 64, 3))
                .describedAs("two plots side by side and not merged still have a road between them")
                .isFalse();
    }

    private static Plot plot(int x, int z) {
        return Plot.claimedBy(new PlotId("creative", new PlotCoordinates(x, z)), OWNER, Instant.EPOCH);
    }

    private static EditBoundary.Edit edit(UUID player, String world, boolean bypassing) {
        return new EditBoundary.Edit() {

            @Override
            public UUID player() {
                return player;
            }

            @Override
            public String world() {
                return world;
            }

            @Override
            public boolean holds(String permission) {
                return bypassing && PlotAccess.BYPASS.equals(permission);
            }
        };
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
            throw new UnsupportedOperationException("a boundary reads and never writes");
        }

        @Override
        public void delete(PlotId id) {
            throw new UnsupportedOperationException("a boundary reads and never writes");
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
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
