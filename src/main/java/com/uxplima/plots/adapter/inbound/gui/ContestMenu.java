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

@NullMarked
public final class ContestMenu {

    public static final String MENU = "contest";

    public static final int ROWS = 6;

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

    public void open(Player viewer) {
        Objects.requireNonNull(viewer, "viewer");
        windows.open(viewer, MENU, null);
    }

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

    private void howToEnter(MenuActionContext context) {
        Optional<ContestSpec> contest = contestOf(context.context());
        Player viewer = context.viewer();
        viewer.closeInventory();
        contest.ifPresent(which -> messages.send(
                viewer,
                Keys.CONTEST_CARD_HOW_TO_ENTER,
                Text.placeholder("command", enterCommand.get() + " " + which.id())));
    }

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
