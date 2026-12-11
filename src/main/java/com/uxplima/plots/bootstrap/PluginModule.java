package com.uxplima.plots.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Function;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.plots.adapter.inbound.BoardSigns;
import com.uxplima.plots.adapter.inbound.ChangedPlots;
import com.uxplima.plots.adapter.inbound.ClaimedWalls;
import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.ContestArchive;
import com.uxplima.plots.adapter.inbound.ContestBossBar;
import com.uxplima.plots.adapter.inbound.ContestFreeze;
import com.uxplima.plots.adapter.inbound.ContestGround;
import com.uxplima.plots.adapter.inbound.ContestGroundReturn;
import com.uxplima.plots.adapter.inbound.ContestSettlement;
import com.uxplima.plots.adapter.inbound.ContestWatch;
import com.uxplima.plots.adapter.inbound.CrossServerVisits;
import com.uxplima.plots.adapter.inbound.EditBoundaries;
import com.uxplima.plots.adapter.inbound.EditRegions;
import com.uxplima.plots.adapter.inbound.ExpiryNotices;
import com.uxplima.plots.adapter.inbound.FastAsyncWorldEditRegions;
import com.uxplima.plots.adapter.inbound.FollowNotices;
import com.uxplima.plots.adapter.inbound.GameModes;
import com.uxplima.plots.adapter.inbound.HeardFromTheEstate;
import com.uxplima.plots.adapter.inbound.LagNotices;
import com.uxplima.plots.adapter.inbound.OwnerGate;
import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.adapter.inbound.PlotAccess;
import com.uxplima.plots.adapter.inbound.PlotBoundaries;
import com.uxplima.plots.adapter.inbound.PlotChat;
import com.uxplima.plots.adapter.inbound.PlotFeeling;
import com.uxplima.plots.adapter.inbound.PlotFlagLookup;
import com.uxplima.plots.adapter.inbound.PlotLocations;
import com.uxplima.plots.adapter.inbound.PlotOutline;
import com.uxplima.plots.adapter.inbound.PlotRelease;
import com.uxplima.plots.adapter.inbound.PlotSigns;
import com.uxplima.plots.adapter.inbound.PlotTeleports;
import com.uxplima.plots.adapter.inbound.PlotTemplates;
import com.uxplima.plots.adapter.inbound.RandomVisit;
import com.uxplima.plots.adapter.inbound.RedstoneLimiter;
import com.uxplima.plots.adapter.inbound.Refusals;
import com.uxplima.plots.adapter.inbound.ReportDesk;
import com.uxplima.plots.adapter.inbound.ScheduledSnapshots;
import com.uxplima.plots.adapter.inbound.Shop;
import com.uxplima.plots.adapter.inbound.StaffBench;
import com.uxplima.plots.adapter.inbound.Standing;
import com.uxplima.plots.adapter.inbound.ViewingPlots;
import com.uxplima.plots.adapter.inbound.VisitCounter;
import com.uxplima.plots.adapter.inbound.VotePayouts;
import com.uxplima.plots.adapter.inbound.WorkNotices;
import com.uxplima.plots.adapter.inbound.command.AdminCommand;
import com.uxplima.plots.adapter.inbound.command.ContestCommand;
import com.uxplima.plots.adapter.inbound.command.LanguageSuggestions;
import com.uxplima.plots.adapter.inbound.command.ListedSuggestions;
import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.inbound.command.PlotCommand;
import com.uxplima.plots.adapter.inbound.command.PlotMerges;
import com.uxplima.plots.adapter.inbound.command.PlotPurchases;
import com.uxplima.plots.adapter.inbound.command.PlotRents;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.adapter.inbound.command.PlotSales;
import com.uxplima.plots.adapter.inbound.command.PlotShowcase;
import com.uxplima.plots.adapter.inbound.command.PlotSlots;
import com.uxplima.plots.adapter.inbound.command.PlotTravel;
import com.uxplima.plots.adapter.inbound.gui.BenchMenu;
import com.uxplima.plots.adapter.inbound.gui.BoardMenu;
import com.uxplima.plots.adapter.inbound.gui.ContestEditor;
import com.uxplima.plots.adapter.inbound.gui.ContestMenu;
import com.uxplima.plots.adapter.inbound.gui.FlagsMenu;
import com.uxplima.plots.adapter.inbound.gui.GalleryMenu;
import com.uxplima.plots.adapter.inbound.gui.GuestbookMenu;
import com.uxplima.plots.adapter.inbound.gui.HallOfFameMenu;
import com.uxplima.plots.adapter.inbound.gui.InactiveMenu;
import com.uxplima.plots.adapter.inbound.gui.LevelMenu;
import com.uxplima.plots.adapter.inbound.gui.MarketMenu;
import com.uxplima.plots.adapter.inbound.gui.MemberMenu;
import com.uxplima.plots.adapter.inbound.gui.MembersMenu;
import com.uxplima.plots.adapter.inbound.gui.PlotPanel;
import com.uxplima.plots.adapter.inbound.gui.PlotTokens;
import com.uxplima.plots.adapter.inbound.gui.ScorecardMenu;
import com.uxplima.plots.adapter.inbound.gui.SessionsMenu;
import com.uxplima.plots.adapter.inbound.gui.ShopMenu;
import com.uxplima.plots.adapter.inbound.gui.StaffMenu;
import com.uxplima.plots.adapter.inbound.gui.Windows;
import com.uxplima.plots.adapter.inbound.gui.WorldEditor;
import com.uxplima.plots.adapter.inbound.listener.ArrivalListener;
import com.uxplima.plots.adapter.inbound.listener.BoundaryListener;
import com.uxplima.plots.adapter.inbound.listener.CrashItemListener;
import com.uxplima.plots.adapter.inbound.listener.DesignChunkListener;
import com.uxplima.plots.adapter.inbound.listener.EntityLimitListener;
import com.uxplima.plots.adapter.inbound.listener.EntryListener;
import com.uxplima.plots.adapter.inbound.listener.ForbiddenBlockListener;
import com.uxplima.plots.adapter.inbound.listener.GameModeListener;
import com.uxplima.plots.adapter.inbound.listener.LanguageListener;
import com.uxplima.plots.adapter.inbound.listener.LastSeenListener;
import com.uxplima.plots.adapter.inbound.listener.OwedRewardsListener;
import com.uxplima.plots.adapter.inbound.listener.PlayerFlagListener;
import com.uxplima.plots.adapter.inbound.listener.PlotChangeListener;
import com.uxplima.plots.adapter.inbound.listener.PlotChatListener;
import com.uxplima.plots.adapter.inbound.listener.PlotPresence;
import com.uxplima.plots.adapter.inbound.listener.PlotProtectionListener;
import com.uxplima.plots.adapter.inbound.listener.WorldFlagListener;
import com.uxplima.plots.adapter.outbound.AllShelves;
import com.uxplima.plots.adapter.outbound.Announcements;
import com.uxplima.plots.adapter.outbound.BoardPosts;
import com.uxplima.plots.adapter.outbound.ContestWords;
import com.uxplima.plots.adapter.outbound.EditorLayouts;
import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.adapter.outbound.FastAsyncWorldEditSettings;
import com.uxplima.plots.adapter.outbound.HallWords;
import com.uxplima.plots.adapter.outbound.LevelFile;
import com.uxplima.plots.adapter.outbound.NoteFilters;
import com.uxplima.plots.adapter.outbound.PermissionPlotLimits;
import com.uxplima.plots.adapter.outbound.PersonalityCatalogue;
import com.uxplima.plots.adapter.outbound.PersonalityShelves;
import com.uxplima.plots.adapter.outbound.PlotCardSource;
import com.uxplima.plots.adapter.outbound.PlotPlaceholders;
import com.uxplima.plots.adapter.outbound.PlotScores;
import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.adapter.outbound.PluginHealth;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.ShopCatalogue;
import com.uxplima.plots.adapter.outbound.ShopWords;
import com.uxplima.plots.adapter.outbound.SignFile;
import com.uxplima.plots.adapter.outbound.TagCatalogue;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.ContestSheet;
import com.uxplima.plots.adapter.outbound.currency.CurrencyFiles;
import com.uxplima.plots.adapter.outbound.network.AloneEstate;
import com.uxplima.plots.adapter.outbound.network.ChannelEstate;
import com.uxplima.plots.adapter.outbound.network.TableEstate;
import com.uxplima.plots.adapter.outbound.snapshot.ArchiveFiles;
import com.uxplima.plots.adapter.outbound.snapshot.PlotSnapshots;
import com.uxplima.plots.adapter.outbound.snapshot.SnapshotFiles;
import com.uxplima.plots.adapter.outbound.snapshot.TemplateFiles;
import com.uxplima.plots.adapter.outbound.store.MergedPlots;
import com.uxplima.plots.adapter.outbound.store.SqlAcrossServers;
import com.uxplima.plots.adapter.outbound.store.SqlArchiveRepository;
import com.uxplima.plots.adapter.outbound.store.SqlContestEntryRepository;
import com.uxplima.plots.adapter.outbound.store.SqlContestResultRepository;
import com.uxplima.plots.adapter.outbound.store.SqlContestVoteRepository;
import com.uxplima.plots.adapter.outbound.store.SqlFeaturedRepository;
import com.uxplima.plots.adapter.outbound.store.SqlFollowRepository;
import com.uxplima.plots.adapter.outbound.store.SqlGuestbookRepository;
import com.uxplima.plots.adapter.outbound.store.SqlLastSeen;
import com.uxplima.plots.adapter.outbound.store.SqlMergeRepository;
import com.uxplima.plots.adapter.outbound.store.SqlPlotRepository;
import com.uxplima.plots.adapter.outbound.store.SqlRatingRepository;
import com.uxplima.plots.adapter.outbound.store.SqlRentRepository;
import com.uxplima.plots.adapter.outbound.store.SqlReportRepository;
import com.uxplima.plots.adapter.outbound.store.SqlSaleRepository;
import com.uxplima.plots.adapter.outbound.store.SqlSlotRepository;
import com.uxplima.plots.adapter.outbound.store.SqlTipRepository;
import com.uxplima.plots.adapter.outbound.store.SqlUnlockRepository;
import com.uxplima.plots.adapter.outbound.store.SqlVisitRepository;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.adapter.outbound.world.AsyncChunks;
import com.uxplima.plots.adapter.outbound.world.DesignDetailsPaster;
import com.uxplima.plots.adapter.outbound.world.DesignFiles;
import com.uxplima.plots.adapter.outbound.world.DesignedBiomeProvider;
import com.uxplima.plots.adapter.outbound.world.PlotChunkGenerator;
import com.uxplima.plots.adapter.outbound.world.PlotWorldFiles;
import com.uxplima.plots.adapter.outbound.world.PregenFiles;
import com.uxplima.plots.adapter.outbound.world.TerrainPalette;
import com.uxplima.plots.adapter.outbound.world.WorldCreation;
import com.uxplima.plots.adapter.outbound.world.WorldFolders;
import com.uxplima.plots.adapter.outbound.world.WorldShapes;
import com.uxplima.plots.adapter.outbound.world.WorldSheet;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.BanFromPlot;
import com.uxplima.plots.application.BrowseArchive;
import com.uxplima.plots.application.BrowsePlots;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.BuyASlot;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.EnterContest;
import com.uxplima.plots.application.FeaturePlots;
import com.uxplima.plots.application.FindFreePlot;
import com.uxplima.plots.application.Following;
import com.uxplima.plots.application.GenerateAhead;
import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.application.Guestbook;
import com.uxplima.plots.application.HandOutAPlot;
import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.JudgeEntry;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.application.LiftBan;
import com.uxplima.plots.application.ListWorlds;
import com.uxplima.plots.application.MergePlots;
import com.uxplima.plots.application.PlotHonours;
import com.uxplima.plots.application.PlotLevels;
import com.uxplima.plots.application.PriceOfNextPlot;
import com.uxplima.plots.application.RatePlot;
import com.uxplima.plots.application.RenamePlot;
import com.uxplima.plots.application.RentPlot;
import com.uxplima.plots.application.Reports;
import com.uxplima.plots.application.RequireOwner;
import com.uxplima.plots.application.RevokeTrust;
import com.uxplima.plots.application.SellPlot;
import com.uxplima.plots.application.SetFlag;
import com.uxplima.plots.application.SetListing;
import com.uxplima.plots.application.SetPersonality;
import com.uxplima.plots.application.SettleContest;
import com.uxplima.plots.application.TipBuilder;
import com.uxplima.plots.application.VoteRewards;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.Estate;
import com.uxplima.plots.application.port.PlotLimits;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.application.port.Shelves;
import com.uxplima.plots.domain.BuildSession;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.network.Change;
import com.uxplima.plots.domain.notice.Announcement;
import com.uxplima.plots.domain.safety.ItemRule;
import com.uxplima.plots.domain.shop.Offer;
import com.uxplima.plots.domain.social.Milestone;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.PlotTerrain;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.uxmlib.bedrock.BedrockDetector;
import com.uxplima.uxmlib.bedrock.BedrockScreen;
import com.uxplima.uxmlib.command.annotation.AnnotatedCommands;
import com.uxplima.uxmlib.command.annotation.CommandMessages;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import com.uxplima.uxmlib.command.annotation.ParamResolvers;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.common.Log;
import com.uxplima.uxmlib.config.ClasspathFiles;
import com.uxplima.uxmlib.config.FeatureFiles;
import com.uxplima.uxmlib.content.ContentHooks;
import com.uxplima.uxmlib.content.Operands;
import com.uxplima.uxmlib.gui.CatalogueWords;
import com.uxplima.uxmlib.gui.Guis;
import com.uxplima.uxmlib.gui.anvil.AnvilInput;
import com.uxplima.uxmlib.gui.input.TextInputInstaller;
import com.uxplima.uxmlib.gui.style.MenuSoundsFile;
import com.uxplima.uxmlib.hologram.HologramManager;
import com.uxplima.uxmlib.hook.PlaceholderApi;
import com.uxplima.uxmlib.hook.economy.EconomyBridge;
import com.uxplima.uxmlib.hook.edit.EditBoundary;
import com.uxplima.uxmlib.hook.edit.EditGuard;
import com.uxplima.uxmlib.hook.placeholder.PlaceholderExpansions;
import com.uxplima.uxmlib.hook.placeholder.PlaceholderRegistry;
import com.uxplima.uxmlib.menu.MenuBasics;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.binding.MenuPlaceholders;
import com.uxplima.uxmlib.menu.providers.IconProviders;
import com.uxplima.uxmlib.menu.render.EditorRenderer;
import com.uxplima.uxmlib.menu.render.ItemRenderer;
import com.uxplima.uxmlib.menu.render.MenuRenderer;
import com.uxplima.uxmlib.menu.runtime.MenuListener;
import com.uxplima.uxmlib.packet.display.HologramPackets;
import com.uxplima.uxmlib.packet.display.PacketHologramClicks;
import com.uxplima.uxmlib.packet.display.ServerHologramPackets;
import com.uxplima.uxmlib.scheduler.PaperScheduler;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.scheduler.TaskHandle;
import com.uxplima.uxmlib.schematic.paper.SchematicPaster;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageCopy;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.text.language.FilePlayerLanguages;
import com.uxplima.uxmlib.text.language.LanguageChoices;
import com.uxplima.uxmlib.text.language.LanguageFiles;
import com.uxplima.uxmlib.text.language.LanguageResolver;
import com.uxplima.uxmlib.text.language.LanguageServices;
import com.uxplima.uxmlib.text.language.Languages;
import com.uxplima.uxmlib.text.message.MessageCatalog;
import com.uxplima.uxmlib.text.message.Messages;
import com.uxplima.uxmlib.text.style.Styler;
import com.uxplima.uxmlib.text.style.Theme;
import com.uxplima.uxmlib.text.style.ThemeFiles;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurateException;

/**
 * The composition root. Every object in the plugin is built here and handed its collaborators through a
 * constructor. Nothing reaches for a singleton, and nothing calls {@code JavaPlugin.getInstance()}, which
 * is what lets every other class be built in a test with a fake.
 *
 * <p>This is the only class that names {@link JavaPlugin}.
 */
final class PluginModule {

    private static final String MESSAGES = "messages";

    /** Where the plot worlds live, one file per world, named after the world. */
    private static final String WORLDS = "worlds";

    /** Where the windows live, one file per window, named after the window. */
    private static final String MENUS = "menus";

    /** How each prompt asks a player to type: an anvil, a chat line, a sign or a dialog. */
    private static final String TEXT_INPUT = "text-input.conf";

    /** Where the lists an operator writes live: the tags, and everything the decoration shop offers. */
    private static final String CATALOGUES = "catalogues";

    /** Where the pictures of a plot live, one folder per plot. */
    private static final String SNAPSHOTS = "snapshots";

    /**
     * Where a winning build is kept, which is deliberately not under {@link #SNAPSHOTS}.
     *
     * <p>A plot's history is deleted by deleting the plot's folder, and that happens on an abandon, a
     * staff delete and a take-back. An archive under that root would go with it, and nothing would say so.
     */
    private static final String ARCHIVE = "archive";

    /** Where the layouts an operator keeps and hands out live. */
    private static final String TEMPLATES = "templates";

    /**
     * How often a viewing plot whose time is up is put back.
     *
     * <p>Half a minute. The hold itself is minutes long, so this only decides how late the ground goes
     * back, and a sweep that reads a map of at most a handful of entries costs nothing.
     */
    private static final Duration VIEWING_SWEEP = Duration.ofSeconds(30);

    /**
     * How often the contest bars are redrawn.
     *
     * <p>A second, because the last minute of a judging phase is the minute people watch. It costs one pass
     * over the contests, the languages online and the roster, all of it off maps.
     */
    private static final Duration BAR_TICK = Duration.ofSeconds(1);

    /**
     * How often everybody's hour, sky, music and air are brought into line with where they are standing.
     *
     * <p>A second. The hour and the sky are sent once and stay, so this is really how often the ambience
     * is redrawn, and particles at a second apart read as a haze rather than as a pulse.
     */
    private static final Duration FEELING_TICK = Duration.ofSeconds(1);

    /**
     * How often the signs are put up, taken down and redrawn.
     *
     * <p>Three seconds. A sign says a rating and a visit count, neither of which moves in less time than
     * that, and the sweep spawns and removes entities, which is the one thing here worth doing rarely.
     */
    private static final Duration SIGN_SWEEP = Duration.ofSeconds(3);

    /**
     * How often the contests are looked at to see whether one has moved on.
     *
     * <p>Half a minute. A phase change is a thing a channel hears about, and being thirty seconds late to
     * a Discord message nobody is waiting for costs nothing at all.
     */
    private static final Duration CONTEST_WATCH = Duration.ofSeconds(30);

    /**
     * How often this server says it is still here and still has its worlds.
     *
     * <p>A minute. It is two writes and a read, and the number that matters is how long a crashed
     * server's worlds keep answering, which is the stale setting and not this.
     */
    private static final Duration HERE_I_AM = Duration.ofMinutes(1);

    /**
     * The folder beside the plugins that our suite keeps its one theme file in. The library asks for the
     * name rather than choosing it, because which plugins form a suite is our convention and not its
     * business.
     */
    private static final String THEME_FOLDER = "uxmTheme";

    /** How often the choices a player made reach the disk. A leave writes nothing on its own. */
    private static final Duration SAVE_PERIOD = Duration.ofMinutes(5);

    private final JavaPlugin plugin;
    private final PluginSettings settings;

    private final PlotWorldFiles worlds;

    /** The designs worlds are drawn with, read once and kept until their file changes. */
    private final DesignFiles designs;

    private com.uxplima.plots.adapter.inbound.@Nullable DesignDesk designDesk;

    private final TagCatalogue tags;

    /** The price list for everything that is not a disc, read from its own file beside the others. */
    private final ShopCatalogue shopPrices;

    /** Everything on offer, read as one list, which is the only thing the till ever asks. */
    private final Shelves shelves;

    private final PersonalityCatalogue feelings;
    private final SignFile signWriting;
    private final ContestFiles contests;
    private final LevelFile levels;

    /** Held so the shutdown can close it. */
    private @Nullable Database database;

    private com.uxplima.uxmlib.storage.sql.@org.jspecify.annotations.Nullable StorageSettings storageOpened;

    /** The one effect runner. Built with the scheduler, because two of its seams need one. */
    private @Nullable Effects effectsHeld;

    /** Held so the doctor can say how many plots are loaded. */
    private @Nullable SqlPlotRepository plots;

    /** Held so the rating rules can read how long somebody has been standing somewhere. */
    private @Nullable SqlRatingRepository ratings;

    private @Nullable PlotPresence presence;

    /** Held so the doctor can say how many visits are loaded, and so the sweep can be stopped. */
    private @Nullable SqlVisitRepository visits;

    /** Held so the doctor can say how many notes are loaded. */
    private @Nullable SqlGuestbookRepository notes;

    /** Held so the doctor can say how many tip totals are loaded. */
    private @Nullable SqlTipRepository tips;

    /** The ways this server can be paid, read from currencies.conf. */
    private @Nullable CurrencyFiles money;

    private @Nullable TaskHandle visitSweep;

    /** The timer that photographs plots somebody has built on. */
    private @Nullable TaskHandle snapshotSweep;

    /** The timer that tells somebody their plots are running out of time. */
    private @Nullable TaskHandle expiryTell;

    /** What the block listener writes into and the sweep above drains. */
    private @Nullable ChangedPlots changedPlots;

    /** Held so the doctor can say how many plots are being counted, and so the sweep can be stopped. */
    private @Nullable RedstoneLimiter redstone;

    /** Built once, because the queue behind it is what makes one job per plot true. */
    private @Nullable NoteFilters noteFilters;

    private @Nullable ReportDesk desk;

    /** The report queue as a window, which is the only way a Bedrock member of staff reaches it. */
    private @Nullable StaffMenu staffWindow;

    /** The marked plots as a window, which is the other half of the same bench. */
    private @Nullable InactiveMenu inactiveWindow;

    /** The staff bench's verbs, held when the admin command is on, which is the only time they exist. */
    private StaffBench.@Nullable Verbs benchVerbs;

    /** The names commands.conf gave every command, held so a line that tells a player what to type says them. */
    private @Nullable ConfiguredCommands named;

    /** Where a player stands, as the commands read it, which the windows' buttons read too. */
    private @Nullable PlotLocations menuLocations;

    /** The branches of {@code /plot}, read once from the command's own annotations. */
    private final com.uxplima.plots.adapter.inbound.command.PlotBranches branches =
            com.uxplima.plots.adapter.inbound.command.PlotBranches.read();

    /** The one draw that sends a player to a build they have not seen, shared by the command and the gallery. */
    private @Nullable RandomVisit randomVisit;

    /** A plot's members and bans as a window, reached from the panel and from /plot members. */
    private @Nullable MembersMenu membersWindow;

    /** The open building sessions as a window, which requirement 46 says a player joins from. */
    private @Nullable SessionsMenu sessionsWindow;

    /** A plot's level ladder, held so {@code /plot level} can open it. */
    private @Nullable LevelMenu levelWindow;
    /** The plots for sale and to rent, held so {@code /plot market} can open it. */
    private @Nullable MarketMenu marketWindow;

    /** Selling and letting, held so the market window does it the way the commands do. */
    private @Nullable PlotSales sales;

    private @Nullable PlotRents rents;

    /** Releasing a marked plot, built long after the windows are and handed over once it exists. */
    private @Nullable PlotRelease releasing;

    private @Nullable PlotOperations operations;

    /**
     * Told when a job is held for the server.
     *
     * <p>Late bound on purpose. The queue is built the first time anything asks for an operation, which is
     * before the stores that say who owns a plot exist. A held job with nobody to tell says nothing, which
     * is the right answer during start up: nobody is standing on a plot yet.
     */
    private @Nullable WorkNotices workNotices;

    /** The wall marker, built with the commands and used again by the sweep that takes plots back. */
    private @Nullable ClaimedWalls claimedWalls;

    /** Held so the doctor can say how many plots are being worked on. */
    private @Nullable PlotWorkQueue workQueue;

    /** Held so a quit can forget what somebody was about to confirm. */
    private final Confirmations confirmations = new Confirmations();

    /** Held so the panel's buttons reach the same objects the command does. */
    private @Nullable PlotSnapshots snapshots;

    private @Nullable OwnerGate ownerGate;

    /**
     * The four the windows share with the commands, held because the commands are wired first.
     *
     * <p>One of each, not two. A second way to reach a plot, a second reading of the cards or a second set
     * of scores would each be a second answer to a question that has one, and the copy that drifts is the
     * one nobody reads.
     */
    private @Nullable PlotTravel travel;

    private @Nullable PlotCardSource cards;

    /** The gallery's two rows, and the store behind them. */
    private @Nullable SqlFeaturedRepository featuredStore;

    private @Nullable FeaturePlots featuring;

    private @Nullable PlotShowcase showcase;

    private @Nullable BrowsePlots browse;

    /** What this plugin can say about a plot, which the windows write and the placeholders answer. */
    private @Nullable PlotWords vocabulary;

    /** How the expansion is taken down again, held so a reload does not leave two of them. */
    private @Nullable Runnable unpublish;

    /** The open building sessions, held so the commands and the sweep reach the same ones. */
    private @Nullable BuildSessions sessions;

    /** Held so the doctor can say how many contest entries are loaded. */
    private @Nullable SqlContestEntryRepository entries;

    /** Whether a plot may not be touched because it is being judged. */
    private @Nullable ContestFreeze freeze;

    /** How far a plot has climbed, which the panel, the placeholders and the limits all read. */
    private @Nullable PlotLevels levelling;

    /** Which plots belong to somebody who has stopped coming, which staff read and the release sweeps. */
    private @Nullable InactivePlots inactive;

    /** The report queue, held so the staff bench and the player command reach the same one. */
    private @Nullable Reports reporting;

    /** The boards, built on a timer and read from a snapshot by every placeholder. */
    private @Nullable Leaderboards boards;

    /** Who is talking to the plot they are standing in, held so the command and the listener agree. */
    private @Nullable PlotChat chat;

    /** The timer that builds them, which is the only thing that changes what one says. */
    private @Nullable TaskHandle boardRefresh;

    /** Held so the doctor can say how many reports are waiting. */
    private @Nullable SqlReportRepository reportsHeld;

    /** Who is listening to whom, held so the commands, the notices and the doctor reach one store. */
    private @Nullable SqlFollowRepository followsHeld;

    /** The notices, held so the settlement, the publish verb and the level watch all speak through one. */
    private @Nullable FollowNotices notices;

    /** Who is listening to whom, as the commands ask it. */
    private @Nullable Following following;

    /** What each player owns, held so the doctor can count it and every gate can ask it. */
    private @Nullable SqlUnlockRepository unlocks;

    /** Which plots are on the market, held so the doctor can count them. */
    private @Nullable SqlSaleRepository saleRows;

    /** Where the estate's worlds are, held so a visit can cross and the doctor can count them. */
    private @Nullable SqlAcrossServers whereEverythingIs;

    /** The estate over a table, when that is how this server talks, for the doctor to read. */
    private @Nullable TableEstate estateTable;

    /** How somebody reaches a plot that is not on this server. */
    private @Nullable CrossServerVisits across;

    /** The timer that says this server is still here and still has its worlds. */
    private @Nullable TaskHandle hereIAm;

    /** The other servers, held so the doctor can name the transport and say whether the wire is up. */
    private @Nullable Estate estate;

    /** The timer that reads the change table, when the transport is the database. */
    private @Nullable TaskHandle estatePoll;

    /** Where a Discord channel is told things, held so the doctor can say how many are wired up. */
    private @Nullable Announcements announcements;

    /** How each prompt asks, from text-input.conf, held so a reload reads the file again. */
    private com.uxplima.uxmlib.gui.input.@Nullable InputSettings typingSettings;

    /** The watch that notices a contest has moved on, and the timer that runs it. */
    private @Nullable ContestWatch contestWatch;

    private @Nullable TaskHandle contestWatchTick;

    /** How many extra plots each player has paid for, which the limit adds on top of their node. */
    private @Nullable SqlSlotRepository slots;

    /** The contest prizes waiting for a winner who was away, built with the stores. */
    private com.uxplima.plots.application.port.@Nullable OwedRewards owedRewards;

    /** Which plots are held as one, held so the doctor can count them and every read can resolve them. */
    private @Nullable SqlMergeRepository merges;

    /**
     * The plot store with merges resolved in front of it, which is what everything above the store reads.
     *
     * <p>Held rather than rebuilt, because two of these would be two answers to what a merged plot is.
     */
    private @Nullable PlotRepository resolvedPlots;

    /** Which plots are up to rent and who is renting them, held so the doctor can count them. */
    private @Nullable SqlRentRepository rentRows;

    /** Whether somebody's time on a plot has run out, asked on every block event. */
    private @Nullable RentPlot renting;

    /** The three ways of being allowed to use something, held so the commands and the gates agree. */
    private @Nullable WhatTheyOwn owning;

    /** Every build that ever won something, held so the doctor and the hall of fame reach one archive. */
    private @Nullable SqlArchiveRepository archive;

    /** The timer that looks at the plots of followed builders to see whether one has levelled up. */
    private @Nullable TaskHandle followWatch;

    /** The timer that takes back what the operator asked to have taken back. */
    private @Nullable TaskHandle releaseSweep;

    /** When each player was last on any server of the network. */
    private @Nullable SqlLastSeen seenAnywhere;

    /** Reads the other servers' joins and quits again. */
    private @Nullable TaskHandle lastSeenRefresh;

    /** Held so the doctor can say how many contest votes are loaded. */
    private @Nullable SqlContestVoteRepository votes;

    /** Held so the doctor can say how many contest places are loaded. */
    private @Nullable SqlContestResultRepository results;

    /** The contest archive, held so the freeze can ask which builds it is photographing. */
    private @Nullable ContestArchive contestArchive;

    /** The timer that notices a contest is over and pays its ladder. */
    private @Nullable TaskHandle settleSweep;

    /** The timer that tells the people whose session has run out. */
    private @Nullable TaskHandle sessionSweep;

    private @Nullable GalleryMenu gallery;

    private @Nullable HallOfFameMenu hall;

    private @Nullable ShopMenu shopWindow;

    /** The board window, the third place a board reaches. */
    private @Nullable BoardMenu boardWindow;

    /** The in game contest editor, held so the command that opens it can reach it once it exists. */
    private @Nullable ContestEditor contestEditor;

    /** The in game world editor, held for the same reason. */
    private @Nullable WorldEditor worldEditor;

    /** What a world does to somebody's game mode, held so the doctor can say which worlds have an opinion. */
    private @Nullable GameModes gameModes;

    /** The boundary over whatever world editor is installed, held so the shutdown can take it off again. */
    private @Nullable EditGuard editGuard;

    /** The plots named to FastAsyncWorldEdit as the regions its players may edit, when it is running. */
    private @Nullable AutoCloseable faweRegions;

    /** Generating the worlds ahead of their players, held so the shutdown can write down where it got to. */
    private @Nullable GenerateAhead ahead;

    private @Nullable TaskHandle aheadTick;

    /**
     * How often a batch of chunks is asked for.
     *
     * <p>Not a setting. How fast a world generates is chunks-per-batch, which the operator writes; this
     * only decides how finely the work is chopped up, and a second is fine enough for a job that runs for
     * hours and coarse enough not to be a timer nobody notices.
     */
    private static final Duration AHEAD_TICK = Duration.ofSeconds(1L);

    /** The anvil the text prompts borrow, and what takes the input seam's listeners back down. */
    private @Nullable AnvilInput anvil;

    private @Nullable Runnable closeTextInput;

    /** The ground set aside for looking at a kept build, held so the doctor can say how much is usable. */
    private @Nullable ViewingPlots viewingPlots;

    /** The timer that puts a viewing plot back when the time is up. */
    private @Nullable TaskHandle viewingSweep;

    /** The signs over the plots people are near, held so shutdown can take every one of them down. */
    private @Nullable PlotSigns signs;

    /** The timer that puts them up and takes them down. */
    private @Nullable TaskHandle signSweep;

    /** What every plot sounds and looks like, held so shutdown can put everybody's hour and sky back. */
    private @Nullable PlotFeeling feeling;

    /** The timer that keeps it in step with where people are standing. */
    private @Nullable TaskHandle feelingTick;

    /** The bars that count a contest's phase down, held so shutdown can take them off every screen. */
    private @Nullable ContestBossBar bossBars;

    /** The timer that redraws them. */
    private @Nullable TaskHandle barTick;

    private @Nullable Guestbook guestbook;

    private @Nullable GuestbookMenu book;

    /** The card a contest entry is scored on, held so the vote tour can put one in front of somebody. */
    private @Nullable ScorecardMenu scorecard;

    /** Every contest as a window, held so the command with no argument can open it. */
    private @Nullable ContestMenu contestWindow;

    /** The menu engine and what it drew, held so the shutdown can take them down again. */
    private @Nullable Menus menus;

    /** What the shipped and written windows name that nothing answers, which the enable test reads. */
    private List<String> unanswered = List.of();

    /** The buttons a page turn of their own window would write over, which the enable test reads. */
    private List<String> buriedByAPage = List.of();

    private @Nullable MenuListener menuClicks;

    private @Nullable Windows windows;

    private @Nullable PlotPanel panel;

    private @Nullable TaskHandle redstoneSweep;

    /** How often the idle redstone counters are dropped. */
    private static final Duration IDLE_SWEEP = Duration.ofMinutes(5L);

    /**
     * How often the sessions that have run out are swept up.
     *
     * <p>Not a setting. It decides how soon somebody is told their session ended and nothing else: the
     * rights themselves are gone the moment the clock passes, whether or not this has been round.
     */
    private static final Duration SESSION_SWEEP = Duration.ofSeconds(20L);

    /**
     * How often the contests are looked at to see whether one is over.
     *
     * <p>Not a setting. A contest ends at a time the operator wrote, and this decides how soon after it
     * the result is announced. A minute is close enough for something that runs for days.
     */
    private static final Duration SETTLE_SWEEP = Duration.ofMinutes(1L);

    /**
     * How often the plots of owners who have stopped coming are looked at.
     *
     * <p>Not a setting, and long on purpose. Nothing here is urgent: a plot whose owner has been away for
     * three months can wait another hour, and a server that expires nothing does one map walk and stops.
     */
    private static final Duration RELEASE_SWEEP = Duration.ofHours(1L);

    /** How often the network's last-seen table is read again. An absence is counted in days. */
    private static final Duration LAST_SEEN_REFRESH = Duration.ofMinutes(1L);

    private @Nullable Styler styler;

    private @Nullable Messages messages;

    /** The lanes, held so a seam built with the commands can hop off the one it is called on. */
    private @Nullable Scheduler lanes;

    /** What each plot has won, held so the doctor can say how many have won anything. */
    private @Nullable PlotHonours honours;

    /** The boards standing in the world, and the file that says where they are. */
    private @Nullable BoardPosts boardPosts;

    private @Nullable BoardSigns boardSigns;

    private @Nullable TaskHandle boardSignTick;

    /**
     * How often a planted board is redrawn.
     *
     * <p>Not a setting. What a board says changes when the board is rebuilt, which is the operator's own
     * refresh, and this only decides how soon a redraw follows it.
     */
    private static final Duration BOARD_SIGN_TICK = Duration.ofSeconds(10L);

    /**
     * How far apart the lines of a planted board are, in blocks.
     *
     * <p>Not a setting on the command. It is written into the file the command creates, which is where an
     * operator changes it, and a command with eight arguments is a command nobody types twice.
     */
    private static final double BOARD_LINE_HEIGHT = 0.28d;

    /**
     * How far above the planter's feet a new board's lowest line hangs. A post's height is its top line and the
     * rest hang below it, so a board written at the feet stood in the ground under the planter and nobody saw it.
     */
    private static final double BOARD_LOWEST_LINE = 1.0d;

    // The files that were found the last time they were read. A reload reads them again, so a language file
    // written while the server runs becomes a choice without a restart.
    private volatile Languages languages;

    private @Nullable FilePlayerLanguages store;

    private @Nullable TaskHandle saveTask;

    PluginModule(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        Path dataFolder = plugin.getDataFolder().toPath();
        extractDefaults(dataFolder);
        this.settings = new PluginSettings(dataFolder.resolve("config.conf"));
        this.languages = readLanguages();
        // The ground has the last word on a world's shape. The record lives in the world's own folder, so
        // it travels with the world: a database row would be right on this server and wrong the moment
        // anybody copied a world to another one.
        this.designs = new DesignFiles(dataFolder.resolve(DesignFiles.FOLDER));
        this.worlds = new PlotWorldFiles(
                dataFolder.resolve(WORLDS),
                this::sayOnce,
                new WorldShapes(WorldFolders.forServer(plugin.getServer()), this::sayOnce)::settle,
                name -> designs.load(name).design());
        this.tags = new TagCatalogue(dataFolder.resolve(CATALOGUES).resolve("tags.conf"), this::sayOnce);
        this.shopPrices = new ShopCatalogue(dataFolder, this::sayOnce);
        this.feelings = new PersonalityCatalogue(dataFolder, this::sayOnce);
        // The discs first, so a kind both files name is the one that also says what the thing is.
        this.shelves = new AllShelves(List.of(new PersonalityShelves(feelings), shopPrices));
        this.signWriting = new SignFile(dataFolder.resolve(SignFile.FILE), this::sayOnce);
        // The economy is resolved once, here, and a server with none gets a bridge that says so rather
        // than a null anybody has to check. Whether a currency can be used is the currency's own answer.
        this.levels = new LevelFile(dataFolder.resolve(LevelFile.FILE), this::sayOnce);
        this.contests = new ContestFiles(
                dataFolder.resolve(ContestFiles.FOLDER), java.time.ZoneId.systemDefault(), this::sayOnce);
        this.money = new CurrencyFiles(
                dataFolder.resolve(CurrencyFiles.FILE),
                plugin.getServer(),
                EconomyBridge.orDummy(),
                this::resolvePlaceholder,
                line -> plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), line),
                this::sayOnce);
    }

    /**
     * What a placeholder answers for one player, or the text as written when nothing answers it.
     *
     * <p>Only a currency the operator described by hand ever asks this, and it asks on the async lane. The
     * expansion behind it is somebody else's code, so the player has to be online for it to have anything
     * to read: an absent player reads as the text itself, which parses as no balance and refuses the
     * payment rather than inventing one.
     */
    private String resolvePlaceholder(java.util.UUID player, String placeholder) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online == null ? placeholder : PlaceholderApi.apply(online, placeholder);
    }

    /**
     * Say what an operator has to hear once, at the moment it is found.
     *
     * <p>A world file that is wrong costs that world and nothing else, and the reason has to reach the
     * console rather than a thrown exception, because a server has to start on the morning somebody edits
     * one.
     */
    private void sayOnce(String problem) {
        plugin.getSLF4JLogger().warn(problem);
    }

    /**
     * The note a plot's owner pinned, read off the guestbook's own memory.
     *
     * <p>The guestbook store is built after the vocabulary, so it is read when a word is asked for rather
     * than when the vocabulary is made. Until it exists no plot has a pinned note, which is true: nothing
     * has been read yet.
     */
    private Optional<PlotWords.Pinned> pinnedNoteOf(PlotId plot, Function<UUID, String> names) {
        SqlGuestbookRepository held = notes;
        if (held == null) {
            return Optional.empty();
        }
        return held.of(plot).stream()
                .filter(GuestbookNote::pinned)
                .findFirst()
                .map(note -> new PlotWords.Pinned(note.text().value(), names.apply(note.author())));
    }

    /**
     * The one way this plugin asks somebody to type a line.
     *
     * <p>Built once: the editors ask through it, and so does the window engine for a search button. The seam reads
     * {@code text-input.conf} for whether a prompt is an anvil, a chat line or a sign, so the operator
     * decides that and not us, and a Bedrock player gets a native form instead of any of the three
     * without anything here asking which they are.
     *
     * <p>Its two listeners come down in {@link #shutdown}. A reload that left them would handle every
     * chat line twice.
     */
    private com.uxplima.uxmlib.gui.input.TextInput textInput(CatalogueWords words, Scheduler scheduler) {
        AnvilInput anvils = new AnvilInput(plugin);
        anvils.install();
        this.anvil = anvils;
        TextInputInstaller.Installed installed = TextInputInstaller.install(
                plugin,
                plugin.getDataFolder().toPath(),
                anvils,
                words,
                scheduler,
                Log.of(plugin.getLogger()),
                BedrockDetector.forServer(plugin.getServer()),
                BedrockScreen.forServer(plugin.getServer()));
        this.closeTextInput = installed.uninstall();
        this.typingSettings = installed.settings();
        return installed.textInput();
    }

    /**
     * The player command, with its eight verbs.
     *
     * <p>Built here rather than inline so the registration stays one line: a constructor call with eleven
     * arguments inside an if inside a method is a place where the wrong order goes unnoticed.
     */
    private PlotCommand plotCommand(
            Scheduler scheduler,
            Messages messages,
            LanguageChoices choices,
            PlotRepository repository,
            PlotLimits limits,
            PlayerDirectory directory,
            PlotLocations locations) {
        PlotReplies replies = new PlotReplies(
                messages,
                directory,
                this::levelUnlocksTheFlag,
                this::redstonePaused,
                plugin.getSLF4JLogger(),
                this::plotLine);
        // One of these, shared by the sell verb, the market list and the buy verb. Two would be two
        // answers to what a plot is up for.
        SellPlot selling = new SellPlot(
                repository,
                Objects.requireNonNull(saleRows, "the market is built with the stores"),
                limits,
                Clock.systemUTC(),
                this::breakUpTheGroup);
        PlotTeleports teleports = new PlotTeleports(plugin.getServer());
        ClaimPlot claim = new ClaimPlot(worlds, repository, limits, Clock.systemUTC());
        FindFreePlot free = new FindFreePlot(repository);
        RequireOwner owner = new RequireOwner(repository);
        PlotOperations built = operations(scheduler);
        ClaimedWalls wallMarks = new ClaimedWalls(worlds, built, plugin.getSLF4JLogger());
        this.claimedWalls = wallMarks;
        PlotSnapshots snapshots = new PlotSnapshots(
                built,
                new SnapshotFiles(plugin.getDataFolder().toPath().resolve(SNAPSHOTS)),
                scheduler,
                messages,
                () -> settings.current().snapshots(),
                Clock.systemUTC(),
                plugin.getSLF4JLogger(),
                this::squaresOf,
                this::buildOf);
        this.snapshots = snapshots;
        OwnerGate gate = new OwnerGate(
                messages, owner, built, worlds, Objects.requireNonNull(freeze, "the freeze is built with the stores"));
        this.ownerGate = gate;
        PlotScores scores = new PlotScores(
                Objects.requireNonNull(ratings, "ratings"),
                () -> settings.current().rating(),
                Clock.systemUTC(),
                Objects.requireNonNull(visits, "visits"));
        AbandonPlot giveBack = new AbandonPlot(
                repository,
                Objects.requireNonNull(ratings, "ratings"),
                Objects.requireNonNull(visits, "visits"),
                Objects.requireNonNull(notes, "notes"),
                Objects.requireNonNull(tips, "tips"),
                Objects.requireNonNull(reportsHeld, "reports"),
                Objects.requireNonNull(saleRows, "sales"),
                Objects.requireNonNull(rentRows, "rents"),
                this::breakUpTheGroup);
        // What each plot has won, walked once. Everything that wants an honour reads a map: the archive
        // is every build every contest ever kept, and a hologram line asking it a question would walk the
        // whole of that for every plot near every player.
        PlotHonours honoured = new PlotHonours(
                () -> Objects.requireNonNull(archive, "the archive is built with the stores")
                        .all(),
                () -> settings.current().boards().honourPoints(),
                plot -> repository.find(plot).map(com.uxplima.plots.domain.Plot::owner));
        this.honours = honoured;
        // The one cache in this plugin, and the only thing that changes what it says is its own timer. A
        // board is read several times a second per player by a scoreboard, so it cannot be sorted there.
        // The cards first: the boards read them, and they used to be built after the boards asked for them,
        // which on a real server was a null and a plugin that did not enable.
        PlotCardSource cardSource = holding(new PlotCardSource(
                repository,
                scores,
                Objects.requireNonNull(visits, "visits"),
                Objects.requireNonNull(tips, "tips"),
                directory::of));
        Leaderboards walls = new Leaderboards(
                cardSource,
                Objects.requireNonNull(levelling, "the level ladder is built with the stores"),
                () -> new Leaderboards.Rules(
                        settings.current().boards().size(),
                        com.uxplima.plots.domain.CurrencyId.parse(
                                        settings.current().boards().tipsCurrency())
                                .orElse(new com.uxplima.plots.domain.CurrencyId("none")),
                        settings.current().rating().confidenceVotes(),
                        settings.current().rating().confidenceAverage(),
                        settings.current().boards().honourPoints()),
                honoured);
        this.boards = walls;
        Duration boardRefresh = settings.current().boards().refreshEvery();
        this.boardRefresh = scheduler.asyncTimer(boardRefresh, boardRefresh, handle -> {
            // The honours first: the boards read them, so building them in the other order would put a
            // board one refresh behind the words drawn beside it.
            honoured.rebuild();
            walls.rebuild();
        });
        // No board message goes out, on purpose. Every server rebuilds its own boards on its own timer,
        // and what they are built from is refreshed by the plot and vote messages, so telling the estate
        // would be every server telling every other to do what it was already about to do.
        this.vocabulary = new PlotWords(
                cardSource,
                repository,
                Objects.requireNonNull(levelling, "the level ladder is built with the stores"),
                honoured,
                plot -> pinnedNoteOf(plot, directory::of),
                Clock.systemUTC());
        PriceOfNextPlot pricing = new PriceOfNextPlot(repository, worlds, Objects.requireNonNull(money, "money"));
        // One of these, shared by the typed claim, the auto claim and the abandon. Two would be two places
        // for the money to move in a different order from the claim being written.
        PlotTemplates layouts = new PlotTemplates(
                new TemplateFiles(plugin.getDataFolder().toPath().resolve(TEMPLATES)),
                snapshots,
                built,
                messages,
                scheduler,
                Clock.systemUTC(),
                plugin.getSLF4JLogger());
        PlotPurchases purchases = new PlotPurchases(
                claim,
                giveBack,
                pricing,
                new Payments(scheduler),
                replies,
                messages,
                plot -> {
                    worlds.find(plot.world()).ifPresent(world -> layouts.startOff(plot, world));
                    tellTheEstate(Change.PLOT, plot.toString());
                    Announcements said = announcements;
                    if (said != null) {
                        said.say(
                                Announcement.PLOT_CLAIMED,
                                java.util.Map.of(
                                        "plot", plot.toString(),
                                        "player", directory.of(claimedBy(plot, repository))));
                    }
                },
                wallMarks,
                (plot, written, failed) -> worlds.find(plot.world())
                        .ifPresentOrElse(world -> snapshots.takeQuietly(plot, world, written, failed), failed),
                plugin.getSLF4JLogger());
        // Held, because the market window sells and lets through the same two the commands do.
        PlotSales sales = new PlotSales(
                selling,
                Objects.requireNonNull(money, "money"),
                directory,
                messages,
                plugin.getServer(),
                scheduler,
                words -> {
                    tellTheEstate(Change.PLOT, words.getOrDefault("plot", ""));
                    announce(Announcement.PLOT_SOLD, words);
                },
                plugin.getSLF4JLogger());
        PlotRents rents = new PlotRents(
                Objects.requireNonNull(renting, "renting is built with the stores"),
                Objects.requireNonNull(money, "money"),
                messages,
                plugin.getServer(),
                scheduler,
                this::plotTitle,
                plugin.getSLF4JLogger());
        this.sales = sales;
        this.rents = rents;
        return new PlotCommand(
                messages,
                choices,
                settings,
                scheduler,
                new PlotCommand.Verbs(
                        claim,
                        giveBack,
                        free,
                        new GrantTrust(repository),
                        new RevokeTrust(repository),
                        new BanFromPlot(repository, who -> holds(who, PlotAccess.BYPASS), this::putOut),
                        new LiftBan(repository),
                        new RenamePlot(repository),
                        new SetFlag(repository, worlds, this::levelUnlocksTheFlag),
                        owner,
                        new RatePlot(
                                repository,
                                Objects.requireNonNull(ratings, "ratings"),
                                (player, plot) -> Objects.requireNonNull(presence, "presence")
                                        .secondsIn(player, plot),
                                Clock.systemUTC()),
                        new SetListing(repository),
                        holding(new BrowsePlots(Objects.requireNonNull(cards, "cards"))),
                        pricing,
                        Objects.requireNonNull(levelling, "the level ladder is built with the stores"),
                        // What the ladder has actually given them, worked out the same way the plot limit
                        // works it out, so the line a player reads and the number they are held to agree.
                        player -> earnedPlotsBy(
                                player,
                                repository,
                                Objects.requireNonNull(levelling, "the level ladder is built with the stores")),
                        holding(new Reports(
                                repository,
                                Objects.requireNonNull(reportsHeld, "reports"),
                                () -> settings.current().reports(),
                                Clock.systemUTC())),
                        Objects.requireNonNull(boards, "the boards are built with the stores"),
                        holding(new Guestbook(
                                repository,
                                Objects.requireNonNull(notes, "notes"),
                                () -> settings.current().guestbook(),
                                noteFilters()::current,
                                Clock.systemUTC())),
                        new TipBuilder(
                                repository,
                                Objects.requireNonNull(tips, "tips"),
                                Objects.requireNonNull(money, "money"),
                                () -> settings.current().tips(),
                                new com.uxplima.plots.adapter.inbound.PaymentWallets(
                                        new com.uxplima.plots.adapter.inbound.Payments(scheduler), plugin.getServer())),
                        Objects.requireNonNull(sessions, "sessions"),
                        Objects.requireNonNull(following, "following is built with the stores"),
                        new SetPersonality(repository, this::mayUse),
                        selling),
                new PlotCommand.Wiring(
                        locations,
                        repository,
                        replies,
                        directory,
                        worlds,
                        built,
                        confirmations,
                        snapshots,
                        holding(new PlotTravel(
                                messages,
                                scheduler,
                                repository,
                                worlds,
                                teleports,
                                settings,
                                free,
                                purchases,
                                replies,
                                () -> Objects.requireNonNull(across, "the estate is built with the stores"))),
                        gate,
                        purchases,
                        this::openPanel,
                        this::openGallery,
                        this::openBook,
                        scores,
                        tags,
                        Objects.requireNonNull(visits, "visits"),
                        Objects.requireNonNull(tips, "tips"),
                        Objects.requireNonNull(chat, "the channel is built with the listeners"),
                        Objects.requireNonNull(notices, "the notices are built with the stores"),
                        feelings,
                        new PlotOutline(
                                worlds, scheduler, () -> settings.current().outline(), this::squaresOf),
                        new Shop(
                                shelves(),
                                Objects.requireNonNull(owning, "the shop is built with the stores"),
                                Objects.requireNonNull(money, "money"),
                                messages,
                                scheduler,
                                plugin.getSLF4JLogger()),
                        this::openShop,
                        Objects.requireNonNull(owning, "the shop is built with the stores"),
                        sales,
                        rents,
                        new PlotMerges(
                                new MergePlots(
                                        repository,
                                        Objects.requireNonNull(merges, "the merges are built with the stores")),
                                built,
                                worlds,
                                messages,
                                player -> settings.current().mergeFloor()
                                        + earnedMergesBy(
                                                player,
                                                repository,
                                                Objects.requireNonNull(
                                                        levelling, "the level ladder is built with the stores")),
                                Objects.requireNonNull(freeze, "the freeze is built with the stores")::isFrozen),
                        layouts,
                        new com.uxplima.plots.adapter.inbound.PlotSurfaces(
                                built,
                                snapshots::takeQuietly,
                                Objects.requireNonNull(owning, "the shop is built with the stores"),
                                messages,
                                scheduler,
                                this::squaresOf),
                        new com.uxplima.plots.adapter.inbound.PlotBiomes(
                                built,
                                Objects.requireNonNull(owning, "the shop is built with the stores"),
                                messages,
                                scheduler,
                                this::squaresOf),
                        new PlotSlots(
                                new BuyASlot(
                                        Objects.requireNonNull(slots, "the slots are built with the stores"),
                                        () -> settings.current().slots()),
                                repository,
                                limits,
                                Objects.requireNonNull(money, "money"),
                                messages,
                                scheduler,
                                plugin.getSLF4JLogger()),
                        holding(new PlotShowcase(
                                Objects.requireNonNull(featuring, "the gallery rows are built with the stores"),
                                locations,
                                repository,
                                Objects.requireNonNull(money, "money"),
                                () -> settings.current().featured(),
                                messages,
                                scheduler,
                                plugin.getSLF4JLogger())),
                        new com.uxplima.plots.adapter.inbound.PlotsByName(repository, messages),
                        this::openBoards,
                        this::openSessions,
                        this::openLevel,
                        this::openMarket,
                        this::openMembers,
                        words -> announce(Announcement.REPORT_FILED, words),
                        holding(new RandomVisit(
                                () -> Objects.requireNonNull(browse, "the gallery reader is built with the commands"),
                                () -> settings.current().rating(),
                                repository,
                                Objects.requireNonNull(visits, "visits"),
                                directory::of,
                                // The draw is the only place this plugin wants a random number, and the thread
                                // local generator is the one that costs nothing when several regions ask at once.
                                () -> ThreadLocalRandom.current().nextDouble(),
                                () -> Objects.requireNonNull(travel, "travel is built with the commands"),
                                messages,
                                scheduler)),
                        this::openHub));
    }

    /** Run {@code forget} for every player who leaves, so what a window kept for them goes with them. */
    private void whenTheyLeave(java.util.function.Consumer<java.util.UUID> forget) {
        plugin.getServer()
                .getPluginManager()
                .registerEvent(
                        org.bukkit.event.player.PlayerQuitEvent.class,
                        new org.bukkit.event.Listener() {},
                        org.bukkit.event.EventPriority.MONITOR,
                        (listener, event) -> {
                            if (event instanceof org.bukkit.event.player.PlayerQuitEvent quit) {
                                forget.accept(quit.getPlayer().getUniqueId());
                            }
                        },
                        plugin);
    }

    /**
     * Show the plots window, once the windows exist: what {@code /plot} opens off a plot.
     *
     * <p>Nothing happens before they do, for the same reason as {@link #openPanel}.
     */
    private void openHub(org.bukkit.entity.Player player) {
        Windows open = windows;
        if (open != null) {
            open.open(player, HUB, null);
        }
    }

    /**
     * Show the panel, once the windows exist.
     *
     * <p>Nothing happens before they do, which is the window between a command being registered and the
     * menus being installed. Nobody can type a command in it.
     */
    private void openPanel(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        PlotPanel open = panel;
        if (open != null) {
            open.open(player, plot);
        }
    }

    /**
     * The menu engine, the windows and the panel.
     *
     * <p>The two {@code forServer} calls are not guarded, and that is the point of them: the factory owns
     * the guard, so a server with Floodgate draws a native form and a server without one draws a chest, and
     * nothing in this plugin ever asks which. That is how a plugin of ours gains Bedrock.
     *
     * <p>Built after the commands, because the panel's buttons reach the same gate and the same snapshot
     * runner the commands do, and those are made while the commands are wired.
     */
    private void installMenus(
            Scheduler scheduler, Messages messages, PlotRepository repository, PlayerDirectory directory) {
        Guis.install(plugin, scheduler);
        MenuBindings bindings = new MenuBindings();
        // One resolver for every window of this plugin, the file drawn ones and the editor alike. Two
        // would be two answers to the same key, and the one nobody reads is the one that drifts.
        CatalogueWords words = new CatalogueWords(messages, styler());
        MenuRenderer renderer = new MenuRenderer(
                new ItemRenderer(words, () -> styler().theme(), bindings.placeholders(), IconProviders.defaults()),
                bindings.conditions());
        // The editor renderer is what draws the world and contest editors. It was null, so both commands threw
        // "wired without editor support" on a real server, and no test opened an editor through this engine.
        EditorRenderer editors = new EditorRenderer(words, () -> styler().theme());
        Menus engine = Menus.builder(renderer, scheduler, bindings.lists())
                .editorRenderer(editors)
                .openRegistries(bindings.actions(), bindings.conditions())
                .bedrock(BedrockDetector.forServer(plugin.getServer()), BedrockScreen.forServer(plugin.getServer()))
                .pagedLists(bindings.pagedLists())
                .build();
        this.menus = engine;
        MenuBasics.register(bindings, engine);
        // Whether the viewer holds a node, written plots:holds:<node>. A button that opens another window has
        // to ask what that window's command asks, or a member of staff with one node walks into a list the
        // server never gave them. Named in this plugin's own space rather than as the library's perm, which
        // the library's loader names and nothing registers.
        bindings.condition(
                HOLDS, (context, arguments) -> context.viewer().hasPermission(arguments.getOrDefault("value", "")));
        MenuPlaceholders.registerPaging(bindings.placeholders());
        // One prompt for both editors and for every search button. Each build installs an anvil listener and a chat
        // listener and keeps one handle to take them down, so a second build would leave the first pair running.
        com.uxplima.uxmlib.gui.input.TextInput typing = textInput(words, scheduler);
        // The long form. The short one hands the listener no paged lists and no prompt, so every sort, filter and tab
        // of a paged window, and every search, was a click that did nothing: the shop's shelf tabs and the hall's
        // order among them, on a real server, while every test that handed an action a mocked control passed.
        MenuSoundsFile menuSounds =
                MenuSoundsFile.read(plugin.getDataFolder().toPath().resolve("config.conf"), "menu.sounds");
        settings.afterReload(menuSounds::reload);
        MenuListener clicks = MenuListener.builder(
                        renderer, bindings.actions(), bindings.conditions(), scheduler, plugin)
                .editorRenderer(editors)
                .pagedLists(bindings.pagedLists())
                .textPrompt(typing::promptResolved)
                .feedback(menuSounds)
                // A file's confirm: step opens the engine's own yes and no window. Without the opener it ran the
                // no branch, so a destructive button written that way did nothing at all.
                .confirmOpener(engine.confirmOpener())
                .build();
        clicks.install();
        this.menuClicks = clicks;

        Windows open = new Windows(engine, messages, plugin.getDataFolder().toPath(), Log.of(plugin.getLogger()));
        this.windows = open;
        // The way back, for every window: a back button steps to the window its viewer came from, plot and all,
        // and is drawn only when there is one.
        bindings.action("plots:back", context -> open.back(context.viewer()));
        // A file's open:<menu> goes through the same door, so the window it opens has its way back too.
        bindings.action(
                "open", context -> open.open(context.viewer(), context.arg().strip(), null));
        bindings.condition("plots:has-back", (context, arguments) -> open.hasBack(context.viewer()));
        whenTheyLeave(open::forget);
        OwnerGate gate = Objects.requireNonNull(ownerGate, "the owner gate is built while the commands are");
        PlotSnapshots taking = Objects.requireNonNull(snapshots, "the snapshot runner is built with the commands");
        // Every word a tile writes is answered once for every window of this plugin, so the panel and a
        // gallery row cannot mean two different things by plot_owner.
        new PlotTokens(Objects.requireNonNull(vocabulary, "the vocabulary is built while the commands are"))
                .register(bindings);
        this.panel = new PlotPanel(
                bindings,
                open,
                repository,
                worlds,
                new PlotPanel.Buttons(
                        gate,
                        taking,
                        confirmations,
                        new PlotReplies(
                                messages,
                                directory,
                                this::levelUnlocksTheFlag,
                                this::redstonePaused,
                                plugin.getSLF4JLogger(),
                                this::plotLine),
                        messages,
                        scheduler),
                this::levelUnlocksTheFlag);
        new com.uxplima.plots.adapter.inbound.gui.PicturesMenu(bindings, open, gate, taking, messages, scheduler);
        com.uxplima.plots.adapter.inbound.gui.MenuVerbs verbs = new com.uxplima.plots.adapter.inbound.gui.MenuVerbs(
                bindings,
                open,
                Objects.requireNonNull(menuLocations, "the locations are built with the commands"),
                new com.uxplima.plots.adapter.inbound.gui.MenuVerbs.Commands() {
                    @Override
                    public Optional<String> line(String branch) {
                        return branchLine(branch);
                    }

                    @Override
                    public boolean may(org.bukkit.entity.Player player, String branch) {
                        return branches.find(branch)
                                .map(found -> found.permission().isBlank() || player.hasPermission(found.permission()))
                                .orElse(false);
                    }
                },
                confirmations,
                messages);
        new com.uxplima.plots.adapter.inbound.gui.ChoicesMenu(
                bindings,
                open,
                worlds,
                Objects.requireNonNull(owning, "the shop is built with the stores"),
                () -> new TemplateFiles(plugin.getDataFolder().toPath().resolve(TEMPLATES)).all(),
                verbs,
                (kind, id) -> shelves().find(kind, id).map(com.uxplima.plots.domain.shop.Offer::word),
                messages,
                (text, locale) -> styler().apply(text, locale));
        com.uxplima.plots.adapter.inbound.gui.MyPlotsMenu mine = new com.uxplima.plots.adapter.inbound.gui.MyPlotsMenu(
                bindings,
                repository,
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                this::openPanel,
                scheduler);
        whenTheyLeave(mine::forget);
        com.uxplima.plots.adapter.inbound.gui.TipsMenu tipped = new com.uxplima.plots.adapter.inbound.gui.TipsMenu(
                bindings, Objects.requireNonNull(tips, "tips"), messages);
        whenTheyLeave(tipped::forget);
        this.gallery = new GalleryMenu(
                bindings,
                open,
                Objects.requireNonNull(browse, "the gallery reader is built while the commands are"),
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                this::openPanel,
                scheduler,
                () -> settings.current().rating(),
                Objects.requireNonNull(featuring, "the gallery rows are built with the stores"),
                Objects.requireNonNull(randomVisit, "the random visit is built with the commands"),
                messages);
        ViewingPlots showing = new ViewingPlots(
                new ArchiveFiles(plugin.getDataFolder().toPath().resolve(ARCHIVE)),
                operations(scheduler),
                repository,
                worlds,
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                messages,
                scheduler,
                () -> settings.current().viewing(),
                Clock.systemUTC(),
                plugin.getSLF4JLogger(),
                entered(Objects.requireNonNull(entries, "the entries are built with the stores")));
        this.viewingPlots = showing;
        this.viewingSweep = scheduler.asyncTimer(VIEWING_SWEEP, VIEWING_SWEEP, handle -> showing.sweep());
        this.hall = new HallOfFameMenu(
                bindings,
                open,
                new BrowseArchive(Objects.requireNonNull(archive, "the archive is built with the stores")),
                new HallWords(repository, directory::of, Clock.system(java.time.ZoneId.systemDefault())),
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                showing,
                messages,
                scheduler);
        this.shopWindow = new ShopMenu(
                bindings,
                open,
                new Shop(
                        shelves(),
                        Objects.requireNonNull(owning, "the shop is built with the stores"),
                        Objects.requireNonNull(money, "money"),
                        messages,
                        scheduler,
                        plugin.getSLF4JLogger()),
                new ShopWords(),
                new SetPersonality(repository, this::mayUse),
                messages,
                scheduler);
        com.uxplima.uxmlib.menu.property.CatalogTextPrompt typed = typing::prompt;
        this.contestEditor = new ContestEditor(
                engine,
                words,
                () -> styler().theme(),
                contests,
                new ContestSheet(plugin.getDataFolder().toPath().resolve(ContestFiles.FOLDER), this::sayOnce),
                new EditorLayouts(plugin.getDataFolder().toPath(), this::sayOnce),
                typed,
                messages,
                scheduler);
        this.worldEditor = new WorldEditor(
                engine,
                words,
                () -> styler().theme(),
                worlds,
                new WorldSheet(plugin.getDataFolder().toPath().resolve(WORLDS), this::sayOnce),
                new EditorLayouts(plugin.getDataFolder().toPath(), this::sayOnce),
                typed,
                messages,
                scheduler);
        this.boardWindow = new BoardMenu(
                bindings,
                open,
                Objects.requireNonNull(boards, "the boards are built with the commands"),
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                scheduler);
        this.staffWindow = new StaffMenu(
                bindings,
                open,
                reportDesk(),
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                scheduler,
                directory::of,
                plot -> {
                    PlotWords known = vocabulary;
                    return known == null ? plot.toString() : known.of(plot, "plot_title");
                },
                Clock.systemUTC(),
                messages);
        this.inactiveWindow = new InactiveMenu(
                bindings,
                open,
                () -> Objects.requireNonNull(inactive, "the inactive list is built with the stores"),
                this::releaseByHand,
                confirmations,
                messages,
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                scheduler,
                directory::of,
                plot -> {
                    PlotWords known = vocabulary;
                    return known == null ? plot.toString() : known.of(plot, "plot_title");
                },
                Clock.systemUTC());
        // Held by the bindings it registers and reached only from the panel, which opens it over the plot the
        // panel is about. Nothing here opens it by hand, so nothing here keeps it.
        new FlagsMenu(
                bindings,
                open,
                repository,
                worlds,
                new SetFlag(repository, worlds, this::levelUnlocksTheFlag),
                new PlotReplies(
                        messages,
                        directory,
                        this::levelUnlocksTheFlag,
                        this::redstonePaused,
                        plugin.getSLF4JLogger(),
                        this::plotLine),
                scheduler,
                this::levelUnlocksTheFlag);
        // The same: held by their bindings, reached from the panel and from each other.
        MembersMenu.Verbs trusting = new MembersMenu.Verbs(
                new GrantTrust(repository),
                new RevokeTrust(repository),
                // The same staff rule the command keeps: an owner may not ban somebody who bypasses.
                new BanFromPlot(repository, who -> holds(who, PlotAccess.BYPASS), this::putOut),
                new LiftBan(repository),
                new PlotReplies(
                        messages,
                        directory,
                        this::levelUnlocksTheFlag,
                        this::redstonePaused,
                        plugin.getSLF4JLogger(),
                        this::plotLine));
        this.membersWindow = new MembersMenu(
                bindings,
                open,
                repository,
                trusting,
                Objects.requireNonNull(sessions, "the sessions are built with the stores"),
                scheduler,
                directory::of,
                Clock.systemUTC());
        new MemberMenu(bindings, open, repository, trusting, scheduler);
        new BenchMenu(bindings, () -> Optional.ofNullable(benchVerbs), confirmations, messages);
        this.levelWindow = new LevelMenu(
                bindings,
                open,
                levels,
                this::levelOf,
                player -> earnedPlotsBy(
                        player,
                        repository,
                        Objects.requireNonNull(levelling, "the level ladder is built with the stores")),
                messages);
        this.marketWindow = new MarketMenu(
                bindings,
                open,
                Objects.requireNonNull(sales, "the sales are built with the commands"),
                Objects.requireNonNull(rents, "the rents are built with the commands"),
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                this::plotTitle,
                directory::of,
                messages,
                scheduler);
        this.sessionsWindow = new SessionsMenu(
                bindings,
                open,
                Objects.requireNonNull(sessions, "the sessions are built with the stores"),
                new PlotReplies(
                        messages,
                        directory,
                        this::levelUnlocksTheFlag,
                        this::redstonePaused,
                        plugin.getSLF4JLogger(),
                        this::plotLine),
                Objects.requireNonNull(travel, "travel is built while the commands are"),
                scheduler,
                directory::of,
                this::plotTitle,
                Clock.systemUTC());
        this.book = new GuestbookMenu(
                bindings,
                open,
                Objects.requireNonNull(guestbook, "the guestbook is built while the commands are"),
                new PlotReplies(
                        messages,
                        directory,
                        this::levelUnlocksTheFlag,
                        this::redstonePaused,
                        plugin.getSLF4JLogger(),
                        this::plotLine),
                messages,
                scheduler,
                directory::of,
                Clock.systemUTC());
        this.scorecard = new ScorecardMenu(
                bindings,
                open,
                this::judgingNow,
                messages,
                scheduler,
                () -> commandLine(ContestCommand.KEY, "tour"),
                voter -> votePayouts().forVote(voter));
        this.contestWindow = new ContestMenu(
                bindings,
                open,
                contests::all,
                this::judgingNow,
                messages,
                scheduler,
                Clock.systemUTC(),
                () -> commandLine(ContestCommand.KEY, "enter"));
        readWindows();
        this.unanswered = bindings.validate(open.specs());
        for (String name : unanswered) {
            plugin.getSLF4JLogger().warn("A window file names '{}', and nothing answers it.", name);
        }
        List<String> buried = new java.util.ArrayList<>();
        for (com.uxplima.uxmlib.menu.spec.MenuSpec spec : open.specs()) {
            for (String button : Windows.overwritten(spec)) {
                buried.add(button);
                plugin.getSLF4JLogger()
                        .warn("'{}' sits in a slot the list is paged through, so a page turn writes over it.", button);
            }
        }
        this.buriedByAPage = List.copyOf(buried);
    }

    /**
     * Show the shop, once the windows exist.
     *
     * <p>The same seam as the panel: nothing happens in the window between a command being registered and
     * the menus being installed, and nobody can type a command in it.
     */
    private void openShop(org.bukkit.entity.Player player, com.uxplima.plots.domain.@Nullable PlotId plot) {
        ShopMenu open = shopWindow;
        if (open != null) {
            open.open(player, plot);
        }
    }

    /**
     * Show the hall of fame, once the windows exist.
     *
     * <p>The same seam as the panel: nothing happens in the window between a command being registered and
     * the menus being installed, and nobody can type a command in it.
     */
    private void openHall(org.bukkit.entity.Player player) {
        HallOfFameMenu open = hall;
        if (open != null) {
            open.open(player);
        }
    }

    /**
     * Open the contest editor, once the windows exist.
     *
     * <p>The same seam as {@link #openHall}: the editor is built with the menus and the command that
     * opens it is registered before them, and nobody can type a command in between.
     */
    private void openContestEditor(org.bukkit.entity.Player player, String contest) {
        ContestEditor open = contestEditor;
        if (open != null) {
            open.open(player, contest);
        }
    }

    /**
     * Put the build a staff member is standing in on the pinned row, or take it off.
     *
     * <p>Built here rather than handed to the command, because the command layer is wired before the
     * stores it reads and this seam is read at the moment somebody types, not at the moment it is wired.
     */
    private void pinTheBuildTheyAreIn(org.bukkit.entity.Player staff, Boolean on) {
        PlotShowcase showing = showcase;
        if (showing == null) {
            return;
        }
        if (Boolean.TRUE.equals(on)) {
            showing.pin(staff);
        } else {
            showing.unpin(staff);
        }
    }

    /**
     * Tell somebody their edit stopped at the edge of what they may build on.
     *
     * <p>The boundary is asked on the editor's own thread, where nothing may touch the server, so this is
     * the hop back: the roster belongs to the global region and the line belongs to the player's own.
     * Somebody who left between the edit and this is simply not told.
     */
    private void tellThemTheEditStopped(
            Scheduler scheduler, com.uxplima.plots.adapter.inbound.Refusals refusals, EditBoundary.Edit edit) {
        scheduler.global(() -> {
            org.bukkit.entity.Player who = plugin.getServer().getPlayer(edit.player());
            if (who != null) {
                scheduler.entity(who, () -> refusals.sayEditWasHeld(who));
            }
        });
    }

    /**
     * Plant a board where somebody is standing, or take one down.
     *
     * <p>A blank board name means take it down, which is the shape the command hands over: one seam
     * rather than two, because both of them are one write to one file and one redraw.
     *
     * <p>On the async lane, because it writes a file, and the redraw hops back to the global region
     * because a hologram is an entity.
     */
    private void plantABoard(org.bukkit.entity.Player staff, String board, String name) {
        BoardPosts file = boardPosts;
        BoardSigns signs = boardSigns;
        Scheduler lanes = this.lanes;
        if (file == null || signs == null || lanes == null) {
            return;
        }
        org.bukkit.Location where = staff.getLocation();
        lanes.async(() -> {
            Messages words = Objects.requireNonNull(messages, "the words are built first");
            boolean done;
            if (board.isBlank()) {
                // Taking one down. A name nobody planted is a typing mistake, and the file is never touched
                // for it: saying it could not be written sent staff to a console that had nothing to say.
                if (file.all().stream().noneMatch(post -> post.id().equals(name))) {
                    words.send(staff, Keys.PLOT_BOARD_NO_SUCH, com.uxplima.uxmlib.text.Text.placeholder("name", name));
                    return;
                }
                done = file.uproot(name);
                words.send(
                        staff,
                        done ? Keys.PLOT_BOARD_UPROOTED : Keys.PLOT_BOARD_NOT_PLANTED,
                        com.uxplima.uxmlib.text.Text.placeholder("name", name));
            } else {
                java.util.Optional<com.uxplima.plots.domain.board.BoardKind> kind =
                        com.uxplima.plots.domain.board.BoardKind.parse(board);
                if (kind.isEmpty()) {
                    words.send(
                            staff, Keys.PLOT_BOARD_UNKNOWN, com.uxplima.uxmlib.text.Text.placeholder("input", board));
                    return;
                }
                done = file.plant(new BoardPosts.Post(
                        name,
                        kind.get(),
                        where == null ? "" : where.getWorld().getName(),
                        where == null ? 0.0d : where.getX(),
                        where == null
                                ? 0.0d
                                : where.getY()
                                        + BOARD_LOWEST_LINE
                                        // One line higher than the places alone, for the title over them.
                                        + settings.current().boards().size() * BOARD_LINE_HEIGHT,
                        where == null ? 0.0d : where.getZ(),
                        settings.current().boards().size(),
                        BOARD_LINE_HEIGHT,
                        boardTitle(words, kind.get()),
                        settings.current().boards().postFormat()));
                words.send(
                        staff,
                        done ? Keys.PLOT_BOARD_PLANTED : Keys.PLOT_BOARD_NOT_PLANTED,
                        com.uxplima.uxmlib.text.Text.placeholder("name", name));
            }
            if (done) {
                lanes.global(signs::redraw);
            }
        });
    }

    /**
     * The line over a planted board: which board it is, in the server's language, as the board window names it.
     *
     * <p>Written into {@code boards.conf} as the post's header, so it is the operator's to change afterwards. A
     * board planted with no header was a column of numbered lines that said nothing about what they ranked.
     */
    private String boardTitle(Messages words, com.uxplima.plots.domain.board.BoardKind kind) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(words.render(
                        settings.current().language().defaultLocale(),
                        null,
                        com.uxplima.uxmlib.text.message.MessageKey.of(
                                "menu.board." + kind.id() + ".title", kind.id())));
        return "<accent>" + title;
    }

    /** Show a plot's members, once the windows exist. The same seam as the sessions. */
    private void openMembers(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        MembersMenu open = membersWindow;
        if (open != null) {
            open.open(player, plot);
        }
    }

    /** Show a plot's level ladder, once the windows exist. The same seam as the sessions. */
    private void openLevel(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        LevelMenu open = levelWindow;
        if (open != null) {
            open.open(player, plot);
        }
    }

    /** A plot's level: its build's, since a merged build's votes, visits and tips are kept on its root. */
    private com.uxplima.plots.domain.level.PlotLevel levelOf(com.uxplima.plots.domain.PlotId plot) {
        PlotLevels ladder = levelling;
        PlotRepository repository = plots;
        if (ladder == null) {
            return com.uxplima.plots.domain.level.PlotLevel.of(0L, levels.curve());
        }
        com.uxplima.plots.domain.PlotId build = repository == null
                ? plot
                : repository.find(plot).map(com.uxplima.plots.domain.Plot::id).orElse(plot);
        return ladder.of(build);
    }

    /** Show the plots for sale and to rent, once the windows exist. The same seam as the sessions. */
    private void openMarket(org.bukkit.entity.Player player) {
        MarketMenu open = marketWindow;
        if (open != null) {
            open.open(player);
        }
    }

    /** What a plot is called where a player reads it: its own name, or its owner's when it has none. */
    private String plotTitle(PlotId plot) {
        PlotWords words = vocabulary;
        return words == null ? plot.toString() : words.of(plot, "plot_title");
    }

    /** Show the open building sessions, once the windows exist. The same seam as the boards. */
    private void openSessions(org.bukkit.entity.Player player) {
        SessionsMenu open = sessionsWindow;
        if (open != null) {
            open.open(player);
        }
    }

    /** Show the boards, once the windows exist. The same seam as the hall. */
    private void openBoards(org.bukkit.entity.Player player) {
        BoardMenu open = boardWindow;
        if (open != null) {
            open.open(player);
        }
    }

    /** Open the world editor, once the windows exist. The same seam as the contest editor. */
    private void openWorldEditor(org.bukkit.entity.Player player, String world) {
        WorldEditor open = worldEditor;
        if (open != null) {
            open.open(player, world);
        }
    }

    /**
     * Show the gallery, once the windows exist.
     *
     * <p>The same seam as {@link #openPanel}: nothing happens in the window between a command being
     * registered and the menus being installed, and nobody can type a command in it.
     */
    private void openBook(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        GuestbookMenu open = book;
        if (open != null) {
            open.open(player, plot);
        }
    }

    private void openGallery(org.bukkit.entity.Player player) {
        GalleryMenu open = gallery;
        if (open != null) {
            open.open(player);
        }
    }

    /** Whether a contest has an entry on a plot, whatever the plot's claim says. */
    private static java.util.function.Predicate<PlotId> entered(
            com.uxplima.plots.application.port.ContestEntryRepository entries) {
        return plot -> entries.entryOn(plot).isPresent();
    }

    /** The condition a window file gates a button on a permission node with. */
    private static final String HOLDS = "plots:holds";

    /** The window {@code /plot} opens off a plot, and every file drawn window with no Java of its own. */
    private static final String HUB = "hub";

    /** The rows a plain window falls back to when its file names none. */
    private static final int PLAIN_ROWS = 6;

    private static final List<String> PLAIN_WINDOWS = List.of(HUB, "looks", "settings", "land", "visitor");

    /**
     * The line a window's button runs for one branch of {@code /plot}, without its slash, or empty when the
     * branch is unknown or switched off either way {@code commands.conf} can switch one off.
     */
    private Optional<String> branchLine(String name) {
        ConfiguredCommands held = named;
        Optional<com.uxplima.plots.adapter.inbound.command.PlotBranches.Branch> found = branches.find(name);
        if (held == null || found.isEmpty()) {
            return Optional.empty();
        }
        com.uxplima.plots.adapter.inbound.command.PlotBranches.Branch branch = found.get();
        ConfiguredCommands.Entry root = held.entryOf(branch.root(), branch.root());
        if (!root.enabled()) {
            return Optional.empty();
        }
        if (branch.key().isEmpty()) {
            return Optional.of(root.name());
        }
        ConfiguredCommands.Entry entry =
                held.entryOf(ConfiguredCommands.branchKey(branch.root(), branch.key()), branch.fallbackName());
        if (!entry.enabled() || !held.isBranchEnabled(branch.root(), branch.key())) {
            return Optional.empty();
        }
        return Optional.of(root.name() + " " + entry.name());
    }

    /** What a player types for one branch of the plot command, as commands.conf names it. */
    private String plotLine(String branch) {
        return commandLine(PlotCommand.KEY, branch);
    }

    /**
     * What a player types for one branch, as commands.conf names it: {@code /contest enter}.
     *
     * <p>A line that tells a player what to type and spells the command itself is a line that is wrong the
     * day an operator renames it, and one of them spelt a root the plugin never had. Asked of the names the
     * commands were registered with, which are the names the server answers to.
     */
    private String commandLine(String root, String branch) {
        ConfiguredCommands held = named;
        if (held == null) {
            return "/" + root + " " + branch;
        }
        return "/" + held.entryOf(root, root).name() + " "
                + held.entryOf(ConfiguredCommands.branchKey(root, branch), branch)
                        .name();
    }

    /**
     * Put somebody just banned out of the plot, if they are standing in it.
     *
     * <p>Built when a ban is made, because the presence map and the resolver are opened with the stores and
     * the ban verbs are built before them.
     */
    private void putOut(java.util.UUID player, PlotId plot) {
        PlotPresence here = presence;
        PlotRepository resolved = resolvedPlots;
        Scheduler lane = lanes;
        Messages words = messages;
        if (here == null || resolved == null || lane == null || words == null) {
            return;
        }
        new com.uxplima.plots.adapter.inbound.PlotEviction(
                        plugin.getServer(),
                        here,
                        resolved,
                        worlds,
                        lane,
                        words,
                        org.bukkit.entity.Player::teleportAsync)
                .putOut(player, plot);
    }

    /** Keep the contest archive, so the freeze can hold a build still while its picture is taken. */
    private ContestArchive keeping(ContestArchive built) {
        this.contestArchive = built;
        return built;
    }

    /** Keep the bench's verbs, so the bench window calls the ones the commands call. */
    private StaffBench.Verbs holding(StaffBench.Verbs built) {
        this.benchVerbs = built;
        return built;
    }

    /** Keep the one random visit, so the gallery's button draws the way the command does. */
    private RandomVisit holding(RandomVisit built) {
        this.randomVisit = built;
        return built;
    }

    /** Hold a collaborator the windows will need, and hand it straight back to whoever is building. */
    private PlotTravel holding(PlotTravel built) {
        this.travel = built;
        return built;
    }

    /** The gallery rows' command handler, held so the admin command's pin verb can reach it. */
    private PlotShowcase holding(PlotShowcase built) {
        this.showcase = built;
        return built;
    }

    private PlotCardSource holding(PlotCardSource built) {
        this.cards = built;
        // The gallery's two rows read the same cards the ranking does and nothing else. They are built
        // here so that is visibly the only thing they share: the ranking never learns they exist.
        this.featuring = new FeaturePlots(
                Objects.requireNonNull(featuredStore, "the featured store is built with the stores"),
                built,
                () -> settings.current().featured(),
                Clock.systemUTC(),
                this::buildOf);
        return built;
    }

    private BrowsePlots holding(BrowsePlots built) {
        this.browse = built;
        return built;
    }

    private Guestbook holding(Guestbook built) {
        this.guestbook = built;
        return built;
    }

    private Reports holding(Reports built) {
        this.reporting = built;
        return built;
    }

    /**
     * Tell everybody who was building on a session that has ended.
     *
     * <p>The owner is told too. A session they opened and forgot is one they should know is over, and it
     * is one line a couple of times an hour at worst.
     */
    private void tellWhoseSessionEnded(Messages messages, java.util.List<BuildSession> over) {
        for (BuildSession session : over) {
            for (java.util.UUID who : session.guests()) {
                org.bukkit.entity.Player building = plugin.getServer().getPlayer(who);
                if (building != null) {
                    messages.send(
                            building,
                            com.uxplima.plots.application.message.Keys.PLOT_SESSION_ENDED,
                            com.uxplima.uxmlib.text.Text.placeholder(
                                    "plot", session.plot().toString()));
                }
            }
            org.bukkit.entity.Player owner = plugin.getServer().getPlayer(session.owner());
            if (owner != null) {
                messages.send(owner, com.uxplima.plots.application.message.Keys.PLOT_SESSION_CLOSED);
            }
        }
    }

    /**
     * Whether this player is on a contest's jury.
     *
     * <p>Two ways in and either is enough: the node the operator named, or the list in the contest file. A
     * node cannot be read in the domain, which is why this is here and handed down as a question.
     */
    private boolean isAJudge(java.util.UUID player, com.uxplima.plots.domain.contest.ContestSpec contest) {
        if (contest.judging().isNamed(player)) {
            return true;
        }
        String node = contest.judging().juryPermission();
        if (node.isBlank()) {
            return false;
        }
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online != null && online.hasPermission(node);
    }

    /**
     * Break up whatever group holds this plot, for a use case that may not know merges exist.
     *
     * <p>Here rather than in {@link com.uxplima.plots.application.AbandonPlot} because exactly three
     * classes in this plugin may name the merge store, and the root is the fourth by the same rule that
     * lets it wire them. The owner is passed through because the use case that breaks a group asks whose
     * it is, and at this moment it is theirs: they are giving it back.
     */
    private void breakUpTheGroup(java.util.UUID owner, com.uxplima.plots.domain.PlotId plot) {
        SqlMergeRepository joined = merges;
        SqlPlotRepository held = plots;
        if (joined == null || held == null) {
            return;
        }
        com.uxplima.plots.application.MergePlots.Outcome parted =
                new com.uxplima.plots.application.MergePlots(held, joined).unmerge(owner, plot);
        // The rows alone left the roads the merge opened open, between plots that now belong to different
        // people or to nobody: no road, no wall, and ground the protection reads as a road again.
        PlotOperations built = operations;
        if (parted instanceof com.uxplima.plots.application.MergePlots.Outcome.Parted were && built != null) {
            worlds.find(plot.world())
                    .ifPresent(world -> com.uxplima.plots.adapter.inbound.command.PlotMerges.putTheRoadsBack(
                            built,
                            were.were(),
                            world,
                            square -> held.find(square).isPresent()));
        }
    }

    /**
     * What a contest has to pay out, which is its entry fees added up.
     *
     * <p>Worked out from the entries rather than kept, for the reason nothing else about a contest is
     * kept: an entry withdrawn before building closed took its fee back out, and a stored pot would still
     * be holding it.
     */
    private com.uxplima.plots.domain.contest.Pot potOf(String contest) {
        SqlContestEntryRepository entered = entries;
        var spec = contests.find(contest);
        if (entered == null || spec.isEmpty() || spec.get().fee().isEmpty()) {
            return com.uxplima.plots.domain.contest.Pot.EMPTY;
        }
        com.uxplima.plots.domain.Money fee = spec.get().fee().orElseThrow();
        com.uxplima.plots.domain.contest.Pot pot = com.uxplima.plots.domain.contest.Pot.EMPTY;
        for (int index = 0; index < entered.of(contest).size(); index++) {
            pot = pot.plus(fee);
        }
        return pot;
    }

    /**
     * How many extra plots this player has earned by levelling a build up.
     *
     * <p>Counted off the best plot they own rather than added up across all of them. Somebody with one
     * level five plot and nine level one plots earns the level five unlock once: a ladder that added them
     * would pay a hoarder for hoarding, which is the opposite of what a plot limit is for.
     */
    private int earnedPlotsBy(java.util.UUID player, PlotRepository repository, PlotLevels levelling) {
        int best = 1;
        for (com.uxplima.plots.domain.Plot plot : repository.ownedBy(player)) {
            best = Math.max(best, levelling.of(plot.id()).level());
        }
        return levels.extraPlotsAt(best);
    }

    /**
     * How many plots a level lets somebody hold as one, on top of the world's own floor.
     *
     * <p>Counted off the best plot they own, the same way the extra slots are, so the two numbers a player
     * is held to are worked out by one rule. A merge is an allowance on an account rather than a property
     * of the squares being joined: somebody merges before they build, and the level of two empty plots
     * says nothing about the builder.
     */
    private int earnedMergesBy(java.util.UUID player, PlotRepository repository, PlotLevels levelling) {
        int best = 1;
        for (com.uxplima.plots.domain.Plot plot : repository.ownedBy(player)) {
            best = Math.max(best, levelling.of(plot.id()).level());
        }
        return levels.extraMergesAt(best);
    }

    /**
     * Whether a plot's own level has earned a flag its world otherwise keeps shut.
     *
     * <p>The plot's level and not the owner's best, because this unlock is about the build. A world that
     * locks explosions is a world where most plots should not have them; a plot that people have voted up,
     * visited and tipped is the one the operator meant to let through.
     */
    private boolean levelUnlocksTheFlag(com.uxplima.plots.domain.PlotId plot, com.uxplima.plots.domain.PlotFlag flag) {
        PlotLevels ladder = this.levelling;
        return ladder != null && levels.flagsAt(ladder.of(plot).level()).contains(flag.key());
    }

    /**
     * Whether a level has granted this player an entry out of one of the catalogues.
     *
     * <p>Their best build's level, the same way the extra slots and merges are counted, because an entry is
     * used on every plot they hold. Named {@code kind/entry}, which is the pair the shop and the unlock
     * store already speak in, so the operator writes in the file exactly what those two read.
     */
    private boolean levelGrantsTheEntry(java.util.UUID player, String kindAndEntry) {
        PlotRepository repository = this.plots;
        PlotLevels ladder = this.levelling;
        if (repository == null || ladder == null) {
            return false;
        }
        int best = 1;
        for (com.uxplima.plots.domain.Plot plot : repository.ownedBy(player)) {
            best = Math.max(best, ladder.of(plot.id()).level());
        }
        return levels.catalogueAt(best).contains(kindAndEntry.toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Thank a reporter who turned out to have been right.
     *
     * <p>An effect list like every other in this plugin, so an operator who wants to pay in money writes a
     * give-money line and one who wants to say thank you writes a message. Nothing happens when they are
     * away: a reward that waited would be a second ledger, and a second ledger disagrees with the first.
     */
    private void payTheReporter(java.util.UUID reporter) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(reporter);
        if (online != null) {
            effects().run(online, settings.current().reportReward());
        }
    }

    /**
     * Whether a player may use one entry of one catalogue.
     *
     * <p>The one place the three ways of being allowed are put together, so the command, the shop's list
     * and the gate all read the same answer. An entry the catalogue no longer holds is not usable by
     * anybody, which is how an operator takes something off the list.
     */
    private boolean mayUse(java.util.UUID player, com.uxplima.plots.domain.personality.Kind kind, String id) {
        return feelings.find(kind, id)
                .map(entry -> Objects.requireNonNull(owning, "the shop is built with the stores")
                        .mayUse(
                                player,
                                new WhatTheyOwn.OnOffer(kind.id(), entry.id(), entry.permission(), entry.price())))
                .orElse(false);
    }

    /**
     * The channel transport, or a server on its own when the library for it is not here.
     *
     * <p>Lettuce is a soft dependency, the way PlaceholderAPI is: touched only past a guard, and its
     * absence costs the network rather than the plugin. An operator who wrote a Redis address and did not
     * install the library gets one line in the console saying exactly that, and a server that works.
     *
     * <p>The address is never in that line. It is a credential the same way a webhook is.
     */
    private Estate overRedis(PluginSettings.Network network, org.slf4j.Logger logger) {
        try {
            io.lettuce.core.RedisClient client = io.lettuce.core.RedisClient.create(network.redisUri());
            ChannelEstate channel = new ChannelEstate(
                    new com.uxplima.uxmlib.redis.LettuceRedisBus(client, line -> logger.warn("event=redis {}", line)),
                    network.channel(),
                    nameOnTheWire(network),
                    logger);
            channel.start();
            return channel;
        } catch (NoClassDefFoundError missing) {
            logger.warn("event=redis_library_missing note=add io.lettuce:lettuce-core to run the redis transport");
            return new AloneEstate();
        } catch (RuntimeException wrong) {
            // Never the address, and never the failure's own words: a bad URI puts it in the message.
            logger.warn("event=redis_unreachable reason={}", wrong.getClass().getSimpleName());
            return new AloneEstate();
        }
    }

    /** What this server calls itself on the wire, made up when the operator named nothing. */
    private String nameOnTheWire(PluginSettings.Network network) {
        return network.name().isBlank()
                ? plugin.getServer().getPort() + "-" + java.util.UUID.randomUUID()
                : network.name();
    }

    /**
     * Tell the other servers something changed, if there are any.
     *
     * <p>One place that checks, because the estate is built partway through the wiring and every caller
     * would otherwise have its own null check written slightly differently.
     *
     * <p>What goes out is what changed and never what it changed to: the receiver reads the row.
     */
    private void tellTheEstate(Change what, String about) {
        Estate others = estate;
        if (others != null) {
            others.tell(what, about);
        }
    }

    /**
     * Say something to Discord, if anything is listening.
     *
     * <p>One place that checks, because the announcements are built partway through the wiring and every
     * caller would otherwise have its own null check written slightly differently.
     */
    private void announce(Announcement event, java.util.Map<String, String> words) {
        Announcements said = announcements;
        if (said != null) {
            said.say(event, words);
        }
    }

    /**
     * Who holds a plot, for a line that names them.
     *
     * <p>Read back off the store rather than carried in, because the claim has already been written by
     * the time anybody is told about it and the store is the one answer.
     */
    private static java.util.UUID claimedBy(PlotId plot, PlotRepository plots) {
        return plots.find(plot).map(com.uxplima.plots.domain.Plot::owner).orElse(new java.util.UUID(0L, 0L));
    }

    /** The sign's file, which the sweep and the doctor both read. */
    private SignFile signs() {
        return signWriting;
    }

    /**
     * Whether a player holds a node, asked of the server.
     *
     * <p>An offline player holds nothing we can read, so they hold nothing. Every caller here is a player
     * who typed a command, so that case is the reload window rather than a feature.
     */
    private boolean holds(java.util.UUID player, String node) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online != null && online.hasPermission(node);
    }

    /**
     * The judging use case, built when somebody asks rather than held.
     *
     * <p>The scorecard is built with the windows and the stores it needs are opened after them, so a
     * window that took the use case as a value would take null. Built per call, which costs nothing: it
     * holds three stores, a clock and two lambdas and decides everything from its arguments.
     */
    private com.uxplima.plots.application.JudgeEntry judgingNow() {
        return new com.uxplima.plots.application.JudgeEntry(
                Objects.requireNonNull(entries, "the entries are built with the stores"),
                Objects.requireNonNull(votes, "the votes are built with the stores"),
                (player, plot) -> Duration.ofSeconds(
                        Objects.requireNonNull(presence, "presence").secondsIn(player, plot)),
                this::isAJudge,
                Clock.systemUTC(),
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"));
    }

    /**
     * What a vote is paid, for the command and the scorecard alike.
     *
     * <p>One method so the two ways of voting cannot pay differently: the scorecard, where the tour sends
     * every voter, paid nobody at all. Built when asked, because the stores open after the windows and the
     * cap is counted off the votes themselves, so there is nothing to hold.
     */
    private VotePayouts votePayouts() {
        return new VotePayouts(
                new VoteRewards(
                        Objects.requireNonNull(votes, "the votes are built with the stores"),
                        () -> settings.current().voteReward(),
                        Clock.systemUTC()),
                effects(),
                () -> settings.current().votePaid(),
                () -> settings.current().voteCapped());
    }

    /** Put the card for one build in front of somebody, when the windows are up. */
    private void showTheCard(
            org.bukkit.entity.Player viewer,
            com.uxplima.plots.domain.contest.ContestSpec contest,
            com.uxplima.plots.domain.PlotId plot) {
        ScorecardMenu card = scorecard;
        if (card != null) {
            card.open(viewer, contest, plot);
        }
    }

    /** Show every contest, when the windows are up. */
    private void openContests(org.bukkit.entity.Player player) {
        ContestMenu open = contestWindow;
        if (open != null) {
            open.open(player);
        }
    }

    /** Read every window file again, which a reload does. */
    private void readWindows() {
        Windows open = windows;
        if (open != null) {
            open.read(PlotPanel.MENU, PlotPanel.ROWS);
            open.read(GalleryMenu.MENU, GalleryMenu.ROWS);
            open.read(GuestbookMenu.MENU, GuestbookMenu.ROWS);
            open.read(HallOfFameMenu.MENU, HallOfFameMenu.ROWS);
            open.read(ShopMenu.MENU, ShopMenu.ROWS);
            open.read(BoardMenu.MENU, BoardMenu.ROWS);
            open.read(StaffMenu.MENU, StaffMenu.ROWS);
            open.read(ScorecardMenu.MENU, ScorecardMenu.ROWS);
            open.read(ContestMenu.MENU, ContestMenu.ROWS);
            open.read(InactiveMenu.MENU, InactiveMenu.ROWS);
            open.read(SessionsMenu.MENU, SessionsMenu.ROWS);
            open.read(LevelMenu.MENU, LevelMenu.ROWS);
            open.read(MarketMenu.MENU, MarketMenu.ROWS);
            open.read(FlagsMenu.MENU, FlagsMenu.ROWS);
            open.read(MembersMenu.MENU, MembersMenu.ROWS);
            open.read(MemberMenu.MENU, MemberMenu.ROWS);
            open.read(BenchMenu.MENU, BenchMenu.ROWS);
            open.read(
                    com.uxplima.plots.adapter.inbound.gui.PicturesMenu.MENU,
                    com.uxplima.plots.adapter.inbound.gui.PicturesMenu.ROWS);
            open.read(
                    com.uxplima.plots.adapter.inbound.gui.ChoicesMenu.MENU,
                    com.uxplima.plots.adapter.inbound.gui.ChoicesMenu.ROWS);
            open.read(
                    com.uxplima.plots.adapter.inbound.gui.MyPlotsMenu.MENU,
                    com.uxplima.plots.adapter.inbound.gui.MyPlotsMenu.ROWS);
            open.read(
                    com.uxplima.plots.adapter.inbound.gui.TipsMenu.MENU,
                    com.uxplima.plots.adapter.inbound.gui.TipsMenu.ROWS);
            for (String plain : PLAIN_WINDOWS) {
                open.read(plain, PLAIN_ROWS);
            }
        }
    }

    /**
     * Whether a plot's redstone is paused, read when somebody asks rather than when the replies are built.
     *
     * <p>The limiter is built with the listeners, after the commands; before it exists nothing is paused.
     */
    private boolean redstonePaused(com.uxplima.plots.domain.PlotId plot) {
        RedstoneLimiter counting = redstone;
        return counting != null && counting.isPaused(plot);
    }

    /**
     * Switch the redstone of the build a square belongs to back on, answering whether it was off.
     *
     * <p>The bench names the square a member of staff stands on and the limiter counts a merged build
     * under its root, so the square is read through the resolver first; without it, staff on any square
     * but the root would be told the build was running while it stayed off.
     */
    private boolean switchRedstoneOn(com.uxplima.plots.domain.PlotId square) {
        RedstoneLimiter counting = redstone;
        PlotRepository resolver = resolvedPlots;
        if (counting == null || resolver == null) {
            return false;
        }
        return counting.release(
                resolver.find(square).map(com.uxplima.plots.domain.Plot::id).orElse(square));
    }

    /** The build a square belongs to: its merge's root, or the square itself. */
    private com.uxplima.plots.domain.PlotId buildOf(com.uxplima.plots.domain.PlotId square) {
        PlotRepository resolver = resolvedPlots;
        return resolver == null
                ? square
                : resolver.find(square).map(com.uxplima.plots.domain.Plot::id).orElse(square);
    }

    /** Whether two squares are held as one build, read on every block event that lands on a road. */
    private boolean sameBuild(com.uxplima.plots.domain.PlotId one, com.uxplima.plots.domain.PlotId other) {
        SqlMergeRepository joined = merges;
        return joined != null
                && joined.groupHolding(one).map(group -> group.holds(other)).orElse(false);
    }

    /** Every square of the build a square belongs to, which only this class and the merge code may ask. */
    private java.util.Set<com.uxplima.plots.domain.PlotId> squaresOf(com.uxplima.plots.domain.PlotId square) {
        SqlMergeRepository joined = merges;
        if (joined == null) {
            return java.util.Set.of(square);
        }
        return joined.groupHolding(square)
                .map(com.uxplima.plots.domain.merge.Merged::members)
                .orElse(java.util.Set.of(square));
    }

    /** The one effect runner, which exists from the moment the scheduler does. */
    private Effects effects() {
        return Objects.requireNonNull(effectsHeld, "the effect runner is built while the plugin starts");
    }

    /**
     * The block operations, built once and shared.
     *
     * <p>The queue holds what is running, so two of them would be two queues over one plot and the whole
     * point of a queue is that there is one.
     */
    private PlotOperations operations(Scheduler scheduler) {
        PlotOperations built = this.operations;
        if (built != null) {
            return built;
        }
        PlotWorkQueue queue = new PlotWorkQueue(
                scheduler,
                () -> settings.current().work().blocksPerBatch(),
                // A server whose turns are already late gets further behind for as long as it is pushed,
                // and a plot reset is half a million blocks of pushing.
                () -> plugin.getServer().getTPS()[0]
                        >= settings.current().work().tpsFloor(),
                plot -> {
                    WorkNotices told = workNotices;
                    if (told != null) {
                        told.held(plot);
                    }
                },
                plugin.getSLF4JLogger());
        this.workQueue = queue;
        DesignDetailsPaster details = new DesignDetailsPaster(designs, new SchematicPaster(scheduler), this::sayOnce);
        plugin.getServer().getPluginManager().registerEvents(new DesignChunkListener(worlds, details), plugin);
        PlotOperations made = new PlotOperations(plugin.getServer(), queue, scheduler, details);
        this.operations = made;
        return made;
    }

    /**
     * The hook a filtering plugin registers itself through, built once and asked per note.
     *
     * <p>Held here rather than passed around, because the doctor asks it the same question a guestbook
     * does: whether anybody is filtering at all.
     */
    private NoteFilters noteFilters() {
        NoteFilters built = this.noteFilters;
        if (built != null) {
            return built;
        }
        NoteFilters made = new NoteFilters(plugin.getServer());
        this.noteFilters = made;
        return made;
    }

    /**
     * Offers of a face that no world in this estate has a pattern for.
     *
     * <p>Only the four faces, because they are the only kinds whose meaning lives in another file. A disc
     * carries its own sound and cannot be sold without one.
     */
    private List<String> offersNoWorldWears() {
        List<String> stray = new java.util.ArrayList<>();
        for (Surface surface : Surface.values()) {
            java.util.Set<String> known = new java.util.LinkedHashSet<>();
            for (com.uxplima.plots.domain.world.PlotWorldSpec world : worlds.all()) {
                for (BlockPattern pattern : world.patternsFor(surface)) {
                    known.add(pattern.id());
                }
            }
            for (Offer offer : shelves.of(surface.kind())) {
                if (!known.contains(offer.id())) {
                    stray.add(surface.kind() + " '" + offer.id() + "'");
                }
            }
        }
        return List.copyOf(stray);
    }

    /** Everything on offer, which is the discs and whatever else the operator put a price on. */
    private Shelves shelves() {
        return shelves;
    }

    /**
     * Deciding a report, which a command and a window both do.
     *
     * <p>Built once and late, because the reports themselves are built with the commands. Deciding is four
     * things and not one: the decision, the line to the person who made it, the line to a channel and the
     * money to a reporter who was right. Written in two places, the pair drift.
     */
    private ReportDesk reportDesk() {
        ReportDesk built = this.desk;
        if (built != null) {
            return built;
        }
        ReportDesk made = new ReportDesk(
                () -> Objects.requireNonNull(reporting, "the reports are built with the commands"),
                this::payTheReporter,
                words -> announce(Announcement.REPORT_DECIDED, words),
                Objects.requireNonNull(messages, "the words are built with the commands"));
        this.desk = made;
        return made;
    }

    /**
     * Show the report queue as a window.
     *
     * <p>Nothing happens for a console, which has the list in front of it already and no inventory to put
     * a window in.
     */
    private void openTheQueue(org.bukkit.entity.Player staff) {
        StaffMenu window = this.staffWindow;
        if (window != null) {
            window.open(staff);
        }
    }

    /** Show the staff bench, once the windows exist. */
    private void openTheBench(org.bukkit.entity.Player staff) {
        Windows open = windows;
        if (open != null) {
            open.open(staff, BenchMenu.MENU, null);
        }
    }

    /**
     * Show the marked plots as a window.
     *
     * <p>Nothing happens for a console, which has the list in front of it already and no inventory to put
     * a window in.
     */
    private void openTheInactiveList(org.bukkit.entity.Player staff) {
        InactiveMenu window = this.inactiveWindow;
        if (window != null) {
            window.open(staff);
        }
    }

    /**
     * Release one marked plot because a member of staff decided to.
     *
     * <p>Nothing happens before the release is built, which is after the windows are. A click that early
     * is a click on a server that has not finished starting.
     */
    private void releaseByHand(org.bukkit.entity.Player staff, InactivePlots.Dormant dormant) {
        PlotRelease taking = this.releasing;
        if (taking != null) {
            taking.byHand(staff, dormant);
        }
    }

    /**
     * Forget the run of a contest that has just been settled.
     *
     * <p>The votes first and the entries after, so nothing is ever a vote about an entry that is no
     * longer there. A crash between the two leaves entries with no votes, which the next run reads as
     * builds nobody judged; the other order would leave votes keyed to entries that do not exist, and the
     * next run would read them as opinions about this week's build on the same square.
     */
    private void forgetTheRun(com.uxplima.plots.domain.contest.ContestSpec contest) {
        SqlContestEntryRepository entered = this.entries;
        SqlContestVoteRepository said = this.votes;
        if (entered == null || said == null) {
            return;
        }
        for (com.uxplima.plots.domain.contest.ContestEntry entry : entered.of(contest.id())) {
            said.forget(contest.id(), entry.plot());
        }
        entered.forget(contest.id());
    }

    /** The plot worlds this server runs, read from the folder beside the configuration. */
    PlotWorlds worlds() {
        return worlds;
    }

    /**
     * The generator for a world, or empty when the server is loading a world that is not ours.
     *
     * <p>Empty rather than a generator that does nothing: the server reads empty as "use your own", which
     * is the right answer for every world this plugin was not asked about.
     *
     * <p>A world whose file names a block or a biome this server does not have is refused here, by name, and
     * the world then generates as vanilla. That is loud in the console and visible in the world, which is
     * better than a plot world silently made of air.
     */
    java.util.Optional<PlotChunkGenerator> generatorFor(String world) {
        return worlds.find(world).flatMap(spec -> {
            try {
                PlotTerrain terrain = new PlotTerrain(spec);
                return java.util.Optional.of(
                        new PlotChunkGenerator(TerrainPalette.of(terrain), DesignedBiomeProvider.of(terrain)));
            } catch (IllegalArgumentException unknownBlock) {
                sayOnce("the world " + world + " cannot be generated: " + unknownBlock.getMessage());
                return java.util.Optional.empty();
            }
        });
    }

    /** Lists, saves and imports designs, built the first time a command needs it. */
    private com.uxplima.plots.adapter.inbound.DesignDesk designDesk(Scheduler scheduler) {
        com.uxplima.plots.adapter.inbound.DesignDesk built = this.designDesk;
        if (built != null) {
            return built;
        }
        Path dataFolder = plugin.getDataFolder().toPath();
        built = new com.uxplima.plots.adapter.inbound.DesignDesk(
                designs,
                dataFolder.resolve(DesignFiles.FOLDER),
                dataFolder.resolve(WORLDS),
                worlds,
                scheduler,
                Objects.requireNonNull(messages, "the messages are read before any command"),
                new com.uxplima.uxmlib.schematic.paper.SchematicCapture(scheduler),
                line -> plugin.getSLF4JLogger().warn(line));
        this.designDesk = built;
        return built;
    }

    /** The buttons a page turn would write over, as the startup check found them. */
    List<String> buriedByAPage() {
        return buriedByAPage;
    }

    /** What the windows name that nothing answers, as the startup check found it. */
    List<String> unansweredInWindows() {
        return unanswered;
    }

    /** Build the graph and register everything that the server must see. */
    void wire() {
        // What a skill plugin says a player's level is, so a line an operator writes can compare one:
        // {if=%mcmmo_level_mining% >= 50}. uxmLib is relocated into this jar, so the source is this
        // plugin's alone and one another plugin of ours installed never reaches here. Installed before
        // the runner below exists, so no list is ever read without it.
        Operands.readingSkills(ContentHooks.skillLevels(plugin.getServer()));
        // The worlds that ask to be created are made before anything below looks one up by name.
        // Read again once any is made, so a new world's shape is written down on the start that made it
        // rather than on the next one, after an operator has had a restart to change it.
        if (!new WorldCreation(
                        plugin.getServer(),
                        this::generatorFor,
                        WorldFolders.forServer(plugin.getServer()),
                        plugin.getSLF4JLogger()::info,
                        this::sayOnce)
                .createMissing(worlds.all())
                .isEmpty()) {
            worlds.reload();
        }
        Scheduler scheduler = new PaperScheduler(plugin);
        // One runner, wired once. Every seam the action engine offers is wired here, so a verb an
        // operator writes reaches the server instead of being discarded by a seam nobody filled in.
        this.effectsHeld = new Effects(
                plugin.getSLF4JLogger(),
                plugin.getServer(),
                scheduler,
                () -> Objects.requireNonNull(money, "money"),
                () -> java.util.Optional.ofNullable(messages),
                // The theme's roles and labels, in the reader's own language: a label is in small capitals
                // where that language writes them, as it is on every line of the language files. Before the
                // catalogue is built nothing resolves a reader, so the server's default answers.
                (reader, words) -> styler().tokens(
                                words,
                                messages == null
                                        ? settings.current().language().defaultLocale()
                                        : messages.localeOf(reader)));
        this.lanes = scheduler;
        reportLanguageProblems();

        FilePlayerLanguages chosen =
                FilePlayerLanguages.loadedFrom(plugin.getDataFolder().toPath().resolve("languages.conf"));
        this.store = chosen;

        // The resolver reads the settings on every call, so a reload changes what a player reads without
        // anything here being built again. uxmLang is asked first when a server runs it, and the lookup is a
        // service and not an import: this plugin works the same on a server that has never heard of it.
        LanguageResolver resolver =
                new LanguageResolver(() -> settings.current().language(), chosen, LanguageServices::registered);

        Messages messages = new Messages(styledCatalog(), resolver);
        this.messages = messages;
        settings.afterReload(this::reload);

        LanguageChoices choices = new LanguageChoices(
                this::foundLocales, resolver, settings.current().language());

        plugin.getServer().getPluginManager().registerEvents(new LanguageListener(resolver), plugin);
        // The store answers from memory and owes the disk a write. The write happens here, on a timer and
        // once more at shutdown, so a busy server never touches the disk on the thread that draws a message.
        this.saveTask = scheduler.asyncTimer(SAVE_PERIOD, SAVE_PERIOD, handle -> saveChoices());

        Database opened = openDatabase();
        this.database = opened;
        SqlPlotRepository repository =
                new SqlPlotRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        repository.load();
        this.plots = repository;
        SqlSlotRepository slotsBought =
                new SqlSlotRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        slotsBought.load();
        this.slots = slotsBought;
        this.owedRewards = new com.uxplima.plots.adapter.outbound.store.SqlOwedRewards(
                opened, settings.current().storage(), plugin.getSLF4JLogger());
        SqlMergeRepository joined =
                new SqlMergeRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        joined.load();
        this.merges = joined;
        SqlFeaturedRepository shown =
                new SqlFeaturedRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        shown.load();
        this.featuredStore = shown;
        // Everything above this line reads the store directly; everything below reads through here, so a
        // merged plot answers with its root and nothing else in the plugin has to know merges exist.
        PlotRepository resolved = new MergedPlots(repository, joined);
        this.resolvedPlots = resolved;
        SqlRatingRepository rated =
                new SqlRatingRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        rated.load();
        this.ratings = rated;
        SqlVisitRepository seen =
                new SqlVisitRepository(opened, settings.current().storage(), scheduler, plugin.getSLF4JLogger());
        seen.load();
        this.visits = seen;
        SqlLastSeen anywhere = new SqlLastSeen(opened, settings.current().storage(), plugin.getSLF4JLogger());
        anywhere.load();
        this.seenAnywhere = anywhere;
        plugin.getServer()
                .getPluginManager()
                .registerEvents(new LastSeenListener(anywhere, scheduler, Clock.systemUTC()), plugin);
        this.lastSeenRefresh = scheduler.asyncTimer(LAST_SEEN_REFRESH, LAST_SEEN_REFRESH, handle -> anywhere.load());
        SqlGuestbookRepository written =
                new SqlGuestbookRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        written.load();
        this.notes = written;
        SqlTipRepository paid = new SqlTipRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        paid.load();
        this.tips = paid;
        SqlContestEntryRepository entered =
                new SqlContestEntryRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        entered.load();
        this.entries = entered;
        SqlContestVoteRepository judged =
                new SqlContestVoteRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        judged.load();
        this.votes = judged;
        SqlContestResultRepository placed =
                new SqlContestResultRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        placed.load();
        this.results = placed;
        SqlReportRepository filed =
                new SqlReportRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        filed.load();
        this.reportsHeld = filed;
        SqlFollowRepository listening =
                new SqlFollowRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        listening.load();
        this.followsHeld = listening;
        SqlUnlockRepository bought =
                new SqlUnlockRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        bought.load();
        this.unlocks = bought;
        SqlSaleRepository market =
                new SqlSaleRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        market.load();
        this.saleRows = market;
        SqlRentRepository letting =
                new SqlRentRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        letting.load();
        this.rentRows = letting;
        // One of these, shared by the rent verbs and by the protection layer. The protection layer asks it
        // on every block event, so it reads a map and a clock and never a query.
        this.renting = new RentPlot(resolved, letting, Clock.systemUTC());
        // One of these, shared by the shop's till, the shop's list and every gate that asks whether
        // somebody may use a thing. Two would be two answers to one question.
        this.owning = new WhatTheyOwn(bought, this::holds, this::levelGrantsTheEntry, Clock.systemUTC());
        SqlArchiveRepository kept =
                new SqlArchiveRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        kept.load();
        this.archive = kept;
        // When somebody was last seen is the server's own record, so nothing here stores it and nothing
        // has to be swept: a plot expires because of a date the server already keeps.
        InactivePlots away = new InactivePlots(
                repository, this::lastSeenAnywhere, () -> settings.current().expiry(), Clock.systemUTC());
        this.inactive = away;
        PlotLevels levelling = new PlotLevels(
                Objects.requireNonNull(ratings, "ratings"),
                Objects.requireNonNull(visits, "visits"),
                Objects.requireNonNull(tips, "tips"),
                Objects.requireNonNull(results, "results"),
                levels::curve,
                levels::weights);
        this.levelling = levelling;
        PlotLimits limits = new PermissionPlotLimits(
                plugin.getServer(),
                worlds,
                () -> settings.current().limits(),
                player -> earnedPlotsBy(player, repository, levelling),
                player -> Objects.requireNonNull(slots, "the slots are built with the stores")
                        .of(player));

        PlayerDirectory directory = new PlayerDirectory(plugin.getServer(), player -> {
            SqlLastSeen network = seenAnywhere;
            return network == null ? java.util.Optional.empty() : network.name(player);
        });
        Following listeners = new Following(listening, Clock.systemUTC());
        this.following = listeners;
        FollowNotices telling = new FollowNotices(
                listeners,
                repository,
                levelling,
                effects(),
                plugin.getServer(),
                directory::of,
                () -> settings.current().follows().lines());
        this.notices = telling;
        // A level is worked out rather than stored, so nothing happens at the moment one changes and
        // somebody has to look. This looks at the builders people follow and nothing else, so it costs the
        // size of the social graph rather than the size of the world.
        Duration watch = settings.current().follows().watchEvery();
        this.followWatch = scheduler.asyncTimer(watch, watch, handle -> telling.watchLevels());
        PlotLocations locations = new PlotLocations(worlds, this::sameBuild);
        // Built here rather than with the commands, because the protection layer asks it on every block
        // event and the protection layer is wired first.
        BuildSessions sessions =
                new BuildSessions(resolved, () -> settings.current().sessions(), Clock.systemUTC());
        this.sessions = sessions;
        // The protection layer asks this on every block event, so it reads two maps and a clock and never
        // a database: the entries are in memory, the contests are in memory, and a phase is worked out.
        ContestFreeze frozen = new ContestFreeze(
                Objects.requireNonNull(entries, "entries"),
                contests,
                Clock.systemUTC(),
                (contest, since) -> {
                    // No result store means nothing can be settled, and a freeze that waited on one
                    // would never lift. Read as settled.
                    SqlContestResultRepository stored = results;
                    return stored == null || stored.settled(contest, since);
                },
                plot -> {
                    ContestArchive keeping = contestArchive;
                    return keeping == null ? Optional.empty() : keeping.photographing(plot);
                },
                this::buildOf);
        this.freeze = frozen;
        PlotPresence standing = new PlotPresence(locations, Clock.systemUTC(), this::buildOf);
        this.presence = standing;
        plugin.getServer().getPluginManager().registerEvents(standing, plugin);
        PlotChat channel = new PlotChat();
        this.chat = channel;
        VisitCounter counting = new VisitCounter(
                standing, repository, seen, () -> settings.current().visits(), Clock.systemUTC());
        Duration sweep = settings.current().visits().sweepEvery();
        this.visitSweep = scheduler.asyncTimer(sweep, sweep, handle -> counting.sweep());
        ChangedPlots built = new ChangedPlots(
                () -> settings.current().snapshots().scheduled().on());
        this.changedPlots = built;
        plugin.getServer().getPluginManager().registerEvents(new PlotChangeListener(locations, built), plugin);
        ScheduledSnapshots photographing = new ScheduledSnapshots(
                built,
                resolved,
                worlds,
                // Read when the timer fires and not now. A method reference checks its receiver the moment it
                // is made, and the snapshot runner is built with the commands, further down this method: the
                // eager form threw here and the plugin never enabled on a real server.
                (plot, world) -> Objects.requireNonNull(snapshots, "the snapshot runner is built with the commands")
                        .takeOnTheTimer(plot, world),
                () -> settings.current().snapshots().scheduled());
        // A minute when it is off, so an operator who turns it on with a reload does not have to restart.
        // The sweep reads one boolean and stops, which is what a switched off feature should cost.
        Duration photographs = settings.current().snapshots().scheduled().on()
                ? settings.current().snapshots().scheduled().every()
                : Duration.ofMinutes(1L);
        this.snapshotSweep = scheduler.asyncTimer(photographs, photographs, handle -> photographing.sweep());
        // The rights are already gone by the time this runs, because a session reads as over off the clock
        // the moment anybody asks. This exists to tell the people who were building.
        this.sessionSweep = scheduler.asyncTimer(
                SESSION_SWEEP, SESSION_SWEEP, handle -> tellWhoseSessionEnded(messages, sessions.sweep()));
        // A sign is sent now, never spawned, but an older build spawned them as entities saved with the
        // world. Each carried this plugin's name, so one a crash left standing is taken down as its chunk
        // loads. Another plugin's displays are never touched.
        new HologramManager(plugin.getName()).sweepLeftoversAsTheyLoad(plugin);
        // Everything a plot's personality does is sent to a player, so it follows people rather than
        // plots: the tick asks where everybody is and brings what they are being sent into line.
        PlotFeeling felt = new PlotFeeling(
                plugin.getServer(),
                standing,
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                feelings,
                () -> settings.current().ambienceCount(),
                Clock.systemUTC(),
                plugin.getSLF4JLogger());
        this.feeling = felt;
        this.feelingTick = scheduler.globalTimer(FEELING_TICK, FEELING_TICK, handle -> felt.tick());
        SqlAcrossServers estateWorlds = new SqlAcrossServers(
                opened,
                settings.current().storage(),
                Clock.systemUTC(),
                settings.current().network().stale());
        estateWorlds.load();
        this.whereEverythingIs = estateWorlds;
        this.across = new CrossServerVisits(
                plugin,
                estateWorlds,
                messages,
                scheduler,
                () -> settings.current().network().handoffWithin(),
                Clock.systemUTC(),
                plugin.getSLF4JLogger());
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CrossServerVisits.channel());
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new ArrivalListener(
                                Objects.requireNonNull(across, "the estate is built with the stores"),
                                scheduler,
                                world -> worlds.find(world).isPresent(),
                                (arriving, plot) -> Objects.requireNonNull(travel, "travel is built with the commands")
                                        .goToPlot(arriving, plot)),
                        plugin);
        // The game mode a world asks for. Built here and not with the menus, because it answers a join
        // and a world change, and both can happen before anybody opens a window.
        GameModes modes = new GameModes(worlds, plugin.getServer(), effects(), messages);
        this.gameModes = modes;
        plugin.getServer().getPluginManager().registerEvents(new GameModeListener(modes), plugin);
        // Generating ahead. The floor is read off the server every pass, so the work stops on its own the
        // moment the server is busy and starts again on its own when it is not.
        GenerateAhead generating = new GenerateAhead(
                worlds,
                new AsyncChunks(plugin.getServer(), scheduler, this::sayOnce),
                new PregenFiles(WorldFolders.forServer(plugin.getServer()), this::sayOnce),
                () -> plugin.getServer().getTPS()[0]);
        this.ahead = generating;
        this.aheadTick = scheduler.globalTimer(AHEAD_TICK, AHEAD_TICK, handle -> generating.tick());
        // Written again on a timer rather than once at boot. A server that crashes never gets to say it
        // is leaving, so nothing may depend on it saying so: its rows simply stop being refreshed.
        String meOnTheWire = nameOnTheWire(settings.current().network());
        this.hereIAm = scheduler.asyncTimer(
                Duration.ZERO,
                HERE_I_AM,
                handle -> estateWorlds.hereIAm(
                        meOnTheWire,
                        worlds.all().stream()
                                .map(com.uxplima.plots.domain.world.PlotWorldSpec::world)
                                .toList()));
        // The other servers. A server on its own gets one that does nothing, which is what most of them
        // run for ever and costs one method call per change.
        PluginSettings.Network network = settings.current().network();
        Estate others;
        if (network.overRedis()) {
            others = overRedis(network, plugin.getSLF4JLogger());
        } else if (network.alone()) {
            others = new AloneEstate();
        } else {
            TableEstate table = new TableEstate(
                    opened,
                    settings.current().storage(),
                    nameOnTheWire(network),
                    Clock.systemUTC(),
                    network.keepFor(),
                    plugin.getSLF4JLogger());
            table.start();
            this.estatePoll = scheduler.asyncTimer(network.every(), network.every(), handle -> table.poll());
            // Held so the doctor can read the mark. A network that has stopped talking looks exactly like
            // a network with nothing to say, and the mark is the only sign of life there is.
            this.estateTable = table;
            others = table;
        }
        this.estate = others;
        // Every answer is the same shape: read it again. A message says what changed and never what it
        // changed to, so the only thing to do about one is to go and look.
        others.listen(new HeardFromTheEstate(
                        repository::load,
                        () -> {
                            rated.load();
                            judged.load();
                        },
                        () -> {
                            entered.load();
                            placed.load();
                        },
                        () -> {
                            bought.load();
                            slotsBought.load();
                        },
                        plugin.getSLF4JLogger())
                .asListener());
        Announcements toDiscord = new Announcements(
                plugin.getDataFolder().toPath().resolve(Announcements.FILE),
                scheduler,
                this::sayOnce,
                plugin.getSLF4JLogger());
        this.announcements = toDiscord;
        // A phase is worked out from the clock, so nothing changes at the moment one does and something
        // has to look. This is the cheapest watch in the plugin: a handful of files and a comparison.
        ContestWatch watching = new ContestWatch(
                contests::all,
                Objects.requireNonNull(entries, "entries"),
                toDiscord,
                contests::effectsOf,
                effects(),
                scheduler,
                plugin.getServer(),
                Clock.systemUTC(),
                plugin.getSLF4JLogger());
        this.contestWatch = watching;
        this.contestWatchTick = scheduler.asyncTimer(CONTEST_WATCH, CONTEST_WATCH, handle -> watching.sweep());
        // One bar per contest and language rather than per player, and everything in it worked out from
        // the clock on every pass. Nothing is counted down, so a restart needs no catching up.
        ContestBossBar bars = new ContestBossBar(
                plugin.getServer(),
                messages,
                Objects.requireNonNull(entries, "entries"),
                contests::all,
                world -> worlds.find(world).isPresent(),
                () -> settings.current().bars(),
                Clock.systemUTC());
        this.bossBars = bars;
        // On the global region, because it reads the roster and shows bars to players.
        this.barTick = scheduler.globalTimer(BAR_TICK, BAR_TICK, handle -> bars.tick());
        // Nothing here decides whether a contest is over: it asks, and the answer is the clock and the
        // result store. A server down through the whole judging phase settles on the first sweep after it
        // comes back, and one that crashed halfway through paying settles nothing twice.
        ContestSettlement settlement = new ContestSettlement(
                new SettleContest(
                        new JudgeEntry(
                                Objects.requireNonNull(entries, "entries"),
                                Objects.requireNonNull(votes, "votes"),
                                (player, plot) -> Duration.ofSeconds(standing.secondsIn(player, plot)),
                                this::isAJudge,
                                Clock.systemUTC(),
                                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores")),
                        Objects.requireNonNull(results, "results"),
                        Clock.systemUTC()),
                contests,
                contests::ladderOf,
                this::potOf,
                Objects.requireNonNull(money, "money"),
                new Payments(scheduler),
                effects(),
                messages,
                plugin.getServer(),
                scheduler,
                (winner, place) -> telling.tell(winner, Milestone.PLACED, place),
                keeping(new ContestArchive(
                        Objects.requireNonNull(archive, "the archive is built with the stores"),
                        new ArchiveFiles(plugin.getDataFolder().toPath().resolve(ARCHIVE)),
                        operations(scheduler)::snapshotOf,
                        worlds,
                        scheduler,
                        Clock.systemUTC(),
                        plugin.getSLF4JLogger(),
                        this::squaresOf))::keep,
                new ContestGroundReturn(
                        Objects.requireNonNull(entries, "entries"),
                        repository,
                        worlds,
                        (plot, world, finished) -> operations(scheduler)
                                .reset(plot, world, false, outcome -> finished.accept(outcome.finished())),
                        Clock.systemUTC(),
                        plugin.getSLF4JLogger())::settle,
                this::forgetTheRun,
                (contest, result) -> {
                    tellTheEstate(Change.CONTEST, contest.id());
                    Announcements said = announcements;
                    if (said != null) {
                        said.say(
                                Announcement.CONTEST_RESULT,
                                java.util.Map.of(
                                        "contest",
                                        contest.name(),
                                        "winner",
                                        result.team()
                                                .orElseGet(() -> directory.of(result.builders()
                                                        .iterator()
                                                        .next())),
                                        "place",
                                        String.valueOf(result.place()),
                                        "score",
                                        String.format(java.util.Locale.ROOT, "%.2f", result.score())));
                    }
                },
                Objects.requireNonNull(owedRewards, "the owed prizes are built with the stores"),
                plugin.getSLF4JLogger());
        this.settleSweep = scheduler.asyncTimer(SETTLE_SWEEP, SETTLE_SWEEP, handle -> settlement.sweep());
        // A winner who was away when their contest closed is paid the next time they join.
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new OwedRewardsListener(
                                Objects.requireNonNull(owedRewards, "the owed prizes are built with the stores"),
                                Objects.requireNonNull(money, "money"),
                                new Payments(scheduler),
                                messages,
                                scheduler,
                                id -> contests.find(id)
                                        .map(com.uxplima.plots.domain.contest.ContestSpec::name)
                                        .orElse(id),
                                plugin.getSLF4JLogger()),
                        plugin);
        // Requirement seventy seven. Everything it needs was written and nothing called it: the rules, the
        // three states, the query and both lines, and a player came back after three months to plots on
        // the staff's list having never been told anything.
        ExpiryNotices warning = new ExpiryNotices(
                away,
                plugin.getServer(),
                messages,
                () -> settings.current().expiry(),
                scheduler,
                Clock.systemUTC(),
                this::lastSeenAnywhere);
        plugin.getServer().getPluginManager().registerEvents(warning, plugin);
        Duration warningEvery = settings.current().expiry().tellEvery();
        this.expiryTell = scheduler.asyncTimer(warningEvery, warningEvery, handle -> warning.sweep());
        PlotAccess access = new PlotAccess(
                locations,
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                () -> settings.current().protection(),
                sessions,
                frozen,
                new ContestGround(Objects.requireNonNull(entries, "entries"), contests::all, Clock.systemUTC()),
                Objects.requireNonNull(renting, "renting is built with the stores"));
        Refusals refusals = new Refusals(
                messages, effects(), directory::of, () -> settings.current().protection());
        // The world editors. An edit goes through no event a listener can see, so this is the only thing
        // in the plugin that closes that hole. Requirement twenty nine: neither editor is required, and the
        // library asks whether one is installed before it loads a single WorldEdit type (0.125.0), so a server
        // with neither gets a guard that does nothing.
        EditGuard editing = EditGuard.forServer();
        editing.install(new EditBoundaries(
                locations,
                worlds,
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                edit -> tellThemTheEditStopped(scheduler, refusals, edit),
                Objects.requireNonNull(freeze, "the freeze is built with the stores")::isFrozen,
                () -> settings.current().protection().forbiddenBlocks()));
        this.editGuard = editing;
        // FastAsyncWorldEdit, as it ships, refuses an edit outside a region some plugin named. The boundary above
        // is the exact rule and this is the region around it: the build a player stands in, when they may build.
        this.faweRegions = FastAsyncWorldEditRegions.install(
                        new EditRegions(
                                locations,
                                worlds,
                                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                                Objects.requireNonNull(freeze, "the freeze is built with the stores")::isFrozen,
                                this::squaresOf),
                        plugin.getServer().getPluginManager(),
                        plugin.getSLF4JLogger())
                .orElse(null);
        if (fastAsyncWorldEditRefusesEveryEdit()) {
            // Said once, where an operator reads first. The doctor says it too, for the one who runs it.
            plugin.getSLF4JLogger()
                    .warn("FastAsyncWorldEdit refuses every edit outside a region registered with it, and plots"
                            + " could not register one, so no player can edit in a plot world. Set region-restrictions"
                            + " to false in its config.yml: this plugin holds an edit inside the plot itself.");
        }
        PlotFlagLookup flagLookup = new PlotFlagLookup(
                locations,
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                this::levelUnlocksTheFlag);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new PlotProtectionListener(access, refusals, flagLookup, new PlotBoundaries(locations)),
                        plugin);
        // The entry flag. It has to hold against walking as well as against a teleport: a plot that
        // refuses a visit command and lets anybody stroll in over the wall is a plot that is not closed.
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new EntryListener(
                                flagLookup,
                                (player, at) -> access.decide(player, at, com.uxplima.plots.domain.TrustGrade.BUILD)
                                        .allowed()),
                        plugin);
        this.workNotices = new WorkNotices(
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                plugin.getServer(),
                messages,
                effects(),
                scheduler,
                () -> settings.current().work().onHeld());
        RedstoneLimiter redstone = new RedstoneLimiter(
                () -> settings.current().protection().redstone(),
                // Told once per pause. Switching a plot off is half of what an operator needs;
                // the other half is that its owner and the staff know which plot it was.
                new LagNotices(
                        Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                        plugin.getServer(),
                        messages,
                        effects(),
                        scheduler,
                        () -> settings.current().protection().redstone().onPaused())::paused,
                plugin.getSLF4JLogger(),
                Clock.systemUTC());
        this.redstone = redstone;
        plugin.getServer()
                .getPluginManager()
                .registerEvents(new WorldFlagListener(flagLookup, locations, redstone), plugin);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(new EntityLimitListener(locations, flagLookup, refusals, this::squaresOf), plugin);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new CrashItemListener(
                                locations,
                                messages,
                                effects(),
                                () -> settings.current().items(),
                                () -> settings.current().itemTaken(),
                                plugin.getSLF4JLogger()),
                        plugin);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new ForbiddenBlockListener(
                                flagLookup,
                                refusals,
                                () -> settings.current().protection().forbiddenBlocks()),
                        plugin);
        // A counter per plot is dropped once that plot has gone quiet, so a server that has run for a
        // month does not hold one for every plot anybody has ever wired.
        this.redstoneSweep = scheduler.asyncTimer(IDLE_SWEEP, IDLE_SWEEP, handle -> redstone.forgetIdle());
        plugin.getServer().getPluginManager().registerEvents(new PlayerFlagListener(flagLookup), plugin);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new PlotChatListener(channel, standing, flagLookup, messages, plugin.getServer()), plugin);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new BoundaryListener(
                                new PlotBoundaries(locations),
                                () -> settings.current().protection().crossBoundary()),
                        plugin);

        registerCommands(scheduler, messages, choices, repository, limits, directory, locations);
        // Built after the commands, because each of these takes something the commands build: the words a
        // sign says, the boards a planted board draws, and the picture taker and wall marker a release uses.
        // Built before them, they read those as null, and the plugin failed to enable on a real server.
        // A sign and a board line are sent to each player near them, never spawned, and asked for that player's
        // words on every frame, so a language they choose reaches a sign they already see on its own.
        HologramPackets hologramPackets = ServerHologramPackets.orNone(plugin);
        PlotSigns wearing = new PlotSigns(
                plugin.getServer(),
                scheduler,
                hologramPackets,
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                worlds,
                Objects.requireNonNull(vocabulary, "the vocabulary is built while the commands are"),
                signs(),
                () -> settings.current().signRadius(),
                // A sign line written as @key reads in each viewer's own language. A line written in the file
                // has the theme's roles in it too, and only the catalogue is painted when it loads, so the
                // line is painted here; a catalogue line is already painted and comes through unchanged.
                (viewer, line) -> styler().tokens(messages.expandLine(viewer, line), messages.localeOf(viewer)));
        this.signs = wearing;
        this.signSweep = scheduler.globalTimer(SIGN_SWEEP, SIGN_SWEEP, handle -> wearing.sweep());
        // The boards standing in the world, which is the second of the three places a board reaches and
        // the only one a player meets without asking for it.
        // The listener that routes a click on a board line. Registered once; the plugin manager takes it
        // down with everything else this plugin registered when it disables.
        PacketHologramClicks clicks = new PacketHologramClicks(scheduler);
        plugin.getServer().getPluginManager().registerEvents(clicks, plugin);
        BoardPosts planted = new BoardPosts(plugin.getDataFolder().toPath().resolve(BoardPosts.FILE), this::sayOnce);
        this.boardPosts = planted;
        BoardSigns standingBoards = new BoardSigns(
                plugin.getServer(),
                scheduler,
                hologramPackets,
                clicks,
                planted,
                Objects.requireNonNull(boards, "the boards are built with the commands"),
                (who, plot) -> scheduler.async(() -> Objects.requireNonNull(travel, "travel is built with the commands")
                        .goToPlot(who, plot)),
                // A board line is drawn once for everybody who passes, so it is painted in the server's language.
                line -> styler().tokens(line, settings.current().language().defaultLocale()));
        this.boardSigns = standingBoards;
        this.boardSignTick = scheduler.globalTimer(BOARD_SIGN_TICK, BOARD_SIGN_TICK, handle -> standingBoards.redraw());
        PlotRelease releasing = new PlotRelease(
                away,
                new AbandonPlot(
                        repository,
                        Objects.requireNonNull(ratings, "ratings"),
                        Objects.requireNonNull(visits, "visits"),
                        Objects.requireNonNull(notes, "notes"),
                        Objects.requireNonNull(tips, "tips"),
                        Objects.requireNonNull(reportsHeld, "reports"),
                        Objects.requireNonNull(saleRows, "sales"),
                        Objects.requireNonNull(rentRows, "rents"),
                        this::breakUpTheGroup),
                Objects.requireNonNull(snapshots, "the snapshot runner is built with the commands"),
                worlds,
                Objects.requireNonNull(claimedWalls, "the wall marker is built with the commands"),
                () -> settings.current().expiry(),
                messages,
                plugin.getSLF4JLogger());
        this.releasing = releasing;
        this.releaseSweep = scheduler.asyncTimer(RELEASE_SWEEP, RELEASE_SWEEP, handle -> releasing.sweep());
        installMenus(scheduler, messages, repository, directory);
        publishPlaceholders(repository, limits, standing);
    }

    /**
     * Who a placeholder is read for, so its words are in their language.
     *
     * <p>A scoreboard asks for somebody who is here. A placeholder asked for somebody who is not reads in the
     * server's own language, which is what nobody in particular reads.
     */
    private net.kyori.adventure.audience.Audience readerOf(java.util.UUID player) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online == null ? net.kyori.adventure.audience.Audience.empty() : online;
    }

    /**
     * Offer what this plugin knows to PlaceholderAPI, when that plugin is there.
     *
     * <p>The library owns the expansion and only touches PlaceholderAPI when it is installed, so this is
     * not guarded here and nothing loads early because of it. The way to take it down again is held, so a
     * reload does not leave a second expansion beside the first.
     */
    private void publishPlaceholders(PlotRepository repository, PlotLimits limits, Standing standing) {
        this.unpublish = PlaceholderExpansions.registered(
                        PlotPlaceholders.IDENTIFIER,
                        new PlaceholderRegistry()
                                .fallback(new PlotPlaceholders(
                                        Objects.requireNonNull(vocabulary, "the vocabulary is built with the commands"),
                                        standing,
                                        repository,
                                        limits,
                                        Objects.requireNonNull(boards, "the boards are built with the stores"),
                                        new ContestWords(
                                                contests::all,
                                                Objects.requireNonNull(entries, "entries"),
                                                Clock.systemUTC(),
                                                Objects.requireNonNull(messages, "messages"),
                                                this::readerOf))),
                        "UXPLIMA",
                        plugin.getPluginMeta().getVersion())
                .orElse(null);
    }

    /**
     * What this plugin says about itself when an operator asks.
     *
     * <p>Asked for on every run rather than built once, so a reload that fixed a file is a doctor run that
     * says so. Every check is read only, which is why the branch runs the whole list on the lane.
     */
    private java.util.List<com.uxplima.uxmlib.health.HealthCheck> healthChecks() {
        return java.util.List.of(
                PluginHealth.configuration(() -> settings.current().plots().nameMaxLength()),
                PluginHealth.worlds(worlds::count, this::worldsReachable),
                PluginHealth.worldShapes(worlds::refusedShapes),
                PluginHealth.noteFilter(noteFilters()::filteredBy),
                PluginHealth.shopOffers(this::offersNoWorldWears, () -> worlds.count() == 0 && worldsReachable() > 0),
                PluginHealth.whatIsHeld(
                        () -> changedPlots == null ? 0 : changedPlots.waiting(),
                        () -> freeze == null ? 0 : freeze.letGo(),
                        () -> presence == null ? 0 : presence.following()),
                PluginHealth.estate(() -> estateTable == null
                        ? java.util.Optional.<Long>empty()
                        : java.util.Optional.of(estateTable.lastSeen())),
                PluginHealth.gameModes(
                        () -> gameModes == null ? java.util.Optional.<String>empty() : gameModes.anyForcing()),
                PluginHealth.generatingAhead(() -> ahead == null ? java.util.List.<String>of() : ahead.progress()),
                PluginHealth.galleryRows(() -> featuring == null ? "the rows are not built yet" : featuring.said()),
                PluginHealth.worldEdits(
                        () -> {
                            EditGuard guard = editGuard;
                            if (guard == null || !guard.isAvailable()) {
                                return "no world editor is installed, so there is nothing to hold";
                            }
                            long guarded = worlds.all().stream()
                                    .filter(com.uxplima.plots.domain.world.PlotWorldSpec::guardEdits)
                                    .count();
                            return PluginHealth.worldEditSaying(guard.pluginName(), guarded, worlds.count());
                        },
                        this::fastAsyncWorldEditRefusesEveryEdit),
                PluginHealth.boardPosts(
                        () -> boardPosts == null ? 0 : boardPosts.count(),
                        () -> boardSigns == null ? 0 : boardSigns.standing()),
                PluginHealth.honours(() -> honours == null ? 0 : honours.honoured()),
                PluginHealth.tags(tags::count),
                PluginHealth.storage(
                        () -> {
                            Database opened = database;
                            return opened != null && opened.ping();
                        },
                        () -> {
                            Database opened = database;
                            com.uxplima.uxmlib.storage.sql.StorageSettings openedWith = storageOpened;
                            return opened == null || openedWith == null ? "not open" : openedWith.describe(opened);
                        }),
                PluginHealth.plots(() -> {
                    SqlPlotRepository held = plots;
                    return held == null ? 0 : held.size();
                }),
                PluginHealth.redstone(() -> {
                    RedstoneLimiter counting = redstone;
                    return counting == null ? 0 : counting.watching();
                }),
                PluginHealth.work(() -> {
                    PlotWorkQueue queue = workQueue;
                    return queue == null ? 0 : queue.busyPlots();
                }),
                PluginHealth.contests(contests::count),
                PluginHealth.levels(levels::levels),
                PluginHealth.estateWorlds(this::worldsReachable),
                PluginHealth.estate(
                        () -> {
                            Estate others = estate;
                            return others == null ? "none" : others.name();
                        },
                        () -> {
                            Estate others = estate;
                            return others == null || others.healthy();
                        }),
                PluginHealth.discord(
                        () -> {
                            Announcements toDiscord = announcements;
                            return toDiscord == null ? 0 : toDiscord.wiredUp();
                        },
                        Announcement.values().length,
                        () -> {
                            ContestWatch watching = contestWatch;
                            return watching == null ? 0 : watching.watching();
                        }),
                PluginHealth.slots(() -> {
                    SqlSlotRepository bought = slots;
                    return bought == null ? 0 : bought.buyers();
                }),
                PluginHealth.crashItems(() -> settings.current().items().on().size(), ItemRule.values().length),
                PluginHealth.templates(
                        () -> new TemplateFiles(plugin.getDataFolder().toPath().resolve(TEMPLATES)).count()),
                PluginHealth.merges(() -> {
                    SqlMergeRepository joined = merges;
                    return joined == null ? 0 : joined.size();
                }),
                PluginHealth.lettings(
                        () -> {
                            SqlRentRepository letting = rentRows;
                            return letting == null ? 0 : letting.offerCount();
                        },
                        () -> {
                            SqlRentRepository letting = rentRows;
                            return letting == null ? 0 : letting.tenancyCount();
                        }),
                PluginHealth.market(() -> {
                    SqlSaleRepository market = saleRows;
                    return market == null ? 0 : market.size();
                }),
                PluginHealth.shop(feelings::size, () -> {
                    SqlUnlockRepository bought = unlocks;
                    return bought == null ? 0 : bought.size();
                }),
                PluginHealth.signs(() -> signs().lineCount(), () -> {
                    PlotSigns wearing = signs;
                    return wearing == null ? 0 : wearing.standing();
                }),
                PluginHealth.personality(feelings::size, () -> {
                    PlotFeeling felt = feeling;
                    return felt == null ? 0 : felt.feeling();
                }),
                PluginHealth.bars(() -> {
                    ContestBossBar drawn = bossBars;
                    return drawn == null ? 0 : drawn.showing();
                }),
                PluginHealth.viewing(() -> settings.current().viewing().plots().size(), () -> {
                    ViewingPlots showing = viewingPlots;
                    return showing == null ? 0 : showing.usable();
                }),
                PluginHealth.archive(() -> {
                    SqlArchiveRepository kept = archive;
                    return kept == null ? 0 : kept.size();
                }),
                PluginHealth.follows(
                        () -> {
                            SqlFollowRepository listening = followsHeld;
                            return listening == null ? 0 : listening.size();
                        },
                        () -> {
                            FollowNotices telling = notices;
                            return telling == null ? 0 : telling.watching();
                        }),
                PluginHealth.reports(() -> {
                    SqlReportRepository filed = reportsHeld;
                    return filed == null ? 0 : filed.openCount();
                }),
                PluginHealth.entries(() -> {
                    SqlContestEntryRepository entered = entries;
                    return entered == null ? 0 : entered.size();
                }),
                PluginHealth.contestVotes(() -> {
                    SqlContestVoteRepository judged = votes;
                    return judged == null ? 0 : judged.size();
                }),
                PluginHealth.contestResults(() -> {
                    SqlContestResultRepository placed = results;
                    return placed == null ? 0 : placed.size();
                }),
                PluginHealth.sessions(() -> {
                    BuildSessions open = sessions;
                    return open == null ? 0 : open.count();
                }),
                PluginHealth.placeholders(() -> unpublish != null),
                PluginHealth.currencies(
                        () -> {
                            CurrencyFiles held = money;
                            return held == null ? 0 : held.count();
                        },
                        () -> {
                            CurrencyFiles held = money;
                            return held == null ? 0 : held.ready();
                        }),
                PluginHealth.tips(() -> {
                    SqlTipRepository paid = tips;
                    return paid == null ? 0 : paid.size();
                }),
                PluginHealth.notes(() -> {
                    SqlGuestbookRepository written = notes;
                    return written == null ? 0 : written.size();
                }),
                PluginHealth.visits(() -> {
                    SqlVisitRepository seen = visits;
                    return seen == null ? 0 : seen.size();
                }),
                PluginHealth.windows(() -> {
                    Windows open = windows;
                    return open == null ? 0 : open.count();
                }));
    }

    /**
     * Give back everything that the server does not take back by itself. A reload disables and enables the
     * plugin again, so anything left open here is leaked once per reload.
     *
     * <p>Closed in the reverse order of {@link #wire()}: the timer first, so the last write is this one and
     * not a task that runs while the server is already tearing the plugin down.
     */
    void shutdown() {
        // The skill source holds this server's plugins, and a reload that kept it would read the old ones.
        Operands.forgetEverything();
        if (unpublish != null) {
            unpublish.run();
            unpublish = null;
        }
        if (menuClicks != null) {
            menuClicks.uninstall();
            menuClicks = null;
        }
        if (menus != null) {
            menus.shutdown();
            menus = null;
        }
        if (faweRegions != null) {
            // Before the store closes, for the same reason as the boundary below.
            try {
                faweRegions.close();
            } catch (Exception failure) {
                plugin.getSLF4JLogger().warn("Could not take the plots off FastAsyncWorldEdit", failure);
            }
            faweRegions = null;
        }
        if (editGuard != null) {
            // Taken off the editor's event bus before the plugin goes. A rule left on it would be a rule
            // reading a plot store that has been closed, on the next edit anybody made.
            editGuard.uninstall();
            editGuard = null;
        }
        if (aheadTick != null) {
            aheadTick.cancel();
            aheadTick = null;
        }
        if (ahead != null) {
            // Where every world got to, written down before the plugin goes. A restart that lost it would
            // walk the same chunks again, which is slow and harmless, and there is no reason to pay it.
            ahead.rest();
            ahead = null;
        }
        Guis.uninstall();
        contestEditor = null;
        if (closeTextInput != null) {
            closeTextInput.run();
            closeTextInput = null;
        }
        if (anvil != null) {
            anvil.uninstall();
            anvil = null;
        }
        if (hereIAm != null) {
            hereIAm.cancel();
            hereIAm = null;
        }
        across = null;
        whereEverythingIs = null;
        estateTable = null;
        if (estatePoll != null) {
            estatePoll.cancel();
            estatePoll = null;
        }
        if (estate != null) {
            // The poll is stopped first and the transport closed second, so nothing is in flight when its
            // listeners go. A reload that only dropped this reference left the client's own threads
            // running and its subscription live, handing frames to closures over stores that had shut.
            estate.close();
            estate = null;
        }
        if (contestWatchTick != null) {
            contestWatchTick.cancel();
            contestWatchTick = null;
        }
        contestWatch = null;
        announcements = null;
        if (signSweep != null) {
            signSweep.cancel();
            signSweep = null;
        }
        if (boardSignTick != null) {
            boardSignTick.cancel();
            boardSignTick = null;
        }
        if (boardSigns != null) {
            // Taken down before the plugin goes. A board left standing is a row of entities nothing owns,
            // with a click nothing answers.
            boardSigns.takeEverythingDown();
            boardSigns = null;
        }
        boardPosts = null;
        if (signs != null) {
            // Taken down before the plugin goes. A hologram left standing is an entity nothing owns,
            // ticking in a chunk nobody is in, until somebody finds it a month later.
            signs.takeEverythingDown();
            signs = null;
        }
        if (feelingTick != null) {
            feelingTick.cancel();
            feelingTick = null;
        }
        if (feeling != null) {
            // Everybody's hour and sky put back before the plugin goes. A reload that left them would
            // leave every player standing in a plot at midnight until they logged out.
            feeling.stop();
            feeling = null;
        }
        if (barTick != null) {
            barTick.cancel();
            barTick = null;
        }
        if (bossBars != null) {
            // Taken off every screen before the plugin goes. A bar let go of without being hidden stays on
            // the screen of whoever was looking at it until they reconnect, which on a reload is everybody.
            bossBars.hideEverything();
            bossBars = null;
        }
        if (viewingSweep != null) {
            viewingSweep.cancel();
            viewingSweep = null;
        }
        if (followWatch != null) {
            followWatch.cancel();
            followWatch = null;
        }
        if (boardRefresh != null) {
            boardRefresh.cancel();
            boardRefresh = null;
        }
        if (lastSeenRefresh != null) {
            lastSeenRefresh.cancel();
            lastSeenRefresh = null;
        }
        if (releaseSweep != null) {
            releaseSweep.cancel();
            releaseSweep = null;
        }
        if (settleSweep != null) {
            settleSweep.cancel();
            settleSweep = null;
        }
        if (sessionSweep != null) {
            sessionSweep.cancel();
            sessionSweep = null;
        }
        if (expiryTell != null) {
            expiryTell.cancel();
            expiryTell = null;
        }
        if (snapshotSweep != null) {
            snapshotSweep.cancel();
            snapshotSweep = null;
        }
        if (changedPlots != null) {
            changedPlots.forgetAll();
            changedPlots = null;
        }
        if (visitSweep != null) {
            visitSweep.cancel();
            visitSweep = null;
        }
        if (redstoneSweep != null) {
            redstoneSweep.cancel();
            redstoneSweep = null;
        }
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        saveChoices();
        store = null;
    }

    /**
     * Write the language a player chose, when there is one to write.
     *
     * <p>A failed write must not stop a shutdown, so the reason goes to the console and the server carries
     * on. The operator needs to see it, because a lost choice is a player who has to choose again.
     */
    private void saveChoices() {
        FilePlayerLanguages open = store;
        if (open == null || !open.dirty()) {
            return;
        }
        try {
            open.save();
        } catch (RuntimeException unwritable) {
            plugin.getSLF4JLogger().warn("Cannot write the language store.", unwritable);
        }
    }

    /**
     * Open the database and bring the schema up to date.
     *
     * <p>Through {@code SchemaMigrations} rather than the library's own loader: an empty migration list
     * reads as a finished run, so a plugin whose schema did not survive the jar enables cleanly, makes no
     * table and fails at the first player. The guard turns that into a start that says why.
     */
    private Database openDatabase() {
        StorageSettings storage = settings.current().storage();
        Database opened = storage.open(plugin.getDataFolder().toPath(), plugin.getName());
        this.storageOpened = storage;
        Consumer<Database> migrate =
                into -> SchemaMigrations.apply(storage, into, getClass().getClassLoader());
        // Migrated here, and on the start that moves off the SQLite file filled from it, when the storage block
        // asks with copy-from-file.
        StorageCopy.atStart(storage, plugin.getDataFolder().toPath(), migrate, opened);
        return opened;
    }

    private void registerCommands(
            Scheduler scheduler,
            Messages messages,
            LanguageChoices choices,
            SqlPlotRepository repository,
            PlotLimits limits,
            PlayerDirectory directory,
            PlotLocations locations) {
        // commands.conf names every command. @FromConfig carries only a key, and this replacer
        // rewrites it into the @Command the DSL expects. A handler must never also declare
        // @Command: uxmLib keeps a declared annotation over a produced one, so the file would be
        // read and then ignored, which is worse than not reading it at all.
        ConfiguredCommands commands =
                ConfiguredCommands.load(plugin.getDataFolder().toPath().resolve("commands.conf"));
        this.named = commands;
        this.menuLocations = locations;
        ParamResolvers resolvers = ParamResolvers.withDefaults()
                .messages(CommandMessages.fromCatalogue(messages))
                .replacer(FromConfig.class, commands.replacer())
                .suggestions(LanguageSuggestions.KEY, new LanguageSuggestions(choices))
                .suggestions(ListedSuggestions.DESIGNS, new ListedSuggestions(designs::names))
                .suggestions(ListedSuggestions.TEMPLATES, new ListedSuggestions(designDesk(scheduler)::templates));

        if (commands.isEnabled(PlotCommand.KEY, "plot")) {
            AnnotatedCommands.register(
                    plugin,
                    plotCommand(
                            scheduler,
                            messages,
                            choices,
                            Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                            limits,
                            directory,
                            locations),
                    resolvers,
                    scheduler);
        }
        if (commands.isEnabled(ContestCommand.KEY, "contest")) {
            AnnotatedCommands.register(
                    plugin,
                    new ContestCommand(
                            contests,
                            messages,
                            Clock.systemUTC(),
                            new EnterContest(
                                    Objects.requireNonNull(entries, "entries"),
                                    Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                                    Objects.requireNonNull(votes, "votes"),
                                    Clock.systemUTC()),
                            locations,
                            directory,
                            scheduler,
                            new JudgeEntry(
                                    Objects.requireNonNull(entries, "entries"),
                                    Objects.requireNonNull(votes, "votes"),
                                    (player, plot) ->
                                            java.time.Duration.ofSeconds(Objects.requireNonNull(presence, "presence")
                                                    .secondsIn(player, plot)),
                                    this::isAJudge,
                                    Clock.systemUTC(),
                                    Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores")),
                            new HandOutAPlot(Objects.requireNonNull(entries, "entries"), repository, Clock.systemUTC()),
                            votePayouts(),
                            this::openHall,
                            Objects.requireNonNull(travel, "travel"),
                            this::openContestEditor,
                            Objects.requireNonNull(money, "money"),
                            this::showTheCard,
                            this::openContests,
                            branch -> commandLine(ContestCommand.KEY, branch),
                            plugin.getSLF4JLogger()),
                    resolvers,
                    scheduler);
        }
        if (commands.isEnabled(AdminCommand.KEY, "uxmplots")) {
            AnnotatedCommands.register(
                    plugin,
                    new AdminCommand(
                            settings,
                            messages,
                            plugin.getPluginMeta().getVersion(),
                            scheduler,
                            this::healthChecks,
                            () -> Objects.requireNonNull(inactive, "the inactive list is built with the stores"),
                            directory::of,
                            this::reportDesk,
                            this::openWorldEditor,
                            this::pinTheBuildTheyAreIn,
                            this::plantABoard,
                            this::openTheQueue,
                            this::openTheInactiveList,
                            this::openTheBench,
                            () -> java.util.Optional.ofNullable(ahead),
                            new ListWorlds(worlds, repository)::rows,
                            holding(new StaffBench(
                                            locations,
                                            directory,
                                            repository,
                                            worlds,
                                            Objects.requireNonNull(
                                                    snapshots, "the snapshot runner is built with the commands"),
                                            new AbandonPlot(
                                                    repository,
                                                    Objects.requireNonNull(ratings, "ratings"),
                                                    Objects.requireNonNull(visits, "visits"),
                                                    Objects.requireNonNull(notes, "notes"),
                                                    Objects.requireNonNull(tips, "tips"),
                                                    Objects.requireNonNull(reportsHeld, "reports"),
                                                    Objects.requireNonNull(saleRows, "sales"),
                                                    Objects.requireNonNull(rentRows, "rents"),
                                                    this::breakUpTheGroup),
                                            Objects.requireNonNull(
                                                    claimedWalls, "the wall marker is built with the commands"),
                                            Objects.requireNonNull(freeze, "the freeze is built with the stores"),
                                            contests,
                                            new ContestSheet(
                                                    plugin.getDataFolder()
                                                            .toPath()
                                                            .resolve(ContestFiles.FOLDER),
                                                    this::sayOnce),
                                            Clock.systemUTC(),
                                            java.time.ZoneId.systemDefault(),
                                            messages,
                                            scheduler,
                                            plugin.getSLF4JLogger(),
                                            this::breakUpTheGroup,
                                            this::switchRedstoneOn)
                                    .verbs()),
                            new com.uxplima.plots.adapter.inbound.PlotsByName(repository, messages),
                            designDesk(scheduler)),
                    resolvers,
                    scheduler);
        }
    }

    /** The languages this plugin found, which is the set a player may choose from. */
    private Set<Locale> foundLocales() {
        return languages.locales();
    }

    /**
     * The words, read from the folder rather than from a list in this class.
     *
     * <p>A plugin gains a language by gaining a file. Nothing here names {@code en} or {@code tr}, so an
     * operator who writes {@code messages_de.conf} has German and needs no new build.
     *
     * <p>Read over the files the jar ships, so a key a release adds reaches a server whose files an older release
     * wrote in that server's own language rather than in English.
     */
    private Languages readLanguages() {
        return Languages.load(
                plugin.getDataFolder().toPath().resolve(MESSAGES),
                settings.current().defaultLocale(),
                getClass().getClassLoader(),
                MESSAGES);
    }

    /**
     * Say once what is wrong with the files, and start anyway.
     *
     * <p>A file that cannot be read and a translation that is missing a key are both survivable: the catalog
     * falls back through the default language to the text each key carries. An operator still has to be told,
     * because a silent fallback looks like a plugin that ignores their file.
     */
    private void reportLanguageProblems() {
        for (String problem : languages.problems()) {
            plugin.getSLF4JLogger().warn(problem);
        }
    }

    /**
     * The palette, read once. The menus need it for the parts of a tile that are not text, and the message
     * catalog needs it for every line, so it is built here and handed to both.
     */
    private Styler styler() {
        if (styler == null) {
            styler = new Styler(loadTheme());
        }
        return styler;
    }

    private Theme loadTheme() {
        Path dataFolder = plugin.getDataFolder().toPath();
        try {
            return ThemeFiles.load(ThemeFiles.shared(dataFolder, THEME_FOLDER), ThemeFiles.own(dataFolder));
        } catch (ConfigurateException | IllegalArgumentException unreadableTheme) {
            // A broken palette must not stop a server. The shipped colours are always correct.
            plugin.getSLF4JLogger().warn("Cannot read theme.conf. The shipped palette is used.", unreadableTheme);
            return Theme.defaults();
        }
    }

    /**
     * The words, painted. The style pass covers the keys the code knows and the paths a file adds.
     *
     * <p>A plugin can build a key at run time: one lore line of several, one cosmetic of a pack, one lobby of
     * a network. A path like that is in no enum, so without the file entries the line an operator wrote
     * themselves would be the one line that reached a player with its tokens unexpanded.
     */
    private MessageCatalog styledCatalog() {
        Map<Locale, Map<String, String>> entries = languages.entries();
        return styler().style(
                        languages.catalog(),
                        List.of(Keys.values()),
                        entries,
                        settings.current().defaultLocale());
    }

    /**
     * Re-read the words and the palette, and hand them to the {@link Messages} that every port already holds.
     *
     * <p>Both go in even though the catalog is usually the only one that changed: a reload that repaints half
     * of what a player sees is worse than one that repaints none. The locale source is not replaced, because
     * it reads the settings on every call and the new snapshot is already in place.
     *
     * <p>The styler takes the new palette rather than being replaced, because every menu holds this one
     * instance and asks it for the theme each time it builds a tile. Replacing it would repaint the chat and
     * leave the menus on the old colours.
     */
    private void reload() {
        readFilesAgain();
        if (messages == null) {
            return;
        }
        this.languages = readLanguages();
        reportLanguageProblems();
        styler().reload(loadTheme());
        messages.reload(styledCatalog());
        readWindows();
    }

    /**
     * Every file an operator edits while the server runs, read again.
     *
     * <p>The reload said the configuration was loaded again and read two files of it: an operator who
     * priced a disc, renamed a tag or moved a window button typed reload, was told it had worked, and saw
     * nothing change until a restart. Each of these swaps its whole snapshot in one go, so a reader never
     * sees half a file.
     */
    private void readFilesAgain() {
        tags.reload();
        shopPrices.load();
        feelings.load();
        signWriting.load();
        levels.reload();
        contests.reload();
        worlds.reload();
        CurrencyFiles monies = money;
        if (monies != null) {
            monies.reload();
        }
        Announcements toDiscord = announcements;
        if (toDiscord != null) {
            toDiscord.load();
        }
        com.uxplima.uxmlib.gui.input.InputSettings typing = typingSettings;
        if (typing != null) {
            typing.reload();
        }
        BoardPosts posts = boardPosts;
        BoardSigns standing = boardSigns;
        Scheduler lanes = this.lanes;
        if (posts != null && standing != null && lanes != null) {
            posts.load();
            // A line keeps the place it was hung at, so a post moved in the file is taken down and hung again.
            lanes.global(() -> {
                standing.takeEverythingDown();
                standing.redraw();
            });
        }
    }

    /**
     * When a player was last on any server: the later of this server's own record and the network's.
     *
     * <p>A server knows only when a player was last on it, and a player it has never seen reads as away since the
     * start of time. On a network that told a player who played every day on another server that their plots had been
     * marked, and a server releasing on its own would have taken them.
     */
    private java.time.Instant lastSeenAnywhere(UUID player) {
        java.time.Instant here = java.time.Instant.ofEpochMilli(
                plugin.getServer().getOfflinePlayer(player).getLastSeen());
        SqlLastSeen network = seenAnywhere;
        return network == null
                ? here
                : network.of(player)
                        .map(there -> SqlLastSeen.later(here, there))
                        .orElse(here);
    }

    /** Whether FastAsyncWorldEdit is the editor here and its own rule refuses every edit a player makes. */
    private boolean fastAsyncWorldEditRefusesEveryEdit() {
        EditGuard guard = editGuard;
        return guard != null
                && faweRegions == null
                && guard.isAvailable()
                && "FastAsyncWorldEdit".equals(guard.pluginName())
                && FastAsyncWorldEditSettings.restrictsToRegions(
                        plugin.getDataFolder().toPath().resolveSibling("FastAsyncWorldEdit"));
    }

    /** How many plot worlds the network knows of, this server's own among them; none on a server on its own. */
    private int worldsReachable() {
        SqlAcrossServers known = whereEverythingIs;
        return known == null ? 0 : known.worldsKnown();
    }

    /**
     * Give an operator who already has the file the keys this release added.
     *
     * <p>A plugin that only writes its config on the first run hands every later knob to a new server and
     * to no existing one: the operator who has run it longest is the one who never gets it, and they find
     * out by reading a changelog. The merge adds what is absent and changes no value anybody wrote, and it
     * keeps the file as it was beside it before it renders the document again.
     */
    private void mergeShippedConfig(Path dataFolder) {
        Path file = dataFolder.resolve("config.conf");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            if (PluginSettings.bringUpToDate(file, getClass().getClassLoader())) {
                plugin.getSLF4JLogger()
                        .info("config.conf has the keys this release adds. Nothing you wrote changed, and the"
                                + " file as it was is in backups/.");
            }
        } catch (RuntimeException unreadable) {
            // A merge that cannot run must not stop a server: the file the operator has still loads, and a
            // key they are missing is a knob they do not have rather than a server that does not start.
            plugin.getSLF4JLogger().warn("config.conf could not be brought up to date: {}", unreadable.getMessage());
        }
    }

    /**
     * Give each large feature its own file beside config.conf. A block an earlier release kept in config.conf moves
     * out once, after config.conf is brought up to date so its renames still apply, and each feature file then gets
     * the keys this release adds.
     */
    private void splitFeatureFiles(Path dataFolder) {
        try {
            List<String> moved = FeatureFiles.moveOut(dataFolder.resolve("config.conf"), PluginSettings.FEATURE_FILES);
            if (!moved.isEmpty()) {
                plugin.getSLF4JLogger()
                        .info("Moved these settings out of config.conf into their own files: {}.", moved);
            }
            for (String block : PluginSettings.FEATURE_FILES) {
                saveIfAbsent(dataFolder, FeatureFiles.file(block));
            }
            List<String> added = FeatureFiles.bringUpToDate(
                    dataFolder, PluginSettings.FEATURE_FILES, getClass().getClassLoader());
            if (!added.isEmpty()) {
                plugin.getSLF4JLogger()
                        .info(
                                "{} have the keys this release adds. Nothing you wrote changed, and each file as it"
                                        + " was is in backups/.",
                                added);
            }
        } catch (RuntimeException unreadable) {
            // As with config.conf: the files the operator has still load, so a server is never stopped by this.
            plugin.getSLF4JLogger()
                    .warn("The feature files could not be brought up to date: {}", unreadable.getMessage());
        }
    }

    /** Write the shipped defaults on first run. An existing file is never overwritten. */
    private void extractDefaults(Path dataFolder) {
        saveIfAbsent(dataFolder, "config.conf");
        mergeShippedConfig(dataFolder);
        splitFeatureFiles(dataFolder);
        saveIfAbsent(dataFolder, "commands.conf");
        saveIfAbsent(dataFolder, TEXT_INPUT);
        saveIfAbsent(dataFolder, CurrencyFiles.FILE);
        saveIfAbsent(dataFolder, LevelFile.FILE);
        saveIfAbsent(dataFolder, SignFile.FILE);
        saveIfAbsent(dataFolder, Announcements.FILE);
        saveSharedTheme(dataFolder);
        // The examples: one world, so that a first install has something to generate, the catalogues, and one
        // contest, so there is something to read rather than a folder an operator has to guess the grammar of.
        // Each is written once: one the operator deletes stays deleted, where every start used to put it back.
        WrittenOnce examples = new WrittenOnce(dataFolder);
        for (String folder : List.of(WORLDS, CATALOGUES, ContestFiles.FOLDER)) {
            for (String file : ClasspathFiles.list(getClass().getClassLoader(), folder)) {
                if (examples.shouldWrite(folder + "/" + file)) {
                    plugin.saveResource(folder + "/" + file, false);
                }
            }
        }
        // The shipped designs, written the same way. Only the schematics: the world file shipped beside each one
        // stays in the jar until /uxmplots design world asks for it, so a first start creates one world, not six.
        for (String file : ClasspathFiles.list(getClass().getClassLoader(), DesignFiles.FOLDER)) {
            String resource = DesignFiles.FOLDER + "/" + file;
            if (file.endsWith(DesignFiles.SUFFIX)
                    && examples.shouldWrite(resource)
                    && !Files.exists(dataFolder.resolve(resource))) {
                plugin.saveResource(resource, false);
            }
        }
        examples.save();
        // The windows. None was ever written out, and a window is read only from the data folder, so on a real
        // server every window answered that it had no file: /plot, the gallery, the shop and the rest. The
        // tests registered their windows by hand and never noticed.
        for (String window : ClasspathFiles.list(getClass().getClassLoader(), MENUS)) {
            saveIfAbsent(dataFolder, MENUS + "/" + window);
        }
        // The editor layouts. One file per editor, so an operator moves a button without us.
        if (EditorLayouts.moveOldFolder(dataFolder)) {
            plugin.getSLF4JLogger().info("Moved the editor layouts from editors/ to {}/.", EditorLayouts.FOLDER);
        }
        for (String editor : ClasspathFiles.list(getClass().getClassLoader(), EditorLayouts.FOLDER)) {
            saveIfAbsent(dataFolder, EditorLayouts.FOLDER + "/" + editor);
        }
        // The language files are discovered in the jar rather than named in a list here. A plugin gains a
        // language by gaining a file, and a list is the one place that gets forgotten when it does.
        LanguageFiles.extractShipped(getClass().getClassLoader(), MESSAGES, dataFolder.resolve(MESSAGES));
    }

    /**
     * Write the shipped palette where every plugin of ours reads it, on first run.
     *
     * <p>It goes beside this plugin's folder rather than inside it, so the second plugin a server installs
     * finds the file the first one wrote and the whole suite reads one look. An existing file is never
     * touched, whoever wrote it.
     */
    private void saveSharedTheme(Path dataFolder) {
        Path shared = ThemeFiles.shared(dataFolder, THEME_FOLDER);
        if (Files.isRegularFile(shared)) {
            return;
        }
        try (InputStream shipped = plugin.getResource("theme.conf")) {
            if (shipped == null) {
                return;
            }
            Path folder = shared.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.copy(shipped, shared);
        } catch (IOException unwritable) {
            plugin.getSLF4JLogger()
                    .warn("Cannot write the theme to {}. The shipped palette is used.", shared, unwritable);
        }
    }

    private void saveIfAbsent(Path dataFolder, String resource) {
        if (Files.isRegularFile(dataFolder.resolve(resource))) {
            return;
        }
        plugin.saveResource(resource, false);
    }
}
