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

/**
 * What each place in a contest is paid.
 *
 * <p>A list of lists, as the brief asks: each place gives any number of currencies, any number of commands,
 * any number of effects and a share of the pot. Items are given by a command, which is how every server
 * already does it and what keeps an operator from having to learn a second grammar for the same thing.
 *
 * <p>An adapter rather than a domain type, and deliberately. A command line and an effect list are things
 * this server does, not rules about who won; the only part of a reward the domain has an opinion about is
 * how a share divides a pot, and that lives in {@link com.uxplima.plots.domain.contest.Pot}.
 *
 * <p>A place is a range rather than a number so that "fourth to tenth get a diamond" is one entry. Ranges
 * are read in the order written and the first one holding a place wins, so an operator writes the specific
 * ones first and the catch-all last, which is how everybody writes them anyway.
 */
public record RewardLadder(List<Place> places) {

    /** A ladder that pays nothing, which is what a contest with no reward block means. */
    public static final RewardLadder NOTHING = new RewardLadder(List.of());

    public RewardLadder {
        Objects.requireNonNull(places, "places");
        places = List.copyOf(places);
    }

    /**
     * One rung.
     *
     * @param from the first place this pays, counting from one
     * @param to the last place it pays
     * @param money what it pays outright, per currency
     * @param potShare how much of the pot it takes, from 0 to 1
     * @param commands what the console runs, with {player} filled in
     * @param effects what the winner sees and hears, as an effect list
     */
    public record Place(
            int from, int to, List<Money> money, double potShare, List<String> commands, List<String> effects) {

        /** What an operator writes where the player's name goes in a command. */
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

        /**
         * The operator's lines with the player filled in. The name, because a command takes one.
         *
         * <p>A line that names the player is left out when the name is not one an account could have: a server
         * told to check names less lets one hold a space, which would add an argument to the command.
         */
        public List<String> commandsFor(String player) {
            Objects.requireNonNull(player, "player");
            List<String> filled = new ArrayList<>(commands.size());
            for (String line : commands) {
                NameFill.into(line, player).ifPresent(filled::add);
            }
            return List.copyOf(filled);
        }
    }

    /** What a place is paid, or nothing when the ladder does not reach that far. */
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

    /**
     * Read a ladder off a contest file.
     *
     * <p>Nothing here throws. A rung an operator got wrong costs that rung and the reason reaches the
     * console, because a contest that would not load over one bad line is a contest an operator loses on
     * the morning they are editing it.
     */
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

    /**
     * The same ladder, with its pot shares scaled down when together they come to more than the pot.
     *
     * <p>Each place a rung pays takes its share, so a rung for places four to ten at 0.05 takes 0.35 of the
     * pot, and a place two rungs hold is paid by the first. The shipped file said a ladder written as 0.5,
     * 0.3 and 0.25 would pay out less than the pot because shares are rounded down. Rounding drops the
     * fractions of a unit and nothing more, so that ladder paid out five parts in a hundred that nobody
     * had paid in. Scaled here so the shares come to the whole pot at most, and the console says so.
     */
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
