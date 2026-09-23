package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * A command that takes a plot takes its id or its name, and never guesses between two.
 *
 * <p>Requirement seven: a name sits on top of the id and every command takes either. An id is arithmetic and needs
 * no store; a name is looked up. A name nobody gave is said as unknown, and a name two owners both chose is said
 * with both ids, so the player can pick one rather than be sent to whichever came first.
 */
final class PlotsByNameTest {

    private static final PlotId LIGHTHOUSE = PlotId.of("creative", 2, -1);

    private final PlotRepository plots = Mockito.mock(PlotRepository.class);

    private PlayerMock asking;
    private PlotsByName byName;

    @BeforeEach
    void setUp() {
        asking = MockBukkit.mock().addPlayer();
        Mockito.when(plots.named(Mockito.anyString())).thenReturn(List.of());
        byName = new PlotsByName(
                plots,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an id is read as it is written, without asking the store")
    void anIdIsArithmetic() {
        assertThat(byName.of(asking, "creative:2;-1")).contains(LIGHTHOUSE);
        Mockito.verify(plots, Mockito.never()).named(Mockito.anyString());
    }

    @Test
    @DisplayName("a name one plot wears is that plot")
    void aNameIsThePlot() {
        Mockito.when(plots.named("Lighthouse")).thenReturn(List.of(named(LIGHTHOUSE, "Lighthouse")));

        assertThat(byName.of(asking, "Lighthouse")).contains(LIGHTHOUSE);
    }

    @Test
    @DisplayName("a name nobody gave is said as unknown, and goes nowhere")
    void anUnknownName() {
        assertThat(byName.of(asking, "Atlantis")).isEmpty();
        assertThat(said()).anyMatch(line -> line.contains("Atlantis"));
    }

    @Test
    @DisplayName("a name two plots wear is said with both ids, and goes to neither")
    void aSharedName() {
        PlotId other = PlotId.of("survival", 0, 4);
        Mockito.when(plots.named("Home")).thenReturn(List.of(named(LIGHTHOUSE, "Home"), named(other, "Home")));

        assertThat(byName.of(asking, "Home")).isEmpty();
        assertThat(said()).anyMatch(line -> line.contains("creative:2;-1") && line.contains("survival:0;4"));
    }

    private static Plot named(PlotId id, String name) {
        return Plot.claimedBy(id, UUID.randomUUID(), Instant.EPOCH).renamedTo(PlotName.of(name, 32));
    }

    private List<String> said() {
        List<String> lines = new ArrayList<>();
        for (String line = asking.nextMessage(); line != null; line = asking.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
