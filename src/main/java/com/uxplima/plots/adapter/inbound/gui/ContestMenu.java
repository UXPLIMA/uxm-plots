package com.uxplima.plots.adapter.inbound.gui;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PhaseWords;
import com.uxplima.plots.adapter.outbound.ReadableLengths;
import com.uxplima.plots.application.JudgeEntry;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Every contest this server runs, which is {@code menus/contest.conf}.
 *
 * <p>Requirement eighty five names the windows a Bedrock player has to get as a form, and the contest is
 * on that list. It was chat: a header, a line per contest, and four more commands to learn before any of
 * it meant anything. A player on a phone read a wall of text and had no way to act on it.
 *
 * <p>What a tile says is what the contest allows it to say. <b>A theme kept back until building opens is
 * kept back here too</b>, and so is the standing of a contest that hides its builders, because a window
 * that told somebody what the chat refuses to tell them would be the way around the rule rather than a
 * second way to read it.
 *
 * <p>The phase is worked out from the clock on every draw rather than captured when the window opens. A
 * contest moves from taking entries to building while somebody is looking at it, and a tile that still
 * said "enter" would be a button that refuses.
 *
 * <p>Entering is not a button. It depends on the build somebody is standing in, and a button pressed from
 * wherever they happen to be would refuse almost everybody: the window closes and names the command, which
 * is the same number of steps and teaches them the one they will use next time.
 */
@NullMarked
public final class ContestMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "contest";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 6;

    /** The list a file lays the contests out in. */
    public static final String LIST = "plots:contests";

    private static final String ACTION_SCORES = "plots:contest-scores";
    private static final String ACTION_ENTER = "plots:contest-enter";

    private static final String CONDITION_ACCEPTING = "plots:contest-accepting";
    private static final String CONDITION_JUDGING = "plots:contest-judging";
    private static final String CONDITION_NONE = "plots:contest-none";

    private static final String PLACEHOLDER_NAME = "contest_name";
    private static final String PLACEHOLDER_ID = "contest_id";
    private static final String PLACEHOLDER_PHASE = "contest_phase";
    private static final String PLACEHOLDER_PHASE_WORD = "contest_phase_word";
    private static final String PLACEHOLDER_THEME = "contest_theme";
    private static final String PLACEHOLDER_FEE = "contest_fee";
    private static final String PLACEHOLDER_ROOM = "contest_room";
    private static final String PLACEHOLDER_LEFT = "contest_left";
    private static final String PLACEHOLDER_TIME_LEFT = "contest_time_left";
    private static final String PLACEHOLDER_STANDING = "contest_standing";

    /** What a player types to enter, as commands.conf names it, which the button that cannot stand anywhere tells them. */
    private final Supplier<String> enterCommand;

    private final Windows windows;
    private final Supplier<List<ContestSpec>> contests;
    private final Supplier<JudgeEntry> judging;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Clock clock;

    public ContestMenu(
            MenuBindings bindings,
            Windows windows,
            Supplier<List<ContestSpec>> contests,
            Supplier<JudgeEntry> judging,
            Messages messages,
            Scheduler scheduler,
            Clock clock,
            Supplier<String> enterCommand) {
        this.enterCommand = Objects.requireNonNull(enterCommand, "enterCommand");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.judging = Objects.requireNonNull(judging, "judging");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(LIST, context -> this.contests.get());
        bindings.action(ACTION_SCORES, this::standing);
        bindings.action(ACTION_ENTER, this::howToEnter);
        bindings.condition(
                CONDITION_ACCEPTING, (context, arguments) -> phaseOf(context).acceptsEntries());
        bindings.condition(CONDITION_JUDGING, (context, arguments) -> phaseOf(context) == ContestPhase.JUDGING);
        bindings.condition(
                CONDITION_NONE, (context, arguments) -> this.contests.get().isEmpty());
        bindings.placeholder(
                PLACEHOLDER_NAME,
                context -> contestOf(context).map(ContestSpec::name).orElse(""));
        bindings.placeholder(
                PLACEHOLDER_ID,
                context -> contestOf(context).map(ContestSpec::id).orElse(""));
        bindings.placeholder(PLACEHOLDER_PHASE, context -> phaseOf(context).id());
        bindings.placeholder(
                PLACEHOLDER_PHASE_WORD, context -> PhaseWords.of(phaseOf(context), messages, context.viewer()));
        bindings.placeholder(
                PLACEHOLDER_THEME,
                context -> contestOf(context)
                        .map(contest -> contest.themeAt(clock.instant()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_FEE,
                context -> contestOf(context)
                        .flatMap(ContestSpec::fee)
                        .map(Object::toString)
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_ROOM,
                context -> contestOf(context)
                        .map(contest -> contest.hasCapacity() ? String.valueOf(contest.room()) : "")
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_LEFT,
                context -> contestOf(context).map(this::minutesLeft).orElse(""));
        // The same, in the reader's units. contest_left stays whole minutes, for an operator's own line.
        bindings.placeholder(
                PLACEHOLDER_STANDING,
                context -> contestOf(context)
                        .map(contest -> com.uxplima.plots.adapter.outbound.ContestStanding.words(
                                contest, clock.instant(), messages, context.viewer()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_TIME_LEFT,
                context -> contestOf(context)
                        .map(contest -> ReadableLengths.of(
                                contest.schedule().phaseLeftAt(clock.instant()), messages, context.viewer()))
                        .orElse(""));
    }

    /** Show every contest. */
    public void open(Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        windows.open(viewer, MENU, null);
    }

    /**
     * How a contest stands, said in the chat because a standing is a list of names and numbers.
     *
     * <p>Hidden where the contest hides its builders, which is the same answer the command gives. A
     * window that showed it anyway would be the way around a rule rather than another way to read it: the
     * order of the list names the builders on a contest that is keeping them back.
     */
    private void standing(MenuActionContext context) {
        Optional<ContestSpec> contest = contestOf(context.context());
        Player viewer = context.viewer();
        viewer.closeInventory();
        if (contest.isEmpty()) {
            return;
        }
        ContestSpec which = contest.get();
        scheduler.async(() -> {
            messages.send(viewer, Keys.CONTEST_STANDING_HEADER);
            if (!which.namesTheBuilderAt(clock.instant())) {
                messages.send(viewer, Keys.CONTEST_STANDING_HIDDEN);
                return;
            }
            int place = 1;
            for (JudgeEntry.Scored scored : judging.get().standing(which)) {
                messages.send(
                        viewer,
                        Keys.CONTEST_STANDING_LINE,
                        Text.placeholder("place", String.valueOf(place++)),
                        Text.placeholder("who", scored.entry().plot().toString()),
                        Text.placeholder(
                                "score",
                                String.format(
                                        java.util.Locale.ROOT,
                                        "%.2f",
                                        scored.score().rankedBy(which.judging()))),
                        Text.placeholder("votes", String.valueOf(scored.score().votes())));
            }
        });
    }

    /** Close the window and say what to type, because entering depends on where they stand. */
    private void howToEnter(MenuActionContext context) {
        Optional<ContestSpec> contest = contestOf(context.context());
        Player viewer = context.viewer();
        viewer.closeInventory();
        contest.ifPresent(which -> messages.send(
                viewer,
                Keys.CONTEST_CARD_HOW_TO_ENTER,
                Text.placeholder("command", enterCommand.get() + " " + which.id())));
    }

    /** How long this phase has left, in whole minutes, or nothing when it is over. */
    private String minutesLeft(ContestSpec contest) {
        Instant now = clock.instant();
        Optional<Instant> ends = contest.schedule().phaseEndsAt(now);
        return ends.map(at ->
                        String.valueOf(Math.max(0L, Duration.between(now, at).toMinutes())))
                .orElse("");
    }

    private ContestPhase phaseOf(MenuContext context) {
        return contestOf(context)
                .map(contest -> contest.phaseAt(clock.instant()))
                .orElse(ContestPhase.CLOSED);
    }

    private static Optional<ContestSpec> contestOf(MenuContext context) {
        return context.entry().filter(ContestSpec.class::isInstance).map(ContestSpec.class::cast);
    }
}
