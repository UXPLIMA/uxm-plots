package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotsByName {

    private final PlotRepository plots;
    private final Messages messages;

    public PlotsByName(PlotRepository plots, Messages messages) {
        this.plots = Objects.requireNonNull(plots, "plots");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    public Optional<PlotId> of(Player who, String written) {
        return of(who, written, Keys.PLOT_UNKNOWN_PLOT);
    }

    public Optional<PlotId> of(Player who, String written, Keys unknown) {
        Objects.requireNonNull(who, "who");
        Objects.requireNonNull(written, "written");
        Objects.requireNonNull(unknown, "unknown");

        Optional<PlotId> parsed = PlotId.parse(written);
        if (parsed.isPresent()) {
            return parsed;
        }
        List<Plot> named = plots.named(written);
        if (named.isEmpty()) {
            messages.send(who, unknown, Text.placeholder("input", written));
            return Optional.empty();
        }
        if (named.size() > 1) {
            messages.send(
                    who,
                    Keys.PLOT_SEVERAL_NAMED,
                    Text.placeholder("input", written),
                    Text.placeholder("plots", idsOf(named)));
            return Optional.empty();
        }
        return Optional.of(named.get(0).id());
    }

    private static String idsOf(List<Plot> named) {
        return named.stream()
                .map(plot -> plot.id().toString())
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }
}
