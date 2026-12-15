package com.uxplima.plots.adapter.inbound.gui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PhaseWords;
import com.uxplima.plots.application.JudgeEntry;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ScorecardMenu {

    public static final String MENU = "scorecard";

    public static final int ROWS = 3;

    public static final String LIST = "plots:scorecard";

    private static final String ACTION_UP = "plots:card-up";
    private static final String ACTION_DOWN = "plots:card-down";
    private static final String ACTION_SEND = "plots:card-send";
    private static final String ACTION_NEXT = "plots:card-next";

    private static final String CONDITION_BY_CATEGORY = "plots:card-by-category";

    private static final String PLACEHOLDER_CATEGORY = "card_category";
    private static final String PLACEHOLDER_STARS = "card_stars";
    private static final String PLACEHOLDER_CONTEST = "card_contest";

    private static final int OPENS_AT = 3;

    public record Row(String category) {

        public Row {
            Objects.requireNonNull(category, "category");
        }
    }

    public record Card(ContestSpec contest, PlotId plot) {

        public Card {
            Objects.requireNonNull(contest, "contest");
            Objects.requireNonNull(plot, "plot");
        }
    }

    private final Windows windows;
    private final java.util.function.Supplier<JudgeEntry> judging;
    private final Messages messages;
    private final Scheduler scheduler;

    private final Map<UUID, Map<String, Stars>> drafts = new ConcurrentHashMap<>();

    private final java.util.function.Supplier<String> tourCommand;

    private final java.util.function.Consumer<Player> paid;

    private final Map<UUID, Card> open = new ConcurrentHashMap<>();

    public ScorecardMenu(
            MenuBindings bindings,
            Windows windows,
            java.util.function.Supplier<JudgeEntry> judging,
            Messages messages,
            Scheduler scheduler,
            java.util.function.Supplier<String> tourCommand,
            java.util.function.Consumer<Player> paid) {
        this.paid = Objects.requireNonNull(paid, "paid");
        this.tourCommand = Objects.requireNonNull(tourCommand, "tourCommand");
        this.windows = Objects.requireNonNull(windows, "windows");
        this.judging = Objects.requireNonNull(judging, "judging");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        Objects.requireNonNull(bindings, "bindings");

        bindings.list(LIST, this::rowsOf);
        bindings.action(ACTION_UP, context -> move(context, 1));
        bindings.action(ACTION_DOWN, context -> move(context, -1));
        bindings.action(ACTION_SEND, this::send);
        bindings.action(ACTION_NEXT, this::next);
        bindings.condition(CONDITION_BY_CATEGORY, (context, arguments) -> byCategory(context));
        bindings.placeholder(
                PLACEHOLDER_CATEGORY,
                context -> rowOf(context)
                        .map(row -> com.uxplima.plots.adapter.outbound.CategoryWords.of(
                                row.category(), messages, context.viewer()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_STARS,
                context -> rowOf(context)
                        .map(row -> String.valueOf(starsOf(context, row).value()))
                        .orElse(""));
        bindings.placeholder(
                PLACEHOLDER_CONTEST,
                context -> cardOf(context).map(card -> card.contest().name()).orElse(""));
    }

    public void open(Player viewer, ContestSpec contest, PlotId plot) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(contest, "contest");
        Objects.requireNonNull(plot, "plot");
        UUID who = viewer.getUniqueId();
        scheduler.async(() -> {
            Map<String, Stars> before = seeded(contest, plot, who);
            scheduler.entity(viewer, () -> {
                drafts.put(who, before);
                open.put(who, new Card(contest, plot));
                windows.open(viewer, MENU, new Card(contest, plot));
            });
        });
    }

    public void forget(UUID viewer) {
        Objects.requireNonNull(viewer, "viewer");
        drafts.remove(viewer);
        open.remove(viewer);
    }

    public int count() {
        return drafts.size();
    }

    private Map<String, Stars> seeded(ContestSpec contest, PlotId plot, UUID voter) {
        Optional<ContestVote> before = judging.get().voteOf(contest, plot, voter);
        Map<String, Stars> draft = new LinkedHashMap<>();
        for (String category : judging.get().scoredBy(voter, contest)) {
            Stars had = before.map(vote -> vote.scores().get(category)).orElse(null);
            draft.put(category, had == null ? new Stars(OPENS_AT) : had);
        }
        return draft;
    }

    private List<Row> rowsOf(MenuContext context) {
        if (cardOf(context).isEmpty()) {
            return List.of();
        }
        Map<String, Stars> draft = drafts.getOrDefault(context.viewer().getUniqueId(), Map.of());
        List<Row> rows = new ArrayList<>();
        for (String category : draft.keySet()) {
            rows.add(new Row(category));
        }
        return List.copyOf(rows);
    }

    private boolean byCategory(MenuContext context) {
        Map<String, Stars> draft = drafts.get(context.viewer().getUniqueId());
        return cardOf(context).isPresent()
                && draft != null
                && !draft.isEmpty()
                && !draft.containsKey(ContestVote.OVERALL);
    }

    private Stars starsOf(MenuContext context, Row row) {
        Map<String, Stars> draft = drafts.getOrDefault(context.viewer().getUniqueId(), Map.of());
        Stars at = draft.get(row.category());
        return at == null ? new Stars(OPENS_AT) : at;
    }

    private void move(MenuActionContext context, int by) {
        Row row = context.entry(Row.class);
        UUID who = context.viewer().getUniqueId();
        drafts.computeIfPresent(who, (viewer, draft) -> {
            Map<String, Stars> moved = new LinkedHashMap<>(draft);
            int at = moved.getOrDefault(row.category(), new Stars(OPENS_AT)).value();
            moved.put(row.category(), new Stars(Math.clamp(at + by, Stars.LOWEST, Stars.HIGHEST)));
            return moved;
        });
        context.control().refresh();
    }

    private void send(MenuActionContext context) {
        Player viewer = context.viewer();
        Card card = open.get(viewer.getUniqueId());
        Map<String, Stars> draft = drafts.get(viewer.getUniqueId());
        if (card == null || draft == null) {
            viewer.closeInventory();
            return;
        }
        Map<String, Stars> sending = Map.copyOf(draft);
        viewer.closeInventory();
        scheduler.async(() -> replied(
                viewer, judging.get().judge(viewer.getUniqueId(), card.contest(), card.plot(), sending), sending));
    }

    private static String starsGiven(Map<String, Stars> given) {
        double average =
                given.values().stream().mapToInt(Stars::value).average().orElse(0.0d);
        return average == Math.rint(average)
                ? String.valueOf((int) average)
                : String.valueOf(Math.round(average * 10.0d) / 10.0d);
    }

    private void next(MenuActionContext context) {
        Player viewer = context.viewer();
        Card card = open.get(viewer.getUniqueId());
        viewer.closeInventory();
        if (card == null) {
            return;
        }
        messages.send(
                viewer,
                Keys.CONTEST_CARD_NEXT,
                Text.placeholder(
                        "command", tourCommand.get() + " " + card.contest().id()));
    }

    private void replied(Player viewer, JudgeEntry.Outcome outcome, Map<String, Stars> given) {
        switch (outcome) {
            case JudgeEntry.Outcome.Judged judged -> {
                messages.send(
                        viewer,
                        judged.changed() ? Keys.CONTEST_JUDGE_CHANGED : Keys.CONTEST_JUDGED,
                        Text.placeholder("stars", starsGiven(given)));
                if (!judged.changed()) {
                    paid.accept(viewer);
                }
            }
            case JudgeEntry.Outcome.NotJudging phase ->
                messages.send(
                        viewer,
                        Keys.CONTEST_NOT_JUDGING,
                        Text.placeholder("phase", PhaseWords.of(phase.phase(), messages, viewer)));
            case JudgeEntry.Outcome.TheirOwn own -> messages.send(viewer, Keys.CONTEST_YOUR_OWN);
            case JudgeEntry.Outcome.LookLonger longer ->
                messages.send(
                        viewer,
                        Keys.CONTEST_LOOK_LONGER,
                        Text.placeholder(
                                "needed", String.valueOf(longer.needed().toSeconds())),
                        Text.placeholder("stood", String.valueOf(longer.stood().toSeconds())));
            case JudgeEntry.Outcome.NoSuchEntry none -> messages.send(viewer, Keys.CONTEST_NO_SUCH_ENTRY);
            case JudgeEntry.Outcome.WrongCategories wrong ->
                messages.send(
                        viewer,
                        Keys.CONTEST_WRONG_CATEGORIES,
                        Text.placeholder("categories", String.join(", ", wrong.wanted())));
            case JudgeEntry.Outcome.NotAJudge judge -> messages.send(viewer, Keys.CONTEST_NOT_A_JUDGE);
            case JudgeEntry.Outcome.OnlyAJuryVotes juryOnly -> messages.send(viewer, Keys.CONTEST_JURY_ONLY);
        }
    }

    private static Optional<Card> cardOf(MenuContext context) {
        return context.subjectRaw().filter(Card.class::isInstance).map(Card.class::cast);
    }

    private static Optional<Row> rowOf(MenuContext context) {
        return context.entry().filter(Row.class::isInstance).map(Row.class::cast);
    }
}
