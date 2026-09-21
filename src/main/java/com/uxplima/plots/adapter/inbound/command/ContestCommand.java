package com.uxplima.plots.adapter.inbound.command;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.uxmlib.command.Sender;
import com.uxplima.uxmlib.command.annotation.annotations.Arg;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * What a player types about a contest.
 *
 * <p>Its own root rather than a branch of {@code /plot}, because a contest is a thing a server talks about
 * for a week and the command has to be short enough to say in chat. The label is the default and an
 * operator renames it in {@code commands.conf} like every other one.
 *
 * <p>Read only for now: a contest can be listed and read. Entering, voting and the result come with the
 * parts of the contest that hold them.
 */
@NullMarked
@FromConfig(value = ContestCommand.KEY, fallbackName = "contest", description = "Read what contests are running")
public final class ContestCommand {

    /** The key this command is named under in {@code commands.conf}. */
    public static final String KEY = "contest";

    private final ContestFiles contests;
    private final Messages messages;
    private final Clock clock;

    public ContestCommand(ContestFiles contests, Messages messages, Clock clock) {
        this.contests = Objects.requireNonNull(contests, "contests");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Every contest, with the phase each one is in right now. */
    @Subcommand("")
    @Permission("uxmplots.contest")
    public void list(Sender sender) {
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
                    Text.placeholder("phase", phaseWord(contest)),
                    Text.placeholder("left", minutesLeft(contest)));
        }
    }

    /** One contest in full: its theme, its times, and how it will be judged. */
    @Subcommand("info")
    @Permission("uxmplots.contest")
    public void info(Sender sender, @Arg("contest") String id) {
        Optional<ContestSpec> found = contests.find(id);
        if (found.isEmpty()) {
            messages.send(sender.bukkit(), Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        ContestSpec contest = found.get();
        messages.send(sender.bukkit(), Keys.CONTEST_INFO_NAME, Text.placeholder("contest", contest.name()));
        // The theme is asked for rather than read, because a contest may keep it back until building opens
        // and a command that read the field would be the hole in that.
        String theme = contest.themeAt(clock.instant());
        messages.send(
                sender.bukkit(),
                theme.isEmpty() ? Keys.CONTEST_INFO_THEME_HIDDEN : Keys.CONTEST_INFO_THEME,
                Text.placeholder("theme", theme));
        messages.send(
                sender.bukkit(),
                Keys.CONTEST_INFO_PHASE,
                Text.placeholder("phase", phaseWord(contest)),
                Text.placeholder("left", minutesLeft(contest)));
        messages.send(
                sender.bukkit(),
                Keys.CONTEST_INFO_ENTRY,
                Text.placeholder("mode", contest.mode().id()),
                Text.placeholder("fee", contest.fee().map(Object::toString).orElse("")));
        messages.send(
                sender.bukkit(),
                Keys.CONTEST_INFO_JUDGING,
                Text.placeholder("public", share(contest.judging().publicShare())),
                Text.placeholder("jury", share(contest.judging().juryShare())));
    }

    /** Which phase it is in, as a word an operator wrote in the catalogue. */
    private String phaseWord(ContestSpec contest) {
        ContestPhase phase = contest.phaseAt(clock.instant());
        return phase.id();
    }

    /** How many minutes are left of the phase, which is zero for a contest that is over for good. */
    private String minutesLeft(ContestSpec contest) {
        return String.valueOf(contest.schedule().phaseLeftAt(clock.instant()).toMinutes());
    }

    /** A share of the score as a whole percentage, which is how an operator wrote it in their head. */
    private static String share(double of) {
        return String.valueOf(Math.round(of * 100.0d));
    }
}
