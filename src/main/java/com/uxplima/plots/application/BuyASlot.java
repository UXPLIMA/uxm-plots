package com.uxplima.plots.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.uxplima.plots.application.port.SlotRepository;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.world.PlotPrice;
import org.jspecify.annotations.NullMarked;

/**
 * Buying room for one more plot.
 *
 * <p><b>It adds to what a permission node already gives rather than replacing it.</b> That is requirement
 * ten in one sentence, and the reason it matters is that the two are tuned by different people at
 * different times: a rank's number is a decision about what a rank is worth, and a slot's price is a
 * decision about what a plot is worth, and a shop that overwrote the rank would make every rank pointless
 * the day somebody bought one slot.
 *
 * <p>The price climbs with how many they already hold, through the same curve a plot's price uses. Each
 * one is more than the last, which is what stops one player holding half the map for pocket change.
 *
 * <p>Nothing here moves money: the caller takes the price and says whether it went through. Same order as
 * everything else, and the slot is written only once it has.
 */
@NullMarked
public final class BuyASlot {

    /** What the operator decided a slot costs and how many anybody may hold. */
    public record Rules(PlotPrice price, int most) {

        public Rules {
            Objects.requireNonNull(price, "price");
        }

        /** Whether any are for sale at all, which is a price with a currency behind it. */
        public boolean forSale() {
            return most > 0 && price.currency() != null;
        }
    }

    /** What happened. */
    @NullMarked
    public sealed interface Outcome {

        /** They have another one, and this is what it cost and what they now hold. */
        record Bought(int held, Money price) implements Outcome {}

        /** The operator does not sell them. */
        record NotForSale() implements Outcome {}

        /** They hold as many as anybody may buy. */
        record AtTheLimit(int most) implements Outcome {}

        /** They could not pay. Nothing was taken. */
        record CannotAfford(Money price) implements Outcome {}
    }

    private final SlotRepository slots;
    private final Supplier<Rules> rules;

    public BuyASlot(SlotRepository slots, Supplier<Rules> rules) {
        this.slots = Objects.requireNonNull(slots, "slots");
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    /** How many this player has bought. */
    public int held(UUID player) {
        Objects.requireNonNull(player, "player");
        return slots.of(player);
    }

    /** What the next one would cost them, or nothing when none are for sale. */
    public java.util.Optional<Money> nextPrice(UUID player) {
        Objects.requireNonNull(player, "player");
        Rules how = rules.get();
        CurrencyId currency = how.price().currency();
        if (!how.forSale() || currency == null) {
            return java.util.Optional.empty();
        }
        // Counting from the ones they have bought rather than the ones they hold. A rank that gives ten
        // plots is not ten purchases, and charging somebody the eleventh price for their first slot
        // would make a rank a punishment.
        return java.util.Optional.of(new Money(currency, how.price().forNumber(held(player))));
    }

    /**
     * The most anybody may buy, when this player already holds that many, or nothing.
     *
     * <p>Asked before any money moves. {@link #buy} refuses at the limit as well, but a caller that charges
     * first learns that only after the charge, and handing it back is a second payment that can fail.
     */
    public java.util.OptionalInt full(UUID player) {
        Objects.requireNonNull(player, "player");
        Rules how = rules.get();
        if (!how.forSale() || held(player) < how.most()) {
            return java.util.OptionalInt.empty();
        }
        return java.util.OptionalInt.of(how.most());
    }

    /**
     * Buy one.
     *
     * <p>Every refusal happens before {@code pay} is called, so somebody told no has had nothing taken.
     */
    public Outcome buy(UUID player, Predicate<Money> pay) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(pay, "pay");

        Rules how = rules.get();
        if (!how.forSale()) {
            return new Outcome.NotForSale();
        }
        int already = held(player);
        if (already >= how.most()) {
            return new Outcome.AtTheLimit(how.most());
        }
        Money price = nextPrice(player).orElse(null);
        if (price == null) {
            return new Outcome.NotForSale();
        }
        if (!pay.test(price)) {
            return new Outcome.CannotAfford(price);
        }
        return new Outcome.Bought(slots.add(player, 1), price);
    }
}
