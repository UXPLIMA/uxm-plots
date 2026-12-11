package com.uxplima.plots.adapter.inbound.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

import com.uxplima.plots.adapter.outbound.ReadableDates;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.adapter.outbound.TagCatalogue;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.BanFromPlot;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.Following;
import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.application.Guestbook;
import com.uxplima.plots.application.LiftBan;
import com.uxplima.plots.application.PriceOfNextPlot;
import com.uxplima.plots.application.RatePlot;
import com.uxplima.plots.application.RenamePlot;
import com.uxplima.plots.application.RevokeTrust;
import com.uxplima.plots.application.SetFlag;
import com.uxplima.plots.application.SetListing;
import com.uxplima.plots.application.SetPersonality;
import com.uxplima.plots.application.TipBuilder;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotFlags;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotScore;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

/**
 * Turns what a use case answered into what the player reads.
 *
 * <p>It is a class of its own because the command is a list of verbs and this is a list of sentences, and
 * putting the two in one file made the verbs impossible to find. Every method here is a switch over one
 * sealed outcome, so a new answer added to a use case is a compile error here rather than a branch nobody
 * wrote a line for.
 *
 * <p>Everything it sends is a packet, which an entity is happy to be asked for off its own thread, so these
 * are called from the async lane where the use case ran.
 */
public final class PlotReplies {

    private final Messages messages;

    private final PlayerDirectory names;

    /**
     * Whether a plot has earned its own answer for a flag its world locks.
     *
     * <p>A reply that said a flag was on while the protection layer read it as off would be the worst of
     * the two, because the owner acts on what they were told.
     */
    private final java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel;

    /** Where money that went missing is written, because the player it is missing from cannot repay it. */
    private final org.slf4j.Logger logger;

    /** What a player types for a branch of the plot command, read from commands.conf. */
    private final java.util.function.Function<String, String> lines;

    /**
     * Whether a plot's redstone is switched off for running too fast right now.
     *
     * <p>The owner is told once, the moment it happens, and a line in chat scrolls away. A plot whose
     * machines have gone quiet is the first thing somebody looks at, and this page is where they look.
     */
    private final java.util.function.Predicate<com.uxplima.plots.domain.PlotId> redstonePaused;

    public PlotReplies(
            Messages messages,
            PlayerDirectory names,
            java.util.function.BiPredicate<com.uxplima.plots.domain.PlotId, PlotFlag> unlockedByLevel,
            java.util.function.Predicate<com.uxplima.plots.domain.PlotId> redstonePaused,
            org.slf4j.Logger logger,
            java.util.function.Function<String, String> lines) {
        this.lines = Objects.requireNonNull(lines, "lines");
        this.redstonePaused = Objects.requireNonNull(redstonePaused, "redstonePaused");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.names = Objects.requireNonNull(names, "names");
        this.unlockedByLevel = Objects.requireNonNull(unlockedByLevel, "unlockedByLevel");
    }

    /**
     * What a player types for one branch of the plot command, as commands.conf names it.
     *
     * <p>A line that tells somebody what to type is wrong the day an operator renames the command, and every
     * confirmation asked here spelt the root and the branch as the plugin ships them. The name is asked of
     * the file the commands were registered from, which is the name the server answers to.
     *
     * @param branch the branch's key in commands.conf, such as {@code snapshot-restore}
     */
    public String commandLine(String branch) {
        Objects.requireNonNull(branch, "branch");
        return lines.apply(branch);
    }

    /** What a claim ended as. */
    public void claimed(Player player, ClaimPlot.Outcome outcome) {
        switch (outcome) {
            case ClaimPlot.Outcome.Claimed taken ->
                messages.send(
                        player,
                        Keys.PLOT_CLAIMED,
                        Text.placeholder("plot", taken.plot().id().toString()));
            case ClaimPlot.Outcome.AlreadyClaimed held ->
                messages.send(
                        player,
                        Keys.PLOT_CLAIM_TAKEN,
                        Text.placeholder("owner", names.of(held.plot().owner())));
            case ClaimPlot.Outcome.WorldLimitReached full ->
                messages.send(player, Keys.PLOT_CLAIM_WORLD_LIMIT, Text.placeholder("limit", number(full.limit())));
            case ClaimPlot.Outcome.TotalLimitReached full ->
                messages.send(player, Keys.PLOT_CLAIM_TOTAL_LIMIT, Text.placeholder("limit", number(full.limit())));
            case ClaimPlot.Outcome.NotAPlotWorld none -> messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
        }
    }

    /** What giving a plot back ended as. */
    public void abandoned(Player player, AbandonPlot.Outcome outcome) {
        switch (outcome) {
            case AbandonPlot.Outcome.Abandoned gone ->
                messages.send(
                        player,
                        Keys.PLOT_ABANDONED,
                        Text.placeholder("plot", gone.plot().id().toString()));
            case AbandonPlot.Outcome.NotTheOwner theirs ->
                messages.send(
                        player,
                        Keys.PLOT_ABANDON_NOT_OWNER,
                        Text.placeholder("owner", names.of(theirs.plot().owner())));
            case AbandonPlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
        }
    }

    /** What a grant ended as. */
    public void granted(Player player, GrantTrust.Outcome outcome) {
        switch (outcome) {
            case GrantTrust.Outcome.Granted given ->
                messages.send(
                        player,
                        Keys.PLOT_TRUSTED,
                        Text.placeholder("player", names.of(given.player())),
                        Text.placeholder("grades", gradeWords(player, given.grades())));
            case GrantTrust.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case GrantTrust.Outcome.NotAllowed refused -> messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
            case GrantTrust.Outcome.TheOwner owner -> messages.send(player, Keys.PLOT_TRUST_THE_OWNER);
            case GrantTrust.Outcome.OwnerOnlyGrade owned ->
                messages.send(
                        player,
                        Keys.PLOT_TRUST_OWNER_ONLY_GRADE,
                        Text.placeholder("grade", gradeWords(player, java.util.Set.of(owned.grade()))));
            case GrantTrust.Outcome.Banned banned ->
                messages.send(player, Keys.PLOT_TRUST_BANNED, Text.placeholder("player", names.of(banned.player())));
        }
    }

    /** What taking somebody off the list ended as. */
    public void revoked(Player player, RevokeTrust.Outcome outcome) {
        switch (outcome) {
            case RevokeTrust.Outcome.Revoked gone ->
                messages.send(player, Keys.PLOT_UNTRUSTED, Text.placeholder("player", names.of(gone.player())));
            case RevokeTrust.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case RevokeTrust.Outcome.NotAllowed refused -> messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
            case RevokeTrust.Outcome.NotAMember none ->
                messages.send(
                        player, Keys.PLOT_UNTRUST_NOT_A_MEMBER, Text.placeholder("player", names.of(none.player())));
            case RevokeTrust.Outcome.OwnerOnly owned -> messages.send(player, Keys.PLOT_UNTRUST_OWNER_ONLY);
        }
    }

    /** What a ban ended as. */
    public void banned(Player player, BanFromPlot.Outcome outcome) {
        switch (outcome) {
            case BanFromPlot.Outcome.Banned out ->
                messages.send(player, Keys.PLOT_BANNED, Text.placeholder("player", names.of(out.player())));
            case BanFromPlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case BanFromPlot.Outcome.NotTheOwner refused -> messages.send(player, Keys.PLOT_OWNER_ONLY);
            case BanFromPlot.Outcome.TheOwner owner -> messages.send(player, Keys.PLOT_BAN_THE_OWNER);
            case BanFromPlot.Outcome.AlreadyBanned already ->
                messages.send(player, Keys.PLOT_BAN_ALREADY, Text.placeholder("player", names.of(already.player())));
            case BanFromPlot.Outcome.TheyAreStaff staff ->
                messages.send(
                        player, Keys.PLOT_BAN_THEY_ARE_STAFF, Text.placeholder("player", names.of(staff.player())));
        }
    }

    /** What lifting a ban ended as. */
    public void lifted(Player player, LiftBan.Outcome outcome) {
        switch (outcome) {
            case LiftBan.Outcome.Lifted back ->
                messages.send(player, Keys.PLOT_UNBANNED, Text.placeholder("player", names.of(back.player())));
            case LiftBan.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case LiftBan.Outcome.NotTheOwner refused -> messages.send(player, Keys.PLOT_OWNER_ONLY);
            case LiftBan.Outcome.NotBanned none ->
                messages.send(player, Keys.PLOT_UNBAN_NOT_BANNED, Text.placeholder("player", names.of(none.player())));
        }
    }

    /** What naming a plot ended as. */
    public void renamed(Player player, RenamePlot.Outcome outcome) {
        switch (outcome) {
            case RenamePlot.Outcome.Renamed named ->
                named.plot()
                        .displayName()
                        .ifPresentOrElse(
                                name -> messages.send(player, Keys.PLOT_NAMED, Text.placeholder("name", name.value())),
                                () -> messages.send(player, Keys.PLOT_NAME_TAKEN_OFF));
            case RenamePlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case RenamePlot.Outcome.NotAllowed refused -> messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
        }
    }

    /** What setting a flag ended as. */
    public void flagSet(Player player, SetFlag.Outcome outcome, PlotWorldSpec world) {
        switch (outcome) {
            case SetFlag.Outcome.Set set -> {
                boolean now = PlotFlags.valueOf(set.flag(), java.util.Optional.of(set.plot()), world, unlockedByLevel);
                messages.send(
                        player,
                        set.value() == null ? Keys.PLOT_FLAG_CLEARED : Keys.PLOT_FLAG_SET,
                        Text.placeholder("flag", flagName(player, set.flag())),
                        Text.placeholder("state", onOrOff(player, now)));
            }
            case SetFlag.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case SetFlag.Outcome.NotAllowed refused -> messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
            case SetFlag.Outcome.Locked locked ->
                messages.send(player, Keys.PLOT_FLAG_LOCKED, Text.placeholder("flag", flagName(player, locked.flag())));
        }
    }

    /**
     * Every flag and where its value came from.
     *
     * <p>Where it came from matters as much as the value. An owner who turned a flag off and sees it on
     * needs to know whether they are looking at the world's default or at a lock, because one of those they
     * can change and the other they cannot.
     *
     * <p>Named in the reader's language, with the key beside it, because the key is what the flag command
     * takes. A list of keys alone read as English to every player on a server in any other language.
     */
    public void flags(Player player, java.util.Optional<Plot> plot, PlotWorldSpec world) {
        messages.send(player, Keys.PLOT_FLAG_HEADER);
        for (PlotFlag flag : PlotFlag.values()) {
            flag(player, flag, plot, world);
        }
    }

    /** One flag's line: its value here and where that value came from. */
    public void flag(Player player, PlotFlag flag, java.util.Optional<Plot> plot, PlotWorldSpec world) {
        boolean value = PlotFlags.valueOf(flag, plot, world, unlockedByLevel);
        messages.send(
                player,
                value ? Keys.PLOT_FLAG_ON : Keys.PLOT_FLAG_OFF,
                Text.placeholder("flag", flagName(player, flag)),
                Text.placeholder("key", flag.key()),
                Text.component("source", sourceOf(player, flag, plot, world)));
    }

    /**
     * A tag went on or came off.
     *
     * <p>Which of the two is read off the plot the use case handed back rather than remembered here. The
     * use case is what decided, and a second opinion about it is a second thing that can be wrong.
     */
    public void listingChanged(Player player, SetListing.Outcome outcome, PlotTag tag) {
        switch (outcome) {
            case SetListing.Outcome.Changed changed ->
                messages.send(
                        player,
                        changed.plot().listing().wears(tag) ? Keys.PLOT_TAG_ADDED : Keys.PLOT_TAG_REMOVED,
                        Text.placeholder("tag", tag.id()));
            case SetListing.Outcome.TooManyTags full ->
                messages.send(player, Keys.PLOT_TAG_FULL, Text.placeholder("limit", String.valueOf(full.limit())));
            default -> refusal(player, outcome);
        }
    }

    /** The gate moved, or it did not. */
    public void policySet(Player player, SetListing.Outcome outcome, VisitPolicy policy) {
        switch (outcome) {
            case SetListing.Outcome.Changed _, SetListing.Outcome.Unchanged _ ->
                messages.send(player, Keys.PLOT_POLICY_SET, Text.component("policy", policyWord(player, policy)));
            default -> refusal(player, outcome);
        }
    }

    /** The gallery was told to look away, or to look again. */
    public void hiddenSet(Player player, SetListing.Outcome outcome, boolean hidden) {
        switch (outcome) {
            case SetListing.Outcome.Changed _, SetListing.Outcome.Unchanged _ ->
                messages.send(player, hidden ? Keys.PLOT_HIDDEN : Keys.PLOT_LISTED);
            default -> refusal(player, outcome);
        }
    }

    /**
     * What this plot wears, and what else the operator offers.
     *
     * <p>Both halves, because a player who does not know a tag exists never asks for it. The available list
     * is the whole catalogue and not the part they may use: a tag they cannot put on is still a tag they
     * can go and look for in the gallery.
     */
    public void tags(Player player, java.util.Optional<Plot> plot, TagCatalogue catalogue) {
        messages.send(player, Keys.PLOT_TAG_HEADER);
        java.util.Set<PlotTag> worn = plot.map(held -> held.listing().tags()).orElse(java.util.Set.of());
        if (worn.isEmpty()) {
            messages.send(player, Keys.PLOT_TAG_NONE);
        }
        for (PlotTag tag : worn) {
            messages.send(player, Keys.PLOT_TAG_LINE, Text.placeholder("tag", tag.id()));
        }
        messages.send(player, Keys.PLOT_TAG_AVAILABLE_HEADER);
        for (TagCatalogue.Entry entry : catalogue.all()) {
            if (!worn.contains(entry.tag())) {
                messages.send(
                        player,
                        Keys.PLOT_TAG_LINE,
                        Text.placeholder("tag", entry.tag().id()));
            }
        }
    }

    /**
     * What came of writing, removing or pinning a note.
     *
     * <p>One method for the three verbs. They share five refusals, and a sentence written once cannot be
     * the one that drifts out of step with the others.
     *
     * <p>A refused note reads as the operator's rule and not as the sentence the domain threw. The domain
     * says "a note takes 120 characters at most" in English, to a log; a player reads a line from their own
     * catalogue, in their own language, with the number filled in.
     */
    public void note(Player player, Guestbook.Outcome outcome) {
        switch (outcome) {
            case Guestbook.Outcome.Written written -> messages.send(player, Keys.PLOT_NOTE_WRITTEN);
            case Guestbook.Outcome.Removed removed -> messages.send(player, Keys.PLOT_NOTE_REMOVED);
            case Guestbook.Outcome.Pinned pinned -> messages.send(player, Keys.PLOT_NOTE_PINNED);
            case Guestbook.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case Guestbook.Outcome.NotAVisitor building -> messages.send(player, Keys.PLOT_NOTE_YOUR_OWN);
            case Guestbook.Outcome.TooSoon soon ->
                messages.send(
                        player,
                        Keys.PLOT_NOTE_TOO_SOON,
                        Text.placeholder(
                                "left", String.valueOf(Math.max(1L, soon.left().toMinutes()))));
            case Guestbook.Outcome.TooLong full ->
                messages.send(player, Keys.PLOT_NOTE_TOO_LONG, Text.placeholder("limit", String.valueOf(full.limit())));
            case Guestbook.Outcome.NotAllowed refused -> messages.send(player, Keys.PLOT_NOTE_NOT_ALLOWED);
            case Guestbook.Outcome.HeldBack filtered -> messages.send(player, Keys.PLOT_GUESTBOOK_HELD_BACK);
            case Guestbook.Outcome.NotYours theirs -> messages.send(player, Keys.PLOT_NOTE_NOT_YOURS);
            case Guestbook.Outcome.NoSuchNote gone -> messages.send(player, Keys.PLOT_NOTE_NO_SUCH);
        }
    }

    /**
     * What came of a tip.
     *
     * <p>Only the person who paid is told here. Telling the builder needs the server, which is the
     * caller's, and a reply class that reached for one would be a reply class that cannot be tested.
     */
    public void tipped(Player player, TipBuilder.Outcome outcome) {
        switch (outcome) {
            case TipBuilder.Outcome.Tipped paid -> {
                messages.send(
                        player,
                        Keys.PLOT_TIP_PAID,
                        Text.placeholder("owner", names.of(paid.plot().owner())),
                        Text.placeholder("amount", ReadableMoney.of(paid.amount(), messages, player)));
            }
            case TipBuilder.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case TipBuilder.Outcome.NotAVisitor building -> messages.send(player, Keys.PLOT_TIP_YOUR_OWN);
            case TipBuilder.Outcome.NoSuchCurrency unknown ->
                messages.send(player, Keys.PLOT_TIP_NO_SUCH_CURRENCY, Text.placeholder("input", unknown.named()));
            case TipBuilder.Outcome.NotReady missing ->
                messages.send(
                        player,
                        Keys.PLOT_TIP_NOT_READY,
                        Text.placeholder(
                                "currency",
                                ReadableMoney.name(missing.currency().id(), messages, player)));
            case TipBuilder.Outcome.NotWhole whole ->
                messages.send(
                        player,
                        Keys.PLOT_TIP_NOT_WHOLE,
                        Text.placeholder(
                                "currency", ReadableMoney.name(whole.currency().id(), messages, player)));
            case TipBuilder.Outcome.OutOfRange range ->
                messages.send(
                        player,
                        Keys.PLOT_TIP_OUT_OF_RANGE,
                        Text.placeholder("least", ReadableMoney.number(range.least())),
                        Text.placeholder("most", ReadableMoney.number(range.most())));
            case TipBuilder.Outcome.NotEnough short_ ->
                messages.send(
                        player,
                        Keys.PLOT_TIP_NOT_ENOUGH,
                        Text.placeholder("held", short_.held().toString()));
            case TipBuilder.Outcome.OwnerAway away ->
                messages.send(
                        player,
                        Keys.PLOT_TIP_OWNER_AWAY,
                        Text.placeholder(
                                "currency", ReadableMoney.name(away.currency().id(), messages, player)));
            case TipBuilder.Outcome.PutBack back ->
                messages.send(
                        player,
                        Keys.PLOT_TIP_PUT_BACK,
                        Text.placeholder("amount", ReadableMoney.of(back.amount(), messages, player)));
            case TipBuilder.Outcome.Stuck stuck -> {
                logger.warn(
                        "event=tip_refund_failed player={} plot={} amount={}",
                        stuck.visitor(),
                        stuck.plot(),
                        stuck.amount());
                messages.send(
                        player,
                        Keys.PLOT_TIP_STUCK,
                        Text.placeholder("amount", ReadableMoney.of(stuck.amount(), messages, player)));
            }
            case TipBuilder.Outcome.Ready waiting -> {
                // Never handed to a player: it is what the money waits on, and the tip answers again once
                // the money has moved.
            }
        }
    }

    /** What a plot has been tipped, one line per currency. */
    public void tips(Player player, java.util.List<com.uxplima.plots.domain.Money> totals) {
        messages.send(player, Keys.PLOT_TIP_HEADER);
        if (totals.isEmpty()) {
            messages.send(player, Keys.PLOT_TIP_NONE);
            return;
        }
        for (com.uxplima.plots.domain.Money amount : totals) {
            messages.send(
                    player, Keys.PLOT_TIP_LINE, Text.placeholder("amount", ReadableMoney.of(amount, messages, player)));
        }
    }

    /**
     * What the next plot would cost, or that there is nothing to pay.
     *
     * <p>A world that prices in money this server cannot take reads as a refusal rather than as free,
     * because that is what it is: the claim would be turned away, and telling somebody a plot is free and
     * then refusing them is worse than telling them now.
     */
    public void price(Player player, PriceOfNextPlot.Answer answer) {
        switch (answer) {
            case PriceOfNextPlot.Answer.Free free -> messages.send(player, Keys.PLOT_PRICE_FREE);
            case PriceOfNextPlot.Answer.Costs costs ->
                messages.send(
                        player,
                        Keys.PLOT_PRICE_NEXT,
                        Text.placeholder("price", ReadableMoney.of(costs.amount(), messages, player)));
            case PriceOfNextPlot.Answer.NoSuchWorld none -> messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
            case PriceOfNextPlot.Answer.CannotBePaid wanted ->
                messages.send(
                        player,
                        Keys.PLOT_PRICE_CANNOT_BE_PAID,
                        Text.placeholder("currency", ReadableMoney.name(wanted.wanted(), messages, player)));
        }
    }

    /**
     * What came of opening, closing, joining or leaving a session.
     *
     * <p>Four verbs and one method, because they share six refusals. The length is drawn in minutes
     * everywhere, which is the unit the command takes and the unit the operator's cap is written in.
     */
    public void session(Player player, BuildSessions.Outcome outcome) {
        switch (outcome) {
            case BuildSessions.Outcome.Opened opened ->
                messages.send(
                        player,
                        Keys.PLOT_SESSION_OPENED,
                        Text.placeholder(
                                "length",
                                String.valueOf(opened.session().length().toMinutes())),
                        Text.placeholder("command", commandLine("session-join")));
            case BuildSessions.Outcome.Closed closed -> messages.send(player, Keys.PLOT_SESSION_CLOSED);
            case BuildSessions.Outcome.Joined joined ->
                messages.send(
                        player, Keys.PLOT_SESSION_JOINED, Text.placeholder("left", minutesLeft(joined.session())));
            case BuildSessions.Outcome.Left left -> messages.send(player, Keys.PLOT_SESSION_LEFT);
            case BuildSessions.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case BuildSessions.Outcome.NotYours theirs -> messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
            case BuildSessions.Outcome.TooLong capped ->
                messages.send(
                        player,
                        Keys.PLOT_SESSION_TOO_LONG,
                        Text.placeholder(
                                "longest", String.valueOf(capped.longest().toMinutes())));
            case BuildSessions.Outcome.NotOpen closed -> messages.send(player, Keys.PLOT_SESSION_NOT_OPEN);
            case BuildSessions.Outcome.Full full ->
                messages.send(
                        player, Keys.PLOT_SESSION_FULL, Text.placeholder("most", String.valueOf(full.mostGuests())));
            case BuildSessions.Outcome.AlreadyBuilds already -> messages.send(player, Keys.PLOT_SESSION_ALREADY_BUILDS);
        }
    }

    /** What a session says about itself when somebody asks, or that there is none. */
    public void sessionRunning(Player player, java.util.Optional<BuildSession> session, java.time.Instant now) {
        if (session.isEmpty()) {
            messages.send(player, Keys.PLOT_SESSION_NOT_OPEN);
            return;
        }
        messages.send(
                player,
                Keys.PLOT_SESSION_RUNNING,
                Text.placeholder(
                        "left", String.valueOf(session.get().leftAt(now).toMinutes())),
                Text.placeholder("guests", String.valueOf(session.get().guests().size())));
    }

    /**
     * How many whole minutes a session has left, which is never under one while it is open.
     *
     * <p>Read off the session's own length rather than a clock, because a reply class that held one would
     * be a reply class a test has to build a clock for, and the number a player wants is "about this long"
     * rather than "to the second".
     */
    private static String minutesLeft(BuildSession session) {
        return String.valueOf(Math.max(1L, session.length().toMinutes()));
    }

    /** The two refusals every listing change shares, said once. */
    private void refusal(Player player, SetListing.Outcome outcome) {
        if (outcome instanceof SetListing.Outcome.NotClaimed) {
            messages.send(player, Keys.PLOT_NOT_CLAIMED);
            return;
        }
        messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
    }

    /** What a policy is called in the reader's own language. */
    private net.kyori.adventure.text.Component policyWord(Player reader, VisitPolicy policy) {
        Keys key =
                switch (policy) {
                    case OPEN -> Keys.PLOT_POLICY_OPEN;
                    case TRUSTED -> Keys.PLOT_POLICY_TRUSTED;
                    case CLOSED -> Keys.PLOT_POLICY_CLOSED;
                };
        return messages.render(reader, key);
    }

    private net.kyori.adventure.text.Component sourceOf(
            Player reader, PlotFlag flag, java.util.Optional<Plot> plot, PlotWorldSpec world) {
        if (world.isLocked(flag)) {
            return messages.render(reader, Keys.PLOT_FLAG_FROM_LOCK);
        }
        boolean setHere = plot.flatMap(held -> held.flag(flag)).isPresent();
        return messages.render(reader, setHere ? Keys.PLOT_FLAG_FROM_PLOT : Keys.PLOT_FLAG_FROM_WORLD);
    }

    /** The word for a flag's value, out of the catalogue rather than written here. */
    private String onOrOff(Player reader, boolean value) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, value ? Keys.PLOT_FLAG_ON_WORD : Keys.PLOT_FLAG_OFF_WORD));
    }

    /** What a piece of block work ended as. */
    public void workFinished(Player player, com.uxplima.plots.adapter.outbound.work.PlotWorkQueue.Outcome outcome) {
        if (!outcome.finished()) {
            messages.send(player, Keys.PLOT_RESET_FAILED);
            return;
        }
        messages.send(
                player,
                Keys.PLOT_RESET_DONE,
                Text.placeholder("plot", outcome.plot().toString()),
                Text.placeholder("changed", String.valueOf(outcome.blocksChanged())));
    }

    /** What a rating ended as. */
    public void rated(Player player, RatePlot.Outcome outcome) {
        switch (outcome) {
            case RatePlot.Outcome.Rated done ->
                messages.send(
                        player,
                        done.changed() ? Keys.PLOT_RATE_CHANGED : Keys.PLOT_RATED,
                        Text.placeholder("stars", done.rating().stars().toString()));
            case RatePlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case RatePlot.Outcome.YourOwn own -> messages.send(player, Keys.PLOT_RATE_YOUR_OWN);
            case RatePlot.Outcome.YouBuildHere member -> messages.send(player, Keys.PLOT_RATE_YOU_BUILD_HERE);
            case RatePlot.Outcome.StayLonger stay ->
                messages.send(
                        player,
                        Keys.PLOT_RATE_STAY_LONGER,
                        Text.placeholder("needed", String.valueOf(stay.needed().toSeconds())),
                        Text.placeholder("stood", String.valueOf(stay.stood().toSeconds())));
            case RatePlot.Outcome.WaitToChange wait ->
                messages.send(
                        player,
                        Keys.PLOT_RATE_WAIT,
                        Text.placeholder(
                                "left", String.valueOf(Math.max(1L, wait.left().toMinutes()))));
            case RatePlot.Outcome.NoSuchCategory wrong ->
                messages.send(
                        player,
                        Keys.PLOT_RATE_NO_SUCH_PART,
                        Text.placeholder("named", wrong.named()),
                        Text.placeholder("asked", String.join(", ", wrong.asked())));
        }
    }

    /**
     * What happened when somebody followed, stopped following, or asked for quiet.
     *
     * <p>Muting and unmuting share one outcome, because they are one call with a boolean, and the two
     * lines are told apart here rather than in the use case. A use case that returned two records for one
     * question would be a use case shaped by its wording.
     */
    public void followed(Player player, Following.Outcome outcome, String who) {
        switch (outcome) {
            case Following.Outcome.Started started ->
                messages.send(player, Keys.PLOT_FOLLOW_STARTED, Text.placeholder("player", who));
            case Following.Outcome.Stopped stopped ->
                messages.send(player, Keys.PLOT_FOLLOW_STOPPED, Text.placeholder("player", who));
            case Following.Outcome.Already already ->
                messages.send(player, Keys.PLOT_FOLLOW_ALREADY, Text.placeholder("player", who));
            case Following.Outcome.NotFollowing none ->
                messages.send(player, Keys.PLOT_FOLLOW_NOT_FOLLOWING, Text.placeholder("player", who));
            case Following.Outcome.Themselves own -> messages.send(player, Keys.PLOT_FOLLOW_YOURSELF);
            case Following.Outcome.TooMany many ->
                messages.send(player, Keys.PLOT_FOLLOW_TOO_MANY, Text.placeholder("most", String.valueOf(many.most())));
            case Following.Outcome.Muted muted ->
                messages.send(
                        player,
                        muted.follow().muted() ? Keys.PLOT_FOLLOW_MUTED : Keys.PLOT_FOLLOW_UNMUTED,
                        Text.placeholder("player", who));
        }
    }

    /** Who somebody follows, with the quiet ones marked so they know why they hear nothing. */
    public void following(Player player, List<com.uxplima.plots.domain.social.Follow> held) {
        messages.send(player, Keys.PLOT_FOLLOW_HEADER);
        if (held.isEmpty()) {
            messages.send(player, Keys.PLOT_FOLLOW_NONE);
            return;
        }
        for (com.uxplima.plots.domain.social.Follow one : held) {
            messages.send(
                    player,
                    one.muted() ? Keys.PLOT_FOLLOW_LINE_MUTED : Keys.PLOT_FOLLOW_LINE,
                    Text.placeholder("player", names.of(one.builder())));
        }
    }

    /**
     * What came of choosing how a plot feels.
     *
     * @param choice what the chosen entry is called in the catalogue, or blank when the choice came off
     */
    public void felt(Player player, SetPersonality.Outcome outcome, Kind kind, String choice) {
        String kindWord = com.uxplima.plots.adapter.outbound.KindWords.of(kind, messages, player);
        switch (outcome) {
            case SetPersonality.Outcome.Changed done -> {
                if (choice.isBlank()) {
                    messages.send(player, Keys.PLOT_FEEL_CLEARED, Text.placeholder("kind", kindWord));
                } else {
                    messages.send(
                            player,
                            Keys.PLOT_FEEL_SET,
                            Text.placeholder("kind", kindWord),
                            Text.placeholder(
                                    "choice",
                                    com.uxplima.plots.adapter.outbound.EntryWords.of(choice, messages, player)));
                }
            }
            case SetPersonality.Outcome.Unchanged same -> messages.send(player, Keys.PLOT_FEEL_UNCHANGED);
            case SetPersonality.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case SetPersonality.Outcome.NotAllowed theirs -> messages.send(player, Keys.PLOT_NOT_YOURS_TO_SET);
            case SetPersonality.Outcome.NotOnOffer nothing ->
                messages.send(
                        player,
                        Keys.PLOT_FEEL_NOT_ON_OFFER,
                        Text.placeholder("kind", kindWord),
                        Text.placeholder("input", nothing.named()));
        }
    }

    /**
     * What the operator offers of one kind.
     *
     * <p>Everything on the list, whether or not this player may use it. Somebody who cannot see what they
     * have not unlocked cannot want it, and a list that changed shape per player is a list nobody can help
     * a friend with.
     */
    public void feelings(Player player, Kind kind, com.uxplima.plots.adapter.outbound.PersonalityCatalogue on) {
        messages.send(player, Keys.PLOT_FEEL_HEADER);
        List<com.uxplima.plots.adapter.outbound.PersonalityCatalogue.Entry> entries = on.of(kind);
        if (entries.isEmpty()) {
            messages.send(player, Keys.PLOT_FEEL_NONE);
            return;
        }
        for (com.uxplima.plots.adapter.outbound.PersonalityCatalogue.Entry entry : entries) {
            messages.send(
                    player,
                    Keys.PLOT_FEEL_LINE,
                    Text.placeholder("id", entry.id()),
                    Text.placeholder(
                            "word", com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, player)));
        }
    }

    /**
     * Everything this player has bought, which is theirs on every plot they will ever hold.
     *
     * <p>Each thing by its name and the shelf it came off, in the reader's words. The list said "music cat", the two
     * ids a command takes, under a header that read as the plots somebody owns.
     *
     * @param offers what is on offer by shelf and id; a thing nobody sells any more is named by its id
     */
    public void owned(
            Player player,
            List<com.uxplima.plots.domain.shop.Unlock> owned,
            java.util.function.BiFunction<String, String, java.util.Optional<com.uxplima.plots.domain.shop.Offer>>
                    offers) {
        messages.send(player, Keys.SHOP_OWNED_HEADER);
        if (owned.isEmpty()) {
            messages.send(player, Keys.SHOP_OWNED_NONE);
            return;
        }
        for (com.uxplima.plots.domain.shop.Unlock one : owned) {
            String word = offers.apply(one.kind(), one.entry())
                    .map(offer -> com.uxplima.plots.adapter.outbound.EntryWords.of(offer.word(), messages, player))
                    .orElse(one.entry());
            messages.send(
                    player,
                    Keys.SHOP_OWNED_LINE,
                    Text.placeholder("word", word),
                    Text.placeholder(
                            "kind",
                            com.uxplima.plots.adapter.outbound.EntryWords.of(
                                    "@menu.shop." + one.kind() + ".title", messages, player)),
                    Text.placeholder("id", one.entry()));
        }
    }

    /** The info page: one key per line, so a translator can reword any of them on its own. */
    public void info(Player player, Plot plot, PlotScore score) {
        messages.send(player, Keys.PLOT_INFO_HEADER);
        messages.send(
                player, Keys.PLOT_INFO_ID, Text.placeholder("plot", plot.id().toString()));
        messages.send(player, Keys.PLOT_INFO_OWNER, Text.placeholder("owner", names.of(plot.owner())));
        plot.displayName()
                .map(PlotName::value)
                .ifPresent(name -> messages.send(player, Keys.PLOT_INFO_NAME, Text.placeholder("name", name)));
        messages.send(
                player,
                Keys.PLOT_INFO_CLAIMED,
                Text.placeholder(
                        "when",
                        ReadableDates.day(
                                plot.claimedAt(), messages.localeOf(player), java.time.ZoneId.systemDefault())));
        messages.send(player, Keys.PLOT_INFO_MEMBERS, Text.component("members", membersOf(player, plot)));
        messages.send(player, Keys.PLOT_INFO_BANNED, Text.component("banned", namesOf(player, plot.banned())));
        if (redstonePaused.test(plot.id())) {
            messages.send(player, Keys.PLOT_INFO_REDSTONE_PAUSED);
        }
        sendScore(player, score);
    }

    /**
     * What people think of it, or that nobody has said.
     *
     * <p>One line for the whole, and one more for each part a server asks for. A part nobody has scored
     * is not drawn: it has no average, and drawing a zero beside four real numbers would read as a part
     * everybody hated.
     */
    private void sendScore(Player player, PlotScore score) {
        if (!score.rated()) {
            messages.send(player, Keys.PLOT_INFO_UNRATED);
            return;
        }
        messages.send(
                player,
                Keys.PLOT_INFO_RATING,
                Text.placeholder("average", String.format(java.util.Locale.ROOT, "%.1f", score.average())),
                Text.placeholder("votes", String.valueOf(score.votes())));
        score.byCategory()
                .forEach((part, average) -> messages.send(
                        player,
                        Keys.PLOT_INFO_RATING_PART,
                        Text.placeholder(
                                "part", com.uxplima.plots.adapter.outbound.CategoryWords.of(part, messages, player)),
                        Text.placeholder("average", String.format(java.util.Locale.ROOT, "%.1f", average))));
    }

    private Component membersOf(Player reader, Plot plot) {
        List<Component> written = new ArrayList<>();
        for (Map.Entry<UUID, Set<TrustGrade>> member : plot.members().entrySet()) {
            written.add(Component.text(names.of(member.getKey()) + " (" + gradeWords(reader, member.getValue()) + ")"));
        }
        return join(reader, written);
    }

    private Component namesOf(Player reader, Set<UUID> players) {
        List<Component> written = new ArrayList<>();
        for (UUID player : players) {
            written.add(Component.text(names.of(player)));
        }
        return join(reader, written);
    }

    /** One line out of a list, with the separator and the empty case both out of the catalogue. */
    private Component join(Player reader, List<Component> written) {
        if (written.isEmpty()) {
            return messages.render(reader, Keys.PLOT_INFO_NOBODY);
        }
        return Component.join(JoinConfiguration.separator(messages.render(reader, Keys.PLOT_INFO_SEPARATOR)), written);
    }

    /**
     * A member's grades as a reader reads them: each grade's own word out of the catalogue, in grade order.
     *
     * <p>Plain text, because a window's placeholder takes text. The keys a command takes are English on
     * purpose, since they are typed. A window that shows what somebody may do is read, and it used to show
     * those typed keys to every language.
     */
    public String gradeWords(Player reader, Set<TrustGrade> grades) {
        Objects.requireNonNull(reader, "reader");
        Objects.requireNonNull(grades, "grades");
        net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer plain =
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        String separator = plain.serialize(messages.render(reader, Keys.PLOT_GRADE_WORD_SEPARATOR));
        return grades.stream()
                .sorted()
                .map(grade -> plain.serialize(messages.render(reader, wordFor(grade))))
                .collect(Collectors.joining(separator));
    }

    /** Whether a plot's gate is open, read the way every other flag on it is: the plot, the world, the level. */
    public boolean entryIsOpen(Plot plot, PlotWorldSpec world) {
        return PlotFlags.valueOf(PlotFlag.ENTRY, java.util.Optional.of(plot), world, unlockedByLevel);
    }

    /** A flag's name in the reader's language, for a window that shows it rather than a command that takes it. */
    public String flagName(Player reader, PlotFlag flag) {
        return com.uxplima.plots.adapter.inbound.FlagNames.of(messages, reader, flag);
    }

    /** What a flag does, for the line under its name in the flags window. */
    public String flagDescription(Player reader, PlotFlag flag) {
        return com.uxplima.plots.adapter.inbound.FlagNames.description(messages, reader, flag);
    }

    private static Keys wordFor(TrustGrade grade) {
        return switch (grade) {
            case BUILD -> Keys.PLOT_GRADE_WORD_BUILD;
            case INTERACT -> Keys.PLOT_GRADE_WORD_INTERACT;
            case CONTAINER -> Keys.PLOT_GRADE_WORD_CONTAINER;
            case SETTINGS -> Keys.PLOT_GRADE_WORD_SETTINGS;
        };
    }

    private static String number(int value) {
        return String.valueOf(value);
    }
}
