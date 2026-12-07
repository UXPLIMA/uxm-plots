package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.FollowNotices;
import com.uxplima.plots.adapter.inbound.OwnerGate;
import com.uxplima.plots.adapter.inbound.PlotBiomes;
import com.uxplima.plots.adapter.inbound.PlotChat;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.PlotOutline;
import com.uxplima.plots.adapter.inbound.PlotSurfaces;
import com.uxplima.plots.adapter.inbound.PlotTemplates;
import com.uxplima.plots.adapter.inbound.PlotsByName;
import com.uxplima.plots.adapter.inbound.RandomVisit;
import com.uxplima.plots.adapter.inbound.Shop;
import com.uxplima.plots.adapter.inbound.gui.BookOpener;
import com.uxplima.plots.adapter.inbound.gui.GalleryOpener;
import com.uxplima.plots.adapter.inbound.gui.PanelOpener;
import com.uxplima.plots.adapter.inbound.gui.ShopOpener;
import com.uxplima.plots.adapter.outbound.PersonalityCatalogue;
import com.uxplima.plots.adapter.outbound.PlotScores;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.ReadableMoney;
import com.uxplima.plots.adapter.outbound.TagCatalogue;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.BanFromPlot;
import com.uxplima.plots.application.BrowsePlots;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.FindFreePlot;
import com.uxplima.plots.application.Following;
import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.application.Guestbook;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.application.LiftBan;
import com.uxplima.plots.application.PlotLevels;
import com.uxplima.plots.application.PriceOfNextPlot;
import com.uxplima.plots.application.RatePlot;
import com.uxplima.plots.application.RenamePlot;
import com.uxplima.plots.application.Reports;
import com.uxplima.plots.application.RequireOwner;
import com.uxplima.plots.application.RevokeTrust;
import com.uxplima.plots.application.SellPlot;
import com.uxplima.plots.application.SetFlag;
import com.uxplima.plots.application.SetListing;
import com.uxplima.plots.application.SetPersonality;
import com.uxplima.plots.application.TipBuilder;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.application.port.TipRepository;
import com.uxplima.plots.application.port.VisitRepository;
import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.Stars;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.social.Milestone;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.Surface;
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
 * <p>The sentences live in {@link PlotReplies} and the four ways of reaching a plot live in
 * {@link PlotTravel}. This class is a list of verbs, and holding the sentences and the machinery as well
 * made the verbs impossible to find.
 *
 * <p>The label is the default and not the truth. An operator renames, aliases or disables it in
 * {@code commands.conf}, and nothing in this class changes.
 */
@FromConfig(value = PlotCommand.KEY, fallbackName = "plot", description = "Claim and manage a plot")
public final class PlotCommand {

    /** The key this command is named under in {@code commands.conf}. */
    public static final String KEY = "plot";

    /** How a list of grades is cut: a comma, a space, or any run of either. */
    private static final java.util.regex.Pattern GRADE_WORDS = java.util.regex.Pattern.compile("[,\\s]+");

    /** The flag value that takes the plot's own setting off, so the flag follows the world again. */
    private static final String DEFAULT_VALUE = "default";

    private final Messages messages;
    private final LanguageChoices choices;
    private final PluginSettings settings;
    private final Scheduler scheduler;
    private final Verbs verbs;
    private final Wiring wiring;

    /**
     * The use cases this command drives.
     *
     * <p>Gathered into one record because these ten belong together: they are every way a plot can be
     * changed, and a constructor taking them one by one is a constructor where two of the same type can be
     * swapped without the compiler noticing.
     */
    public record Verbs(
            ClaimPlot claim,
            AbandonPlot abandon,
            FindFreePlot free,
            GrantTrust grant,
            RevokeTrust revoke,
            BanFromPlot ban,
            LiftBan lift,
            RenamePlot rename,
            SetFlag flag,
            RequireOwner owner,
            RatePlot rate,
            SetListing listing,
            BrowsePlots browse,
            PriceOfNextPlot price,
            PlotLevels levels,
            java.util.function.ToIntFunction<java.util.UUID> earnedPlots,
            Reports reports,
            Leaderboards boards,
            Guestbook guestbook,
            TipBuilder tip,
            BuildSessions sessions,
            Following follow,
            SetPersonality feel,
            SellPlot sell) {

        public Verbs {
            Objects.requireNonNull(claim, "claim");
            Objects.requireNonNull(abandon, "abandon");
            Objects.requireNonNull(free, "free");
            Objects.requireNonNull(grant, "grant");
            Objects.requireNonNull(revoke, "revoke");
            Objects.requireNonNull(ban, "ban");
            Objects.requireNonNull(lift, "lift");
            Objects.requireNonNull(rename, "rename");
            Objects.requireNonNull(flag, "flag");
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(rate, "rate");
            Objects.requireNonNull(listing, "listing");
            Objects.requireNonNull(browse, "browse");
            Objects.requireNonNull(price, "price");
            Objects.requireNonNull(levels, "levels");
            Objects.requireNonNull(earnedPlots, "earnedPlots");
            Objects.requireNonNull(reports, "reports");
            Objects.requireNonNull(boards, "boards");
            Objects.requireNonNull(guestbook, "guestbook");
            Objects.requireNonNull(tip, "tip");
            Objects.requireNonNull(sessions, "sessions");
            Objects.requireNonNull(follow, "follow");
            Objects.requireNonNull(feel, "feel");
            Objects.requireNonNull(sell, "sell");
        }
    }

    /**
     * Everything this command reaches for that is not a use case.
     *
     * <p>The same reason as {@link Verbs}: a positional list this long is one where two collaborators of
     * the same shape can change places and nothing says so until a player presses a button.
     */
    public record Wiring(
            PlotLocations where,
            PlotRepository plots,
            PlotReplies replies,
            PlayerDirectory names,
            PlotWorlds worlds,
            PlotOperations operations,
            Confirmations confirmations,
            PlotSnapshots snapshots,
            PlotTravel travel,
            OwnerGate gate,
            PlotPurchases purchases,
            PanelOpener panel,
            GalleryOpener gallery,
            BookOpener book,
            PlotScores scores,
            TagCatalogue tags,
            VisitRepository visits,
            TipRepository tips,
            PlotChat chat,
            FollowNotices notices,
            PersonalityCatalogue feelings,
            PlotOutline outline,
            Shop shop,
            ShopOpener shopWindow,
            WhatTheyOwn owning,
            PlotSales sales,
            PlotRents rents,
            PlotMerges merges,
            PlotTemplates templates,
            PlotSurfaces surfaces,
            PlotBiomes biomes,
            PlotSlots slots,
            PlotShowcase showcase,
            PlotsByName byName,
            java.util.function.Consumer<Player> boardWindow,
            java.util.function.Consumer<Player> sessionWindow,
            java.util.function.BiConsumer<Player, PlotId> membersWindow,
            java.util.function.Consumer<java.util.Map<String, String>> announcing,
            RandomVisit randomVisit,
            java.util.function.Consumer<Player> hubWindow) {

        public Wiring {
            Objects.requireNonNull(byName, "byName");
            Objects.requireNonNull(hubWindow, "hubWindow");
            Objects.requireNonNull(showcase, "showcase");
            Objects.requireNonNull(surfaces, "surfaces");
            Objects.requireNonNull(biomes, "biomes");
            Objects.requireNonNull(boardWindow, "boardWindow");
            Objects.requireNonNull(sessionWindow, "sessionWindow");
            Objects.requireNonNull(membersWindow, "membersWindow");
            Objects.requireNonNull(where, "where");
            Objects.requireNonNull(plots, "plots");
            Objects.requireNonNull(replies, "replies");
            Objects.requireNonNull(names, "names");
            Objects.requireNonNull(worlds, "worlds");
            Objects.requireNonNull(operations, "operations");
            Objects.requireNonNull(confirmations, "confirmations");
            Objects.requireNonNull(snapshots, "snapshots");
            Objects.requireNonNull(travel, "travel");
            Objects.requireNonNull(gate, "gate");
            Objects.requireNonNull(purchases, "purchases");
            Objects.requireNonNull(panel, "panel");
            Objects.requireNonNull(gallery, "gallery");
            Objects.requireNonNull(book, "book");
            Objects.requireNonNull(scores, "scores");
            Objects.requireNonNull(tags, "tags");
            Objects.requireNonNull(visits, "visits");
            Objects.requireNonNull(tips, "tips");
            Objects.requireNonNull(chat, "chat");
            Objects.requireNonNull(notices, "notices");
            Objects.requireNonNull(feelings, "feelings");
            Objects.requireNonNull(outline, "outline");
            Objects.requireNonNull(shop, "shop");
            Objects.requireNonNull(shopWindow, "shopWindow");
            Objects.requireNonNull(sales, "sales");
            Objects.requireNonNull(rents, "rents");
            Objects.requireNonNull(merges, "merges");
            Objects.requireNonNull(templates, "templates");
            Objects.requireNonNull(slots, "slots");
            Objects.requireNonNull(announcing, "announcing");
            Objects.requireNonNull(owning, "owning");
            Objects.requireNonNull(randomVisit, "randomVisit");
        }
    }

    public PlotCommand(
            Messages messages,
            LanguageChoices choices,
            PluginSettings settings,
            Scheduler scheduler,
            Verbs verbs,
            Wiring wiring) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.choices = Objects.requireNonNull(choices, "choices");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.verbs = Objects.requireNonNull(verbs, "verbs");
        this.wiring = Objects.requireNonNull(wiring, "wiring");
    }

    /**
     * Open the panel for the plot you are standing on, or the plots window anywhere else.
     *
     * <p>The bare command, because opening a window is what most players want and it needs no typing. Every
     * button on either window does something one of the branches below also does, so a player who prefers to
     * type never has to open them and a player who does not never has to learn the branches. A player on a
     * road, or in no plot world at all, gets the window that reaches everything that is not about one plot:
     * their own plots, a free one, the gallery, the boards.
     */
    @Subcommand("")
    @Permission("uxmplots.info")
    @PlayerOnly
    public void panel(Sender sender) {
        Player player = player(sender);
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            return;
        }
        if (wiring.where().at(standing) instanceof PlotLocations.Where.InAPlot inside) {
            wiring.panel().open(player, inside.plot());
            return;
        }
        wiring.hubWindow().accept(player);
    }

    /**
     * Take the nearest plot nobody has, and go and stand on it.
     *
     * <p>It searches outward from where the player is standing rather than handing out the next index in a
     * counter, so a new player lands beside the roads they can already see. A world whose plots near them
     * are all taken says so rather than sending them to the far edge of the map.
     *
     * <p>A player in no plot world is sent to one, the way somebody who has just joined from a lobby expects.
     */
    @FromConfig(value = "auto", fallbackName = "auto", description = "Take the next free plot and go to it")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void auto(Sender sender) {
        Player player = player(sender);
        // Where the player is belongs to the region ticking them, so it is read here, once, on the thread
        // the command ran on. Asking for it on the async lane throws under Folia, because no region is
        // ticking there.
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            return;
        }
        Optional<PlotWorldSpec> here = wiring.worlds().find(standing.getWorld().getName());
        Optional<PlotWorldSpec> world = AutoWorld.choose(
                here, wiring.worlds().all(), settings.current().plots().autoWorld());
        if (world.isEmpty()) {
            messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
            return;
        }
        PlotWorldSpec spec = world.get();
        // From where they stand in a plot world, and from the middle of one they are not in yet.
        PlotCoordinates from = here.isPresent()
                ? spec.grid().nearestPlot(standing.getBlockX(), standing.getBlockZ())
                : spec.grid().nearestPlot(0, 0);
        wiring.travel().claimNearest(player, spec, from);
    }

    /** Take the plot you are standing on. */
    @FromConfig(value = "claim", fallbackName = "claim", description = "Take the plot you are standing on")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void claim(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.purchases()
                        .claim(player, id, outcome -> wiring.purchases().said(player, outcome)));
    }

    /** Ask what the next plot here would cost, without taking one. */
    @FromConfig(value = "price", fallbackName = "price", description = "Read what your next plot costs")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void price(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().price(player, verbs.price().forNextPlot(player.getUniqueId(), id.world())));
    }

    /** Give the plot you are standing on back. */
    @FromConfig(value = "abandon", fallbackName = "abandon", description = "Give a plot of yours back")
    @Permission("uxmplots.abandon")
    @PlayerOnly
    public void abandon(Sender sender) {
        onThePlotUnder(sender, (player, id) -> {
            // Asked twice, the way a clear and a reset are. Those two put a plot back to how the world
            // made it; this one hands it to whoever claims the square next, with the ratings, the
            // guestbook, the tips and the whole history going with it, and nothing brings any of it back.
            if (!wiring.confirmations().confirmed(player.getUniqueId(), "abandon:" + id)) {
                messages.send(
                        player,
                        Keys.PLOT_ABANDON_ASK,
                        Text.placeholder("command", wiring.replies().commandLine("abandon")));
                return;
            }
            wiring.purchases().abandon(player, id, outcome -> wiring.replies().abandoned(player, outcome));
        });
    }

    /** Read who owns the plot you are standing on, and who may do what on it. */
    @FromConfig(value = "info", fallbackName = "info", description = "Read who owns the plot you are standing on")
    @Permission("uxmplots.info")
    @PlayerOnly
    public void info(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.plots()
                        .find(id)
                        .ifPresentOrElse(
                                plot -> wiring.replies()
                                        .info(player, plot, wiring.scores().of(plot.id())),
                                () -> messages.send(
                                        player, Keys.PLOT_INFO_UNCLAIMED, Text.placeholder("plot", id.toString()))));
    }

    /**
     * Say what you think of the plot you are standing on.
     *
     * <p>Five refusals stand between a player and a rating, and every one of them is a way the market's
     * version is gamed. The most important is the one that asks whether they have actually looked at it.
     */
    @FromConfig(value = "rate", fallbackName = "rate", description = "Say what you think of somebody else's plot")
    @Permission("uxmplots.rate")
    @PlayerOnly
    public void rate(Sender sender, @Arg(value = "stars", min = 1, max = 5) int stars) {
        rate(sender, "", stars);
    }

    /**
     * Say what you think of one part of it, on a server that asks for parts.
     *
     * <p>The parts are the operator's words and this plugin names none of them, so the argument is a word
     * rather than a choice: a list of choices would be a list this plugin holds, and it holds none.
     *
     * <p>Naming no part on a server that asks for them says the same number about every part, which is
     * what somebody who just wants to say five means.
     */
    @FromConfig(value = "rate-part", fallbackName = "rate part", description = "Rate one part of a build")
    @Permission("uxmplots.rate")
    @PlayerOnly
    public void rate(Sender sender, @Arg("part") String part, @Arg(value = "stars", min = 1, max = 5) int stars) {
        Player asking = player(sender);
        Optional<Stars> given = Stars.parse(stars);
        if (given.isEmpty()) {
            messages.send(asking, Keys.PLOT_RATE_OUT_OF_RANGE);
            return;
        }
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies()
                        .rated(
                                player,
                                verbs.rate()
                                        .run(
                                                player.getUniqueId(),
                                                id,
                                                part,
                                                given.get(),
                                                new RatePlot.Rules(
                                                        settings.current()
                                                                .rating()
                                                                .mustHaveStoodFor(),
                                                        settings.current()
                                                                .rating()
                                                                .waitBeforeChanging(),
                                                        settings.current()
                                                                .rating()
                                                                .categories()))));
    }

    /** Read what one kind of personality has on offer. A branch rather than the word list after the kind. */
    @FromConfig(value = "feel-list", fallbackName = "feel list", description = "Read what one kind has on offer")
    @Permission("uxmplots.feel")
    @PlayerOnly
    public void feelList(Sender sender, @Arg("kind") String written) {
        Player asking = player(sender);
        Optional<Kind> kind = Kind.parse(written);
        if (kind.isEmpty()) {
            messages.send(asking, Keys.PLOT_FEEL_UNKNOWN_KIND);
            return;
        }
        wiring.replies().feelings(asking, kind.get(), wiring.feelings());
    }

    /**
     * Choose what this plot sounds and looks like: its music, its ambience, its hour or its sky.
     *
     * <p>One verb for all four rather than four commands. They are the same three steps and an operator
     * renaming four commands instead of one is four chances to forget.
     *
     * <p>With nothing typed after the kind, the choice comes off and the plot follows the world again.
     * What is on offer is feel list, a branch of its own.
     */
    @FromConfig(
            value = "feel",
            fallbackName = "feel",
            description = "Choose what a plot of yours sounds and looks like")
    @Permission("uxmplots.feel")
    @PlayerOnly
    public void feel(
            Sender sender,
            @Arg("kind") String written,
            @Arg(value = "choice", optional = true, def = "") String choice) {
        Player asking = player(sender);
        Optional<Kind> kind = Kind.parse(written);
        if (kind.isEmpty()) {
            messages.send(asking, Keys.PLOT_FEEL_UNKNOWN_KIND);
            return;
        }
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies()
                        .felt(
                                player,
                                verbs.feel()
                                        .set(
                                                player.getUniqueId(),
                                                id,
                                                kind.get(),
                                                choice.isBlank() ? null : choice.trim()),
                                kind.get(),
                                // What the entry is called rather than the id typed to choose it.
                                wiring.feelings()
                                        .find(kind.get(), choice.trim())
                                        .map(com.uxplima.plots.adapter.outbound.PersonalityCatalogue.Entry::word)
                                        .orElse(choice.trim())));
    }

    /**
     * Read what the operator sells of one kind.
     *
     * <p>Not on a plot, because nothing in the shop is about a plot: everything in it is bought once and
     * used on every plot the buyer will ever hold. Asking them to stand somewhere to read a shop would be
     * asking them to stand somewhere for no reason.
     */
    @FromConfig(value = "shop", fallbackName = "shop", description = "Read what a plot may wear")
    @Permission("uxmplots.shop")
    @PlayerOnly
    public void shop(Sender sender, @Arg(value = "kind", optional = true, def = "") String written) {
        Player asking = player(sender);
        if (written.isBlank()) {
            // The window, carrying the plot they are standing on so its use button has somewhere to put
            // things. Standing anywhere else is fine: the shop is a catalogue, not a plot.
            wiring.shopWindow().open(asking, plotStoodIn(asking).orElse(null));
            return;
        }
        // Whatever the shop says it sells, which is no longer this plugin's list: an operator who adds a
        // shelf to their shop file adds a word here on the same afternoon.
        String kind = written.trim().toLowerCase(java.util.Locale.ROOT);
        if (!wiring.shop().kinds().contains(kind)) {
            messages.send(asking, Keys.PLOT_FEEL_UNKNOWN_KIND);
            return;
        }
        scheduler.async(() -> wiring.shop().show(asking, kind));
    }

    /**
     * Buy something.
     *
     * <p>Two things, told apart by how much was typed, because they are the same word in English and a
     * player standing on a plot with a sign on it types {@code /plot buy} and means the plot.
     *
     * <p>With nothing after it: the plot you are standing on, if its owner has put it up for sale. With a
     * kind and an entry: that thing out of the shop, which is yours for good on every plot you will ever
     * hold.
     */
    @FromConfig(value = "buy", fallbackName = "buy", description = "Buy something a plot may wear")
    @PlayerOnly
    public void buy(
            Sender sender,
            @Arg(value = "kind", optional = true, def = "") String written,
            @Arg(value = "entry", optional = true, def = "") String id) {
        Player asking = player(sender);
        // One word, two markets: with no kind it buys the plot underfoot from the market /plot market reads,
        // so it asks the market's node; with a kind it buys from the shop, so it asks the shop's.
        if (written.isBlank()) {
            if (!asking.hasPermission("uxmplots.sell")) {
                messages.send(asking, Keys.COMMAND_NO_PERMISSION);
                return;
            }
            onThePlotUnder(sender, (player, plot) -> wiring.sales().buy(player, plot));
            return;
        }
        if (!asking.hasPermission("uxmplots.shop")) {
            messages.send(asking, Keys.COMMAND_NO_PERMISSION);
            return;
        }
        String kind = written.trim().toLowerCase(java.util.Locale.ROOT);
        if (!wiring.shop().kinds().contains(kind) || id.isBlank()) {
            messages.send(asking, Keys.PLOT_FEEL_UNKNOWN_KIND);
            return;
        }
        scheduler.async(() -> wiring.shop().buy(asking, kind, id));
    }

    /**
     * Put the plot you are standing on up for sale, or take the sign down.
     *
     * <p>A sale moves the plot: the build, the members, the bans, the settings and everything anybody ever
     * said about it. Nothing is forgotten and nothing is reset, which is the difference between selling a
     * plot and abandoning one.
     */
    @FromConfig(value = "sell", fallbackName = "sell", description = "Put a plot of yours up for sale")
    @Permission("uxmplots.sell")
    @PlayerOnly
    public void sell(
            Sender sender,
            @Arg("price") String price,
            @Arg(value = "currency", optional = true, def = "") String currency) {
        onThePlotUnder(sender, (player, plot) -> wiring.sales().list(player, plot, price, currency));
    }

    /**
     * Take the sale sign off the plot you are standing on.
     *
     * <p>A branch of its own rather than a word typed where the price goes, so an operator renames it, gives
     * it an alias or turns it off in commands.conf like every other verb, and a server in another language
     * does not have to type the English one.
     */
    @FromConfig(
            value = "sell-cancel",
            fallbackName = "sell cancel",
            description = "Take a plot of yours off the market")
    @Permission("uxmplots.sell")
    @PlayerOnly
    public void sellCancel(Sender sender) {
        onThePlotUnder(sender, (player, plot) -> wiring.sales().unlist(player, plot));
    }

    /**
     * Put the plot you are standing on up to rent, take a sign down, or take a plot for a period.
     *
     * <p>{@code /plot rent} on somebody else's plot takes it for a period. {@code /plot rent <price>
     * <currency> <days>} on your own puts it up. {@code /plot rent cancel} takes the sign down, and
     * anybody renting it keeps what they paid for.
     *
     * <p>Whatever happens, the build stays. A rent that runs out takes away a right to build and nothing
     * else: nothing in this plugin resets, deletes or tidies a plot because somebody's time was up.
     */
    @FromConfig(value = "rent", fallbackName = "rent", description = "Put a plot of yours up to rent, or take one")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void rent(
            Sender sender,
            @Arg(value = "price", optional = true, def = "") String price,
            @Arg(value = "currency", optional = true, def = "") String currency,
            @Arg(value = "days", optional = true, def = "") String days) {
        if (price.isBlank()) {
            onThePlotUnder(sender, (player, plot) -> wiring.rents().take(player, plot));
            return;
        }
        onThePlotUnder(sender, (player, plot) -> wiring.rents().offer(player, plot, price, currency, days));
    }

    /** Take the rent sign down. Anybody renting keeps what they paid for. A branch, for the reason sell cancel is. */
    @FromConfig(
            value = "rent-cancel",
            fallbackName = "rent cancel",
            description = "Stop offering a plot of yours to rent")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void rentCancel(Sender sender) {
        onThePlotUnder(sender, (player, plot) -> wiring.rents().withdraw(player, plot));
    }

    /**
     * Join the plot next door to the one you are standing on, so the two are held as one.
     *
     * <p>Both have to be yours. A merge hands one plot's flags, trust list and settings to the other half,
     * and letting a trusted member do it would be handing over the keys by standing in a garden.
     */
    @FromConfig(value = "merge", fallbackName = "merge", description = "Hold plots of yours as one")
    @Permission("uxmplots.merge")
    @PlayerOnly
    public void merge(Sender sender, @Arg("side") String side) {
        onThePlotUnder(sender, (player, plot) -> wiring.merges().merge(player, plot, side));
    }

    /**
     * Put a layout the operator keeps down on this plot, or keep this plot as one.
     *
     * <p>{@code /plot template} lists them. {@code /plot template <name>} puts one down, which writes over
     * everything here: the plot is photographed first and the blocks go down only once the picture is
     * written. {@code /plot template save <name>} keeps this plot as a layout, and that one is behind its
     * own node because a template is a thing the server hands out.
     */
    @FromConfig(
            value = "template",
            fallbackName = "template",
            description = "Put a layout the operator keeps down on a plot of yours")
    @Permission("uxmplots.template")
    @PlayerOnly
    public void template(Sender sender, @Arg(value = "name", optional = true, def = "") String name) {
        Player asking = player(sender);
        if (name.isBlank()) {
            wiring.templates().list(asking);
            return;
        }
        onTheirOwnPlot(sender, (player, plot, world) -> wiring.templates().apply(player, plot, world, name));
    }

    /**
     * Keep the plot you are standing on as a layout the server hands out.
     *
     * <p>A branch behind its own node rather than the word save typed where a template's name goes. The
     * handler used to read the node itself and send a refusal of its own, which is the one thing a handler
     * here never does: the library reads the node, and a node it reads is one that hides the branch from
     * whoever lacks it rather than answering them with a line nobody can reword.
     */
    @FromConfig(value = "template-save", fallbackName = "template save", description = "Keep a plot as a layout")
    @Permission("uxmplots.template.save")
    @PlayerOnly
    public void templateSave(Sender sender, @Arg(value = "as", optional = true, def = "") String as) {
        onTheirOwnPlot(sender, (player, plot, world) -> wiring.templates().save(player, plot, world, as));
    }

    /** Break the group up. The builds stay: a house across the seam gets a road through it. */
    @FromConfig(value = "unmerge", fallbackName = "unmerge", description = "Split a plot of yours back up")
    @Permission("uxmplots.merge")
    @PlayerOnly
    public void unmerge(Sender sender) {
        onThePlotUnder(sender, (player, plot) -> wiring.merges().unmerge(player, plot));
    }

    /** Read which plots are up to rent. */
    @FromConfig(
            value = "renting",
            fallbackName = "renting",
            description = "Read what you are renting and what you rent out")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void renting(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.rents().market(asking));
    }

    /** Read what you rent and what you rent out. A branch rather than the word mine after renting. */
    @FromConfig(value = "renting-mine", fallbackName = "renting mine", description = "Read what you rent and rent out")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void rentingMine(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.rents().mine(asking));
    }

    /**
     * Read how much room you have, or buy another plot's worth of it.
     *
     * <p>What is bought adds to whatever a permission node already gives, never instead of it, so a rank
     * and a purchase are two things somebody can have at once.
     */
    @FromConfig(value = "slots", fallbackName = "slots", description = "Read how much room you have, and buy more")
    @Permission("uxmplots.slots")
    @PlayerOnly
    public void slots(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.slots().show(asking));
    }

    /** Buy another plot's worth of room. A branch, for the reason sell cancel is. */
    @FromConfig(value = "slots-buy", fallbackName = "slots buy", description = "Buy room for another plot")
    @Permission("uxmplots.slots")
    @PlayerOnly
    public void slotsBuy(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.slots().buy(asking));
    }

    /** Read which plots are on the market. */
    @FromConfig(value = "market", fallbackName = "market", description = "Read what is for sale")
    @Permission("uxmplots.sell")
    @PlayerOnly
    public void market(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.sales().market(asking));
    }

    /** Read what you own, which is everything you have bought, on every plot you hold. */
    @FromConfig(value = "owned", fallbackName = "owned", description = "Read what you have bought from the shop")
    @Permission("uxmplots.shop")
    @PlayerOnly
    public void owned(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() ->
                wiring.replies().owned(asking, wiring.owning().everything(asking.getUniqueId()), wiring.shop()::offer));
    }

    /**
     * Draw this plot's edge in the air for a few seconds. No block is placed.
     *
     * <p>It was called {@code border} and it is called {@code outline} now, because a border is a thing
     * made of blocks that an owner chooses and this is a line in the air that goes away. Two verbs under
     * one word is how somebody types the wrong one.
     */
    @FromConfig(
            value = "outline",
            fallbackName = "outline",
            description = "Draw the edge of a plot in the air for a few seconds")
    @Permission("uxmplots.outline")
    @PlayerOnly
    public void outline(Sender sender) {
        Player asking = player(sender);
        Optional<PlotId> id = plotUnder(asking);
        if (id.isEmpty()) {
            return;
        }
        wiring.outline().show(asking, id.get());
        messages.send(asking, Keys.PLOT_OUTLINE_SHOWN);
    }

    /**
     * Read what a sponsored place in the gallery costs.
     *
     * <p>A separate verb from buying one, because somebody asking the price has not decided to pay it.
     */
    @FromConfig(
            value = "sponsor",
            fallbackName = "sponsor",
            description = "Read what a sponsored place in the gallery costs")
    @Permission("uxmplots.sponsor")
    @PlayerOnly
    public void sponsorOffer(Sender sender) {
        wiring.showcase().offer(player(sender));
    }

    /**
     * Pay to put the build you are standing in into the gallery's sponsored row.
     *
     * <p>The sponsored row is labelled and it is not the ranking. Nothing bought here moves a build up
     * the list: a gallery that sells rank is a gallery nobody trusts.
     */
    @FromConfig(
            value = "sponsor-buy",
            fallbackName = "sponsor buy",
            description = "Buy a sponsored place in the gallery")
    @Permission("uxmplots.sponsor")
    @PlayerOnly
    public void sponsorBuy(Sender sender) {
        wiring.showcase().sponsor(player(sender));
    }

    /** Hear about what a builder does. They are not asked, the same way a gallery is not asked. */
    @FromConfig(value = "follow", fallbackName = "follow", description = "Follow a builder and hear what they build")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void follow(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        aboutPlayer(
                sender,
                who,
                (player, subject) -> wiring.replies()
                        .followed(
                                player,
                                verbs.follow()
                                        .start(
                                                player.getUniqueId(),
                                                subject,
                                                settings.current().follows().maxFollowed()),
                                who));
    }

    /** Stop hearing about them. */
    @FromConfig(value = "unfollow", fallbackName = "unfollow", description = "Stop following a builder")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void unfollow(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        aboutPlayer(
                sender,
                who,
                (player, subject) ->
                        wiring.replies().followed(player, verbs.follow().stop(player.getUniqueId(), subject), who));
    }

    /** Keep following somebody and hear nothing from them. */
    @FromConfig(value = "mute", fallbackName = "mute", description = "Keep following somebody without hearing about it")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void mute(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        muting(sender, who, true);
    }

    /** Hear from somebody you follow again. A branch rather than the word off after mute, as sell cancel is. */
    @FromConfig(value = "unmute", fallbackName = "unmute", description = "Hear from somebody you follow again")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void unmute(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        muting(sender, who, false);
    }

    private void muting(Sender sender, String who, boolean quiet) {
        aboutPlayer(
                sender,
                who,
                (player, subject) -> wiring.replies()
                        .followed(player, verbs.follow().mute(player.getUniqueId(), subject, quiet), who));
    }

    /** Read who you follow, with the quiet ones marked. */
    @FromConfig(value = "following", fallbackName = "following", description = "Read who you follow")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void following(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.replies().following(asking, verbs.follow().followedBy(asking.getUniqueId())));
    }

    /**
     * The plot you stand on's members and bans, as a window.
     *
     * <p>Grades are four switches there rather than a list typed out after trust, and a Bedrock player taps
     * them. Adding somebody new stays the trust command below, because a name is typed.
     */
    @FromConfig(value = "members", fallbackName = "members", description = "See who builds here and who is kept off")
    @Permission("uxmplots.trust")
    @PlayerOnly
    public void members(Sender sender) {
        Player player = player(sender);
        plotUnder(player).ifPresent(plot -> wiring.membersWindow().accept(player, plot));
    }

    /** Let somebody build here. Without a grade, they may build and interact and nothing else. */
    @FromConfig(value = "trust", fallbackName = "trust", description = "Let somebody build on a plot of yours")
    @Permission("uxmplots.trust")
    @PlayerOnly
    public void trust(
            Sender sender,
            @Arg("player") @SuggestUsing(PlayerNames.KEY) String who,
            @Arg(value = "grades", optional = true, greedy = true) String written) {
        Optional<Set<TrustGrade>> grades = gradesFrom(sender, written);
        if (grades.isEmpty()) {
            return;
        }
        withPlayer(
                sender,
                who,
                (player, id, subject) -> wiring.replies()
                        .granted(player, verbs.grant().run(player.getUniqueId(), id, subject, grades.get())));
    }

    /** Take somebody off the member list. */
    @FromConfig(value = "untrust", fallbackName = "untrust", description = "Take that away again")
    @Permission("uxmplots.trust")
    @PlayerOnly
    public void untrust(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        withPlayer(
                sender,
                who,
                (player, id, subject) ->
                        wiring.replies().revoked(player, verbs.revoke().run(player.getUniqueId(), id, subject)));
    }

    /** Keep somebody off your plot, whatever else they hold. */
    @FromConfig(value = "ban", fallbackName = "ban", description = "Keep somebody off a plot of yours")
    @Permission("uxmplots.ban")
    @PlayerOnly
    public void ban(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        withPlayer(
                sender,
                who,
                (player, id, subject) ->
                        wiring.replies().banned(player, verbs.ban().run(player.getUniqueId(), id, subject)));
    }

    /** Let somebody back in. It gives them no grade back. */
    @FromConfig(value = "unban", fallbackName = "unban", description = "Let somebody back in")
    @Permission("uxmplots.ban")
    @PlayerOnly
    public void unban(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        withPlayer(
                sender,
                who,
                (player, id, subject) ->
                        wiring.replies().lifted(player, verbs.lift().run(player.getUniqueId(), id, subject)));
    }

    /** Write a name on the plot you are standing on, or take its name off with no name at all. */
    @FromConfig(value = "name", fallbackName = "name", description = "Write a name on a plot of yours")
    @Permission("uxmplots.name")
    @PlayerOnly
    public void name(Sender sender, @Arg(value = "name", optional = true, greedy = true) String written) {
        Player asking = player(sender);
        @Nullable PlotName name;
        try {
            name = written == null || written.isBlank()
                    ? null
                    : PlotName.of(written, settings.current().plots().nameMaxLength());
        } catch (IllegalArgumentException refused) {
            @Nullable String reason = refused.getMessage();
            messages.send(asking, Keys.PLOT_NAME_REFUSED, Text.placeholder("reason", reason == null ? "" : reason));
            return;
        }
        onThePlotUnder(sender, (player, id) -> {
            RenamePlot.Outcome outcome = verbs.rename().run(player.getUniqueId(), id, name);
            wiring.replies().renamed(player, outcome);
            // Naming a build for the first time is the builder saying it is finished, which is what
            // requirement forty five tells followers about. It was told only when a plot came out of hiding,
            // and a plot is visible from the day it is claimed, so hardly a build was ever announced. A plot
            // still hidden is announced when it comes out, and not twice.
            if (outcome instanceof RenamePlot.Outcome.Renamed named
                    && named.firstName()
                    && !named.plot().listing().hidden()) {
                wiring.notices()
                        .tell(
                                named.plot().owner(),
                                Milestone.PUBLISHED,
                                named.plot()
                                        .displayName()
                                        .map(com.uxplima.plots.domain.PlotName::value)
                                        .orElseGet(() -> named.plot().id().toString()));
            }
        });
    }

    /**
     * Take down what you have built here and leave the ground.
     *
     * <p>It asks first, the same as a reset does and for the same reason. The difference between the two
     * is the ground: a clear leaves the floor the owner laid, which matters as soon as they paid for it.
     */
    @FromConfig(value = "clear", fallbackName = "clear", description = "Take down what you built, keeping the ground")
    @Permission("uxmplots.clear")
    @PlayerOnly
    public void clear(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> {
            if (!wiring.confirmations().confirmed(player.getUniqueId(), "clear:" + id)) {
                messages.send(
                        player,
                        Keys.PLOT_CLEAR_ASK,
                        Text.placeholder("command", wiring.replies().commandLine("clear")));
                return;
            }
            messages.send(player, Keys.PLOT_CLEAR_STARTED, Text.placeholder("plot", id.toString()));
            wiring.snapshots().clearKeepingAPicture(player, id, world);
        });
    }

    /**
     * Lay one of the world's floors on the plot you are standing on.
     *
     * <p>None of the three faces asks first, unlike a reset. They write one course and leave the build
     * standing, so the worst a mistyped name does is a look somebody did not want, undone by laying the
     * old one again.
     */
    @FromConfig(
            value = "floor",
            fallbackName = "floor",
            description = "Lay one of the world's floors on a plot of yours")
    @Permission("uxmplots.floor")
    @PlayerOnly
    public void floor(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.FLOOR, named));
    }

    /** Read what floors this world offers and which of them are yours. */
    @FromConfig(value = "floor-list", fallbackName = "floor list", description = "Read the floors this world offers")
    @Permission("uxmplots.floor")
    @PlayerOnly
    public void floorList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.FLOOR));
    }

    /** Build the ring around your plot out of one of the world's walls. */
    @FromConfig(value = "wall", fallbackName = "wall", description = "Build the ring around a plot of yours")
    @Permission("uxmplots.wall")
    @PlayerOnly
    public void wall(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.WALL, named));
    }

    /** Read what walls this world offers and which of them are yours. */
    @FromConfig(value = "wall-list", fallbackName = "wall list", description = "Read the walls this world offers")
    @Permission("uxmplots.wall")
    @PlayerOnly
    public void wallList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.WALL));
    }

    /**
     * Lay one of the world's borders on the course on top of your wall.
     *
     * <p>It is the course a claim repaints to say a plot is taken, and an owner's own border stands over
     * that mark while they hold the plot. That is the right way round: the mark is for people looking for
     * a free plot, and a plot with an owner is not one. Giving the plot up puts the mark back.
     */
    @FromConfig(value = "border", fallbackName = "border", description = "Lay a border on the wall of a plot of yours")
    @Permission("uxmplots.border")
    @PlayerOnly
    public void border(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.BORDER, named));
    }

    /**
     * Fill what your plot is made of under the floor.
     *
     * <p>The one face of the four that photographs first, because it is the one that can bury a build: a
     * basement and a mine are inside the ground rather than standing on it.
     */
    @FromConfig(
            value = "ground",
            fallbackName = "ground",
            description = "Fill what a plot of yours is made of under its floor")
    @Permission("uxmplots.ground")
    @PlayerOnly
    public void ground(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.GROUND, named));
    }

    /**
     * Put one of the world's biomes on the plot you are standing on.
     *
     * <p>Its own verb and not a fifth face, because a biome is not a pattern: a plot has exactly one, and
     * it writes no block at all. Nothing is photographed, because there is nothing to lose.
     */
    @FromConfig(
            value = "biome",
            fallbackName = "biome",
            description = "Put one of the world's biomes on a plot of yours")
    @Permission("uxmplots.biome")
    @PlayerOnly
    public void biome(Sender sender, @Arg("biome") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.biomes().set(player, id, world, named));
    }

    /** Read what biomes this world offers and which of them are yours. */
    @FromConfig(value = "biome-list", fallbackName = "biome list", description = "Read the biomes this world offers")
    @Permission("uxmplots.biome")
    @PlayerOnly
    public void biomeList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.biomes().list(player, world));
    }

    /** Read what grounds this world offers and which of them are yours. */
    @FromConfig(value = "ground-list", fallbackName = "ground list", description = "Read the grounds this world offers")
    @Permission("uxmplots.ground")
    @PlayerOnly
    public void groundList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.GROUND));
    }

    /** Read what borders this world offers and which of them are yours. */
    @FromConfig(value = "border-list", fallbackName = "border list", description = "Read the borders this world offers")
    @Permission("uxmplots.border")
    @PlayerOnly
    public void borderList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.BORDER));
    }

    /**
     * Put the plot you are standing on back as the generator made it.
     *
     * <p>It asks first. A reset is the one verb here that cannot be undone, and a player who typed it by
     * accident has lost a month of building. Typing it again inside the window goes ahead, which is one
     * keystroke for somebody who meant it and a stop for somebody who did not.
     */
    @FromConfig(value = "reset", fallbackName = "reset", description = "Put a plot of yours back as it was generated")
    @Permission("uxmplots.reset")
    @PlayerOnly
    public void reset(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> {
            if (!wiring.confirmations().confirmed(player.getUniqueId(), "reset:" + id)) {
                messages.send(
                        player,
                        Keys.PLOT_RESET_ASK,
                        Text.placeholder("command", wiring.replies().commandLine("reset")));
                return;
            }
            messages.send(player, Keys.PLOT_RESET_STARTED, Text.placeholder("plot", id.toString()));
            wiring.snapshots().resetKeepingAPicture(player, id, world);
        });
    }

    /**
     * Take a picture of the plot you are standing on, so a mistake later is not a disaster.
     *
     * <p>It is the same walk as a reset and it writes nothing, so it costs one pass over the plot.
     */
    @FromConfig(value = "snapshot", fallbackName = "snapshot", description = "Take a picture of a plot of yours")
    @Permission("uxmplots.snapshot")
    @PlayerOnly
    public void snapshot(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> {
            messages.send(player, Keys.PLOT_SNAPSHOT_TAKING, Text.placeholder("plot", id.toString()));
            wiring.snapshots().take(player, id, world);
        });
    }

    /** Read what pictures this plot has kept, newest first. */
    @FromConfig(
            value = "snapshot-list",
            fallbackName = "snapshot list",
            description = "Read the pictures you have taken")
    @Permission("uxmplots.snapshot")
    @PlayerOnly
    public void snapshotList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.snapshots().list(player, id));
    }

    /** Put one back. It asks twice, because it takes down whatever is standing now. */
    @FromConfig(
            value = "snapshot-restore",
            fallbackName = "snapshot restore",
            description = "Put one of your pictures back")
    @Permission("uxmplots.snapshot")
    @PlayerOnly
    public void snapshotRestore(Sender sender, @Arg("name") String name) {
        // The question is asked by the runner, once it knows the picture is there and fits. Asked here, it
        // asked about pictures that did not exist, in the words of a reset.
        onTheirOwnPlot(
                sender,
                (player, id, world) -> wiring.snapshots()
                        .restore(
                                player,
                                id,
                                world,
                                name,
                                picture -> wiring.confirmations()
                                        .confirmed(player.getUniqueId(), "restore:" + id + ":" + picture),
                                wiring.replies().commandLine("snapshot-restore") + " " + name));
    }

    /**
     * Throw a switch on the plot you are standing on.
     *
     * <p>Without a value it says what the flag is; with {@code default} it goes back to following the
     * world, which is a first class answer rather than a second command.
     */
    @FromConfig(value = "flag", fallbackName = "flag", description = "Read and change the flags on a plot of yours")
    @Permission("uxmplots.flag")
    @PlayerOnly
    public void flag(
            Sender sender, @Arg("flag") String written, @Arg(value = "value", optional = true, def = "") String value) {
        Player asking = player(sender);
        Optional<PlotFlag> flag = PlotFlag.parse(written);
        if (flag.isEmpty()) {
            messages.send(asking, Keys.PLOT_FLAG_UNKNOWN, Text.placeholder("input", written));
            return;
        }
        if (value.isBlank()) {
            // Asked, not told: the line the flags list shows for this one flag, with where it comes from.
            onThePlotUnderInWorld(
                    sender,
                    (player, id, world) -> wiring.replies()
                            .flag(player, flag.get(), wiring.plots().find(id), world));
            return;
        }
        @Nullable Boolean wanted = readValue(value);
        if (wanted == null && !value.trim().equalsIgnoreCase(DEFAULT_VALUE)) {
            // A word that is neither on, off nor default is a mistake, and taking it as default threw away
            // whatever the owner had set.
            messages.send(asking, Keys.PLOT_FLAG_UNKNOWN_VALUE, Text.placeholder("input", value.trim()));
            return;
        }
        onThePlotUnderInWorld(
                sender,
                (player, id, world) -> wiring.replies()
                        .flagSet(player, verbs.flag().run(player.getUniqueId(), id, flag.get(), wanted), world));
    }

    /**
     * Put a word on your plot, or take it off again by typing it twice.
     *
     * <p>One verb for both. A player typing a tag they already wear has changed their mind about it, and
     * making them remember whether the word is add or remove is a second thing to get wrong for no gain.
     */
    @FromConfig(value = "tag", fallbackName = "tag", description = "Put a word on a plot of yours")
    @Permission("uxmplots.tag")
    @PlayerOnly
    public void tag(Sender sender, @Arg("tag") String written) {
        Player asking = player(sender);
        Optional<PlotTag> tag = PlotTag.parse(written);
        Optional<TagCatalogue.Entry> offered = tag.flatMap(wiring.tags()::find);
        if (offered.isEmpty()) {
            messages.send(asking, Keys.PLOT_TAG_UNKNOWN, Text.placeholder("input", written));
            return;
        }
        TagCatalogue.Entry entry = offered.get();
        onThePlotUnder(sender, (player, id) -> {
            // The one gate every other shelf goes through: free to all, a node, a level, or a purchase.
            // A tag asked only about the node until today, so an operator could write a price for one,
            // the till would take the money, the unlock would be written, and the word would still be
            // refused. Requirement seventy one sells seven shelves and this is the seventh.
            //
            // Inside the hop, because the gate reads the unlock store and that is a table.
            if (!wiring.owning()
                    .mayUse(
                            player.getUniqueId(),
                            new WhatTheyOwn.OnOffer(
                                    TagCatalogue.KIND, entry.tag().id(), entry.permission(), null))) {
                messages.send(
                        player,
                        Keys.PLOT_TAG_NOT_PERMITTED,
                        Text.placeholder(
                                "tag",
                                com.uxplima.plots.adapter.outbound.EntryWords.of(entry.word(), messages, player)));
                return;
            }
            wiring.replies()
                    .listingChanged(
                            player,
                            verbs.listing()
                                    .toggleTag(
                                            player.getUniqueId(),
                                            id,
                                            entry.tag(),
                                            wiring.tags().maxPerPlot()),
                            entry.tag());
        });
    }

    /** Read what this plot wears, and what else it could. */
    @FromConfig(value = "tags", fallbackName = "tags", description = "Read the words a plot wears")
    @Permission("uxmplots.tag")
    @PlayerOnly
    public void tags(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies().tags(player, wiring.plots().find(id), wiring.tags()));
    }

    /** Say who may come: open, trusted or closed. */
    @FromConfig(value = "visiting", fallbackName = "visiting", description = "Say who may come to a plot of yours")
    @Permission("uxmplots.visiting")
    @PlayerOnly
    public void visiting(Sender sender, @Arg("policy") String written) {
        Player asking = player(sender);
        Optional<VisitPolicy> policy = VisitPolicy.parse(written);
        if (policy.isEmpty()) {
            messages.send(asking, Keys.PLOT_POLICY_UNKNOWN, Text.placeholder("input", written));
            return;
        }
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies()
                        .policySet(
                                player, verbs.listing().policy(player.getUniqueId(), id, policy.get()), policy.get()));
    }

    /** Keep this plot out of the gallery, or put it back. */
    @FromConfig(value = "hide", fallbackName = "hide", description = "Keep a plot of yours out of the gallery")
    @Permission("uxmplots.hide")
    @PlayerOnly
    public void hide(Sender sender, @Arg(value = "value", optional = true, def = "") String value) {
        onThePlotUnder(sender, (player, id) -> {
            // With nothing typed it is a switch, which is what a player who wants to be left alone for an
            // hour reaches for. The written value is there so a menu button can say which way it means.
            boolean wanted = readValue(value) != null
                    ? Boolean.TRUE.equals(readValue(value))
                    : wiring.plots()
                            .find(id)
                            .map(plot -> !plot.listing().hidden())
                            .orElse(true);
            SetListing.Outcome outcome = verbs.listing().hidden(player.getUniqueId(), id, wanted);
            wiring.replies().hiddenSet(player, outcome, wanted);
            // Coming out of hiding is what publishing is here. There is no separate publish verb, because a
            // second verb that did the same thing would be a second state to disagree with this one.
            if (!wanted && outcome instanceof SetListing.Outcome.Changed shown) {
                wiring.notices()
                        .tell(
                                shown.plot().owner(),
                                Milestone.PUBLISHED,
                                shown.plot()
                                        .displayName()
                                        .map(com.uxplima.plots.domain.PlotName::value)
                                        .orElseGet(() -> shown.plot().id().toString()));
            }
        });
    }

    /** Read every flag here, and where each value came from. */
    @FromConfig(value = "flags", fallbackName = "flags", description = "Read every flag and what it does")
    @Permission("uxmplots.flag")
    @PlayerOnly
    public void flags(Sender sender) {
        onThePlotUnderInWorld(
                sender,
                (player, id, world) ->
                        wiring.replies().flags(player, wiring.plots().find(id), world));
    }

    /** Go to one of your own wiring.plots(). Without a number, the first one you claimed. */
    @FromConfig(value = "home", fallbackName = "home", description = "Go to a plot of your own")
    @Permission("uxmplots.home")
    @PlayerOnly
    public void home(Sender sender, @Arg(value = "number", optional = true, def = "1", min = 1) int number) {
        Player player = player(sender);
        scheduler.async(() -> wiring.travel()
                .goToNumbered(
                        player, wiring.plots().ownedBy(player.getUniqueId()), number, Keys.PLOT_NONE_OF_YOUR_OWN));
    }

    /**
     * Go to a plot by its id, such as creative:-3;5, or by the name its owner gave it.
     *
     * <p>The rest of the line rather than one word. A word stops at the colon and the semicolon, so the id this
     * plugin writes on every page could not be typed back: the command refused it before reading it. A name
     * may also hold a space, which a word would have cut.
     */
    @FromConfig(value = "tp", fallbackName = "tp", description = "Go to a plot by its coordinates")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void tp(Sender sender, @Arg(value = "plot", greedy = true) String written) {
        Player player = player(sender);
        // Read on the async lane, because a name is looked up in the plot store and an id is not.
        scheduler.async(() -> wiring.byName()
                .of(player, written)
                .ifPresent(id -> wiring.travel().goToPlot(player, id)));
    }

    /**
     * Open your plot so other people can build on it for a while.
     *
     * <p>Nothing is written down and nobody is trusted. The rights end with the session and there is no
     * list to tidy, which is the whole reason to open one instead of adding a member.
     */
    @FromConfig(
            value = "session-open",
            fallbackName = "session open",
            description = "Open a plot of yours for others to build on")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionOpen(Sender sender, @Arg(value = "minutes", min = 1, max = 1440) int minutes) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies()
                        .session(
                                player,
                                verbs.sessions()
                                        .open(player.getUniqueId(), id, java.time.Duration.ofMinutes(minutes))));
    }

    /** Close it early. */
    @FromConfig(value = "session-close", fallbackName = "session close", description = "Close a building session")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionClose(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().session(player, verbs.sessions().close(player.getUniqueId(), id)));
    }

    /** Start building on somebody's open plot. */
    @FromConfig(value = "session-join", fallbackName = "session join", description = "Join somebody's building session")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionJoin(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().session(player, verbs.sessions().join(player.getUniqueId(), id)));
    }

    /** Stop building on it. */
    @FromConfig(value = "session-leave", fallbackName = "session leave", description = "Leave a building session")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionLeave(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().session(player, verbs.sessions().leave(player.getUniqueId(), id)));
    }

    /**
     * The sessions that are open, as a window a player joins from.
     *
     * <p>Requirement forty six says a player joins from a menu. The join below is for somebody already
     * standing on the plot; this is for everybody else.
     */
    @FromConfig(value = "sessions", fallbackName = "sessions", description = "See the sessions you can join")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessions(Sender sender) {
        wiring.sessionWindow().accept(player(sender));
    }

    /** Ask whether this plot is open, and for how much longer. */
    @FromConfig(value = "session", fallbackName = "session", description = "Read the sessions that are open")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void session(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().sessionRunning(player, verbs.sessions().running(id), java.time.Instant.now()));
    }

    /**
     * Say there is something wrong with the build you are standing in.
     *
     * <p>Everything after the word is the reason, spaces and all. Nobody reports their own plot and
     * neither does anybody who builds on it: a report is a stranger saying something is wrong, and an
     * owner who does not like their own build resets it.
     */
    @FromConfig(value = "report", fallbackName = "report", description = "Say there is something wrong with a build")
    @Permission("uxmplots.report")
    @PlayerOnly
    public void report(Sender sender, @Arg(value = "reason", greedy = true) String reason) {
        onThePlotUnder(sender, (player, id) -> {
            Reports.Outcome outcome = verbs.reports().file(player.getUniqueId(), id, reason);
            messages.send(player, reportedAs(outcome), reportPlaceholders(outcome));
            if (outcome instanceof Reports.Outcome.Filed filed) {
                // Staff read this one in a channel of their own. Nobody is watching the server for it.
                wiring.announcing()
                        .accept(java.util.Map.of(
                                "plot", id.toString(),
                                "reporter", player.getName(),
                                "reason", filed.report().reason().value()));
            }
        });
    }

    /** The one sentence a report reads as. */
    private static Keys reportedAs(Reports.Outcome outcome) {
        return switch (outcome) {
            case Reports.Outcome.Filed filed -> Keys.PLOT_REPORT_FILED;
            case Reports.Outcome.NotClaimed none -> Keys.PLOT_NOT_CLAIMED;
            case Reports.Outcome.TheirOwn mine -> Keys.PLOT_REPORT_YOUR_OWN;
            case Reports.Outcome.AlreadyOpen open -> Keys.PLOT_REPORT_ALREADY_OPEN;
            case Reports.Outcome.TooSoon soon -> Keys.PLOT_REPORT_TOO_SOON;
            case Reports.Outcome.TooLong full -> Keys.PLOT_REPORT_TOO_LONG;
            case Reports.Outcome.NotAllowed refused -> Keys.PLOT_REPORT_NOT_ALLOWED;
            // Deciding is the staff bench's, and a player never reaches either of these.
            case Reports.Outcome.NoSuchReport gone -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.AlreadyDecided done -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.YourOwnReport mine -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.Decided decided -> Keys.PLOT_REPORT_FILED;
        };
    }

    /**
     * The numbers a refusal carries.
     *
     * <p>Two refusals carry one each and every other carries none, so both placeholders are always
     * offered and the one the line does not name is empty. A line that named a placeholder nobody
     * supplied would draw the word itself to the player.
     */
    private static net.kyori.adventure.text.minimessage.tag.resolver.TagResolver reportPlaceholders(
            Reports.Outcome outcome) {
        String limit = outcome instanceof Reports.Outcome.TooLong full ? String.valueOf(full.limit()) : "";
        String left = outcome instanceof Reports.Outcome.TooSoon soon
                ? String.valueOf(Math.max(1L, soon.left().toSeconds()))
                : "";
        return net.kyori.adventure.text.minimessage.tag.resolver.TagResolver.resolver(
                Text.placeholder("limit", limit), Text.placeholder("left", left));
    }

    /**
     * Point your chat at the plot you are standing in, or back at the server.
     *
     * <p>It follows you rather than the plot: somebody in plot chat who walks next door is talking to the
     * plot next door, which is what "the people standing here" means and what anybody expects after doing
     * it once. Walking off a plot altogether puts you back in the server's chat with no warning, because a
     * warning on every line would be worse than the surprise.
     */
    @FromConfig(value = "chat", fallbackName = "chat", description = "Talk to the people standing in this plot")
    @Permission("uxmplots.chat")
    @PlayerOnly
    public void chat(Sender sender) {
        Player player = player(sender);
        boolean on = wiring.chat().toggle(player.getUniqueId());
        messages.send(player, on ? Keys.PLOT_CHAT_ON : Keys.PLOT_CHAT_OFF);
    }

    /**
     * Read one of the boards.
     *
     * <p>Read from the snapshot a timer built rather than worked out here, which is what stops a player
     * spamming the command from sorting every plot on the server once per press.
     */
    @FromConfig(value = "leaderboard", fallbackName = "leaderboard", description = "Read one of the boards")
    @Permission("uxmplots.leaderboard")
    @PlayerOnly
    public void leaderboard(Sender sender) {
        wiring.boardWindow().accept(player(sender));
    }

    /**
     * Read one board, in chat.
     *
     * <p>Kept beside the window rather than replaced by it. A chat list can be read from the console and
     * copied into a message, and the window cannot.
     */
    @FromConfig(value = "leaderboard-show", fallbackName = "leaderboard show", description = "Read one board in full")
    @Permission("uxmplots.leaderboard")
    public void leaderboard(Sender sender, @Arg("board") String named) {
        Optional<com.uxplima.plots.domain.board.BoardKind> kind = com.uxplima.plots.domain.board.BoardKind.parse(named);
        if (kind.isEmpty()) {
            messages.send(sender.bukkit(), Keys.PLOT_BOARD_UNKNOWN, Text.placeholder("input", named));
            return;
        }
        List<com.uxplima.plots.domain.board.BoardRow> board = verbs.boards().top(kind.get());
        messages.send(
                sender.bukkit(),
                Keys.PLOT_BOARD_HEADER,
                Text.placeholder(
                        "board",
                        com.uxplima.plots.adapter.outbound.BoardNames.of(kind.get(), messages, sender.bukkit())));
        if (board.isEmpty()) {
            messages.send(sender.bukkit(), Keys.PLOT_BOARD_EMPTY);
            return;
        }
        for (com.uxplima.plots.domain.board.BoardRow row : board) {
            messages.send(
                    sender.bukkit(),
                    Keys.PLOT_BOARD_LINE,
                    Text.placeholder("place", String.valueOf(row.place())),
                    Text.placeholder("name", row.name()),
                    Text.placeholder("score", row.value()));
        }
    }

    /**
     * Read how far this plot has climbed.
     *
     * <p>Everything that raises a level is something somebody else did: a vote, a visit, a tip, a place in
     * a contest. Nothing the owner does earns a point, which is why a level says something about the build.
     */
    @FromConfig(value = "level", fallbackName = "level", description = "Read how far a plot has climbed")
    @Permission("uxmplots.level")
    @PlayerOnly
    public void level(Sender sender) {
        onThePlotUnder(sender, (player, id) -> {
            // The build's level: a merged build's votes, visits and tips are kept on its root.
            com.uxplima.plots.domain.level.PlotLevel level = verbs.levels().of(buildOf(id));
            messages.send(
                    player,
                    Keys.PLOT_LEVEL_AT,
                    Text.placeholder("reached", String.valueOf(level.level())),
                    Text.placeholder("points", String.valueOf(level.points())));
            // What the ladder has actually given them, which is the half of a level that is not a number.
            // Counted off their best build, so somebody reading this on a low plot still sees what they
            // earned: the unlock is theirs and not the plot's.
            int earned = verbs.earnedPlots().applyAsInt(player.getUniqueId());
            if (earned > 0) {
                messages.send(player, Keys.PLOT_LEVEL_EARNED, Text.placeholder("plots", String.valueOf(earned)));
            }
            if (level.isHighest()) {
                messages.send(player, Keys.PLOT_LEVEL_HIGHEST);
                return;
            }
            messages.send(
                    player,
                    Keys.PLOT_LEVEL_NEXT,
                    Text.placeholder("left", String.valueOf(level.toGo().orElse(0L))),
                    Text.placeholder("next", String.valueOf(level.level() + 1)));
        });
    }

    /**
     * Pay the person who built what you are standing in.
     *
     * <p>The currency is optional and defaults to whichever one {@code currencies.conf} puts first, so a
     * server with one way to pay never makes anybody type its name.
     *
     * <p>Whether the builder is reachable is read here, on the command thread, and handed down. The use
     * case cannot ask the server and must not: it is what makes every rule below it provable without one.
     */
    @FromConfig(value = "tip", fallbackName = "tip", description = "Tip the builder of a plot you are standing in")
    @Permission("uxmplots.tip")
    @PlayerOnly
    public void tip(
            Sender sender,
            @Arg("amount") String amount,
            @Arg(value = "currency", optional = true, def = "") String currency) {
        Player asking = player(sender);
        java.math.BigDecimal written = amountOf(amount);
        if (written == null) {
            messages.send(
                    asking,
                    Keys.PLOT_TIP_OUT_OF_RANGE,
                    Text.placeholder("least", amount),
                    Text.placeholder("most", amount));
            return;
        }
        onThePlotUnder(sender, (player, id) -> {
            boolean ownerOnline = wiring.plots()
                    .find(id)
                    .map(plot -> player.getServer().getPlayer(plot.owner()) != null)
                    .orElse(false);
            verbs.tip().run(player.getUniqueId(), id, written, currency, ownerOnline, outcome -> {
                wiring.replies().tipped(player, outcome);
                tellTheBuilder(player, outcome);
            });
        });
    }

    /** Read what this plot has been tipped, one line per currency. */
    @FromConfig(value = "tips", fallbackName = "tips", description = "Read what a plot has been tipped")
    @Permission("uxmplots.tip")
    @PlayerOnly
    public void tips(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies().tips(player, wiring.tips().of(buildOf(id))));
    }

    /**
     * Tell the builder they were paid, when they are there to hear it.
     *
     * <p>A payment nobody mentions is a payment a player reports as missing.
     */
    private void tellTheBuilder(Player payer, TipBuilder.Outcome outcome) {
        if (!(outcome instanceof TipBuilder.Outcome.Tipped paid)) {
            return;
        }
        Player owner = payer.getServer().getPlayer(paid.plot().owner());
        if (owner != null) {
            messages.send(
                    owner,
                    Keys.PLOT_TIP_RECEIVED,
                    Text.placeholder("player", payer.getName()),
                    Text.placeholder("amount", ReadableMoney.of(paid.amount(), messages, owner)));
        }
    }

    /** A number somebody typed, or null when it is not one. */
    private static java.math.@Nullable BigDecimal amountOf(String written) {
        try {
            java.math.BigDecimal read = new java.math.BigDecimal(written.trim());
            return read.signum() <= 0 ? null : read;
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    /**
     * Leave a line on the plot you are standing on.
     *
     * <p>Everything after the word is the note, spaces and all, so nobody has to quote it. A visitor who
     * writes four words should not have to think about a shell they are not using.
     */
    @FromConfig(value = "sign", fallbackName = "sign", description = "Leave a line in somebody's guestbook")
    @Permission("uxmplots.guestbook")
    @PlayerOnly
    public void sign(Sender sender, @Arg(value = "note", greedy = true) String written) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().note(player, verbs.guestbook().sign(player.getUniqueId(), id, written)));
    }

    /** Read what visitors wrote here, and tidy it if it is yours. */
    @FromConfig(value = "guestbook", fallbackName = "guestbook", description = "Read a plot's guestbook")
    @Permission("uxmplots.guestbook")
    @PlayerOnly
    public void guestbook(Sender sender) {
        Player player = player(sender);
        plotUnder(player).ifPresent(plot -> wiring.book().open(player, plot));
    }

    /**
     * Open the gallery.
     *
     * <p>Everything the window can do is in its file: the orders it offers, the tags it filters by, the
     * search box. So this command takes no arguments. A player who wants only redstone builds presses the
     * button the operator put there, and an operator who wants a different set of buttons edits one file.
     */
    @FromConfig(value = "browse", fallbackName = "browse", description = "Open the gallery")
    @Permission("uxmplots.browse")
    @PlayerOnly
    public void browse(Sender sender) {
        wiring.gallery().open(player(sender));
    }

    /** Go and look at a build you have not seen. The draw is {@link RandomVisit}'s, which the gallery shares. */
    @FromConfig(value = "random", fallbackName = "random", description = "Go to a plot nobody sent you to")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void random(Sender sender) {
        wiring.randomVisit().send(player(sender));
    }

    /**
     * Go to somebody's plot, or to a plot by its id or its name: {@code visit Steve}, {@code visit Steve 2},
     * {@code visit creative:-3;5}, {@code visit Sky Garden}.
     *
     * <p>The brief's verb takes a player or a plot, and it took a player only: an id this plugin prints everywhere
     * was answered as a player nobody had seen. A player is tried first, since a name is the usual thing to type,
     * and a number after a player's name is which of their plots. Anything else is a plot, read the way tp reads
     * one.
     */
    @FromConfig(value = "visit", fallbackName = "visit", description = "Go to somebody's plot, or to a plot")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void visit(Sender sender, @Arg(value = "target", greedy = true) String written) {
        Player player = player(sender);
        scheduler.async(() -> {
            Visit asked = Visit.read(written);
            Optional<UUID> found = wiring.names().idOf(asked.name());
            if (found.isPresent()) {
                wiring.travel()
                        .goToNumbered(
                                player,
                                wiring.plots().ownedBy(found.get()),
                                asked.number(),
                                Keys.PLOT_THEY_HAVE_NONE,
                                Text.placeholder("name", asked.name()));
                return;
            }
            wiring.byName()
                    .of(player, written.strip(), Keys.PLOT_VISIT_UNKNOWN)
                    .ifPresent(id -> wiring.travel().goToPlot(player, id));
        });
    }

    /** A player's name and which of their plots, read off the end of what was typed. */
    record Visit(String name, int number) {

        /** {@code Steve 2} is Steve's second plot; anything without a number after it is its own first. */
        static Visit read(String written) {
            String typed = written.strip();
            int space = typed.lastIndexOf(' ');
            if (space > 0) {
                String tail = typed.substring(space + 1);
                if (!tail.isEmpty() && tail.chars().allMatch(Character::isDigit) && tail.length() < 6) {
                    int number = Integer.parseInt(tail);
                    if (number > 0) {
                        return new Visit(typed.substring(0, space).strip(), number);
                    }
                }
            }
            return new Visit(typed, 1);
        }
    }

    /** What a verb does once it knows the plot and the player standing on it. */
    @FunctionalInterface
    private interface OnPlot {
        void run(Player player, PlotId plot);
    }

    /** What a verb does once it knows the plot and the world it is in. */
    @FunctionalInterface
    private interface OnPlotInWorld {
        void run(Player player, PlotId plot, PlotWorldSpec world);
    }

    /** What a verb does once it also knows who it is about. */
    @FunctionalInterface
    private interface OnPlotAbout {
        void run(Player player, PlotId plot, UUID subject);
    }

    /** The build a square belongs to: its merge's root, or the square itself. */
    private PlotId buildOf(PlotId square) {
        return wiring.plots()
                .find(square)
                .map(com.uxplima.plots.domain.Plot::id)
                .orElse(square);
    }

    /**
     * Run {@code verb} against the plot the player is standing in, on the async lane.
     *
     * <p>The location is read here, on the thread the command ran on, because where a player is belongs to
     * the region ticking them. Everything after it reads or writes the storage, which belongs anywhere but
     * a region thread.
     */
    private void onThePlotUnder(Sender sender, OnPlot verb) {
        Player player = player(sender);
        Optional<PlotId> id = plotUnder(player);
        id.ifPresent(plot -> scheduler.async(() -> verb.run(player, plot)));
    }

    /** The same, for a verb that also needs the world the plot is in. */
    private void onThePlotUnderInWorld(Sender sender, OnPlotInWorld verb) {
        Player player = player(sender);
        Optional<PlotId> id = plotUnder(player);
        id.ifPresent(plot -> wiring.worlds()
                .find(plot.world())
                .ifPresent(world -> scheduler.async(() -> verb.run(player, plot, world))));
    }

    /**
     * What a player wrote as a flag's value: on, off, or back to the world's own.
     *
     * <p>An empty word and the word {@code default} both mean "follow the world", because a player who
     * types neither a true nor a false usually means they want to stop deciding.
     */
    private static @Nullable Boolean readValue(String written) {
        String word = written.trim().toLowerCase(Locale.ROOT);
        return switch (word) {
            case "true", "on", "yes", "allow" -> Boolean.TRUE;
            case "false", "off", "no", "deny" -> Boolean.FALSE;
            default -> null;
        };
    }

    /** Run a verb on the plot the player is standing on, but only if it is theirs. */
    private void onTheirOwnPlot(Sender sender, OnPlotInWorld verb) {
        onThePlotUnderInWorld(
                sender,
                (player, id, world) -> wiring.gate().run(player, id, (who, plot, where) -> verb.run(who, plot, where)));
    }

    /**
     * Run something about another player, wherever the two of them are standing.
     *
     * <p>The sibling of {@link #withPlayer} for the verbs that are about a person rather than about a
     * plot. Following somebody is not something you do on a plot, so asking for the plot underneath would
     * refuse the command in the one place people would use it: the spawn.
     */
    private void aboutPlayer(Sender sender, String who, java.util.function.BiConsumer<Player, UUID> verb) {
        Player player = player(sender);
        scheduler.async(() -> {
            Optional<UUID> subject = wiring.names().idOf(who);
            if (subject.isEmpty()) {
                messages.send(player, Keys.PLOT_UNKNOWN_PLAYER, Text.placeholder("name", who));
                return;
            }
            verb.accept(player, subject.get());
        });
    }

    /** The same, for a verb that also names another player. */
    private void withPlayer(Sender sender, String who, OnPlotAbout verb) {
        Player player = player(sender);
        Optional<PlotId> id = plotUnder(player);
        if (id.isEmpty()) {
            return;
        }
        scheduler.async(() -> {
            Optional<UUID> subject = wiring.names().idOf(who);
            if (subject.isEmpty()) {
                messages.send(player, Keys.PLOT_UNKNOWN_PLAYER, Text.placeholder("name", who));
                return;
            }
            verb.run(player, id.get(), subject.get());
        });
    }

    /** The grades a player named, the default when they named none, or empty after saying which word is wrong. */
    private Optional<Set<TrustGrade>> gradesFrom(Sender sender, @Nullable String written) {
        if (written == null || written.isBlank()) {
            return Optional.of(TrustGrade.DEFAULT);
        }
        Set<TrustGrade> named = new java.util.LinkedHashSet<>();
        // Splitter rather than String.split, which drops a trailing empty field and would read "build ,"
        // as one well formed word by accident.
        for (String word : GRADE_WORDS.split(written.trim(), -1)) {
            Optional<TrustGrade> grade = TrustGrade.parse(word);
            if (grade.isEmpty()) {
                messages.send(
                        player(sender),
                        Keys.PLOT_UNKNOWN_GRADE,
                        Text.placeholder("input", word),
                        Text.placeholder("allowed", everyGrade()));
                return Optional.empty();
            }
            named.add(grade.get());
        }
        return Optional.of(Set.copyOf(named));
    }

    private static String everyGrade() {
        return java.util.Arrays.stream(TrustGrade.values())
                .map(TrustGrade::key)
                .collect(java.util.stream.Collectors.joining(", "));
    }

    /**
     * The plot they are standing in, or nothing, said to nobody.
     *
     * <p>For a window that works anywhere and uses a plot only when there is one. The shop opened with "there are no
     * plots in this world" above it for anybody not standing on a plot, which is everybody in a lobby.
     */
    private Optional<PlotId> plotStoodIn(Player player) {
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            return Optional.empty();
        }
        return wiring.where().at(standing) instanceof PlotLocations.Where.InAPlot inside
                ? Optional.of(inside.plot())
                : Optional.empty();
    }

    /**
     * The plot the player is standing in, or empty after saying why there is none.
     *
     * <p>The two refusals are kept apart on purpose. A player on a road is told to step onto a plot; a
     * player in a survival world is told there are no plots here. One sentence for both is what makes a
     * plugin feel like it is not listening.
     */
    private Optional<PlotId> plotUnder(Player player) {
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            // An entity with no location is a player who has already left. There is nobody to answer.
            return Optional.empty();
        }
        return switch (wiring.where().at(standing)) {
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
    @FromConfig(value = "lang", fallbackName = "lang", description = "Choose the language you read this plugin in")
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
    @FromConfig(value = "lang-set", fallbackName = "lang set", description = "Set your language")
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
    @FromConfig(value = "lang-reset", fallbackName = "lang reset", description = "Go back to the server's language")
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

    /** Set the language another player reads, for an operator. A player who is away reads it when they join. */
    @FromConfig(
            value = "lang-set-player",
            fallbackName = "lang set-player",
            description = "Set the language another player reads")
    @Permission("uxmplots.admin.language")
    public void setLanguageOf(
            Sender sender,
            @Arg("player") @SuggestUsing(PlayerNames.KEY) String name,
            @Arg("language") @SuggestUsing(LanguageSuggestions.KEY) String language) {
        anotherPlayer().set(sender.bukkit(), name, language);
    }

    /** Clear the language another player chose, for an operator. A player who is away has it cleared on join. */
    @FromConfig(
            value = "lang-reset-player",
            fallbackName = "lang reset-player",
            description = "Clear the language another player chose")
    @Permission("uxmplots.admin.language")
    public void resetLanguageOf(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String name) {
        anotherPlayer().reset(sender.bukkit(), name);
    }

    private LanguageOfAnotherPlayer anotherPlayer() {
        return new LanguageOfAnotherPlayer(
                messages, choices, () -> settings.current().language().forcedLocale());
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
