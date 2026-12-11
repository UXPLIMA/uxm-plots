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

/**
 * The card somebody scores a contest entry on, which is {@code menus/scorecard.conf}.
 *
 * <p>Requirement fifty nine says the vote tour shows the scorecard. It teleported the voter and said one
 * line in the chat, and to score they had to know a command and type a number into it.
 *
 * <p>Requirement sixty two says a jury member scores by category. <b>Nothing could.</b> The use case has
 * taken a score per category since it was written, the contest file declares its categories, the vote
 * record holds a map, and the only caller in the plugin handed it one number under {@code overall}. A jury
 * on a contest with three categories was refused by its own rule: score all of them or none, and there was
 * no way to score all of them.
 *
 * <p><b>The card holds a draft.</b> A contest with categories wants every one of them at once, so a click
 * cannot be a vote; what a click changes is a number on the card, and one button sends the lot. The draft
 * opens on whatever they scored before, because a vote can be changed until judging closes and a card that
 * opened blank would make changing one mean remembering the others.
 *
 * <p>The draft is in memory and nowhere else, and it is theirs alone. It is a thing somebody is doing this
 * minute, and one that survived a restart would be a score nobody remembers giving.
 */
@NullMarked
public final class ScorecardMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "scorecard";

    /** The rows the card falls back to when its file names none. */
    public static final int ROWS = 3;

    /** The list a file lays the categories out in. */
    public static final String LIST = "plots:scorecard";

    private static final String ACTION_UP = "plots:card-up";
    private static final String ACTION_DOWN = "plots:card-down";
    private static final String ACTION_SEND = "plots:card-send";
    private static final String ACTION_NEXT = "plots:card-next";

    private static final String CONDITION_BY_CATEGORY = "plots:card-by-category";

    private static final String PLACEHOLDER_CATEGORY = "card_category";
    private static final String PLACEHOLDER_STARS = "card_stars";
    private static final String PLACEHOLDER_CONTEST = "card_contest";

    /** Where a card starts when they have not scored this build before. */
    private static final int OPENS_AT = 3;

    /**
     * What one line of the card is: a thing being scored.
     *
     * <p>Not what the viewer has it at. The engine keeps the rows it drew and redraws them on a refresh
     * without asking for them again, so stars carried on the row stayed at what the card opened on however
     * often it was clicked. The stars are read off the draft each time a line is drawn.
     */
    public record Row(String category) {

        public Row {
            Objects.requireNonNull(category, "category");
        }
    }

    /** What the card is about: one contest, one build. */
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

    /** What each viewer has their card at, until they send it or walk away from it. */
    private final Map<UUID, Map<String, Stars>> drafts = new ConcurrentHashMap<>();

    /** What a player types for the next build, as commands.conf names it. */
    private final java.util.function.Supplier<String> tourCommand;

    /** Pays a voter for a vote that was not there before, the same seam the command pays through. */
    private final java.util.function.Consumer<Player> paid;

    /** Which card each viewer has open, so a click knows what it is scoring. */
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

    /**
     * Show the card for one build.
     *
     * <p>The draft is filled in before the window is drawn, from whatever they scored last time. Read on
     * the async lane because the vote store is storage, and opened on the viewer's own lane after.
     */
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

    /** Let go of somebody's draft, which a quit does. */
    public void forget(UUID viewer) {
        Objects.requireNonNull(viewer, "viewer");
        drafts.remove(viewer);
        open.remove(viewer);
    }

    /** How many cards are being filled in, which the doctor reports. */
    public int count() {
        return drafts.size();
    }

    /**
     * What this viewer's card starts at.
     *
     * <p>Their own last vote where there is one, and the middle of the scale where there is not. The
     * middle rather than the bottom: a card that opened at one star would make the laziest click on it a
     * one star vote, and the laziest click is the one a reward for voting pays for.
     */
    private Map<String, Stars> seeded(ContestSpec contest, PlotId plot, UUID voter) {
        Optional<ContestVote> before = judging.get().voteOf(contest, plot, voter);
        Map<String, Stars> draft = new LinkedHashMap<>();
        for (String category : judging.get().scoredBy(voter, contest)) {
            Stars had = before.map(vote -> vote.scores().get(category)).orElse(null);
            draft.put(category, had == null ? new Stars(OPENS_AT) : had);
        }
        return draft;
    }

    /**
     * The lines of the card, which are the lines of the draft.
     *
     * <p>The draft was laid out when the card opened, from what this voter scores: every category for a
     * judge, and one overall number for everybody else, a public voter on a contest with categories
     * included. Drawing the lines from the contest alone showed that voter three lines that sending then
     * refused, because only a judge scores by category.
     */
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

    /** Whether this card scores categories rather than the one overall number. */
    private boolean byCategory(MenuContext context) {
        Map<String, Stars> draft = drafts.get(context.viewer().getUniqueId());
        return cardOf(context).isPresent()
                && draft != null
                && !draft.isEmpty()
                && !draft.containsKey(ContestVote.OVERALL);
    }

    /** What this viewer has one line at, read off the draft as it stands now. */
    private Stars starsOf(MenuContext context, Row row) {
        Map<String, Stars> draft = drafts.getOrDefault(context.viewer().getUniqueId(), Map.of());
        Stars at = draft.get(row.category());
        return at == null ? new Stars(OPENS_AT) : at;
    }

    /**
     * Move one line of the card up or down the scale.
     *
     * <p>It stops at the ends rather than wrapping. A scale that rolled from five back to one would turn
     * the click somebody makes one too many times into the opposite of what they meant, and on a card
     * where five clicks is the whole interaction that is not a small thing.
     */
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

    /** Send the whole card, which is the only thing here that writes a vote. */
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

    /** The stars a card gave, as one number: the only one, or the average of the categories. */
    private static String starsGiven(Map<String, Stars> given) {
        double average =
                given.values().stream().mapToInt(Stars::value).average().orElse(0.0d);
        return average == Math.rint(average)
                ? String.valueOf((int) average)
                : String.valueOf(Math.round(average * 10.0d) / 10.0d);
    }

    /** Go to the next build on the tour, which is the card's own way out. */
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

    /** What came of sending the card, in the words the command already uses. */
    private void replied(Player viewer, JudgeEntry.Outcome outcome, Map<String, Stars> given) {
        switch (outcome) {
            case JudgeEntry.Outcome.Judged judged -> {
                // What they gave, which this used to fill with how many votes the entry has: "you gave this
                // entry 14 out of five" to the fourteenth voter.
                messages.send(
                        viewer,
                        judged.changed() ? Keys.CONTEST_JUDGE_CHANGED : Keys.CONTEST_JUDGED,
                        Text.placeholder("stars", starsGiven(given)));
                // Paid for a new vote and not a changed one, as the command pays. The card is where the tour
                // sends every voter, and it paid nobody, so requirement sixty one held only for somebody who
                // typed their vote instead.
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
