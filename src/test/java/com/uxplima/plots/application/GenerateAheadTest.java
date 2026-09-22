package com.uxplima.plots.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.uxplima.plots.application.port.Chunks;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.application.port.PregenMarks;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.PregenPlan;
import com.uxplima.plots.testing.Worlds;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Generating a world ahead of its players, and stopping when the server cannot afford it.
 *
 * <p>The floor is the whole of what makes this safe to ship. A pre-generator that does not stop is a
 * pre-generator that empties a server, and the operator's report is that the plugin lags rather than that
 * the setting they turned on three weeks ago is still running.
 */
final class GenerateAheadTest {

    private static final PregenPlan PLAN = new PregenPlan(2, 3, 18.0d);

    private final List<String> asked = new ArrayList<>();
    private final Map<String, Long> written = new HashMap<>();

    private double ticks = 20.0d;

    private GenerateAhead ahead(PlotWorldSpec... worlds) {
        return new GenerateAhead(new TheseWorlds(List.of(worlds)), collect(), marks(), () -> ticks);
    }

    @Test
    @DisplayName("a pass asks for one batch, from the middle out")
    void apassAsksForOneBatch() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PLAN));

        ahead.tick();

        assertThat(asked).hasSize(3).first().isEqualTo("creative 0,0");
    }

    @Test
    @DisplayName("the next pass carries on where the last one stopped")
    void itcarriesOn() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PLAN));

        ahead.tick();
        List<String> first = List.copyOf(asked);
        ahead.tick();

        assertThat(asked).hasSize(6);
        assertThat(asked.subList(3, 6))
                .describedAs("a pass that started again would generate the same three chunks for ever")
                .doesNotContainAnyElementsOf(first);
    }

    @Test
    @DisplayName("nothing is asked for while the server is under the floor")
    void itwaitsForTheServer() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PLAN));

        ticks = 12.0d;
        ahead.tick();

        assertThat(asked)
                .describedAs("generating a chunk is the most expensive thing a server does, and doing it"
                        + " on a server that is already struggling is what makes a plugin the thing an"
                        + " operator blames")
                .isEmpty();
        assertThat(ahead.progress()).allSatisfy(said -> assertThat(said).contains("waiting for the server"));
    }

    @Test
    @DisplayName("it starts again on its own when the server recovers")
    void itstartsAgainOnItsOwn() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PLAN));

        ticks = 12.0d;
        ahead.tick();
        ticks = 19.5d;
        ahead.tick();

        assertThat(asked).hasSize(3);
    }

    @Test
    @DisplayName("a world that asks for nothing is left alone")
    void aworldThatAsksForNothing() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PregenPlan.OFF), Worlds.of("plots"));

        ahead.tick();

        assertThat(asked).isEmpty();
        assertThat(ahead.progress()).isEmpty();
    }

    @Test
    @DisplayName("each world is measured against its own floor")
    void eachWorldHasItsOwnFloor() {
        GenerateAhead ahead = ahead(
                Worlds.generatingAhead("careful", new PregenPlan(2, 1, 19.0d)),
                Worlds.generatingAhead("keen", new PregenPlan(2, 1, 10.0d)));

        ticks = 15.0d;
        ahead.tick();

        assertThat(asked).hasSize(1);
        assertThat(asked.getFirst()).startsWith("keen");
    }

    @Test
    @DisplayName("it stops when the square is done rather than walking off the edge")
    void itstopsAtTheEdge() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", new PregenPlan(1, 100, 18.0d)));

        ahead.tick();
        ahead.tick();

        assertThat(asked)
                .describedAs("a radius of one is nine chunks and no more")
                .hasSize(9);
    }

    @Test
    @DisplayName("where it got to is written down when it rests, so a restart does not start again")
    void itwritesTheMarkDown() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PLAN));

        ahead.tick();
        ahead.rest();

        assertThat(written).containsEntry("creative", 3L);
    }

    @Test
    @DisplayName("it picks up from the mark a previous run left")
    void itpicksUpFromTheMark() {
        written.put("creative", 8L);
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", new PregenPlan(3, 1, 18.0d)));

        ahead.tick();

        assertThat(asked).describedAs("step eight of the walk, not step zero").containsExactly("creative " + step(8));
    }

    /** The chunk the walk is on at a step, named the way the collector names it. */
    private static String step(long index) {
        com.uxplima.plots.domain.work.Pregeneration.ChunkAt at =
                new com.uxplima.plots.domain.work.Pregeneration(0, 0, 3).at(index);
        return at.x() + "," + at.z();
    }

    private Chunks collect() {
        return (world, x, z) -> asked.add(world + " " + x + "," + z);
    }

    private PregenMarks marks() {
        return new PregenMarks() {

            @Override
            public long doneIn(String world) {
                return written.getOrDefault(world, 0L);
            }

            @Override
            public void remember(String world, long done) {
                written.put(world, done);
            }
        };
    }

    /** The worlds this test runs on. */
    private record TheseWorlds(List<PlotWorldSpec> worlds) implements PlotWorlds {

        @Override
        public Optional<PlotWorldSpec> find(String world) {
            return worlds.stream().filter(one -> one.world().equals(world)).findFirst();
        }

        @Override
        public List<PlotWorldSpec> all() {
            return worlds;
        }
    }

    @Test
    @DisplayName("a world stopped by hand is asked for nothing, and carries on where it was when started")
    void stoppedByHand() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PLAN));
        ahead.tick();
        int before = asked.size();

        assertThat(ahead.stop("creative", true)).isEqualTo(new GenerateAhead.Change.Stopped("creative"));
        ahead.tick();
        assertThat(asked).describedAs("stopped means nothing asked for").hasSize(before);
        assertThat(ahead.progress()).anyMatch(line -> line.contains("stopped by hand"));

        assertThat(ahead.stop("creative", false)).isEqualTo(new GenerateAhead.Change.Started("creative"));
        ahead.tick();
        assertThat(asked)
                .describedAs("started means the next batch, not the first again")
                .hasSizeGreaterThan(before);
    }

    @Test
    @DisplayName("a world with no such name, or one whose file generates nothing ahead, is said so")
    void nothingToStop() {
        GenerateAhead ahead = ahead(Worlds.generatingAhead("creative", PregenPlan.OFF));

        assertThat(ahead.stop("nether", true)).isEqualTo(new GenerateAhead.Change.NoSuchWorld("nether"));
        assertThat(ahead.stop("creative", true)).isEqualTo(new GenerateAhead.Change.Off("creative"));
    }
}
