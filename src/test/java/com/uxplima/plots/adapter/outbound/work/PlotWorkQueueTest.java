package com.uxplima.plots.adapter.outbound.work;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.World;

import com.uxplima.plots.domain.PlotBounds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.slf4j.helpers.NOPLogger;

/**
 * The queue that walks a plot a batch at a time.
 *
 * <p>Two things are held here and they are different in kind.
 *
 * <p><b>The work stops while the server is behind.</b> A batch is a fixed amount of work per turn, and a
 * server whose turns are already late gets further behind for as long as it is pushed. The job waits where
 * it stood: nothing is cancelled, no cursor is lost, and the person who asked is told once rather than left
 * watching nothing happen.
 *
 * <p><b>The finished line counts every batch.</b> It counted the last one and reported it as the total, so
 * a reset of half a million blocks told the player it had changed four thousand. Nobody would ever report
 * that as a bug: the number is plausible and the plot is correct.
 *
 * <p>Requirement twenty three is the sentence all of this comes from: every block operation runs in chunk
 * sized batches, on the region scheduler for the chunk it touches, paused when the server is under load,
 * with the player told at both ends and a second request queued rather than raced.
 *
 * <p><b>The region a batch is handed to is the one clause of it that nothing could see.</b> The cursor
 * walks the plot and the work has to follow it, because a batch handed to one region while writing blocks
 * in another is writing memory a different thread owns. On Folia that is a crash or a corrupt chunk; on
 * Paper every region is the same thread, so a plugin that asked for one region for the whole plot would
 * pass every test there is and every server anybody develops on. So the region asked for is written down
 * and checked here.
 */
final class PlotWorkQueueTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    /** A plot of eight by eight, so one height is sixty four blocks and a batch of ten is seven batches. */
    private static final PlotBounds BOUNDS = Worlds.small("creative").grid().bounds(PLOT.coordinates());

    /**
     * A plot that is not at the origin, for the cases about where work is sent.
     *
     * <p>Plot nought starts at block nought, so a break that handed out a counter as a coordinate matched
     * the near corner by accident and the first version of those cases passed it. A plot two along and
     * three up has a corner no counter reaches.
     */
    private static final PlotId AWAY = PlotId.of("creative", 2, 3);

    private static final PlotBounds AWAY_BOUNDS =
            Worlds.small("creative").grid().bounds(AWAY.coordinates());

    private final DirectScheduler scheduler = new DirectScheduler();
    private final List<PlotId> held = new ArrayList<>();
    private final List<PlotWorkQueue.Outcome> finished = new ArrayList<>();

    private PlotWorkQueue.Headroom room = () -> true;
    private int batch = 10;

    private ServerMock server;
    private World world;
    private PlotWorkQueue queue;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("creative");
        scheduler.holdDelayedWork = true;
        queue = new PlotWorkQueue(scheduler, () -> batch, () -> room.enough(), held::add, NOPLogger.NOP_LOGGER);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** A task that changes every block it is handed, over one height. */
    private static final class TouchEverything implements BlockTask {

        private int visited;

        /** Every block it was handed, in the order it was handed them. */
        private final List<String> blocks = new ArrayList<>();

        @Override
        public int lowestY() {
            return 0;
        }

        @Override
        public int highestY() {
            return 0;
        }

        @Override
        public boolean visit(World world, int blockX, int y, int blockZ) {
            visited++;
            blocks.add(blockX + ":" + y + ":" + blockZ);
            return true;
        }
    }

    private TouchEverything submit() {
        return submitAt(PLOT, BOUNDS);
    }

    private TouchEverything submitAt(PlotId plot, PlotBounds bounds) {
        TouchEverything task = new TouchEverything();
        queue.submit(plot, world, bounds, task, finished::add);
        return task;
    }

    @Test
    @DisplayName("with room on the server, the work goes through")
    void withRoomItRuns() {
        TouchEverything task = submit();

        assertThat(task.visited).isEqualTo(64);
        assertThat(held).isEmpty();
    }

    @Test
    @DisplayName("the finished line counts every batch, not the last one")
    void thecountIsTheWholeJob() {
        batch = 10;
        submit();

        assertThat(finished)
                .singleElement()
                .satisfies(outcome -> assertThat(outcome.blocksChanged())
                        .describedAs("seven batches of ten over sixty four blocks. Counting the last batch"
                                + " would report four, which is plausible enough that nobody would ever"
                                + " report it")
                        .isEqualTo(64L));
    }

    @Test
    @DisplayName("while the server is behind, not one block is written")
    void withoutRoomNothingRuns() {
        room = () -> false;
        TouchEverything task = submit();

        assertThat(task.visited)
                .describedAs("a fixed batch through a server whose turns are already late is what keeps" + " it late")
                .isZero();
        assertThat(finished).isEmpty();
    }

    @Test
    @DisplayName("a job that was held keeps its place and finishes when the server comes back")
    void ahelpJobGoesOnAfterwards() {
        room = () -> false;
        TouchEverything task = submit();
        assertThat(task.visited).isZero();

        room = () -> true;
        scheduler.letDelayedWorkGo();

        assertThat(task.visited)
                .describedAs("nothing is cancelled and no cursor is lost. A reset that gave up halfway"
                        + " because the server hiccuped would leave a plot half one thing and half another")
                .isEqualTo(64);
        assertThat(finished)
                .singleElement()
                .satisfies(outcome -> assertThat(outcome.finished()).isTrue());
    }

    @Test
    @DisplayName("the owner is told once per hold, however many times the job asks again")
    void theownerIsToldOncePerHold() {
        room = () -> false;
        submit();
        for (int tries = 0; tries < 20; tries++) {
            scheduler.letDelayedWorkGo();
        }

        assertThat(held)
                .describedAs("a server under load stays under load for seconds at a time, and a line a"
                        + " second would be this plugin adding to the noise it is holding back to avoid")
                .containsExactly(PLOT);
    }

    @Test
    @DisplayName("a second hold is said again, because it happened again")
    void asecondHoldIsSaidAgain() {
        // No room on the first look and none on the fourth, room on every other. A server under load is
        // not under load once: it comes and goes, and each going is a new thing the owner was not told.
        room = new PlotWorkQueue.Headroom() {

            private int looks;

            @Override
            public boolean enough() {
                looks++;
                return looks != 1 && looks != 4;
            }
        };
        submit();
        scheduler.letDelayedWorkGo();
        scheduler.letDelayedWorkGo();

        assertThat(held)
                .describedAs("somebody told the first time should be told the second, the same way a"
                        + " redstone pause is said again when the machine is rebuilt")
                .containsExactly(PLOT, PLOT);
        assertThat(finished).isNotEmpty();
    }

    @Test
    @DisplayName("each batch is handed to the region that owns the block it is about to write")
    void eachbatchGoesToItsOwnRegion() {
        batch = 1;
        TouchEverything task = submitAt(AWAY, AWAY_BOUNDS);

        assertThat(task.visited).isEqualTo(64);

        // Not a count and not a shape. Every place a region was asked for, against every block that was
        // then written, in order. A first version of this asked whether the first region was the plot's
        // near corner and whether the places were all different, and a break that handed out the number
        // of blocks done so far as an x passed both: the plot under test starts at nought, so the corner
        // matched by accident and counting up gave sixty four different answers.
        assertThat(placesAsked())
                .describedAs("one region for a whole plot passes on Paper, where every region is the same"
                        + " thread, and writes another thread's memory on Folia")
                .containsExactlyElementsOf(task.blocks);
    }

    @Test
    @DisplayName("a held batch waits on the region of the block it was holding, not somewhere else")
    void aheldBatchWaitsWhereItStood() {
        batch = 1;
        room = () -> false;
        submitAt(AWAY, AWAY_BOUNDS);

        // Nothing was written, so there is no list of blocks to compare against. The block it stopped at
        // is the first one in the plot, and that is what it has to be waiting on.
        assertThat(placesAsked())
                .describedAs("a job that came back on a different region would come back on a thread that"
                        + " does not own the block it stopped at")
                .isNotEmpty()
                .allMatch(place -> place.equals(AWAY_BOUNDS.minX() + ":" + 0 + ":" + AWAY_BOUNDS.minZ()));
    }

    /** Every place a region was asked for, written the way a visited block is written. */
    private List<String> placesAsked() {
        return scheduler.regions.stream()
                .map(at -> at.getBlockX() + ":" + at.getBlockY() + ":" + at.getBlockZ())
                .toList();
    }

    @Test
    @DisplayName("a second request queues rather than racing the first")
    void asecondRequestQueues() {
        room = () -> false;
        TouchEverything first = submit();
        TouchEverything second = submit();

        assertThat(second.visited)
                .describedAs("two jobs over one plot would interleave their batches and leave a plot that"
                        + " is half one and half the other")
                .isZero();

        room = () -> true;
        scheduler.letDelayedWorkGo();

        assertThat(first.visited).isEqualTo(64);
        assertThat(second.visited).isEqualTo(64);
    }
}
