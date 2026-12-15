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

@NullMarked
public final class BuyASlot {

    public record Rules(PlotPrice price, int most) {

        public Rules {
            Objects.requireNonNull(price, "price");
        }

        public boolean forSale() {
            return most > 0 && price.currency() != null;
        }
    }

    @NullMarked
    public sealed interface Outcome {

        record Bought(int held, Money price) implements Outcome {}

        record NotForSale() implements Outcome {}

        record AtTheLimit(int most) implements Outcome {}

        record CannotAfford(Money price) implements Outcome {}
    }

    private final SlotRepository slots;
    private final Supplier<Rules> rules;

    public BuyASlot(SlotRepository slots, Supplier<Rules> rules) {
        this.slots = Objects.requireNonNull(slots, "slots");
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    public int held(UUID player) {
        Objects.requireNonNull(player, "player");
        return slots.of(player);
    }

    public java.util.Optional<Money> nextPrice(UUID player) {
        Objects.requireNonNull(player, "player");
        Rules how = rules.get();
        CurrencyId currency = how.price().currency();
        if (!how.forSale() || currency == null) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new Money(currency, how.price().forNumber(held(player))));
    }

    public java.util.OptionalInt full(UUID player) {
        Objects.requireNonNull(player, "player");
        Rules how = rules.get();
        if (!how.forSale() || held(player) < how.most()) {
            return java.util.OptionalInt.empty();
        }
        return java.util.OptionalInt.of(how.most());
    }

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
