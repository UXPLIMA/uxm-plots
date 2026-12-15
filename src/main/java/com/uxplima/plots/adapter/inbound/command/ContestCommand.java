package com.uxplima.plots.adapter.inbound.command;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.VotePayouts;
import com.uxplima.plots.adapter.outbound.EntryModeWords;
import com.uxplima.plots.adapter.outbound.PhaseWords;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.application.EnterContest;
import com.uxplima.plots.application.HandOutAPlot;
import com.uxplima.plots.application.JudgeEntry;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.uxmlib.command.Sender;
import com.uxplima.uxmlib.command.annotation.PlayerNames;
import com.uxplima.uxmlib.command.annotation.SuggestUsing;
import com.uxplima.uxmlib.command.annotation.annotations.Arg;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.PlayerOnly;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
@FromConfig(value = ContestCommand.KEY, fallbackName = "contest", description = "Read what contests are running")
public final class ContestCommand {

    public static final String KEY = "contest";

    private final ContestFiles contests;

    private final com.uxplima.plots.application.port.Currencies currencies;

    private final ShowTheCard card;

    private final java.util.function.Consumer<Player> window;

    private final Messages messages;
    private final Clock clock;
    private final EnterContest entering;
    private final PlotLocations where;
    private final PlayerDirectory names;
    private final Scheduler scheduler;
    private final JudgeEntry judging;
    private final VotePayouts payouts;
    private final HandOutAPlot handing;
    private final Consumer<Player> hall;
    private final PlotTravel travel;
    private final BiConsumer<Player, String> editor;

    private final java.util.function.Function<String, String> lines;

    private final org.slf4j.Logger logger;

    public ContestCommand(
            ContestFiles contests,
            Messages messages,
            Clock clock,
            EnterContest entering,
            PlotLocations where,
            PlayerDirectory names,
            Scheduler scheduler,
            JudgeEntry judging,
            HandOutAPlot handing,
            VotePayouts payouts,
            Consumer<Player> hall,
            PlotTravel travel,
            BiConsumer<Player, String> editor,
            com.uxplima.plots.application.port.Currencies currencies,
            ShowTheCard card,
            java.util.function.Consumer<Player> window,
            java.util.function.Function<String, String> lines,
            org.slf4j.Logger logger) {
        this.lines = Objects.requireNonNull(lines, "lines");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.currencies = Objects.requireNonNull(currencies, "currencies");
        this.card = Objects.requireNonNull(card, "card");
        this.window = Objects.requireNonNull(window, "window");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.entering = Objects.requireNonNull(entering, "entering");
        this.where = Objects.requireNonNull(where, "where");
        this.names = Objects.requireNonNull(names, "names");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.judging = Objects.requireNonNull(judging, "judging");
        this.handing = Objects.requireNonNull(handing, "handing");
        this.payouts = Objects.requireNonNull(payouts, "payouts");
        this.hall = Objects.requireNonNull(hall, "hall");
        this.travel = Objects.requireNonNull(travel, "travel");
        this.editor = Objects.requireNonNull(editor, "editor");
    }

    @FunctionalInterface
    public interface ShowTheCard {

        void show(Player viewer, ContestSpec contest, com.uxplima.plots.domain.PlotId plot);
    }

    @FromConfig(value = "enter", fallbackName = "enter", description = "Enter a build into a contest")
    @Permission("uxmplots.contest.enter")
    @PlayerOnly
    public void enter(
            Sender sender, @Arg("contest") String id, @Arg(value = "team", optional = true, def = "") String team) {
        Player player = sender.player().orElseThrow();
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(player, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        if (found.get().mode() == EntryMode.FRESH_PLOT) {
            payingTheFee(
                    player,
                    found.get(),
                    () -> scheduler.async(() -> handedOut(
                            player,
                            handing.give(player.getUniqueId(), found.get(), team.isBlank() ? null : team),
                            found.get())));
            return;
        }
        onTheirPlot(
                sender,
                id,
                (player_, contest, plot) -> payingTheFee(
                        player_,
                        contest,
                        () -> paidFor(
                                player_,
                                entering.enter(player_.getUniqueId(), contest, plot, team.isBlank() ? null : team),
                                contest)));
    }

    private void paidFor(Player player, EnterContest.Outcome outcome, ContestSpec contest) {
        if (!(outcome instanceof EnterContest.Outcome.Entered)) {
            putTheFeeBack(player, contest);
        }
        said(player, outcome, contest);
    }

    private void payingTheFee(Player player, ContestSpec contest, Runnable then) {
        Optional<com.uxplima.plots.domain.Money> fee = entering.feeFor(contest);
        if (fee.isEmpty()) {
            then.run();
            return;
        }
        com.uxplima.plots.application.port.Currency currency =
                currencies.find(fee.get().currency()).orElse(null);
        if (currency == null || !currency.isReady()) {
            messages.send(
                    player,
                    Keys.CONTEST_FEE_CANNOT_BE_PAID,
                    Text.placeholder("currency", ReadableMoney.name(fee.get().currency(), messages, player)));
            return;
        }
        new com.uxplima.plots.adapter.inbound.Payments(scheduler).charge(player, currency, fee.get(), paid -> {
            if (!Boolean.TRUE.equals(paid)) {
                messages.send(
                        player,
                        Keys.CONTEST_FEE_NOT_ENOUGH,
                        Text.placeholder("fee", ReadableMoney.of(fee.get(), messages, player)));
                return;
            }
            messages.send(
                    player,
                    Keys.CONTEST_FEE_PAID,
                    Text.placeholder("fee", ReadableMoney.of(fee.get(), messages, player)));
            then.run();
        });
    }

    private void putTheFeeBack(Player player, ContestSpec contest) {
        Optional<com.uxplima.plots.domain.Money> fee = entering.feeFor(contest);
        if (fee.isEmpty()) {
            return;
        }
        com.uxplima.plots.application.port.Currency currency =
                currencies.find(fee.get().currency()).orElse(null);
        if (currency == null) {
            stuck(player, contest, fee.get(), "currency");
            return;
        }
        new com.uxplima.plots.adapter.inbound.Payments(scheduler).pay(player, currency, fee.get(), back -> {
            if (!Boolean.TRUE.equals(back)) {
                stuck(player, contest, fee.get(), "refused");
                return;
            }
            messages.send(
                    player,
                    Keys.CONTEST_FEE_PUT_BACK,
                    Text.placeholder("fee", ReadableMoney.of(fee.get(), messages, player)));
        });
    }

    private void stuck(Player player, ContestSpec contest, com.uxplima.plots.domain.Money fee, String reason) {
        logger.warn(
                "event=contest_fee_refund_failed player={} contest={} fee={} reason={}",
                player.getUniqueId(),
                contest.id(),
                fee,
                reason);
        messages.send(player, Keys.CONTEST_FEE_STUCK, Text.placeholder("fee", ReadableMoney.of(fee, messages, player)));
    }

    private void handedOut(Player player, HandOutAPlot.Outcome outcome, ContestSpec contest) {
        if (!(outcome instanceof HandOutAPlot.Outcome.Given)) {
            putTheFeeBack(player, contest);
        }
        switch (outcome) {
            case HandOutAPlot.Outcome.Given given -> {
                messages.send(
                        player,
                        Keys.CONTEST_GROUND_GIVEN,
                        Text.placeholder("plot", given.entry().plot().toString()));
                travel.goToPlot(player, given.entry().plot());
            }
            case HandOutAPlot.Outcome.WrongMode mode -> messages.send(player, Keys.CONTEST_OWN_PLOT_ONLY);
            case HandOutAPlot.Outcome.NotAccepting phase ->
                messages.send(
                        player,
                        Keys.CONTEST_NOT_ACCEPTING,
                        Text.placeholder("phase", PhaseWords.of(phase.phase(), messages, player)));
            case HandOutAPlot.Outcome.AlreadyIn already -> messages.send(player, Keys.CONTEST_ALREADY_IN);
            case HandOutAPlot.Outcome.NoGroundLeft full ->
                messages.send(
                        player, Keys.CONTEST_GROUND_ALL_TAKEN, Text.placeholder("size", String.valueOf(full.size())));
        }
    }

    @FromConfig(value = "join", fallbackName = "join", description = "Join a team on a contest entry")
    @Permission("uxmplots.contest.enter")
    @PlayerOnly
    public void join(Sender sender, @Arg("contest") String id) {
        Optional<ContestSpec> found = contests.find(id);
        if (found.isPresent() && found.get().mode() == EntryMode.FRESH_PLOT) {
            Player player = sender.player().orElseThrow();
            scheduler.async(() -> joinedByInvitation(player, found.get()));
            return;
        }
        onTheirPlot(
                sender,
                id,
                (player, contest, plot) -> said(player, entering.join(player.getUniqueId(), contest, plot), contest));
    }

    private void joinedByInvitation(Player player, ContestSpec contest) {
        Optional<com.uxplima.plots.domain.PlotId> plot = entering.invitedTo(player.getUniqueId(), contest.id());
        if (plot.isEmpty()) {
            said(player, new EnterContest.Outcome.NotInvited(contest.id()), contest);
            return;
        }
        EnterContest.Outcome outcome = entering.join(player.getUniqueId(), contest, plot.get());
        said(player, outcome, contest);
        if (outcome instanceof EnterContest.Outcome.Joined) {
            travel.goToPlot(player, plot.get());
        }
    }

    @FromConfig(value = "invite", fallbackName = "invite", description = "Ask somebody onto your contest team")
    @Permission("uxmplots.contest.enter")
    @PlayerOnly
    public void invite(
            Sender sender, @Arg("contest") String id, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        Player player = sender.player().orElseThrow();
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(player, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        scheduler.async(() -> {
            Optional<java.util.UUID> invited = names.idOf(who);
            if (invited.isEmpty()) {
                messages.send(player, Keys.PLOT_UNKNOWN_PLAYER, Text.placeholder("name", who));
                return;
            }
            EnterContest.Outcome outcome = entering.invite(player.getUniqueId(), found.get(), invited.get());
            said(player, outcome, found.get());
            if (outcome instanceof EnterContest.Outcome.Invited) {
                names.online(invited.get())
                        .ifPresent(asked -> messages.send(
                                asked,
                                Keys.CONTEST_INVITATION,
                                Text.placeholder("from", player.getName()),
                                Text.placeholder("contest", found.get().name()),
                                Text.placeholder(
                                        "command",
                                        lines.apply("join") + " " + found.get().id())));
            }
        });
    }

    @FromConfig(value = "leave", fallbackName = "leave", description = "Take your build out of a contest")
    @Permission("uxmplots.contest.enter")
    @PlayerOnly
    public void leave(Sender sender, @Arg("contest") String id) {
        Optional<ContestSpec> found = contests.find(id);
        Player player = sender.player().orElseThrow();
        if (found.isEmpty()) {
            messages.send(player, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        scheduler.async(() -> said(player, entering.withdraw(player.getUniqueId(), found.get()), found.get()));
    }

    @FromConfig(value = "hall", fallbackName = "hall", description = "Read the hall of fame")
    @Permission("uxmplots.contest.hall")
    @PlayerOnly
    public void hall(Sender sender) {
        hall.accept(sender.player().orElseThrow());
    }

    @FromConfig(value = "edit", fallbackName = "edit", description = "Build and change a contest in game")
    @Permission("uxmplots.contest.edit")
    @PlayerOnly
    public void edit(Sender sender, @Arg("contest") String id) {
        editor.accept(sender.player().orElseThrow(), id);
    }

    @FromConfig(value = "vote", fallbackName = "vote", description = "Walk the entries, or score the one you stand in")
    @Permission("uxmplots.contest.vote")
    @PlayerOnly
    public void vote(
            Sender sender,
            @Arg(value = "contest", optional = true, def = "") String id,
            @Arg(value = "stars", optional = true, def = "0", min = 0, max = 5) int stars) {
        Player player = sender.player().orElseThrow();
        Optional<ContestSpec> contest = id.isBlank() ? judgedNow(player) : named(player, id);
        if (contest.isEmpty()) {
            return;
        }
        if (stars == 0) {
            walk(player, contest.get());
            return;
        }
        Optional<Stars> given = Stars.parse(stars);
        if (given.isEmpty()) {
            messages.send(player, Keys.PLOT_RATE_OUT_OF_RANGE);
            return;
        }
        onTheirPlot(
                sender,
                contest.get().id(),
                (voter, judged, plot) -> judged(
                        voter,
                        judging.judge(voter.getUniqueId(), judged, plot, Map.of(ContestVote.OVERALL, given.get())),
                        given.get()));
    }

    @FromConfig(value = "tour", fallbackName = "tour", description = "Walk the entries you have not judged")
    @Permission("uxmplots.contest.vote")
    @PlayerOnly
    public void tour(Sender sender, @Arg(value = "contest", optional = true, def = "") String id) {
        Player player = sender.player().orElseThrow();
        (id.isBlank() ? judgedNow(player) : named(player, id)).ifPresent(contest -> walk(player, contest));
    }

    private void walk(Player player, ContestSpec contest) {
        com.uxplima.plots.domain.contest.ContestPhase phase = contest.phaseAt(clock.instant());
        if (phase != com.uxplima.plots.domain.contest.ContestPhase.JUDGING) {
            messages.send(
                    player,
                    Keys.CONTEST_NOT_JUDGING,
                    Text.placeholder("phase", PhaseWords.of(phase, messages, player)));
            return;
        }
        scheduler.async(() -> {
            List<ContestEntry> left = judging.toJudge(player.getUniqueId(), contest);
            if (left.isEmpty()) {
                messages.send(player, Keys.CONTEST_TOUR_DONE);
                return;
            }
            Optional<ContestEntry> next = left.stream()
                    .filter(entry -> travel.mayEnter(player, entry.plot()))
                    .findFirst();
            if (next.isEmpty()) {
                messages.send(player, Keys.CONTEST_TOUR_SHUT);
                return;
            }
            messages.send(player, Keys.CONTEST_TOUR_NEXT);
            travel.goToPlot(player, next.get().plot());
            card.show(player, contest, next.get().plot());
        });
    }

    private Optional<ContestSpec> named(Player player, String id) {
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(player, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
        }
        return found;
    }

    private Optional<ContestSpec> judgedNow(Player player) {
        List<ContestSpec> judged = beingJudged(contests.all(), clock.instant());
        if (judged.size() == 1) {
            return Optional.of(judged.get(0));
        }
        if (judged.isEmpty()) {
            messages.send(player, Keys.CONTEST_NONE_JUDGED);
        } else {
            messages.send(
                    player,
                    Keys.CONTEST_SEVERAL_JUDGED,
                    Text.placeholder(
                            "contests",
                            String.join(
                                    ", ", judged.stream().map(ContestSpec::id).toList())));
        }
        return Optional.empty();
    }

    static List<ContestSpec> beingJudged(List<ContestSpec> all, java.time.Instant now) {
        return all.stream()
                .filter(contest -> contest.phaseAt(now) == com.uxplima.plots.domain.contest.ContestPhase.JUDGING)
                .toList();
    }

    @FromConfig(value = "scores", fallbackName = "scores", description = "Read what a contest has scored so far")
    @Permission("uxmplots.contest")
    public void scores(Sender sender, @Arg("contest") String id) {
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(sender.bukkit(), Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        ContestSpec contest = found.get();
        scheduler.async(() -> {
            messages.send(sender.bukkit(), Keys.CONTEST_STANDING_HEADER);
            boolean named = contest.namesTheBuilderAt(clock.instant());
            if (!named) {
                messages.send(sender.bukkit(), Keys.CONTEST_STANDING_HIDDEN);
                return;
            }
            List<JudgeEntry.Scored> standing = judging.standing(contest);
            if (standing.isEmpty()) {
                messages.send(sender.bukkit(), Keys.CONTEST_STANDING_EMPTY);
                return;
            }
            int place = 1;
            for (JudgeEntry.Scored scored : standing) {
                messages.send(
                        sender.bukkit(),
                        Keys.CONTEST_STANDING_LINE,
                        Text.placeholder("place", String.valueOf(place++)),
                        Text.placeholder("who", who(scored.entry(), true, sender.bukkit())),
                        Text.placeholder(
                                "score",
                                String.format(
                                        java.util.Locale.ROOT,
                                        "%.2f",
                                        scored.score().rankedBy(contest.judging()))),
                        Text.placeholder("votes", String.valueOf(scored.score().votes())));
            }
        });
    }

    private void judged(Player player, JudgeEntry.Outcome outcome, Stars given) {
        switch (outcome) {
            case JudgeEntry.Outcome.Judged done -> {
                messages.send(
                        player,
                        done.changed() ? Keys.CONTEST_JUDGE_CHANGED : Keys.CONTEST_JUDGED,
                        Text.placeholder("stars", String.valueOf(given.value())));
                if (!done.changed()) {
                    payouts.forVote(player);
                }
            }
            case JudgeEntry.Outcome.NoSuchEntry none -> messages.send(player, Keys.CONTEST_NO_SUCH_ENTRY);
            case JudgeEntry.Outcome.NotJudging phase ->
                messages.send(
                        player,
                        Keys.CONTEST_NOT_JUDGING,
                        Text.placeholder("phase", PhaseWords.of(phase.phase(), messages, player)));
            case JudgeEntry.Outcome.TheirOwn mine -> messages.send(player, Keys.CONTEST_YOUR_OWN);
            case JudgeEntry.Outcome.LookLonger wait ->
                messages.send(
                        player,
                        Keys.CONTEST_LOOK_LONGER,
                        Text.placeholder("needed", String.valueOf(wait.needed().toSeconds())),
                        Text.placeholder("stood", String.valueOf(wait.stood().toSeconds())));
            case JudgeEntry.Outcome.WrongCategories wanted ->
                messages.send(
                        player,
                        Keys.CONTEST_WRONG_CATEGORIES,
                        Text.placeholder("categories", String.join(", ", wanted.wanted())));
            case JudgeEntry.Outcome.NotAJudge notAJudge -> messages.send(player, Keys.CONTEST_NOT_A_JUDGE);
            case JudgeEntry.Outcome.OnlyAJuryVotes juryOnly -> messages.send(player, Keys.CONTEST_JURY_ONLY);
        }
    }

    @FromConfig(value = "entries", fallbackName = "entries", description = "Read what is entered in a contest")
    @Permission("uxmplots.contest")
    public void entries(Sender sender, @Arg("contest") String id) {
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(sender.bukkit(), Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        ContestSpec contest = found.get();
        scheduler.async(() -> {
            List<ContestEntry> all = entering.entriesOf(contest.id());
            messages.send(sender.bukkit(), Keys.CONTEST_ENTRIES_HEADER);
            if (all.isEmpty()) {
                messages.send(sender.bukkit(), Keys.CONTEST_ENTRIES_NONE);
                return;
            }
            boolean named = contest.namesTheBuilderAt(clock.instant());
            for (ContestEntry entry : all) {
                messages.send(
                        sender.bukkit(),
                        Keys.CONTEST_ENTRIES_LINE,
                        Text.placeholder("who", who(entry, named, sender.bukkit())),
                        Text.placeholder("plot", entry.plot().toString()));
            }
        });
    }

    private String who(ContestEntry entry, boolean named, org.bukkit.command.CommandSender reader) {
        if (entry.isTeam()) {
            return entry.team().orElse("");
        }
        if (!named) {
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(messages.render(reader, Keys.CONTEST_ENTRIES_KEPT_BACK));
        }
        return entry.builders().stream().findFirst().map(names::of).orElse("");
    }

    private void said(Player player, EnterContest.Outcome outcome, ContestSpec contest) {
        switch (outcome) {
            case EnterContest.Outcome.Entered entered ->
                messages.send(player, Keys.CONTEST_ENTERED, Text.placeholder("contest", contest.name()));
            case EnterContest.Outcome.Joined joined -> messages.send(player, Keys.CONTEST_JOINED);
            case EnterContest.Outcome.Withdrawn gone ->
                messages.send(player, Keys.CONTEST_WITHDRAWN, Text.placeholder("contest", contest.name()));
            case EnterContest.Outcome.NoSuchContest none ->
                messages.send(player, Keys.CONTEST_NO_SUCH, Text.placeholder("input", none.named()));
            case EnterContest.Outcome.NotAccepting phase ->
                messages.send(
                        player,
                        Keys.CONTEST_NOT_ACCEPTING,
                        Text.placeholder("phase", PhaseWords.of(phase.phase(), messages, player)));
            case EnterContest.Outcome.TooLateToLeave late ->
                messages.send(
                        player,
                        Keys.CONTEST_TOO_LATE_TO_LEAVE,
                        Text.placeholder("phase", PhaseWords.of(late.phase(), messages, player)));
            case EnterContest.Outcome.Full full ->
                messages.send(player, Keys.CONTEST_FULL, Text.placeholder("capacity", String.valueOf(full.capacity())));
            case EnterContest.Outcome.AlreadyIn already -> messages.send(player, Keys.CONTEST_ALREADY_IN);
            case EnterContest.Outcome.NotClaimed free -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case EnterContest.Outcome.NotTheirs theirs -> messages.send(player, Keys.CONTEST_NOT_YOURS);
            case EnterContest.Outcome.PlotAlreadyEntered taken -> messages.send(player, Keys.CONTEST_PLOT_ENTERED);
            case EnterContest.Outcome.WrongMode mode ->
                messages.send(
                        player,
                        mode.mode() == com.uxplima.plots.domain.contest.EntryMode.FRESH_PLOT
                                ? Keys.CONTEST_WRONG_MODE
                                : Keys.CONTEST_OWN_PLOT_ONLY);
            case EnterContest.Outcome.NoInvitations none -> messages.send(player, Keys.CONTEST_NO_INVITATIONS);
            case EnterContest.Outcome.NotIn out -> messages.send(player, Keys.CONTEST_NOT_IN);
            case EnterContest.Outcome.Invited invited ->
                messages.send(
                        player,
                        Keys.CONTEST_INVITED,
                        Text.placeholder("who", names.of(invited.invited())),
                        Text.placeholder("contest", contest.name()));
            case EnterContest.Outcome.TheyAreIn in ->
                messages.send(player, Keys.CONTEST_THEY_ARE_IN, Text.placeholder("who", names.of(in.invited())));
            case EnterContest.Outcome.NotInvited asked -> messages.send(player, Keys.CONTEST_NOT_INVITED);
        }
    }

    @FunctionalInterface
    private interface OnTheirPlot {
        void run(Player player, ContestSpec contest, com.uxplima.plots.domain.PlotId plot);
    }

    private void onTheirPlot(Sender sender, String id, OnTheirPlot verb) {
        Player player = sender.player().orElseThrow();
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(player, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        org.bukkit.Location standing = player.getLocation();
        if (standing == null) {
            return;
        }
        Optional<com.uxplima.plots.domain.PlotId> plot = where.plotAt(standing);
        if (plot.isEmpty()) {
            messages.send(player, Keys.PLOT_NOT_IN_A_PLOT);
            return;
        }
        scheduler.async(() -> verb.run(player, found.get(), plot.get()));
    }

    @Subcommand("")
    @Permission("uxmplots.contest")
    public void list(Sender sender) {
        Optional<Player> viewer = sender.player();
        if (viewer.isPresent()) {
            window.accept(viewer.get());
            return;
        }
        List<ContestSpec> all = contests.all();
        messages.send(sender.bukkit(), Keys.CONTEST_HEADER);
        if (all.isEmpty()) {
            messages.send(sender.bukkit(), Keys.CONTEST_NONE);
            return;
        }
        for (ContestSpec contest : all) {
            messages.send(
                    sender.bukkit(),
                    Keys.CONTEST_LINE,
                    Text.placeholder("contest", contest.name()),
                    Text.placeholder("id", contest.id()),
                    Text.parsed("standing", standing(contest, sender.bukkit())));
        }
    }

    @FromConfig(value = "info", fallbackName = "info", description = "Read one contest")
    @Permission("uxmplots.contest")
    public void info(Sender sender, @Arg("contest") String id) {
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(sender.bukkit(), Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        ContestSpec contest = found.get();
        messages.send(sender.bukkit(), Keys.CONTEST_INFO_NAME, Text.placeholder("contest", contest.name()));
        String theme = contest.themeAt(clock.instant());
        messages.send(
                sender.bukkit(),
                theme.isEmpty() ? Keys.CONTEST_INFO_THEME_HIDDEN : Keys.CONTEST_INFO_THEME,
                Text.placeholder("theme", theme));
        messages.send(
                sender.bukkit(), Keys.CONTEST_INFO_PHASE, Text.parsed("standing", standing(contest, sender.bukkit())));
        messages.send(
                sender.bukkit(),
                contest.fee().isPresent() ? Keys.CONTEST_INFO_ENTRY_FEE : Keys.CONTEST_INFO_ENTRY,
                Text.placeholder("mode", EntryModeWords.of(contest.mode(), messages, sender.bukkit())),
                Text.placeholder(
                        "fee",
                        contest.fee()
                                .map(fee -> ReadableMoney.of(fee, messages, sender.bukkit()))
                                .orElse("")));
        messages.send(
                sender.bukkit(),
                Keys.CONTEST_INFO_JUDGING,
                Text.placeholder("public", share(contest.judging().publicShare())),
                Text.placeholder("jury", share(contest.judging().juryShare())));
    }

    private String standing(ContestSpec contest, org.bukkit.command.CommandSender reader) {
        return com.uxplima.plots.adapter.outbound.ContestStanding.of(contest, clock.instant(), messages, reader);
    }

    private static String share(double of) {
        return String.valueOf(Math.round(of * 100.0d));
    }
}
