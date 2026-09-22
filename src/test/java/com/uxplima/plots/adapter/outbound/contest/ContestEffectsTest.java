package com.uxplima.plots.adapter.outbound.contest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.uxplima.plots.domain.contest.ContestPhase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * What a contest says to a server when it moves on.
 *
 * <p>Requirement forty eight puts the effect lists in the contest's own file, and the cases worth writing
 * are the ones an operator produces on a live server: a phase they misspelt, a list they emptied to turn
 * something off, and a block they have not written at all.
 */
final class ContestEffectsTest {

    private final List<String> problems = new ArrayList<>();

    private static ConfigurationNode read(String body) throws ConfigurateException {
        return HoconConfigurationLoader.builder().buildAndLoadString(body);
    }

    @Test
    @DisplayName("one list per phase, in the order the operator wrote them")
    void onelistPerPhase() throws ConfigurateException {
        ContestEffects fanfare = ContestEffects.read(read("""
                        effects {
                          building = ["[message] open", "[sound] X 1.0 1.0"]
                          judging = ["[message] judging"]
                        }
                        """), "example.conf", problems::add);

        assertThat(problems).isEmpty();
        assertThat(fanfare.on(ContestPhase.BUILDING)).containsExactly("[message] open", "[sound] X 1.0 1.0");
        assertThat(fanfare.on(ContestPhase.JUDGING)).containsExactly("[message] judging");
        assertThat(fanfare.on(ContestPhase.CLOSED))
                .describedAs("a phase nobody wrote says nothing, which is how an operator turns one off")
                .isEmpty();
        assertThat(fanfare.saysAnything()).isTrue();
    }

    @Test
    @DisplayName("a phase we do not know costs that list and says which file it is in")
    void abadPhaseCostsOneList() throws ConfigurateException {
        ContestEffects fanfare = ContestEffects.read(read("""
                        effects {
                          opening = ["[message] open"]
                          judging = ["[message] judging"]
                        }
                        """), "example.conf", problems::add);

        // One misspelt key must never cost a server a contest. The rest of the block still runs and the
        // operator is told which word it was.
        assertThat(fanfare.on(ContestPhase.JUDGING)).isNotEmpty();
        assertThat(problems).anyMatch(said -> said.contains("example.conf") && said.contains("opening"));
    }

    @Test
    @DisplayName("a file with no effects block says nothing, which is every contest until somebody writes one")
    void noblockIsSilence() throws ConfigurateException {
        ContestEffects fanfare = ContestEffects.read(read("name = \"Build off\"\n"), "example.conf", problems::add);

        assertThat(problems).isEmpty();
        assertThat(fanfare.saysAnything()).isFalse();
        for (ContestPhase phase : ContestPhase.values()) {
            assertThat(fanfare.on(phase)).isEmpty();
        }
    }

    @Test
    @DisplayName("an empty list is the same as no list, so turning one off is deleting its lines")
    void anemptyListIsOff() throws ConfigurateException {
        ContestEffects fanfare =
                ContestEffects.read(read("effects { building = [] }\n"), "example.conf", problems::add);

        assertThat(problems).isEmpty();
        assertThat(fanfare.saysAnything())
                .describedAs("a block holding nothing but empty lists is a contest that says nothing")
                .isFalse();
    }
}
