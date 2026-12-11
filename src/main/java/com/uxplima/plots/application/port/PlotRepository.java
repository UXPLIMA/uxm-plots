package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import org.jspecify.annotations.NullMarked;

/**
 * Where claimed plots are kept.
 *
 * <p>An unclaimed plot has no row. Every question below therefore answers about what somebody took, and
 * "no plot" is an empty answer rather than a row that says nobody owns it.
 *
 * <p>Every method here may touch a disk or a network, so nothing calls one from a region thread. The use
 * cases above it run on the async lane and hand the result back to the lane that needs it.
 */
@NullMarked
public interface PlotRepository {

    /** The plot, or empty when nobody has claimed it. */
    Optional<Plot> find(PlotId id);

    /**
     * Every plot carrying this name, however many there are.
     *
     * <p>Requirement seven: a name sits on top of the id and every command takes either. <b>A name is not
     * unique and the brief does not ask it to be</b>, because two people naming their builds "Cathedral"
     * is not a mistake either of them made. So this answers with all of them and the caller says so; a
     * repository that picked one would be picking for a reason nobody wrote down.
     *
     * <p>Matched without case, because a name is something one player says to another out loud.
     */
    List<Plot> named(String name);

    /** Every claimed plot there is. The order is not promised, so a caller who needs one sorts. */
    List<Plot> all();

    /** Every plot {@code owner} holds, in every world, oldest claim first. */
    List<Plot> ownedBy(UUID owner);

    /** How many plots {@code owner} holds in {@code world}, which the world's own limit is measured against. */
    int countIn(UUID owner, String world);

    /** How many plots {@code owner} holds anywhere, which the limit across every world is measured against. */
    int countEverywhere(UUID owner);

    /** Write the plot, whether it is new or changed. */
    void save(Plot plot);

    /** Take the plot's row away, which is what abandoning one does. */
    void delete(PlotId id);

    /**
     * Run a read, a decision and a write about one plot with no other such run on that plot in between.
     *
     * <p>A change reads the whole plot, changes one part and saves the whole plot. Two of them at once, a
     * name and a tag sent in the same tick, both read the plot before either saved, and the second save put
     * back what the first had changed: both answered that they had worked and one of them was gone.
     *
     * <p>A store held by one thread at a time needs no lock, which is what the default is for.
     */
    default <T> T locked(PlotId id, java.util.function.Supplier<T> work) {
        java.util.Objects.requireNonNull(id, "id");
        return work.get();
    }
}
