package com.uxplima.plots.application;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.application.port.MergeRepository;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.merge.Merged;
import com.uxplima.plots.domain.merge.Side;
import org.jspecify.annotations.NullMarked;

/**
 * Holding two plots as one, and letting them go again.
 *
 * <p><b>Both plots have to be the same owner's.</b> Not trusted on, not for sale, not rented: theirs. A
 * merge hands one plot's flags, trust list and settings to the other half, and doing that to somebody
 * because they let you build there would be handing your neighbour your keys by standing in their garden.
 *
 * <p>The root never moves. It is whichever plot the owner was standing on when the group was first made,
 * and it is what every snapshot, contest record and vote was already written against.
 *
 * <p>Unmerging is not a reset. It gives the plots back their own rows and puts the road between them, and
 * the builds stay exactly where they are: somebody who merges two plots, builds a house across the seam and
 * unmerges gets a house with a road through it, which is what they asked for and is theirs to fix.
 */
@NullMarked
public final class MergePlots {

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /**
         * They are one plot now, and this is the group.
         *
         * @param taken the plot next door that was asked for
         * @param brought everything that came in with it: the plot alone, or the whole group it was already in.
         *     The roads to open are the ones between these and the rest of the group, and there may be more
         *     than one: a square of four closed from the fourth corner meets two of the others at once.
         */
        record Joined(Merged merged, PlotId taken, Set<PlotId> brought) implements Outcome {

            public Joined {
                brought = Set.copyOf(brought);
            }
        }

        /** They are separate plots again, and these were in the group. */
        record Parted(Set<PlotId> were) implements Outcome {}

        /** Nobody owns one of them. */
        record NotClaimed(PlotId id) implements Outcome {}

        /** One of them is not theirs. */
        record NotTheirs(PlotId id) implements Outcome {}

        /** They are already one plot. */
        record AlreadyOne(Merged merged) implements Outcome {}

        /** This plot is not part of any merge, so there is nothing to undo. */
        record NotMerged(PlotId id) implements Outcome {}

        /** Their level and their nodes do not stretch to a group this big. */
        record TooMany(int most) implements Outcome {}
    }

    private final PlotRepository plots;
    private final MergeRepository merges;

    public MergePlots(PlotRepository plots, MergeRepository merges) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.merges = Objects.requireNonNull(merges, "merges");
    }

    /** The group holding a plot, when it is part of one. */
    public Optional<Merged> groupOf(PlotId id) {
        Objects.requireNonNull(id, "id");
        return merges.groupHolding(id);
    }

    /**
     * Join the plot next door to this one.
     *
     * @param most how many plots one group may hold, which a level and a node decide and this does not
     */
    public Outcome merge(UUID owner, PlotId here, Side side, int most) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(here, "here");
        Objects.requireNonNull(side, "side");

        PlotId neighbour = new PlotId(here.world(), side.from(here.coordinates()));
        Optional<Outcome> refused = theirs(owner, here).or(() -> theirs(owner, neighbour));
        if (refused.isPresent()) {
            return refused.get();
        }
        Optional<Merged> holding = merges.groupHolding(here);
        Optional<Merged> next = merges.groupHolding(neighbour);
        if (holding.isPresent()
                && next.isPresent()
                && holding.get().root().equals(next.get().root())) {
            return new Outcome.AlreadyOne(holding.get());
        }
        Set<PlotId> together = new LinkedHashSet<>();
        holding.ifPresentOrElse(group -> together.addAll(group.members()), () -> together.add(here));
        next.ifPresentOrElse(group -> together.addAll(group.members()), () -> together.add(neighbour));
        if (together.size() > most) {
            return new Outcome.TooMany(most);
        }
        // The root is whichever plot this group already had, or the one they are standing on. It never
        // moves afterwards: it is what every snapshot, contest record and vote was written against.
        PlotId root = holding.map(Merged::root).orElse(here);
        Merged joined = new Merged(root, together);
        merges.save(joined);
        return new Outcome.Joined(joined, neighbour, next.map(Merged::members).orElse(Set.of(neighbour)));
    }

    /** Break the group holding this plot up. */
    public Outcome unmerge(UUID owner, PlotId here) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(here, "here");

        Optional<Merged> holding = merges.groupHolding(here);
        if (holding.isEmpty()) {
            return new Outcome.NotMerged(here);
        }
        Optional<Outcome> refused = theirs(owner, holding.get().root());
        if (refused.isPresent()) {
            return refused.get();
        }
        merges.remove(holding.get().root());
        return new Outcome.Parted(holding.get().members());
    }

    /** Whether this plot is claimed and theirs, expressed as the refusal when it is not. */
    private Optional<Outcome> theirs(UUID owner, PlotId id) {
        Optional<Plot> held = plots.find(id);
        if (held.isEmpty()) {
            return Optional.of(new Outcome.NotClaimed(id));
        }
        // The owner and nobody else. A merge hands one plot's flags, trust list and settings to the other
        // half, and letting a trusted member do that would be handing over the keys by standing in a garden.
        if (!held.get().isOwner(owner)) {
            return Optional.of(new Outcome.NotTheirs(id));
        }
        return Optional.empty();
    }
}
