package com.uxplima.plots.adapter.outbound.contest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * A reward ladder shares the pot and never more than the pot.
 *
 * <p>The shipped contest file said a ladder written as 0.5, 0.3 and 0.25 pays out less than the pot, because
 * shares are rounded down. Rounding drops the fractions of a unit and nothing else, so that ladder paid five
 * parts in a hundred that nobody had paid in. It is scaled when it is read now, and the console is told.
 */
final class RewardLadderTest {

    private final List<String> problems = new ArrayList<>();

    private RewardLadder read(String written) throws ConfigurateException {
        ConfigurationNode root = HoconConfigurationLoader.builder().buildAndLoadString(written);
        return RewardLadder.read(root, problems::add);
    }

    private double total(RewardLadder ladder, int last) {
        double sum = 0.0d;
        for (int place = 1; place <= last; place++) {
            sum += ladder.at(place).map(RewardLadder.Place::potShare).orElse(0.0d);
        }
        return sum;
    }

    @Test
    @DisplayName("a ladder within the pot is read exactly as written")
    void withinIsUntouched() throws ConfigurateException {
        RewardLadder ladder = read(
                "rewards = [ { from = 1, pot-share = 0.5 }, { from = 2, pot-share = 0.3 }, { from = 3, pot-share = 0.2 } ]");

        assertThat(ladder.at(1).orElseThrow().potShare()).isEqualTo(0.5d);
        assertThat(problems).isEmpty();
    }

    @Test
    @DisplayName("a ladder past the pot is scaled to fit it, and the console is told")
    void pastIsScaled() throws ConfigurateException {
        RewardLadder ladder = read(
                "rewards = [ { from = 1, pot-share = 0.5 }, { from = 2, pot-share = 0.3 }, { from = 3, pot-share = 0.25 } ]");

        assertThat(total(ladder, 3)).isLessThanOrEqualTo(1.0d + 1e-9);
        assertThat(problems).singleElement().asString().contains("more than the whole pot");
    }

    @Test
    @DisplayName("a rung for several places takes its share once for each of them")
    void aRangeCountsEachPlace() throws ConfigurateException {
        RewardLadder ladder =
                read("rewards = [ { from = 1, pot-share = 0.5 }, { from = 2, to = 11, pot-share = 0.1 } ]");

        assertThat(total(ladder, 11))
                .describedAs("ten places at a tenth each is the whole pot again, on top of the first place's half")
                .isLessThanOrEqualTo(1.0d + 1e-9);
        assertThat(problems).hasSize(1);
    }

    @Test
    @DisplayName("a winner's name is filled into a prize command only when an account could have it")
    void aStrangeNameNeverReachesTheConsole() {
        RewardLadder.Place first = new RewardLadder.Place(
                1, 1, List.of(), 0.0d, List.of("give {player} diamond 1", "say the contest is over"), List.of());

        assertThat(first.commandsFor("Alex_1")).containsExactly("give Alex_1 diamond 1", "say the contest is over");
        assertThat(first.commandsFor("a b")).containsExactly("say the contest is over");
    }
}
