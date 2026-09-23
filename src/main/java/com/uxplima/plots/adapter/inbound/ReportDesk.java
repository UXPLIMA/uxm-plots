package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.Reports;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.report.Report;
import com.uxplima.plots.domain.report.ReportState;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Deciding a report, wherever somebody decided it from.
 *
 * <p>There are two ways in now: a command for whoever has the plot's name in front of them, and a window
 * for whoever is working through the queue. <b>Deciding is four things and not one</b>: the decision is
 * written, the person who made it is told, a channel is told, and a reporter who was right is paid. Written
 * twice, the pair drift, and what drifts is whichever half somebody forgot on the day: a queue that pays
 * and does not announce, or a command that announces and does not pay.
 *
 * <p>Reading the queue is here too, so the window and the command see the same list in the same order.
 */
@NullMarked
public final class ReportDesk {

    private final Supplier<Reports> reports;
    private final Consumer<UUID> payTheReporter;
    private final Consumer<Map<String, String>> announcing;
    private final Messages messages;

    public ReportDesk(
            Supplier<Reports> reports,
            Consumer<UUID> payTheReporter,
            Consumer<Map<String, String>> announcing,
            Messages messages) {
        this.reports = Objects.requireNonNull(reports, "reports");
        this.payTheReporter = Objects.requireNonNull(payTheReporter, "payTheReporter");
        this.announcing = Objects.requireNonNull(announcing, "announcing");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    /** Everything still waiting, oldest first, which is the order somebody works through it. */
    public List<Report> open() {
        return reports.get().open();
    }

    /**
     * Decide the oldest open report on a plot.
     *
     * <p>The oldest rather than one named by its moment, because a member of staff standing in a build
     * looking at what is wrong with it does not have a timestamp in front of them. Two people who reported
     * the same plot are two reports, and the queue shows the second the moment the first is decided.
     */
    public void decideOldestOn(Player staff, PlotId plot, ReportState decision) {
        Optional<Report> oldest =
                open().stream().filter(report -> report.plot().equals(plot)).findFirst();
        if (oldest.isEmpty()) {
            messages.send(staff, Keys.ADMIN_REPORT_NO_SUCH);
            return;
        }
        decide(staff, oldest.get(), decision);
    }

    /**
     * The decision in the reader's language. The announcement keeps the raw word, because that one is a token
     * in an operator's own line; the member of staff read "Marked as valid" in every language.
     */
    private String wordFor(Player staff, ReportState decision) {
        Keys word =
                switch (decision) {
                    case VALID -> Keys.ADMIN_REPORT_WORD_VALID;
                    case CLEANED -> Keys.ADMIN_REPORT_WORD_CLEANED;
                    default -> Keys.ADMIN_REPORT_WORD_UNFOUNDED;
                };
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(staff, word));
    }

    /** Decide one report, which is what a window clicks on. */
    public void decide(Player staff, Report report, ReportState decision) {
        Objects.requireNonNull(staff, "staff");
        Objects.requireNonNull(report, "report");
        Objects.requireNonNull(decision, "decision");

        Reports.Outcome outcome =
                reports.get().decide(staff.getUniqueId(), report.plot(), report.reporter(), report.filedAt(), decision);
        switch (outcome) {
            case Reports.Outcome.Decided decided -> {
                messages.send(staff, Keys.ADMIN_REPORT_DECIDED, Text.placeholder("decision", wordFor(staff, decision)));
                announcing.accept(Map.of(
                        "plot", report.plot().toString(),
                        "decision", decision.id(),
                        "staff", staff.getName()));
                if (decided.paysTheReporter()) {
                    payTheReporter.accept(decided.report().reporter());
                }
            }
            case Reports.Outcome.AlreadyDecided already -> messages.send(staff, Keys.ADMIN_REPORT_ALREADY_DECIDED);
            case Reports.Outcome.YourOwnReport mine -> messages.send(staff, Keys.ADMIN_REPORT_YOUR_OWN);
            default -> messages.send(staff, Keys.ADMIN_REPORT_NO_SUCH);
        }
    }
}
