package com.uxplima.plots.adapter.inbound.command;

import java.util.Objects;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.PriceOfNextPlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * Paying for a plot, and being paid for giving one back.
 *
 * <p>The order is the whole design and it is not obvious. Work out the price, take the money, and only then
 * write the claim: a claim written before the money moved is a plot somebody has for free the moment a
 * payment fails. And if the write then refuses for any reason, the money goes straight back, because a
 * player who paid and got nothing is the one failure nobody forgives.
 *
 * <p>A refund is the same three steps in reverse, and the count has to be read before the row is deleted.
 * A player giving up their fifth plot is refunded for the fifth, and asking after the delete would count
 * four and refund the fourth price, which is less than they paid.
 *
 * <p>Nothing here blocks. Every step that moves money hands its answer back through a callback, on the lane
 * the money lives on, so a currency that is an item in a pocket is touched by the region ticking that
 * player and one that is a row in a database never is.
 */
@NullMarked
public final class PlotPurchases {

    private final ClaimPlot claim;
    private final AbandonPlot abandon;
    private final PriceOfNextPlot prices;
    private final Payments payments;
    private final PlotReplies replies;
    private final Messages messages;
    /**
     * Told which plot was just claimed, so the world's starter layout can go on it.
     *
     * <p>A seam rather than the templates themselves, because taking money for a plot has nothing to do
     * with what is standing on it afterwards, and a purchase that knew would be one nobody can test
     * without a folder of template files.
     */
    private final java.util.function.Consumer<com.uxplima.plots.domain.PlotId> starter;

    /** The top course of the wall, which is what says from the road that this plot is taken. */
    private final com.uxplima.plots.adapter.inbound.ClaimedWalls walls;

    private final Logger logger;

    /**
     * Taking a picture of a plot before it is given up, and saying when it is safely written.
     *
     * <p>Requirement twenty six: a picture before any delete. The blocks stay in the ground when a plot is
     * given up, and the next owner holds them from the moment they claim: they can take the old build down
     * by hand before any reset takes a picture of it. So the picture is taken while the build is still the
     * one that was left, and the plot is given up only once it is on disk.
     */
    @FunctionalInterface
    public interface Photographer {
        void photograph(com.uxplima.plots.domain.PlotId plot, Runnable written, Runnable failed);
    }

    private final Photographer photographer;

    public PlotPurchases(
            ClaimPlot claim,
            AbandonPlot abandon,
            PriceOfNextPlot prices,
            Payments payments,
            PlotReplies replies,
            Messages messages,
            java.util.function.Consumer<com.uxplima.plots.domain.PlotId> starter,
            com.uxplima.plots.adapter.inbound.ClaimedWalls walls,
            Photographer photographer,
            Logger logger) {
        this.photographer = Objects.requireNonNull(photographer, "photographer");
        this.claim = Objects.requireNonNull(claim, "claim");
        this.abandon = Objects.requireNonNull(abandon, "abandon");
        this.prices = Objects.requireNonNull(prices, "prices");
        this.payments = Objects.requireNonNull(payments, "payments");
        this.replies = Objects.requireNonNull(replies, "replies");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.starter = Objects.requireNonNull(starter, "starter");
        this.walls = Objects.requireNonNull(walls, "walls");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Put the world's starter layout on a plot that has just been claimed.
     *
     * <p>Here rather than at each call site. There are two ways to claim a plot today and there will be
     * more, and a starter layout applied by the callers is a starter layout the third caller forgets.
     *
     * <p>The wall goes with it, for the same reason and in the same place.
     */
    private void started(ClaimPlot.Outcome outcome) {
        if (outcome instanceof ClaimPlot.Outcome.Claimed taken) {
            starter.accept(taken.plot().id());
            walls.claimed(taken.plot().id());
        }
    }

    /**
     * Pay for a plot and take it, telling the buyer whatever happened.
     *
     * <p>Runs on the async lane, and {@code then} is handed the outcome there. A free world goes straight
     * through, which is every world until an operator writes a price block.
     */
    public void claim(Player buyer, PlotId id, Consumer<ClaimPlot.Outcome> then) {
        Objects.requireNonNull(buyer, "buyer");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(then, "then");

        switch (prices.forNextPlot(buyer.getUniqueId(), id.world())) {
            case PriceOfNextPlot.Answer.Free ignored -> {
                ClaimPlot.Outcome outcome = claim.run(buyer.getUniqueId(), id);
                started(outcome);
                then.accept(outcome);
            }
            case PriceOfNextPlot.Answer.NoSuchWorld ignored -> messages.send(buyer, Keys.PLOT_NOT_A_PLOT_WORLD);
            case PriceOfNextPlot.Answer.CannotBePaid wanted ->
                messages.send(
                        buyer,
                        Keys.PLOT_PRICE_CANNOT_BE_PAID,
                        Text.placeholder("currency", ReadableMoney.name(wanted.wanted(), messages, buyer)));
            case PriceOfNextPlot.Answer.Costs costs ->
                payments.charge(buyer, costs.currency(), costs.amount(), paid -> {
                    if (!Boolean.TRUE.equals(paid)) {
                        messages.send(
                                buyer,
                                Keys.PLOT_PRICE_NOT_ENOUGH,
                                Text.placeholder("price", ReadableMoney.of(costs.amount(), messages, buyer)));
                        return;
                    }
                    ClaimPlot.Outcome outcome = claim.run(buyer.getUniqueId(), id);
                    if (outcome instanceof ClaimPlot.Outcome.Claimed) {
                        messages.send(
                                buyer,
                                Keys.PLOT_PRICE_PAID,
                                Text.placeholder("price", ReadableMoney.of(costs.amount(), messages, buyer)));
                        started(outcome);
                        then.accept(outcome);
                        return;
                    }
                    // The claim refused after the money moved. Straight back, and the console hears about
                    // it whether or not the refund worked, because this is money nobody can account for.
                    putBack(buyer, costs, outcome);
                    then.accept(outcome);
                });
        }
    }

    /**
     * Give a plot back and be paid whatever the world refunds.
     *
     * <p>The refund is worked out before the row goes, so it is the price of the plot being handed back
     * rather than of the one below it.
     */
    public void abandon(Player seller, PlotId id, Consumer<AbandonPlot.Outcome> then) {
        Objects.requireNonNull(seller, "seller");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(then, "then");

        java.util.Optional<AbandonPlot.Outcome> refused = abandon.refusal(seller.getUniqueId(), id);
        if (refused.isPresent()) {
            then.accept(refused.get());
            return;
        }
        photographer.photograph(
                id, () -> giveUp(seller, id, then), () -> messages.send(seller, Keys.PLOT_ABANDON_UNPHOTOGRAPHED));
    }

    /** Give the plot up, once its picture is on disk, and hand back what a refund owes. */
    private void giveUp(Player seller, PlotId id, Consumer<AbandonPlot.Outcome> then) {
        PriceOfNextPlot.Answer refund = prices.forRefund(seller.getUniqueId(), id.world());
        AbandonPlot.Outcome outcome = abandon.run(seller.getUniqueId(), id);
        then.accept(outcome);
        if (!(outcome instanceof AbandonPlot.Outcome.Abandoned)) {
            return;
        }
        // Before the refund and not with it. A world that refunds nothing still has to stop saying the
        // plot is taken, and a wall repainted inside the money branch would be a wall only paid worlds get.
        walls.released(id);
        if (!(refund instanceof PriceOfNextPlot.Answer.Costs costs)) {
            return;
        }
        payments.pay(seller, costs.currency(), costs.amount(), paid -> {
            if (Boolean.TRUE.equals(paid)) {
                messages.send(
                        seller,
                        Keys.PLOT_REFUNDED,
                        Text.placeholder("price", ReadableMoney.of(costs.amount(), messages, seller)));
                return;
            }
            // The plot is already gone, so this cannot be undone by giving it back. An operator has to
            // know, with enough in the line to pay the player by hand.
            logger.warn("event=refund_failed player={} plot={} amount={}", seller.getUniqueId(), id, costs.amount());
            messages.send(seller, Keys.PLOT_REFUND_FAILED);
        });
    }

    private void putBack(Player buyer, PriceOfNextPlot.Answer.Costs costs, ClaimPlot.Outcome why) {
        payments.pay(buyer, costs.currency(), costs.amount(), back -> {
            if (Boolean.TRUE.equals(back)) {
                messages.send(
                        buyer,
                        Keys.PLOT_PRICE_PUT_BACK,
                        Text.placeholder("price", ReadableMoney.of(costs.amount(), messages, buyer)));
                return;
            }
            logger.warn(
                    "event=claim_refund_failed player={} amount={} because={}",
                    buyer.getUniqueId(),
                    costs.amount(),
                    why.getClass().getSimpleName());
            messages.send(buyer, Keys.PLOT_REFUND_FAILED);
        });
    }

    /** What every caller does with an outcome, so the two commands do not each write it. */
    public void said(Player player, ClaimPlot.Outcome outcome) {
        replies.claimed(player, outcome);
    }
}
