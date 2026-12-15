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

    private boolean notWorthSending(Player player, PlotId plot) {
        boolean beenBefore = visits.lastVisit(plot, player.getUniqueId()).isPresent();
        return BrowsePlots.notWorthSending(plots.find(plot), player.getUniqueId(), beenBefore);
    }
}
