package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.adapter.inbound.ReportDesk;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ClickKind;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * A report is chosen with a click and decided with a button, and a button with nothing chosen decides nothing.
 *
 * <p>The three decision buttons stood under the list from the start and asked for "the report you are looking at".
 * Nothing chose one: a button outside the list has no row, so each of them threw "menu has no entry" on a real
 * server and no report was ever decided from the window. Found by a bot pressing every button of it.
 */
final class StaffMenuTest {

    private final MenuBindings bindings = new MenuBindings();
    private final ReportDesk desk = Mockito.mock(ReportDesk.class);

    private PlayerMock staff;
    private Report report;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        staff = server.addPlayer();
        PlayerMock reporter = server.addPlayer("Reporter");
        report = Report.filed(
                PlotId.of("creative", 1, 2),
                reporter.getUniqueId(),
                NoteText.of("griefed the wall", 64, List.of()),
                Instant.EPOCH);
        Mockito.when(desk.open()).thenReturn(List.of(report));
        new StaffMenu(
                bindings,
                Mockito.mock(Windows.class),
                desk,
                Mockito.mock(PlotTravel.class),
                new DirectScheduler(),
                who -> "Reporter",
                Clock.systemUTC(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a decision with nothing chosen says to choose one, and decides nothing")
    void nothingChosenDecidesNothing() {
        press("plots:report-valid", null);

        assertThat(read()).singleElement().asString().contains("Click a report in the list first");
        Mockito.verify(desk, Mockito.never()).decide(Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("the chosen report is the one decided, once, and the buttons name it until then")
    void theChosenReportIsDecided() {
        assertThat(chosenLine()).contains("none yet");

        press("plots:report-choose", report);
        assertThat(chosenLine()).contains("creative:1;2").contains("Reporter");

        press("plots:report-cleaned", null);
        press("plots:report-cleaned", null);

        Mockito.verify(desk).decide(staff, report, ReportState.CLEANED);
        assertThat(read())
                .describedAs("the second click has nothing chosen, so it decides nothing twice")
                .singleElement()
                .asString()
                .contains("Click a report in the list first");
    }

    private void press(String action, @Nullable Report entry) {
        MenuContext context = MenuContext.of(staff, null, 0);
        bindings.action(action)
                .orElseThrow()
                .accept(new MenuActionContext(
                        entry == null ? context : context.withEntry(entry), staff, ClickKind.LEFT, Map.of()));
    }

    private String chosenLine() {
        return bindings.placeholder("report_chosen").orElseThrow().apply(MenuContext.of(staff, null, 0));
    }

    private List<String> read() {
        List<String> lines = new ArrayList<>();
        for (String line = staff.nextMessage(); line != null; line = staff.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
