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

@FromConfig(value = PlotCommand.KEY, fallbackName = "plot", description = "Claim and manage a plot")
public final class PlotCommand {

    public static final String KEY = "plot";

    private static final java.util.regex.Pattern GRADE_WORDS = java.util.regex.Pattern.compile("[,\\s]+");

    private static final String DEFAULT_VALUE = "default";

    private final Messages messages;
    private final LanguageChoices choices;
    private final PluginSettings settings;
    private final Scheduler scheduler;
    private final Verbs verbs;
    private final Wiring wiring;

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
            java.util.function.BiConsumer<Player, PlotId> levelWindow,
            java.util.function.Consumer<Player> marketWindow,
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
            Objects.requireNonNull(levelWindow, "levelWindow");
            Objects.requireNonNull(marketWindow, "marketWindow");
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

    @FromConfig(value = "auto", fallbackName = "auto", description = "Take the next free plot and go to it")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void auto(Sender sender) {
        Player player = player(sender);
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
        PlotCoordinates from = here.isPresent()
                ? spec.grid().nearestPlot(standing.getBlockX(), standing.getBlockZ())
                : spec.grid().nearestPlot(0, 0);
        wiring.travel().claimNearest(player, spec, from);
    }

    @FromConfig(value = "claim", fallbackName = "claim", description = "Take the plot you are standing on")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void claim(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.purchases()
                        .claim(player, id, outcome -> wiring.purchases().said(player, outcome)));
    }

    @FromConfig(value = "price", fallbackName = "price", description = "Read what your next plot costs")
    @Permission("uxmplots.claim")
    @PlayerOnly
    public void price(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().price(player, verbs.price().forNextPlot(player.getUniqueId(), id.world())));
    }

    @FromConfig(value = "abandon", fallbackName = "abandon", description = "Give a plot of yours back")
    @Permission("uxmplots.abandon")
    @PlayerOnly
    public void abandon(Sender sender) {
        onThePlotUnder(sender, (player, id) -> {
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

    @FromConfig(value = "rate", fallbackName = "rate", description = "Say what you think of somebody else's plot")
    @Permission("uxmplots.rate")
    @PlayerOnly
    public void rate(Sender sender, @Arg(value = "stars", min = 1, max = 5) int stars) {
        rate(sender, "", stars);
    }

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
                                wiring.feelings()
                                        .find(kind.get(), choice.trim())
                                        .map(com.uxplima.plots.adapter.outbound.PersonalityCatalogue.Entry::word)
                                        .orElse(choice.trim())));
    }

    @FromConfig(value = "shop", fallbackName = "shop", description = "Read what a plot may wear")
    @Permission("uxmplots.shop")
    @PlayerOnly
    public void shop(Sender sender, @Arg(value = "kind", optional = true, def = "") String written) {
        Player asking = player(sender);
        if (written.isBlank()) {
            wiring.shopWindow().open(asking, plotStoodIn(asking).orElse(null));
            return;
        }
        String kind = written.trim().toLowerCase(java.util.Locale.ROOT);
        if (!wiring.shop().kinds().contains(kind)) {
            messages.send(asking, Keys.PLOT_FEEL_UNKNOWN_KIND);
            return;
        }
        scheduler.async(() -> wiring.shop().show(asking, kind));
    }

    @FromConfig(value = "buy", fallbackName = "buy", description = "Buy something a plot may wear")
    @PlayerOnly
    public void buy(
            Sender sender,
            @Arg(value = "kind", optional = true, def = "") String written,
            @Arg(value = "entry", optional = true, def = "") String id) {
        Player asking = player(sender);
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

    @FromConfig(value = "sell", fallbackName = "sell", description = "Put a plot of yours up for sale")
    @Permission("uxmplots.sell")
    @PlayerOnly
    public void sell(
            Sender sender,
            @Arg("price") String price,
            @Arg(value = "currency", optional = true, def = "") String currency) {
        onThePlotUnder(sender, (player, plot) -> wiring.sales().list(player, plot, price, currency));
    }

    @FromConfig(
            value = "sell-cancel",
            fallbackName = "sell cancel",
            description = "Take a plot of yours off the market")
    @Permission("uxmplots.sell")
    @PlayerOnly
    public void sellCancel(Sender sender) {
        onThePlotUnder(sender, (player, plot) -> wiring.sales().unlist(player, plot));
    }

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

    @FromConfig(
            value = "rent-cancel",
            fallbackName = "rent cancel",
            description = "Stop offering a plot of yours to rent")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void rentCancel(Sender sender) {
        onThePlotUnder(sender, (player, plot) -> wiring.rents().withdraw(player, plot));
    }

    @FromConfig(value = "merge", fallbackName = "merge", description = "Hold plots of yours as one")
    @Permission("uxmplots.merge")
    @PlayerOnly
    public void merge(Sender sender, @Arg("side") String side) {
        onThePlotUnder(sender, (player, plot) -> wiring.merges().merge(player, plot, side));
    }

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

    @FromConfig(value = "template-save", fallbackName = "template save", description = "Keep a plot as a layout")
    @Permission("uxmplots.template.save")
    @PlayerOnly
    public void templateSave(Sender sender, @Arg(value = "as", optional = true, def = "") String as) {
        onTheirOwnPlot(sender, (player, plot, world) -> wiring.templates().save(player, plot, world, as));
    }

    @FromConfig(value = "unmerge", fallbackName = "unmerge", description = "Split a plot of yours back up")
    @Permission("uxmplots.merge")
    @PlayerOnly
    public void unmerge(Sender sender) {
        onThePlotUnder(sender, (player, plot) -> wiring.merges().unmerge(player, plot));
    }

    @FromConfig(value = "renting", fallbackName = "renting", description = "See the plots up to rent")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void renting(Sender sender) {
        wiring.marketWindow().accept(player(sender));
    }

    @FromConfig(value = "renting-mine", fallbackName = "renting mine", description = "Read what you rent and rent out")
    @Permission("uxmplots.rent")
    @PlayerOnly
    public void rentingMine(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.rents().mine(asking));
    }

    @FromConfig(value = "slots", fallbackName = "slots", description = "Read how much room you have, and buy more")
    @Permission("uxmplots.slots")
    @PlayerOnly
    public void slots(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.slots().show(asking));
    }

    @FromConfig(value = "slots-buy", fallbackName = "slots buy", description = "Buy room for another plot")
    @Permission("uxmplots.slots")
    @PlayerOnly
    public void slotsBuy(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.slots().buy(asking));
    }

    @FromConfig(value = "market", fallbackName = "market", description = "See the plots for sale and to rent")
    @Permission("uxmplots.sell")
    @PlayerOnly
    public void market(Sender sender) {
        wiring.marketWindow().accept(player(sender));
    }

    @FromConfig(value = "owned", fallbackName = "owned", description = "Read what you have bought from the shop")
    @Permission("uxmplots.shop")
    @PlayerOnly
    public void owned(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() ->
                wiring.replies().owned(asking, wiring.owning().everything(asking.getUniqueId()), wiring.shop()::offer));
    }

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

    @FromConfig(
            value = "sponsor",
            fallbackName = "sponsor",
            description = "Read what a sponsored place in the gallery costs")
    @Permission("uxmplots.sponsor")
    @PlayerOnly
    public void sponsorOffer(Sender sender) {
        wiring.showcase().offer(player(sender));
    }

    @FromConfig(
            value = "sponsor-buy",
            fallbackName = "sponsor buy",
            description = "Buy a sponsored place in the gallery")
    @Permission("uxmplots.sponsor")
    @PlayerOnly
    public void sponsorBuy(Sender sender) {
        wiring.showcase().sponsor(player(sender));
    }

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

    @FromConfig(value = "mute", fallbackName = "mute", description = "Keep following somebody without hearing about it")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void mute(Sender sender, @Arg("player") @SuggestUsing(PlayerNames.KEY) String who) {
        muting(sender, who, true);
    }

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

    @FromConfig(value = "following", fallbackName = "following", description = "Read who you follow")
    @Permission("uxmplots.follow")
    @PlayerOnly
    public void following(Sender sender) {
        Player asking = player(sender);
        scheduler.async(() -> wiring.replies().following(asking, verbs.follow().followedBy(asking.getUniqueId())));
    }

    @FromConfig(value = "members", fallbackName = "members", description = "See who builds here and who is kept off")
    @Permission("uxmplots.trust")
    @PlayerOnly
    public void members(Sender sender) {
        Player player = player(sender);
        plotUnder(player).ifPresent(plot -> wiring.membersWindow().accept(player, plot));
    }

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

    @FromConfig(
            value = "floor",
            fallbackName = "floor",
            description = "Lay one of the world's floors on a plot of yours")
    @Permission("uxmplots.floor")
    @PlayerOnly
    public void floor(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.FLOOR, named));
    }

    @FromConfig(value = "floor-list", fallbackName = "floor list", description = "Read the floors this world offers")
    @Permission("uxmplots.floor")
    @PlayerOnly
    public void floorList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.FLOOR));
    }

    @FromConfig(value = "wall", fallbackName = "wall", description = "Build the ring around a plot of yours")
    @Permission("uxmplots.wall")
    @PlayerOnly
    public void wall(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.WALL, named));
    }

    @FromConfig(value = "wall-list", fallbackName = "wall list", description = "Read the walls this world offers")
    @Permission("uxmplots.wall")
    @PlayerOnly
    public void wallList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.WALL));
    }

    @FromConfig(value = "border", fallbackName = "border", description = "Lay a border on the wall of a plot of yours")
    @Permission("uxmplots.border")
    @PlayerOnly
    public void border(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.BORDER, named));
    }

    @FromConfig(
            value = "ground",
            fallbackName = "ground",
            description = "Fill what a plot of yours is made of under its floor")
    @Permission("uxmplots.ground")
    @PlayerOnly
    public void ground(Sender sender, @Arg("pattern") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().lay(player, id, world, Surface.GROUND, named));
    }

    @FromConfig(
            value = "biome",
            fallbackName = "biome",
            description = "Put one of the world's biomes on a plot of yours")
    @Permission("uxmplots.biome")
    @PlayerOnly
    public void biome(Sender sender, @Arg("biome") String named) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.biomes().set(player, id, world, named));
    }

    @FromConfig(value = "biome-list", fallbackName = "biome list", description = "Read the biomes this world offers")
    @Permission("uxmplots.biome")
    @PlayerOnly
    public void biomeList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.biomes().list(player, world));
    }

    @FromConfig(value = "ground-list", fallbackName = "ground list", description = "Read the grounds this world offers")
    @Permission("uxmplots.ground")
    @PlayerOnly
    public void groundList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.GROUND));
    }

    @FromConfig(value = "border-list", fallbackName = "border list", description = "Read the borders this world offers")
    @Permission("uxmplots.border")
    @PlayerOnly
    public void borderList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.surfaces().list(player, world, Surface.BORDER));
    }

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

    @FromConfig(value = "snapshot", fallbackName = "snapshot", description = "Take a picture of a plot of yours")
    @Permission("uxmplots.snapshot")
    @PlayerOnly
    public void snapshot(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> {
            messages.send(player, Keys.PLOT_SNAPSHOT_TAKING, Text.placeholder("plot", id.toString()));
            wiring.snapshots().take(player, id, world);
        });
    }

    @FromConfig(
            value = "snapshot-list",
            fallbackName = "snapshot list",
            description = "Read the pictures you have taken")
    @Permission("uxmplots.snapshot")
    @PlayerOnly
    public void snapshotList(Sender sender) {
        onTheirOwnPlot(sender, (player, id, world) -> wiring.snapshots().list(player, id));
    }

    @FromConfig(
            value = "snapshot-restore",
            fallbackName = "snapshot restore",
            description = "Put one of your pictures back")
    @Permission("uxmplots.snapshot")
    @PlayerOnly
    public void snapshotRestore(Sender sender, @Arg("name") String name) {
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
            onThePlotUnderInWorld(
                    sender,
                    (player, id, world) -> wiring.replies()
                            .flag(player, flag.get(), wiring.plots().find(id), world));
            return;
        }
        @Nullable Boolean wanted = readValue(value);
        if (wanted == null && !value.trim().equalsIgnoreCase(DEFAULT_VALUE)) {
            messages.send(asking, Keys.PLOT_FLAG_UNKNOWN_VALUE, Text.placeholder("input", value.trim()));
            return;
        }
        onThePlotUnderInWorld(
                sender,
                (player, id, world) -> wiring.replies()
                        .flagSet(player, verbs.flag().run(player.getUniqueId(), id, flag.get(), wanted), world));
    }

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

    @FromConfig(value = "tags", fallbackName = "tags", description = "Read the words a plot wears")
    @Permission("uxmplots.tag")
    @PlayerOnly
    public void tags(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies().tags(player, wiring.plots().find(id), wiring.tags()));
    }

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

    @FromConfig(value = "hide", fallbackName = "hide", description = "Keep a plot of yours out of the gallery")
    @Permission("uxmplots.hide")
    @PlayerOnly
    public void hide(Sender sender, @Arg(value = "value", optional = true, def = "") String value) {
        onThePlotUnder(sender, (player, id) -> {
            boolean wanted = readValue(value) != null
                    ? Boolean.TRUE.equals(readValue(value))
                    : wiring.plots()
                            .find(id)
                            .map(plot -> !plot.listing().hidden())
                            .orElse(true);
            SetListing.Outcome outcome = verbs.listing().hidden(player.getUniqueId(), id, wanted);
            wiring.replies().hiddenSet(player, outcome, wanted);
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

    @FromConfig(value = "flags", fallbackName = "flags", description = "Read every flag and what it does")
    @Permission("uxmplots.flag")
    @PlayerOnly
    public void flags(Sender sender) {
        onThePlotUnderInWorld(
                sender,
                (player, id, world) ->
                        wiring.replies().flags(player, wiring.plots().find(id), world));
    }

    @FromConfig(value = "home", fallbackName = "home", description = "Go to a plot of your own")
    @Permission("uxmplots.home")
    @PlayerOnly
    public void home(Sender sender, @Arg(value = "number", optional = true, def = "1", min = 1) int number) {
        Player player = player(sender);
        scheduler.async(() -> wiring.travel()
                .goToNumbered(
                        player, wiring.plots().ownedBy(player.getUniqueId()), number, Keys.PLOT_NONE_OF_YOUR_OWN));
    }

    @FromConfig(value = "tp", fallbackName = "tp", description = "Go to a plot by its coordinates")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void tp(Sender sender, @Arg(value = "plot", greedy = true) String written) {
        Player player = player(sender);
        scheduler.async(() -> wiring.byName()
                .of(player, written)
                .ifPresent(id -> wiring.travel().goToPlot(player, id)));
    }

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

    @FromConfig(value = "session-close", fallbackName = "session close", description = "Close a building session")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionClose(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().session(player, verbs.sessions().close(player.getUniqueId(), id)));
    }

    @FromConfig(value = "session-join", fallbackName = "session join", description = "Join somebody's building session")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionJoin(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().session(player, verbs.sessions().join(player.getUniqueId(), id)));
    }

    @FromConfig(value = "session-leave", fallbackName = "session leave", description = "Leave a building session")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessionLeave(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().session(player, verbs.sessions().leave(player.getUniqueId(), id)));
    }

    @FromConfig(value = "sessions", fallbackName = "sessions", description = "See the sessions you can join")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void sessions(Sender sender) {
        wiring.sessionWindow().accept(player(sender));
    }

    @FromConfig(value = "session", fallbackName = "session", description = "Read the sessions that are open")
    @Permission("uxmplots.session")
    @PlayerOnly
    public void session(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().sessionRunning(player, verbs.sessions().running(id), java.time.Instant.now()));
    }

    @FromConfig(value = "report", fallbackName = "report", description = "Say there is something wrong with a build")
    @Permission("uxmplots.report")
    @PlayerOnly
    public void report(Sender sender, @Arg(value = "reason", greedy = true) String reason) {
        onThePlotUnder(sender, (player, id) -> {
            Reports.Outcome outcome = verbs.reports().file(player.getUniqueId(), id, reason);
            messages.send(player, reportedAs(outcome), reportPlaceholders(outcome));
            if (outcome instanceof Reports.Outcome.Filed filed) {
                wiring.announcing()
                        .accept(java.util.Map.of(
                                "plot", id.toString(),
                                "reporter", player.getName(),
                                "reason", filed.report().reason().value()));
            }
        });
    }

    private static Keys reportedAs(Reports.Outcome outcome) {
        return switch (outcome) {
            case Reports.Outcome.Filed filed -> Keys.PLOT_REPORT_FILED;
            case Reports.Outcome.NotClaimed none -> Keys.PLOT_NOT_CLAIMED;
            case Reports.Outcome.TheirOwn mine -> Keys.PLOT_REPORT_YOUR_OWN;
            case Reports.Outcome.AlreadyOpen open -> Keys.PLOT_REPORT_ALREADY_OPEN;
            case Reports.Outcome.TooSoon soon -> Keys.PLOT_REPORT_TOO_SOON;
            case Reports.Outcome.TooLong full -> Keys.PLOT_REPORT_TOO_LONG;
            case Reports.Outcome.NotAllowed refused -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.NoSuchReport gone -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.AlreadyDecided done -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.YourOwnReport mine -> Keys.PLOT_REPORT_NOT_ALLOWED;
            case Reports.Outcome.Decided decided -> Keys.PLOT_REPORT_FILED;
        };
    }

    private static net.kyori.adventure.text.minimessage.tag.resolver.TagResolver reportPlaceholders(
            Reports.Outcome outcome) {
        String limit = outcome instanceof Reports.Outcome.TooLong full ? String.valueOf(full.limit()) : "";
        String left = outcome instanceof Reports.Outcome.TooSoon soon
                ? String.valueOf(Math.max(1L, soon.left().toSeconds()))
                : "";
        return net.kyori.adventure.text.minimessage.tag.resolver.TagResolver.resolver(
                Text.placeholder("limit", limit), Text.placeholder("left", left));
    }

    @FromConfig(value = "chat", fallbackName = "chat", description = "Talk to the people standing in this plot")
    @Permission("uxmplots.chat")
    @PlayerOnly
    public void chat(Sender sender) {
        Player player = player(sender);
        boolean on = wiring.chat().toggle(player.getUniqueId());
        messages.send(player, on ? Keys.PLOT_CHAT_ON : Keys.PLOT_CHAT_OFF);
    }

    @FromConfig(value = "leaderboard", fallbackName = "leaderboard", description = "Read one of the boards")
    @Permission("uxmplots.leaderboard")
    @PlayerOnly
    public void leaderboard(Sender sender) {
        wiring.boardWindow().accept(player(sender));
    }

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

    @FromConfig(value = "level", fallbackName = "level", description = "Read how far a plot has climbed")
    @Permission("uxmplots.level")
    @PlayerOnly
    public void level(Sender sender) {
        onThePlotUnder(sender, (player, id) -> wiring.levelWindow().accept(player, id));
    }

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

    @FromConfig(value = "tips", fallbackName = "tips", description = "Read what a plot has been tipped")
    @Permission("uxmplots.tip")
    @PlayerOnly
    public void tips(Sender sender) {
        onThePlotUnder(
                sender,
                (player, id) -> wiring.replies().tips(player, wiring.tips().of(buildOf(id))));
    }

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

    private static java.math.@Nullable BigDecimal amountOf(String written) {
        try {
            java.math.BigDecimal read = new java.math.BigDecimal(written.trim());
            return read.signum() <= 0 ? null : read;
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    @FromConfig(value = "sign", fallbackName = "sign", description = "Leave a line in somebody's guestbook")
    @Permission("uxmplots.guestbook")
    @PlayerOnly
    public void sign(Sender sender, @Arg(value = "note", greedy = true) String written) {
        onThePlotUnder(
                sender,
                (player, id) ->
                        wiring.replies().note(player, verbs.guestbook().sign(player.getUniqueId(), id, written)));
    }

    @FromConfig(value = "guestbook", fallbackName = "guestbook", description = "Read a plot's guestbook")
    @Permission("uxmplots.guestbook")
    @PlayerOnly
    public void guestbook(Sender sender) {
        Player player = player(sender);
        plotUnder(player).ifPresent(plot -> wiring.book().open(player, plot));
    }

    @FromConfig(value = "browse", fallbackName = "browse", description = "Open the gallery")
    @Permission("uxmplots.browse")
    @PlayerOnly
    public void browse(Sender sender) {
        wiring.gallery().open(player(sender));
    }

    @FromConfig(value = "random", fallbackName = "random", description = "Go to a plot nobody sent you to")
    @Permission("uxmplots.visit")
    @PlayerOnly
    public void random(Sender sender) {
        wiring.randomVisit().send(player(sender));
    }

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

    record Visit(String name, int number) {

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

    @FunctionalInterface
    private interface OnPlot {
        void run(Player player, PlotId plot);
    }

    @FunctionalInterface
    private interface OnPlotInWorld {
        void run(Player player, PlotId plot, PlotWorldSpec world);
    }

    @FunctionalInterface
    private interface OnPlotAbout {
        void run(Player player, PlotId plot, UUID subject);
    }

    private PlotId buildOf(PlotId square) {
        return wiring.plots()
                .find(square)
                .map(com.uxplima.plots.domain.Plot::id)
                .orElse(square);
    }

    private void onThePlotUnder(Sender sender, OnPlot verb) {
        Player player = player(sender);
        Optional<PlotId> id = plotUnder(player);
        id.ifPresent(plot -> scheduler.async(() -> verb.run(player, plot)));
    }

    private void onThePlotUnderInWorld(Sender sender, OnPlotInWorld verb) {
        Player player = player(sender);
        Optional<PlotId> id = plotUnder(player);
        id.ifPresent(plot -> wiring.worlds()
                .find(plot.world())
                .ifPresent(world -> scheduler.async(() -> verb.run(player, plot, world))));
    }

    private static @Nullable Boolean readValue(String written) {
        String word = written.trim().toLowerCase(Locale.ROOT);
        return switch (word) {
            case "true", "on", "yes", "allow" -> Boolean.TRUE;
            case "false", "off", "no", "deny" -> Boolean.FALSE;
            default -> null;
        };
    }

    private void onTheirOwnPlot(Sender sender, OnPlotInWorld verb) {
        onThePlotUnderInWorld(
                sender,
                (player, id, world) -> wiring.gate().run(player, id, (who, plot, where) -> verb.run(who, plot, where)));
    }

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

    private Optional<Set<TrustGrade>> gradesFrom(Sender sender, @Nullable String written) {
        if (written == null || written.isBlank()) {
            return Optional.of(TrustGrade.DEFAULT);
        }
        Set<TrustGrade> named = new java.util.LinkedHashSet<>();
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

    private Optional<PlotId> plotStoodIn(Player player) {
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
            return Optional.empty();
        }
        return wiring.where().at(standing) instanceof PlotLocations.Where.InAPlot inside
                ? Optional.of(inside.plot())
                : Optional.empty();
    }

    private Optional<PlotId> plotUnder(Player player) {
        @Nullable Location standing = player.getLocation();
        if (standing == null) {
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
        messages.send(player, Keys.LANGUAGE_CHANGED, Text.placeholder("language", LanguageNames.of(locale)));
    }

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

    private Component available(Player player) {
        Component separator = messages.render(player, Keys.LANGUAGE_SEPARATOR);
        return Component.join(
                JoinConfiguration.separator(separator),
                choices.available().stream()
                        .map(locale -> Component.text(LanguageNames.of(locale)))
                        .toList());
    }

    private boolean refusedBecauseForced(Player player) {
        Optional<Locale> forced = settings.current().language().forcedLocale();
        if (forced.isEmpty()) {
            return false;
        }
        messages.send(player, Keys.LANGUAGE_FORCED, Text.placeholder("language", LanguageNames.of(forced.get())));
        return true;
    }

    private Player player(Sender sender) {
        if (sender.bukkit() instanceof Player player) {
            return player;
        }
        throw new IllegalStateException(
                "a player-only command reached a " + sender.bukkit().getClass());
    }
}
