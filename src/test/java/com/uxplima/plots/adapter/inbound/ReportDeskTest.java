package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.application.Reports;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * A decision is read back in the reader's language, and announced with the word an operator's line expects.
 *
 * <p>"Marked as valid" reached every member of staff in English: the reply carried the decision's raw id.
 */
final class ReportDeskTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private final Reports reports = Mockito.mock(Reports.class);
    private final List<Map<String, String>> announced = new ArrayList<>();

    private PlayerMock staff;
    private ReportDesk desk;
    private Report report;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        staff = server.addPlayer();
        report = Report.filed(
                PlotId.of("creative", 0, 0),
                server.addPlayer().getUniqueId(),
                NoteText.of("a hole in the wall", 64, List.of()),
                Instant.EPOCH);
        Mockito.when(reports.decide(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(new Reports.Outcome.Decided(report, false));
        desk = new ReportDesk(
                () -> reports,
                reporter -> {},
                announced::add,
                new Messages(
                        MessageCatalogLoader.fromNodes(
                                Map.of(
                                        TURKISH,
                                        HoconConfigurationLoader.builder()
                                                .path(Path.of(
                                                        "src", "main", "resources", "messages", "messages_tr.conf"))
                                                .build()
                                                .load()),
                                TURKISH),
                        LocaleSource.ofDefault(TURKISH)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the member of staff reads the decision in their language, and the announcement keeps the raw word")
    void theDecisionIsInWords() {
        desk.decide(staff, report, ReportState.VALID);

        assertThat(staff.nextMessage()).contains("geçerli").doesNotContain("valid");
        assertThat(announced).singleElement().satisfies(line -> assertThat(line).containsEntry("decision", "valid"));
    }
}
