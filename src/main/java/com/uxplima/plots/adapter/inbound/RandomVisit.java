package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.BrowsePlots;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.plots.domain.gallery.GalleryQuery;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Sending a player to a build they have not seen, which requirement 41 calls a random visit button.
 *
 * <p>Weighted towards the ones nobody has found yet, which is the whole reason it exists: a uniform pick sends
 * the thousandth visitor to the plot that already has a thousand, and the build nobody has seen stays unseen.
 * Plots this player has already been to, and plots whose gate would turn them away, are left out of the draw
 * rather than picked and then refused.
 *
 * <p>One of these, reached from the command and from the gallery's button. The requirement names a button and
 * the plugin had only the command; a second copy of the draw beside it would be two answers to where a
 * random visit goes, and the one nobody reads is the one that drifts.
 */
@NullMarked
public final class RandomVisit {

    private final Supplier<BrowsePlots> browse;
    private final Supplier<PluginSettings.RatingRules> rating;
    private final PlotRepository plots;
    private final VisitRepository visits;
    private final Function<UUID, String> names;
    private final DoubleSupplier dice;
    private final Supplier<PlotTravel> travel;
    private final Messages messages;
    private final Scheduler scheduler;

    public RandomVisit(
            Supplier<BrowsePlots> browse,
            Supplier<PluginSettings.RatingRules> rating,
            PlotRepository plots,
            VisitRepository visits,
            Function<UUID, String> names,
            DoubleSupplier dice,
            Supplier<PlotTravel> travel,
            Messages messages,
            Scheduler scheduler) {
        this.browse = Objects.requireNonNull(browse, "browse");
        this.rating = Objects.requireNonNull(rating, "rating");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.visits = Objects.requireNonNull(visits, "visits");
        this.names = Objects.requireNonNull(names, "names");
        this.dice = Objects.requireNonNull(dice, "dice");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    /** Draw a build this player has not seen and send them there, or tell them there is none. */
    public void send(Player player) {
        Objects.requireNonNull(player, "player");
        scheduler.async(() -> {
            PluginSettings.RatingRules rules = rating.get();
            Optional<GalleryCard> found = browse.get()
                    .random(
                            GalleryQuery.EVERYTHING,
                            plot -> notWorthSending(player, plot),
                            dice,
                            rules.confidenceVotes(),
                            rules.confidenceAverage());
            if (found.isEmpty()) {
                messages.send(player, Keys.PLOT_RANDOM_NONE);
                return;
            }
            messages.send(
                    player,
                    Keys.PLOT_RANDOM_GOING,
                    Text.placeholder("owner", names.apply(found.get().owner())));
            travel.get().goToPlot(player, found.get().id());
        });
    }

    /**
     * Whether sending this player to this plot would waste the draw.
     *
     * <p>The facts are looked up here and the rule is {@code BrowsePlots}'s, because whether a build is somewhere
     * worth sending somebody is a question about what the gallery is for.
     */
    private boolean notWorthSending(Player player, PlotId plot) {
        boolean beenBefore = visits.lastVisit(plot, player.getUniqueId()).isPresent();
        return BrowsePlots.notWorthSending(plots.find(plot), player.getUniqueId(), beenBefore);
    }
}
