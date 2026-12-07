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

/**
 * What this plugin says on a scoreboard, a tab list, a hologram or a chat format.
 *
 * <p>A plain provider: uxmLib owns the expansion and touches PlaceholderAPI only when that plugin is on the
 * server, so nothing here is loaded early and nothing here is guarded by the caller.
 *
 * <p>Everything about a plot is answered from {@link PlotWords}, which is the same vocabulary the windows
 * write. {@code plot_rating} on the panel and {@code %uxmplots_plot_rating%} on a scoreboard are one answer,
 * and that is deliberate: two answers to one question is a number a player reads twice and reports once.
 *
 * <p>Where the player is standing comes from the presence tracker rather than from their location. A
 * scoreboard asks several times a second per player, from whatever thread it is on, and reading a location
 * across regions throws on Folia. The tracker is a map that a move event already keeps.
 *
 * <table>
 *   <caption>The placeholders</caption>
 *   <tr><td>{@code %uxmplots_plot_id%}</td><td>where the plot is, such as creative:-3;5</td></tr>
 *   <tr><td>{@code %uxmplots_plot_world%}</td><td>the world it is in</td></tr>
 *   <tr><td>{@code %uxmplots_plot_owner%}</td><td>who owns it, or empty on a free plot</td></tr>
 *   <tr><td>{@code %uxmplots_plot_name%}</td><td>what the owner called it, or empty</td></tr>
 *   <tr><td>{@code %uxmplots_plot_title%}</td><td>its name, or its owner's when it has none</td></tr>
 *   <tr><td>{@code %uxmplots_plot_members%}</td><td>how many players are trusted on it</td></tr>
 *   <tr><td>{@code %uxmplots_plot_banned%}</td><td>how many are banned from it</td></tr>
 *   <tr><td>{@code %uxmplots_plot_rating%}</td><td>the average out of five, or empty when unrated</td></tr>
 *   <tr><td>{@code %uxmplots_plot_votes%}</td><td>how many people have rated it</td></tr>
 *   <tr><td>{@code %uxmplots_plot_visits%}</td><td>how many different people have been there</td></tr>
 *   <tr><td>{@code %uxmplots_plot_tags%}</td><td>the words it wears, separated by commas</td></tr>
 *   <tr><td>{@code %uxmplots_plot_age_days%}</td><td>how many days ago it was claimed</td></tr>
 *   <tr><td>{@code %uxmplots_plot_level%}</td><td>how far the plot has climbed</td></tr>
 *   <tr><td>{@code %uxmplots_plot_level_points%}</td><td>what it has earned altogether</td></tr>
 *   <tr><td>{@code %uxmplots_plot_level_next%}</td><td>points to the next level, or empty at the top</td></tr>
 *   <tr><td>{@code %uxmplots_plot_tips%}</td><td>what it has been tipped, in every money anybody has
 *       tipped it in, or empty when nobody has</td></tr>
 *   <tr><td>{@code %uxmplots_plot_honours%}</td><td>how many contests it has taken an honoured place in,
 *       or empty when none</td></tr>
 *   <tr><td>{@code %uxmplots_plot_honours_best%}</td><td>the best place it has taken, or empty when
 *       none</td></tr>
 *   <tr><td>{@code %uxmplots_plot_note_author%}</td><td>who wrote the guestbook note its owner pinned, or
 *       empty when none is pinned</td></tr>
 *   <tr><td>{@code %uxmplots_plot_note%}</td><td>the guestbook note its owner pinned, or empty when none
 *       is pinned</td></tr>
 *   <tr><td>{@code %uxmplots_contest_name%}</td><td>the running contest, which is the one building, locked or
 *       being judged, and of several the first by id; empty between contests</td></tr>
 *   <tr><td>{@code %uxmplots_contest_id%}</td><td>its id, as its file is called</td></tr>
 *   <tr><td>{@code %uxmplots_contest_phase%}</td><td>the phase it is in, as its id</td></tr>
 *   <tr><td>{@code %uxmplots_contest_phase_word%}</td><td>the same, in the reader's language</td></tr>
 *   <tr><td>{@code %uxmplots_contest_left%}</td><td>whole minutes until that phase ends</td></tr>
 *   <tr><td>{@code %uxmplots_contest_time_left%}</td><td>the same, written out in the reader's language</td></tr>
 *   <tr><td>{@code %uxmplots_contest_entered%}</td><td>true when this player has entered it</td></tr>
 *   <tr><td>{@code %uxmplots_contest_entries%}</td><td>how many entries it holds</td></tr>
 *   <tr><td>{@code %uxmplots_contest_<id>_<field>%}</td><td>any of those eight, for the contest of that id
 *       rather than the running one</td></tr>
 *   <tr><td>{@code %uxmplots_owned%}</td><td>how many plots this player holds anywhere</td></tr>
 *   <tr><td>{@code %uxmplots_owned_here%}</td><td>how many they hold in the world they are standing in</td></tr>
 *   <tr><td>{@code %uxmplots_limit%}</td><td>how many they may hold anywhere, or empty when uncapped</td></tr>
 *   <tr><td>{@code %uxmplots_in_plot%}</td><td>{@code true} or {@code false}</td></tr>
 *   <tr><td>{@code %uxmplots_is_owner%}</td><td>whether they own the plot they are standing in</td></tr>
 * </table>
 *
 * <p>The boards are read by place rather than by name, so they are one shape rather than fifty rows:
 *
 * <table>
 *   <caption>The board placeholders</caption>
 *   <tr><td>{@code %uxmplots_board_<board>_<place>_name%}</td><td>what that line is called</td></tr>
 *   <tr><td>{@code %uxmplots_board_<board>_<place>_value%}</td><td>what it scored</td></tr>
 *   <tr><td>{@code %uxmplots_board_<board>_<place>_plot%}</td><td>where the plot is</td></tr>
 * </table>
 *
 * <p>{@code <board>} is rating, trending, visits, tips, level or honours, and {@code <place>} counts from one. A
 * place further down a board than there are plots reads as nothing, so a scoreboard written for ten lines
 * on a server with three simply shows three.
 */
public final class PlotPlaceholders implements PlaceholderProvider {

    /** The namespace an operator writes: {@code %uxmplots_...%}. */
    public static final String IDENTIFIER = "uxmplots";

    /** The names that are about the player rather than about a plot. */
    public static final List<String> ABOUT_THE_PLAYER = List.of("owned", "owned_here", "limit", "in_plot", "is_owner");

    private static final String NOTHING = "";

    /** What a board placeholder starts with: {@code board_rating_1_name}. */
    private static final String BOARD = "board_";

    /** What a contest placeholder starts with: {@code contest_phase}, or {@code contest_autumn_phase}. */
    private static final String CONTEST = "contest_";

    /** How a board placeholder is cut into its three parts. */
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
            // Null, not an empty string: PlaceholderAPI leaves an unknown placeholder in the text as it was
            // written, which is how an operator finds their own typo.
            default -> null;
        };
    }

    /**
     * One line of one board: {@code rating_1_name}.
     *
     * <p>A map read and nothing else. This is asked several times a second per player by every scoreboard
     * on the server, so it reads the snapshot the timer built and never builds one: a board sorted here
     * would be sorted once per line of every scoreboard.
     *
     * <p>Anything it cannot read is empty rather than null. A place further down a board than there are
     * plots is a scoreboard written for ten lines on a server with three, and showing three is right.
     */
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

    /**
     * How many plots this player may hold anywhere.
     *
     * <p>Empty rather than a number when there is no cap. A scoreboard reading "3 of 0" is worse than one
     * reading "3", and zero is what an uncapped limit is written as everywhere else in this plugin.
     */
    private String limitOf(UUID player) {
        int allowed = limits.everywhere(player);
        return allowed > 0 ? String.valueOf(allowed) : NOTHING;
    }
}
