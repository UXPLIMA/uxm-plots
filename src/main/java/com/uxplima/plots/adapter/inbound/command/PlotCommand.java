package com.uxplima.plots.adapter.inbound.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.PlotTeleports;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.FindFreePlot;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.world.PlotWorldSpec;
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
import com.uxplima.uxmlib.text.language.LanguageChoices;
import com.uxplima.uxmlib.text.language.LanguageNames;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.Nullable;

/**
 * What a player types. Every verb a plot has hangs off this root.
 *
 * <p>An adapter translates: it turns a command into a call on a use case and turns the outcome back into a
 * message. It holds no rule of its own, which is why every rule below it can be proved without a server.
 *
 * <p>The label is the default and not the truth. An operator renames, aliases or disables it in
 * {@code commands.conf}, and nothing in this class changes.
 */
@FromConfig(value = PlotCommand.KEY, fallbackName = "plot", description = "Claim and manage a plot")
public final class PlotCommand {

    /** The key this command is named under in {@code commands.conf}. */
    public static final String KEY = "plot";

    private final Messages messages;
    private final LanguageChoices choices;
    private final PluginSettings settings;
    private final PlotLocations where;
    private final PlotRepository plots;
    private final ClaimPlot claim;
    private final AbandonPlot abandon;
    private final Scheduler scheduler;
    private final PlayerDirectory names;
    private final FindFreePlot free;
    private final PlotTeleports teleports;
    private final PlotWorlds worlds;

    public PlotCommand(
            Messages messages,
            LanguageChoices choices,
            PluginSettings settings,
            PlotLocations where,
            PlotRepository plots,
            ClaimPlot claim,
            AbandonPlot abandon,
            Scheduler scheduler,
            PlayerDirectory names,
            FindFreePlot free,
            PlotTeleports teleports,
            PlotWorlds worlds) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.choices = Objects.requireNonNull(choices, "choices");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.where = Objects.requireNonNull(where, "where");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.claim = Objects.requireNonNull(claim, "claim");
        this.abandon = Objects.requireNonNull(abandon, "abandon");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.names = Objects.requireNonNull(names, "names");
        this.free = Objects.requireNonNull(free, "free");
        this.teleports = Objects.requireNonNull(teleports, "teleports");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
    }

    /**
     * Take the nearest plot nobody has, and go and stand on it.
     *
     * <p>It searches outward from where the player is standing rather than handing out the next index in a
     * counter, so a new player lands beside the roads they can already see. A world whose plots near them
     * are all taken says so rather than sending them to the far edge of the map.
     */
    @Subcommand("auto")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void auto(Sender sender) {
        Player player = player(sender);
        // Where the player is belongs to the region ticking them, so it is read here, once, on the thread
        // the command ran on. Asking for it on the async lane throws "No currently ticking region" under
        // Folia, and AsyncLaneAsksNoRegionTest fails the build over the crossing rather than the symptom.
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(standing.getWorld().getName());
        if (world.isEmpty()) {
            messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
            return;
        }
        PlotWorldSpec spec = world.get();
        searchAndClaim(player, spec, spec.grid().nearestPlot(standing.getBlockX(), standing.getBlockZ()));
    }

    /** The half of the auto claim that reads the storage, which is the half that belongs on the async lane. */
    private void searchAndClaim(Player player, PlotWorldSpec spec, PlotCoordinates from) {
        scheduler.async(() -> {
            Optional<PlotId> found =
                    free.nearest(spec.world(), from, settings.current().plots().autoSearchRings());
            if (found.isEmpty()) {
                messages.send(player, Keys.PLOT_AUTO_NONE_FREE);
                return;
            }
            PlotId id = found.get();
            switch (claim.run(player.getUniqueId(), id)) {
                case ClaimPlot.Outcome.Claimed taken -> {
                    messages.send(player, Keys.PLOT_CLAIMED, Text.placeholder("plot", id.toString()));
                    goTo(player, spec, id);
                }
                case ClaimPlot.Outcome.WorldLimitReached full ->
                    messages.send(
                            player,
                            Keys.PLOT_CLAIM_WORLD_LIMIT,
                            Text.placeholder("limit", String.valueOf(full.limit())));
                case ClaimPlot.Outcome.TotalLimitReached full ->
                    messages.send(
                            player,
                            Keys.PLOT_CLAIM_TOTAL_LIMIT,
                            Text.placeholder("limit", String.valueOf(full.limit())));
                // Somebody took it between the search and the claim. Telling them to try again is the
                // honest answer: the search is not a reservation and pretending otherwise would need one.
                case ClaimPlot.Outcome.AlreadyClaimed held -> messages.send(player, Keys.PLOT_AUTO_NONE_FREE);
                case ClaimPlot.Outcome.NotAPlotWorld none -> messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
            }
        });
    }

    /** Go to one of your own plots. Without a number, the first one you claimed. */
    @Subcommand("home")
    @Permission("uxmplots.home")
    @PlayerOnly
    public void home(Sender sender, @Arg(value = "number", optional = true, def = "1", min = 1) int number) {
        Player player = player(sender);
        scheduler.async(() -> {
            List<Plot> mine = plots.ownedBy(player.getUniqueId());
            if (mine.isEmpty()) {
                messages.send(player, Keys.PLOT_NONE_OF_YOUR_OWN);
                return;
            }
            if (number < 1 || number > mine.size()) {
                messages.send(
                        player,
                        Keys.PLOT_NO_SUCH_PLOT_OF_YOURS,
                        Text.placeholder("count", String.valueOf(mine.size())),
                        Text.placeholder("index", String.valueOf(number)));
                return;
            }
            send(player, mine.get(number - 1).id());
        });
    }

    /** Go to a plot by its id, such as creative:-3;5. */
    @Subcommand("tp")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void tp(Sender sender, @Arg("plot") String written) {
        Player player = player(sender);
        Optional<PlotId> parsed = PlotId.parse(written);
        if (parsed.isEmpty()) {
            messages.send(player, Keys.PLOT_UNKNOWN_PLOT, Text.placeholder("input", written));
            return;
        }
        scheduler.async(() -> send(player, parsed.get()));
    }

    /** Go to somebody else's plot. Without a number, the first one they claimed. */
    @Subcommand("visit")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void visit(
            Sender sender,
            @Arg("player") @SuggestUsing(PlayerNames.KEY) String who,
            @Arg(value = "number", optional = true, def = "1", min = 1) int number) {
        Player player = player(sender);
        scheduler.async(() -> {
            Optional<UUID> found = names.idOf(who);
            if (found.isEmpty()) {
                messages.send(player, Keys.PLOT_UNKNOWN_PLAYER, Text.placeholder("name", who));
                return;
            }
            List<Plot> theirs = plots.ownedBy(found.get());
            if (theirs.isEmpty()) {
                messages.send(player, Keys.PLOT_THEY_HAVE_NONE, Text.placeholder("name", who));
                return;
            }
            if (number < 1 || number > theirs.size()) {
                messages.send(
                        player,
                        Keys.PLOT_NO_SUCH_PLOT_OF_YOURS,
                        Text.placeholder("count", String.valueOf(theirs.size())),
                        Text.placeholder("index", String.valueOf(number)));
                return;
            }
            send(player, theirs.get(number - 1).id());
        });
    }

    /**
     * Send a player to a plot, unless that plot has banned them.
     *
     * <p>The ban is checked here rather than in the teleport, because the teleport is a mechanism and being
     * unwelcome is a rule. An owner who has banned somebody expects the ban to keep them off the plot and
     * not merely to stop them building on it.
     */
    private void send(Player player, PlotId id) {
        Optional<Plot> held = plots.find(id);
        if (held.isPresent() && held.get().isBanned(player.getUniqueId())) {
            messages.send(player, Keys.PLOT_BANNED_FROM_IT);
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(id.world());
        if (world.isEmpty()) {
            messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
            return;
        }
        goTo(player, world.get(), id);
    }

    /**
     * The teleport itself, which says whether it worked.
     *
     * <p>Both endings are answered inside the handler, the refusal and the exception alike, so the future
     * this hands back carries nothing anybody could act on. That is why it is dropped here and nowhere
     * else: a future dropped without a handler would swallow the reason the teleport failed.
     */
    @SuppressWarnings("FutureReturnValueIgnored")
    private void goTo(Player player, PlotWorldSpec spec, PlotId id) {
        teleports.send(player, spec, id).whenComplete((arrived, failure) -> {
            if (failure != null || !Boolean.TRUE.equals(arrived)) {
                messages.send(player, Keys.PLOT_TELEPORT_FAILED);
                return;
            }
            messages.send(player, Keys.PLOT_TELEPORTED, Text.placeholder("plot", id.toString()));
        });
    }

    /**
     * Take the plot you are standing on.
     *
     * <p>The work runs on the async lane because it writes a row, and the answer is sent from there: a
     * player who waited for a database is a player whose region thread did not.
     */
    @Subcommand("claim")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void claim(Sender sender) {
        Player player = player(sender);
        inThePlotUnder(player)
                .ifPresent(id -> scheduler.async(() -> {
                    switch (claim.run(player.getUniqueId(), id)) {
                        case ClaimPlot.Outcome.Claimed taken ->
                            messages.send(
                                    player,
                                    Keys.PLOT_CLAIMED,
                                    Text.placeholder("plot", taken.plot().id().toString()));
                        case ClaimPlot.Outcome.AlreadyClaimed held ->
                            messages.send(
                                    player,
                                    Keys.PLOT_CLAIM_TAKEN,
                                    Text.placeholder(
                                            "owner", names.of(held.plot().owner())));
                        case ClaimPlot.Outcome.WorldLimitReached full ->
                            messages.send(
                                    player,
                                    Keys.PLOT_CLAIM_WORLD_LIMIT,
                                    Text.placeholder("limit", String.valueOf(full.limit())));
                        case ClaimPlot.Outcome.TotalLimitReached full ->
                            messages.send(
                                    player,
                                    Keys.PLOT_CLAIM_TOTAL_LIMIT,
                                    Text.placeholder("limit", String.valueOf(full.limit())));
                        case ClaimPlot.Outcome.NotAPlotWorld none -> messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
                    }
                }));
    }

    /** Give the plot you are standing on back. */
    @Subcommand("abandon")
    @Permission("uxmplots.abandon")
    @PlayerOnly
    public void abandon(Sender sender) {
        Player player = player(sender);
        inThePlotUnder(player)
                .ifPresent(id -> scheduler.async(() -> {
                    switch (abandon.run(player.getUniqueId(), id)) {
                        case AbandonPlot.Outcome.Abandoned gone ->
                            messages.send(
                                    player,
                                    Keys.PLOT_ABANDONED,
                                    Text.placeholder("plot", gone.plot().id().toString()));
                        case AbandonPlot.Outcome.NotTheOwner theirs ->
                            messages.send(
                                    player,
                                    Keys.PLOT_ABANDON_NOT_OWNER,
                                    Text.placeholder(
                                            "owner", names.of(theirs.plot().owner())));
                        case AbandonPlot.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
                    }
                }));
    }

    /** Read who owns the plot you are standing on, and who may do what on it. */
    @Subcommand("info")
    @Permission("uxmplots.info")
    @PlayerOnly
    public void info(Sender sender) {
        Player player = player(sender);
        inThePlotUnder(player)
                .ifPresent(id -> scheduler.async(() -> {
                    Optional<Plot> held = plots.find(id);
                    if (held.isEmpty()) {
                        messages.send(player, Keys.PLOT_INFO_UNCLAIMED, Text.placeholder("plot", id.toString()));
                        return;
                    }
                    sendInfo(player, held.get());
                }));
    }

    /** The six lines of an info page, each its own key so a translator can reorder the page. */
    private void sendInfo(Player player, Plot plot) {
        messages.send(player, Keys.PLOT_INFO_HEADER);
        messages.send(
                player, Keys.PLOT_INFO_ID, Text.placeholder("plot", plot.id().toString()));
        messages.send(player, Keys.PLOT_INFO_OWNER, Text.placeholder("owner", names.of(plot.owner())));
        plot.displayName()
                .ifPresent(name -> messages.send(player, Keys.PLOT_INFO_NAME, Text.placeholder("name", name.value())));
        messages.send(
                player,
                Keys.PLOT_INFO_CLAIMED,
                Text.placeholder("when", plot.claimedAt().toString()));
        messages.send(player, Keys.PLOT_INFO_MEMBERS, Text.component("members", listOfMembers(player, plot)));
        messages.send(player, Keys.PLOT_INFO_BANNED, Text.component("banned", listOfNames(player, plot.banned())));
    }

    private Component listOfMembers(Player reader, Plot plot) {
        List<Component> written = new ArrayList<>();
        for (Map.Entry<UUID, Set<TrustGrade>> member : plot.members().entrySet()) {
            String grades =
                    member.getValue().stream().map(TrustGrade::key).sorted().collect(Collectors.joining("/"));
            written.add(Component.text(names.of(member.getKey()) + " (" + grades + ")"));
        }
        return join(reader, written);
    }

    private Component listOfNames(Player reader, Set<UUID> players) {
        List<Component> written = new ArrayList<>();
        for (UUID player : players) {
            written.add(Component.text(names.of(player)));
        }
        return join(reader, written);
    }

    /** One line out of a list, with the separator and the empty case both coming out of the catalogue. */
    private Component join(Player reader, List<Component> written) {
        if (written.isEmpty()) {
            return messages.render(reader, Keys.PLOT_INFO_NOBODY);
        }
        return Component.join(JoinConfiguration.separator(messages.render(reader, Keys.PLOT_INFO_SEPARATOR)), written);
    }

    /**
     * The plot the player is standing in, or empty after saying why there is none.
     *
     * <p>The two refusals are kept apart on purpose. A player on a road is told to step onto a plot; a
     * player in a survival world is told there are no plots here. One sentence for both is what makes a
     * plugin feel like it is not listening.
     */
    private Optional<PlotId> inThePlotUnder(Player player) {
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            // An entity with no location is a player who has already left. There is nobody to answer.
            return Optional.empty();
        }
        return switch (where.at(standing)) {
            case PlotLocations.Where.InAPlot inside -> Optional.of(inside.plot());
            case PlotLocations.Where.OnARoad road -> {
                messages.send(player, Keys.PLOT_NOT_IN_A_PLOT);
                yield Optional.empty();
            }
            case PlotLocations.Where.NotAPlotWorld none -> {
                messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
                yield Optional.empty();
            }
        };
    }

    /**
     * Say what language this player reads, and what else this server has.
     *
     * <p>The branch sits under this plugin's own root and not under a bare {@code /lang}, because sixteen
     * plugins that each registered {@code /lang} would collide and the last one enabled would win. A server
     * that runs uxmLang gets one command for the whole network as well, and this branch still answers.
     */
    @Subcommand("lang")
    @Permission("uxmplots.language")
    @PlayerOnly
    public void language(Sender sender) {
        Player player = player(sender);
        messages.send(
                player,
                Keys.LANGUAGE_CURRENT,
                Text.placeholder("language", LanguageNames.of(messages.localeOf(player))));
        messages.send(player, Keys.LANGUAGE_CHOICES, Text.component("languages", available(player)));
    }

    /** Read this plugin in one language, whatever the client is set to. */
    @Subcommand("lang set")
    @Permission("uxmplots.language")
    @PlayerOnly
    public void setLanguage(Sender sender, @Arg("language") @SuggestUsing(LanguageSuggestions.KEY) String language) {
        Player player = player(sender);
        if (refusedBecauseForced(player)) {
            return;
        }
        Optional<Locale> wanted = choices.parse(language);
        if (wanted.isEmpty()) {
            messages.send(
                    player,
                    Keys.LANGUAGE_UNKNOWN,
                    Text.placeholder("input", language),
                    Text.component("languages", available(player)));
            return;
        }
        Locale locale = wanted.get();
        if (locale.equals(messages.localeOf(player))) {
            messages.send(player, Keys.LANGUAGE_ALREADY, Text.placeholder("language", LanguageNames.of(locale)));
            return;
        }
        choices.choose(player.getUniqueId(), locale);
        // Sent after the change, so the line that confirms it is already in the language they picked.
        messages.send(player, Keys.LANGUAGE_CHANGED, Text.placeholder("language", LanguageNames.of(locale)));
    }

    /** Follow the client again, as a player who never chose anything does. */
    @Subcommand("lang reset")
    @Permission("uxmplots.language")
    @PlayerOnly
    public void resetLanguage(Sender sender) {
        Player player = player(sender);
        if (refusedBecauseForced(player)) {
            return;
        }
        choices.reset(player.getUniqueId());
        messages.send(player, Keys.LANGUAGE_RESET);
    }

    /**
     * Every language this plugin found, in one line.
     *
     * <p>The separator is a message key rather than a comma in the code, because a language that reads right
     * to left, or one that punctuates a list differently, needs its own.
     */
    private Component available(Player player) {
        Component separator = messages.render(player, Keys.LANGUAGE_SEPARATOR);
        return Component.join(
                JoinConfiguration.separator(separator),
                choices.available().stream()
                        .map(locale -> Component.text(LanguageNames.of(locale)))
                        .toList());
    }

    /**
     * Say nothing can be chosen when the operator has forced one language.
     *
     * <p>The branch still exists on such a server, because taking it away would leave a player who types it
     * with the server's own red error and no reason. It answers instead, in our words.
     */
    private boolean refusedBecauseForced(Player player) {
        Optional<Locale> forced = settings.current().language().forcedLocale();
        if (forced.isEmpty()) {
            return false;
        }
        messages.send(player, Keys.LANGUAGE_FORCED, Text.placeholder("language", LanguageNames.of(forced.get())));
        return true;
    }

    /**
     * The player behind the sender.
     *
     * <p>{@code @PlayerOnly} has already refused a console sender before the method runs, so this cast cannot
     * fail. The check is here so that a future change which drops the annotation fails loudly rather than
     * throwing a {@code ClassCastException} at a player.
     */
    private Player player(Sender sender) {
        if (sender.bukkit() instanceof Player player) {
            return player;
        }
        throw new IllegalStateException(
                "a player-only command reached a " + sender.bukkit().getClass());
    }
}
