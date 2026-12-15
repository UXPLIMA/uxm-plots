package com.uxplima.plots.adapter.outbound.contest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.condition.action.NameFill;
import org.spongepowered.configurate.ConfigurationNode;

public record RewardLadder(List<Place> places) {

    public static final RewardLadder NOTHING = new RewardLadder(List.of());

    public RewardLadder {
        Objects.requireNonNull(places, "places");
        places = List.copyOf(places);
    }

    public record Place(
            int from, int to, List<Money> money, double potShare, List<String> commands, List<String> effects) {

        public static final String PLAYER = "{player}";

        public Place {
            Objects.requireNonNull(money, "money");
            Objects.requireNonNull(commands, "commands");
            Objects.requireNonNull(effects, "effects");
            money = List.copyOf(money);
            commands = List.copyOf(commands);
            effects = List.copyOf(effects);
            if (from < 1 || to < from) {
                throw new IllegalArgumentException("a reward place cannot run from " + from + " to " + to);
            }
            if (potShare < 0.0d || potShare > 1.0d) {
                throw new IllegalArgumentException("a share of the pot is between 0 and 1, got " + potShare);
            }
        }

        public boolean holds(int place) {
            return place >= from && place <= to;
        }

        public List<String> commandsFor(String player) {
            Objects.requireNonNull(player, "player");
            List<String> filled = new ArrayList<>(commands.size());
            for (String line : commands) {
                NameFill.into(line, player).ifPresent(filled::add);
            }
            return List.copyOf(filled);
        }
    }

    public Optional<Place> at(int place) {
        for (Place rung : places) {
            if (rung.holds(place)) {
                return Optional.of(rung);
            }
        }
        return Optional.empty();
    }

    public boolean paysNothing() {
        return places.isEmpty();
    }

    public static RewardLadder read(ConfigurationNode root, java.util.function.Consumer<String> problems) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(problems, "problems");
        List<Place> read = new ArrayList<>();
        for (ConfigurationNode written : root.node("rewards").childrenList()) {
            try {
                read.add(new Place(
                        written.node("from").getInt(1),
                        written.node("to").getInt(written.node("from").getInt(1)),
                        money(written),
                        written.node("pot-share").getDouble(0.0d),
                        strings(written.node("commands")),
                        strings(written.node("effects"))));
            } catch (IllegalArgumentException wrong) {
                problems.accept("a reward place is not one we can pay: " + wrong.getMessage());
            }
        }
        return withinThePot(new RewardLadder(read), problems);
    }

    private static RewardLadder withinThePot(RewardLadder ladder, java.util.function.Consumer<String> problems) {
        int last = 0;
        for (Place rung : ladder.places()) {
            last = Math.max(last, rung.to());
        }
        double total = 0.0d;
        for (int place = 1; place <= last; place++) {
            total += ladder.at(place).map(Place::potShare).orElse(0.0d);
        }
        if (total <= 1.0d) {
            return ladder;
        }
        problems.accept("the pot shares of the reward places come to " + total
                + ", which is more than the whole pot, so each is scaled down to fit");
        List<Place> scaled = new ArrayList<>();
        for (Place rung : ladder.places()) {
            scaled.add(new Place(
                    rung.from(), rung.to(), rung.money(), rung.potShare() / total, rung.commands(), rung.effects()));
        }
        return new RewardLadder(scaled);
    }

    private static List<Money> money(ConfigurationNode written) {
        List<Money> paid = new ArrayList<>();
        for (ConfigurationNode one : written.node("money").childrenList()) {
            CurrencyId.parse(one.node("currency").getString(""))
                    .ifPresent(currency -> paid.add(new Money(
                            currency, BigDecimal.valueOf(one.node("amount").getDouble(0.0d)))));
        }
        return paid;
    }

    private static List<String> strings(ConfigurationNode written) {
        List<String> read = new ArrayList<>();
        for (ConfigurationNode one : written.childrenList()) {
            String line = one.getString("");
            if (!line.isBlank()) {
                read.add(line);
            }
        }
        return read;
    }
}
