package com.uxplima.plots.adapter.outbound;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.OfflinePlayer;

import com.uxplima.plots.adapter.inbound.Standing;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.uxmlib.hook.placeholder.PlaceholderProvider;
import org.jspecify.annotations.Nullable;

public final class PlotPlaceholders implements PlaceholderProvider {

    public static final String IDENTIFIER = "uxmplots";

    public static final List<String> ABOUT_THE_PLAYER = List.of("owned", "owned_here", "limit", "in_plot", "is_owner");

    private static final String NOTHING = "";

    private static final String BOARD = "board_";

    private static final String CONTEST = "contest_";

    private static final java.util.regex.Pattern PARTS = java.util.regex.Pattern.compile("_");

    private final PlotWords words;
    private final Standing standing;
    private final PlotRepository plots;
    private final PlotLimits limits;
    private final Leaderboards boards;
    private final ContestWords contests;

    public PlotPlaceholders(
            PlotWords words,
            Standing standing,
            PlotRepository plots,
            PlotLimits limits,
            Leaderboards boards,
            ContestWords contests) {
        this.words = Objects.requireNonNull(words, "words");
        this.standing = Objects.requireNonNull(standing, "standing");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.boards = Objects.requireNonNull(boards, "boards");
        this.contests = Objects.requireNonNull(contests, "contests");
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, String parameter) {
        if (player == null) {
            return null;
        }
        String name = parameter.toLowerCase(Locale.ROOT);
        UUID who = player.getUniqueId();
        Optional<PlotId> here = standing.at(who);

        if (words.names().contains(name)) {
            return here.map(plot -> words.of(plot, name)).orElse(NOTHING);
        }
        if (name.startsWith(BOARD)) {
            return board(name.substring(BOARD.length()));
        }
        if (name.startsWith(CONTEST)) {
            return contests.answer(who, name.substring(CONTEST.length()));
        }
        return switch (name) {
            case "owned" -> String.valueOf(plots.countEverywhere(who));
            case "owned_here" ->
                here.map(plot -> String.valueOf(plots.countIn(who, plot.world())))
                        .orElse(NOTHING);
            case "limit" -> limitOf(who);
            case "in_plot" -> String.valueOf(here.isPresent());
            case "is_owner" ->
                String.valueOf(
                        here.flatMap(plots::find).map(plot -> plot.isOwner(who)).orElse(false));
            default -> null;
        };
    }

    private String board(String asked) {
        List<String> parts = PARTS.splitAsStream(asked).toList();
        if (parts.size() < 3) {
            return NOTHING;
        }
        Optional<BoardKind> kind = BoardKind.parse(parts.get(0));
        if (kind.isEmpty()) {
            return NOTHING;
        }
        int place;
        try {
            place = Integer.parseInt(parts.get(1));
        } catch (NumberFormatException notAPlace) {
            return NOTHING;
        }
        return boards.at(kind.get(), place)
                .map(row -> switch (parts.get(2)) {
                    case "name" -> row.name();
                    case "value" -> row.value();
                    case "plot" -> row.plot().toString();
                    default -> NOTHING;
                })
                .orElse(NOTHING);
    }

    private String limitOf(UUID player) {
        int allowed = limits.everywhere(player);
        return allowed > 0 ? String.valueOf(allowed) : NOTHING;
    }
}
