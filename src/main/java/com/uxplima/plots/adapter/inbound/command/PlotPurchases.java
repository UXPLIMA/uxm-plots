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

@NullMarked
public final class PlotPurchases {

    private final ClaimPlot claim;
    private final AbandonPlot abandon;
    private final PriceOfNextPlot prices;
    private final Payments payments;
    private final PlotReplies replies;
    private final Messages messages;
    private final java.util.function.Consumer<com.uxplima.plots.domain.PlotId> starter;

    private final com.uxplima.plots.adapter.inbound.ClaimedWalls walls;

    private final Logger logger;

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

    private void started(ClaimPlot.Outcome outcome) {
        if (outcome instanceof ClaimPlot.Outcome.Claimed taken) {
            starter.accept(taken.plot().id());
            walls.claimed(taken.plot().id());
        }
    }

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
                    putBack(buyer, costs, outcome);
                    then.accept(outcome);
                });
        }
    }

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

    private void giveUp(Player seller, PlotId id, Consumer<AbandonPlot.Outcome> then) {
        PriceOfNextPlot.Answer refund = prices.forRefund(seller.getUniqueId(), id.world());
        AbandonPlot.Outcome outcome = abandon.run(seller.getUniqueId(), id);
        then.accept(outcome);
        if (!(outcome instanceof AbandonPlot.Outcome.Abandoned)) {
            return;
        }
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

    public void said(Player player, ClaimPlot.Outcome outcome) {
        replies.claimed(player, outcome);
    }
}
