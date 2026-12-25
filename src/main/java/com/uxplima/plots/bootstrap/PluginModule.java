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

final class PluginModule {

    private static final String MESSAGES = "messages";

    private static final String WORLDS = "worlds";

    private static final String MENUS = "menus";

    private static final String TEXT_INPUT = "text-input.conf";

    private static final String CATALOGUES = "catalogues";

    private static final String SNAPSHOTS = "snapshots";

    private static final String ARCHIVE = "archive";

    private static final String TEMPLATES = "templates";

    private static final Duration VIEWING_SWEEP = Duration.ofSeconds(30);

    private static final Duration BAR_TICK = Duration.ofSeconds(1);

    private static final Duration FEELING_TICK = Duration.ofSeconds(1);

    private static final Duration SIGN_SWEEP = Duration.ofSeconds(3);

    private static final Duration CONTEST_WATCH = Duration.ofSeconds(30);

    private static final Duration HERE_I_AM = Duration.ofMinutes(1);

    private static final String THEME_FOLDER = "uxmTheme";

    private static final Duration SAVE_PERIOD = Duration.ofMinutes(5);

    private final JavaPlugin plugin;
    private final PluginSettings settings;

    private final PlotWorldFiles worlds;

    private final DesignFiles designs;

    private com.uxplima.plots.adapter.inbound.@Nullable DesignDesk designDesk;

    private final TagCatalogue tags;

    private final ShopCatalogue shopPrices;

    private final Shelves shelves;

    private final PersonalityCatalogue feelings;
    private final SignFile signWriting;
    private final ContestFiles contests;
    private final LevelFile levels;

    private @Nullable Database database;

    private com.uxplima.uxmlib.storage.sql.@org.jspecify.annotations.Nullable StorageSettings storageOpened;

    private @Nullable Effects effectsHeld;

    private @Nullable SqlPlotRepository plots;

    private @Nullable SqlRatingRepository ratings;

    private @Nullable PlotPresence presence;

    private @Nullable SqlVisitRepository visits;

    private @Nullable SqlGuestbookRepository notes;

    private @Nullable SqlTipRepository tips;

    private @Nullable CurrencyFiles money;

    private @Nullable TaskHandle visitSweep;

    private @Nullable TaskHandle snapshotSweep;

    private @Nullable TaskHandle expiryTell;

    private @Nullable ChangedPlots changedPlots;

    private @Nullable RedstoneLimiter redstone;

    private @Nullable NoteFilters noteFilters;

    private @Nullable ReportDesk desk;

    private @Nullable StaffMenu staffWindow;

    private @Nullable InactiveMenu inactiveWindow;

    private StaffBench.@Nullable Verbs benchVerbs;

    private @Nullable ConfiguredCommands named;

    private @Nullable PlotLocations menuLocations;

    private final com.uxplima.plots.adapter.inbound.command.PlotBranches branches =
            com.uxplima.plots.adapter.inbound.command.PlotBranches.read();

    private @Nullable RandomVisit randomVisit;

    private @Nullable MembersMenu membersWindow;

    private @Nullable SessionsMenu sessionsWindow;

    private @Nullable LevelMenu levelWindow;
    private @Nullable MarketMenu marketWindow;

    private @Nullable PlotSales sales;

    private @Nullable PlotRents rents;

    private @Nullable PlotRelease releasing;

    private @Nullable PlotOperations operations;

    private @Nullable WorkNotices workNotices;

    private @Nullable ClaimedWalls claimedWalls;

    private @Nullable PlotWorkQueue workQueue;

    private final Confirmations confirmations = new Confirmations();

    private @Nullable PlotSnapshots snapshots;

    private @Nullable OwnerGate ownerGate;

    private @Nullable PlotTravel travel;

    private @Nullable PlotCardSource cards;

    private @Nullable SqlFeaturedRepository featuredStore;

    private @Nullable FeaturePlots featuring;

    private @Nullable PlotShowcase showcase;

    private @Nullable BrowsePlots browse;

    private @Nullable PlotWords vocabulary;

    private @Nullable Runnable unpublish;

    private @Nullable BuildSessions sessions;

    private @Nullable SqlContestEntryRepository entries;

    private @Nullable ContestFreeze freeze;

    private @Nullable PlotLevels levelling;

    private @Nullable InactivePlots inactive;

    private @Nullable Reports reporting;

    private @Nullable Leaderboards boards;

    private @Nullable PlotChat chat;

    private @Nullable TaskHandle boardRefresh;

    private @Nullable SqlReportRepository reportsHeld;

    private @Nullable SqlFollowRepository followsHeld;

    private @Nullable FollowNotices notices;

    private @Nullable Following following;

    private @Nullable SqlUnlockRepository unlocks;

    private @Nullable SqlSaleRepository saleRows;

    private @Nullable SqlAcrossServers whereEverythingIs;

    private @Nullable TableEstate estateTable;

    private @Nullable CrossServerVisits across;

    private @Nullable TaskHandle hereIAm;

    private @Nullable Estate estate;

    private @Nullable TaskHandle estatePoll;

    private @Nullable Announcements announcements;

    private com.uxplima.uxmlib.gui.input.@Nullable InputSettings typingSettings;

    private @Nullable ContestWatch contestWatch;

    private @Nullable TaskHandle contestWatchTick;

    private @Nullable SqlSlotRepository slots;

    private com.uxplima.plots.application.port.@Nullable OwedRewards owedRewards;

    private @Nullable SqlMergeRepository merges;

    private @Nullable PlotRepository resolvedPlots;

    private @Nullable SqlRentRepository rentRows;

    private @Nullable RentPlot renting;

    private @Nullable WhatTheyOwn owning;

    private @Nullable SqlArchiveRepository archive;

    private @Nullable TaskHandle followWatch;

    private @Nullable TaskHandle releaseSweep;

    private @Nullable SqlLastSeen seenAnywhere;

    private @Nullable TaskHandle lastSeenRefresh;

    private @Nullable SqlContestVoteRepository votes;

    private @Nullable SqlContestResultRepository results;

    private @Nullable ContestArchive contestArchive;

    private @Nullable TaskHandle settleSweep;

    private @Nullable TaskHandle sessionSweep;

    private @Nullable GalleryMenu gallery;

    private @Nullable HallOfFameMenu hall;

    private @Nullable ShopMenu shopWindow;

    private @Nullable BoardMenu boardWindow;

    private @Nullable ContestEditor contestEditor;

    private @Nullable WorldEditor worldEditor;

    private @Nullable GameModes gameModes;

    private @Nullable EditGuard editGuard;

    private @Nullable AutoCloseable faweRegions;

    private @Nullable GenerateAhead ahead;

    private @Nullable TaskHandle aheadTick;

    private static final Duration AHEAD_TICK = Duration.ofSeconds(1L);

    private @Nullable AnvilInput anvil;

    private @Nullable Runnable closeTextInput;

    private @Nullable ViewingPlots viewingPlots;

    private @Nullable TaskHandle viewingSweep;

    private @Nullable PlotSigns signs;

    private @Nullable TaskHandle signSweep;

    private @Nullable PlotFeeling feeling;

    private @Nullable TaskHandle feelingTick;

    private @Nullable ContestBossBar bossBars;

    private @Nullable TaskHandle barTick;

    private @Nullable Guestbook guestbook;

    private @Nullable GuestbookMenu book;

    private @Nullable ScorecardMenu scorecard;

    private @Nullable ContestMenu contestWindow;

    private @Nullable Menus menus;

    private List<String> unanswered = List.of();

    private List<String> buriedByAPage = List.of();

    private @Nullable MenuListener menuClicks;

    private @Nullable Windows windows;

    private @Nullable PlotPanel panel;

    private @Nullable TaskHandle redstoneSweep;

    private static final Duration IDLE_SWEEP = Duration.ofMinutes(5L);

    private static final Duration SESSION_SWEEP = Duration.ofSeconds(20L);

    private static final Duration SETTLE_SWEEP = Duration.ofMinutes(1L);

    private static final Duration RELEASE_SWEEP = Duration.ofHours(1L);

    private static final Duration LAST_SEEN_REFRESH = Duration.ofMinutes(1L);

    private @Nullable Styler styler;

    private @Nullable Messages messages;

    private @Nullable Scheduler lanes;

    private @Nullable PlotHonours honours;

    private @Nullable BoardPosts boardPosts;

    private @Nullable BoardSigns boardSigns;

    private @Nullable TaskHandle boardSignTick;

    private static final Duration BOARD_SIGN_TICK = Duration.ofSeconds(10L);

    private static final double BOARD_LINE_HEIGHT = 0.28d;

    private static final double BOARD_LOWEST_LINE = 1.0d;

    private volatile Languages languages;

    private @Nullable FilePlayerLanguages store;

    private @Nullable TaskHandle saveTask;

    PluginModule(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        Path dataFolder = plugin.getDataFolder().toPath();
        extractDefaults(dataFolder);
        this.settings = new PluginSettings(dataFolder.resolve("config.conf"));
        this.languages = readLanguages();
        this.designs = new DesignFiles(dataFolder.resolve(DesignFiles.FOLDER));
        this.worlds = new PlotWorldFiles(
                dataFolder.resolve(WORLDS),
                this::sayOnce,
                new WorldShapes(WorldFolders.forServer(plugin.getServer()), this::sayOnce)::settle,
                name -> designs.load(name).design());
        this.tags = new TagCatalogue(dataFolder.resolve(CATALOGUES).resolve("tags.conf"), this::sayOnce);
        this.shopPrices = new ShopCatalogue(dataFolder, this::sayOnce);
        this.feelings = new PersonalityCatalogue(dataFolder, this::sayOnce);
        this.shelves = new AllShelves(List.of(new PersonalityShelves(feelings), shopPrices));
        this.signWriting = new SignFile(dataFolder.resolve(SignFile.FILE), this::sayOnce);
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

    private String resolvePlaceholder(java.util.UUID player, String placeholder) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online == null ? placeholder : PlaceholderApi.apply(online, placeholder);
    }

    private void sayOnce(String problem) {
        plugin.getSLF4JLogger().warn(problem);
    }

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
        PlotHonours honoured = new PlotHonours(
                () -> Objects.requireNonNull(archive, "the archive is built with the stores")
                        .all(),
                () -> settings.current().boards().honourPoints(),
                plot -> repository.find(plot).map(com.uxplima.plots.domain.Plot::owner));
        this.honours = honoured;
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
            honoured.rebuild();
            walls.rebuild();
        });
        this.vocabulary = new PlotWords(
                cardSource,
                repository,
                Objects.requireNonNull(levelling, "the level ladder is built with the stores"),
                honoured,
                plot -> pinnedNoteOf(plot, directory::of),
                Clock.systemUTC());
        PriceOfNextPlot pricing = new PriceOfNextPlot(repository, worlds, Objects.requireNonNull(money, "money"));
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
                                () -> ThreadLocalRandom.current().nextDouble(),
                                () -> Objects.requireNonNull(travel, "travel is built with the commands"),
                                messages,
                                scheduler)),
                        this::openHub));
    }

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

    private void openHub(org.bukkit.entity.Player player) {
        Windows open = windows;
        if (open != null) {
            open.open(player, HUB, null);
        }
    }

    private void openPanel(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        PlotPanel open = panel;
        if (open != null) {
            open.open(player, plot);
        }
    }

    private void installMenus(
            Scheduler scheduler, Messages messages, PlotRepository repository, PlayerDirectory directory) {
        Guis.install(plugin, scheduler);
        MenuBindings bindings = new MenuBindings();
        CatalogueWords words = new CatalogueWords(messages, styler());
        MenuRenderer renderer = new MenuRenderer(
                new ItemRenderer(words, () -> styler().theme(), bindings.placeholders(), IconProviders.defaults()),
                bindings.conditions());
        EditorRenderer editors = new EditorRenderer(words, () -> styler().theme());
        Menus engine = Menus.builder(renderer, scheduler, bindings.lists())
                .editorRenderer(editors)
                .openRegistries(bindings.actions(), bindings.conditions())
                .bedrock(BedrockDetector.forServer(plugin.getServer()), BedrockScreen.forServer(plugin.getServer()))
                .pagedLists(bindings.pagedLists())
                .build();
        this.menus = engine;
        MenuBasics.register(bindings, engine);
        bindings.condition(
                HOLDS, (context, arguments) -> context.viewer().hasPermission(arguments.getOrDefault("value", "")));
        MenuPlaceholders.registerPaging(bindings.placeholders());
        com.uxplima.uxmlib.gui.input.TextInput typing = textInput(words, scheduler);
        MenuSoundsFile menuSounds =
                MenuSoundsFile.read(plugin.getDataFolder().toPath().resolve("config.conf"), "menu.sounds");
        settings.afterReload(menuSounds::reload);
        MenuListener clicks = MenuListener.builder(
                        renderer, bindings.actions(), bindings.conditions(), scheduler, plugin)
                .editorRenderer(editors)
                .pagedLists(bindings.pagedLists())
                .textPrompt(typing::promptResolved)
                .feedback(menuSounds)
                .confirmOpener(engine.confirmOpener())
                .build();
        clicks.install();
        this.menuClicks = clicks;

        Windows open = new Windows(engine, messages, plugin.getDataFolder().toPath(), Log.of(plugin.getLogger()));
        this.windows = open;
        bindings.action("plots:back", context -> open.back(context.viewer()));
        bindings.action(
                "open", context -> open.open(context.viewer(), context.arg().strip(), null));
        bindings.condition("plots:has-back", (context, arguments) -> open.hasBack(context.viewer()));
        whenTheyLeave(open::forget);
        OwnerGate gate = Objects.requireNonNull(ownerGate, "the owner gate is built while the commands are");
        PlotSnapshots taking = Objects.requireNonNull(snapshots, "the snapshot runner is built with the commands");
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
        MembersMenu.Verbs trusting = new MembersMenu.Verbs(
                new GrantTrust(repository),
                new RevokeTrust(repository),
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

    private void openShop(org.bukkit.entity.Player player, com.uxplima.plots.domain.@Nullable PlotId plot) {
        ShopMenu open = shopWindow;
        if (open != null) {
            open.open(player, plot);
        }
    }

    private void openHall(org.bukkit.entity.Player player) {
        HallOfFameMenu open = hall;
        if (open != null) {
            open.open(player);
        }
    }

    private void openContestEditor(org.bukkit.entity.Player player, String contest) {
        ContestEditor open = contestEditor;
        if (open != null) {
            open.open(player, contest);
        }
    }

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

    private void tellThemTheEditStopped(
            Scheduler scheduler, com.uxplima.plots.adapter.inbound.Refusals refusals, EditBoundary.Edit edit) {
        scheduler.global(() -> {
            org.bukkit.entity.Player who = plugin.getServer().getPlayer(edit.player());
            if (who != null) {
                scheduler.entity(who, () -> refusals.sayEditWasHeld(who));
            }
        });
    }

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

    private String boardTitle(Messages words, com.uxplima.plots.domain.board.BoardKind kind) {
        String title = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(words.render(
                        settings.current().language().defaultLocale(),
                        null,
                        com.uxplima.uxmlib.text.message.MessageKey.of(
                                "menu.board." + kind.id() + ".title", kind.id())));
        return "<accent>" + title;
    }

    private void openMembers(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        MembersMenu open = membersWindow;
        if (open != null) {
            open.open(player, plot);
        }
    }

    private void openLevel(org.bukkit.entity.Player player, com.uxplima.plots.domain.PlotId plot) {
        LevelMenu open = levelWindow;
        if (open != null) {
            open.open(player, plot);
        }
    }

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

    private void openMarket(org.bukkit.entity.Player player) {
        MarketMenu open = marketWindow;
        if (open != null) {
            open.open(player);
        }
    }

    private String plotTitle(PlotId plot) {
        PlotWords words = vocabulary;
        return words == null ? plot.toString() : words.of(plot, "plot_title");
    }

    private void openSessions(org.bukkit.entity.Player player) {
        SessionsMenu open = sessionsWindow;
        if (open != null) {
            open.open(player);
        }
    }

    private void openBoards(org.bukkit.entity.Player player) {
        BoardMenu open = boardWindow;
        if (open != null) {
            open.open(player);
        }
    }

    private void openWorldEditor(org.bukkit.entity.Player player, String world) {
        WorldEditor open = worldEditor;
        if (open != null) {
            open.open(player, world);
        }
    }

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

    private static java.util.function.Predicate<PlotId> entered(
            com.uxplima.plots.application.port.ContestEntryRepository entries) {
        return plot -> entries.entryOn(plot).isPresent();
    }

    private static final String HOLDS = "plots:holds";

    private static final String HUB = "hub";

    private static final int PLAIN_ROWS = 6;

    private static final List<String> PLAIN_WINDOWS = List.of(HUB, "looks", "settings", "land", "visitor");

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

    private String plotLine(String branch) {
        return commandLine(PlotCommand.KEY, branch);
    }

    private String commandLine(String root, String branch) {
        ConfiguredCommands held = named;
        if (held == null) {
            return "/" + root + " " + branch;
        }
        return "/" + held.entryOf(root, root).name() + " "
                + held.entryOf(ConfiguredCommands.branchKey(root, branch), branch)
                        .name();
    }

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

    private ContestArchive keeping(ContestArchive built) {
        this.contestArchive = built;
        return built;
    }

    private StaffBench.Verbs holding(StaffBench.Verbs built) {
        this.benchVerbs = built;
        return built;
    }

    private RandomVisit holding(RandomVisit built) {
        this.randomVisit = built;
        return built;
    }

    private PlotTravel holding(PlotTravel built) {
        this.travel = built;
        return built;
    }

    private PlotShowcase holding(PlotShowcase built) {
        this.showcase = built;
        return built;
    }

    private PlotCardSource holding(PlotCardSource built) {
        this.cards = built;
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

    private void breakUpTheGroup(java.util.UUID owner, com.uxplima.plots.domain.PlotId plot) {
        SqlMergeRepository joined = merges;
        SqlPlotRepository held = plots;
        if (joined == null || held == null) {
            return;
        }
        com.uxplima.plots.application.MergePlots.Outcome parted =
                new com.uxplima.plots.application.MergePlots(held, joined).unmerge(owner, plot);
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

    private int earnedPlotsBy(java.util.UUID player, PlotRepository repository, PlotLevels levelling) {
        int best = 1;
        for (com.uxplima.plots.domain.Plot plot : repository.ownedBy(player)) {
            best = Math.max(best, levelling.of(plot.id()).level());
        }
        return levels.extraPlotsAt(best);
    }

    private int earnedMergesBy(java.util.UUID player, PlotRepository repository, PlotLevels levelling) {
        int best = 1;
        for (com.uxplima.plots.domain.Plot plot : repository.ownedBy(player)) {
            best = Math.max(best, levelling.of(plot.id()).level());
        }
        return levels.extraMergesAt(best);
    }

    private boolean levelUnlocksTheFlag(com.uxplima.plots.domain.PlotId plot, com.uxplima.plots.domain.PlotFlag flag) {
        PlotLevels ladder = this.levelling;
        return ladder != null && levels.flagsAt(ladder.of(plot).level()).contains(flag.key());
    }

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

    private void payTheReporter(java.util.UUID reporter) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(reporter);
        if (online != null) {
            effects().run(online, settings.current().reportReward());
        }
    }

    private boolean mayUse(java.util.UUID player, com.uxplima.plots.domain.personality.Kind kind, String id) {
        return feelings.find(kind, id)
                .map(entry -> Objects.requireNonNull(owning, "the shop is built with the stores")
                        .mayUse(
                                player,
                                new WhatTheyOwn.OnOffer(kind.id(), entry.id(), entry.permission(), entry.price())))
                .orElse(false);
    }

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
            logger.warn("event=redis_unreachable reason={}", wrong.getClass().getSimpleName());
            return new AloneEstate();
        }
    }

    private String nameOnTheWire(PluginSettings.Network network) {
        return network.name().isBlank()
                ? plugin.getServer().getPort() + "-" + java.util.UUID.randomUUID()
                : network.name();
    }

    private void tellTheEstate(Change what, String about) {
        Estate others = estate;
        if (others != null) {
            others.tell(what, about);
        }
    }

    private void announce(Announcement event, java.util.Map<String, String> words) {
        Announcements said = announcements;
        if (said != null) {
            said.say(event, words);
        }
    }

    private static java.util.UUID claimedBy(PlotId plot, PlotRepository plots) {
        return plots.find(plot).map(com.uxplima.plots.domain.Plot::owner).orElse(new java.util.UUID(0L, 0L));
    }

    private SignFile signs() {
        return signWriting;
    }

    private boolean holds(java.util.UUID player, String node) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online != null && online.hasPermission(node);
    }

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

    private void showTheCard(
            org.bukkit.entity.Player viewer,
            com.uxplima.plots.domain.contest.ContestSpec contest,
            com.uxplima.plots.domain.PlotId plot) {
        ScorecardMenu card = scorecard;
        if (card != null) {
            card.open(viewer, contest, plot);
        }
    }

    private void openContests(org.bukkit.entity.Player player) {
        ContestMenu open = contestWindow;
        if (open != null) {
            open.open(player);
        }
    }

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

    private boolean redstonePaused(com.uxplima.plots.domain.PlotId plot) {
        RedstoneLimiter counting = redstone;
        return counting != null && counting.isPaused(plot);
    }

    private boolean switchRedstoneOn(com.uxplima.plots.domain.PlotId square) {
        RedstoneLimiter counting = redstone;
        PlotRepository resolver = resolvedPlots;
        if (counting == null || resolver == null) {
            return false;
        }
        return counting.release(
                resolver.find(square).map(com.uxplima.plots.domain.Plot::id).orElse(square));
    }

    private com.uxplima.plots.domain.PlotId buildOf(com.uxplima.plots.domain.PlotId square) {
        PlotRepository resolver = resolvedPlots;
        return resolver == null
                ? square
                : resolver.find(square).map(com.uxplima.plots.domain.Plot::id).orElse(square);
    }

    private boolean sameBuild(com.uxplima.plots.domain.PlotId one, com.uxplima.plots.domain.PlotId other) {
        SqlMergeRepository joined = merges;
        return joined != null
                && joined.groupHolding(one).map(group -> group.holds(other)).orElse(false);
    }

    private java.util.Set<com.uxplima.plots.domain.PlotId> squaresOf(com.uxplima.plots.domain.PlotId square) {
        SqlMergeRepository joined = merges;
        if (joined == null) {
            return java.util.Set.of(square);
        }
        return joined.groupHolding(square)
                .map(com.uxplima.plots.domain.merge.Merged::members)
                .orElse(java.util.Set.of(square));
    }

    private Effects effects() {
        return Objects.requireNonNull(effectsHeld, "the effect runner is built while the plugin starts");
    }

    private PlotOperations operations(Scheduler scheduler) {
        PlotOperations built = this.operations;
        if (built != null) {
            return built;
        }
        PlotWorkQueue queue = new PlotWorkQueue(
                scheduler,
                () -> settings.current().work().blocksPerBatch(),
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

    private NoteFilters noteFilters() {
        NoteFilters built = this.noteFilters;
        if (built != null) {
            return built;
        }
        NoteFilters made = new NoteFilters(plugin.getServer());
        this.noteFilters = made;
        return made;
    }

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

    private Shelves shelves() {
        return shelves;
    }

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

    private void openTheQueue(org.bukkit.entity.Player staff) {
        StaffMenu window = this.staffWindow;
        if (window != null) {
            window.open(staff);
        }
    }

    private void openTheBench(org.bukkit.entity.Player staff) {
        Windows open = windows;
        if (open != null) {
            open.open(staff, BenchMenu.MENU, null);
        }
    }

    private void openTheInactiveList(org.bukkit.entity.Player staff) {
        InactiveMenu window = this.inactiveWindow;
        if (window != null) {
            window.open(staff);
        }
    }

    private void releaseByHand(org.bukkit.entity.Player staff, InactivePlots.Dormant dormant) {
        PlotRelease taking = this.releasing;
        if (taking != null) {
            taking.byHand(staff, dormant);
        }
    }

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

    PlotWorlds worlds() {
        return worlds;
    }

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

    List<String> buriedByAPage() {
        return buriedByAPage;
    }

    List<String> unansweredInWindows() {
        return unanswered;
    }

    void wire() {
        Operands.readingSkills(ContentHooks.skillLevels(plugin.getServer()));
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
        this.effectsHeld = new Effects(
                plugin.getSLF4JLogger(),
                plugin.getServer(),
                scheduler,
                () -> Objects.requireNonNull(money, "money"),
                () -> java.util.Optional.ofNullable(messages),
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

        LanguageResolver resolver =
                new LanguageResolver(() -> settings.current().language(), chosen, LanguageServices::registered);

        Messages messages = new Messages(styledCatalog(), resolver);
        this.messages = messages;
        settings.afterReload(this::reload);

        LanguageChoices choices = new LanguageChoices(
                this::foundLocales, resolver, settings.current().language());

        plugin.getServer().getPluginManager().registerEvents(new LanguageListener(resolver), plugin);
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
        this.renting = new RentPlot(resolved, letting, Clock.systemUTC());
        this.owning = new WhatTheyOwn(bought, this::holds, this::levelGrantsTheEntry, Clock.systemUTC());
        SqlArchiveRepository kept =
                new SqlArchiveRepository(opened, settings.current().storage(), plugin.getSLF4JLogger());
        kept.load();
        this.archive = kept;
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
        Duration watch = settings.current().follows().watchEvery();
        this.followWatch = scheduler.asyncTimer(watch, watch, handle -> telling.watchLevels());
        PlotLocations locations = new PlotLocations(worlds, this::sameBuild);
        BuildSessions sessions =
                new BuildSessions(resolved, () -> settings.current().sessions(), Clock.systemUTC());
        this.sessions = sessions;
        ContestFreeze frozen = new ContestFreeze(
                Objects.requireNonNull(entries, "entries"),
                contests,
                Clock.systemUTC(),
                (contest, since) -> {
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
                (plot, world) -> Objects.requireNonNull(snapshots, "the snapshot runner is built with the commands")
                        .takeOnTheTimer(plot, world),
                () -> settings.current().snapshots().scheduled());
        Duration photographs = settings.current().snapshots().scheduled().on()
                ? settings.current().snapshots().scheduled().every()
                : Duration.ofMinutes(1L);
        this.snapshotSweep = scheduler.asyncTimer(photographs, photographs, handle -> photographing.sweep());
        this.sessionSweep = scheduler.asyncTimer(
                SESSION_SWEEP, SESSION_SWEEP, handle -> tellWhoseSessionEnded(messages, sessions.sweep()));
        new HologramManager(plugin.getName()).sweepLeftoversAsTheyLoad(plugin);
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
        GameModes modes = new GameModes(worlds, plugin.getServer(), effects(), messages);
        this.gameModes = modes;
        plugin.getServer().getPluginManager().registerEvents(new GameModeListener(modes), plugin);
        GenerateAhead generating = new GenerateAhead(
                worlds,
                new AsyncChunks(plugin.getServer(), scheduler, this::sayOnce),
                new PregenFiles(WorldFolders.forServer(plugin.getServer()), this::sayOnce),
                () -> plugin.getServer().getTPS()[0]);
        this.ahead = generating;
        this.aheadTick = scheduler.globalTimer(AHEAD_TICK, AHEAD_TICK, handle -> generating.tick());
        String meOnTheWire = nameOnTheWire(settings.current().network());
        this.hereIAm = scheduler.asyncTimer(
                Duration.ZERO,
                HERE_I_AM,
                handle -> estateWorlds.hereIAm(
                        meOnTheWire,
                        worlds.all().stream()
                                .map(com.uxplima.plots.domain.world.PlotWorldSpec::world)
                                .toList()));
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
            this.estateTable = table;
            others = table;
        }
        this.estate = others;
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
        ContestBossBar bars = new ContestBossBar(
                plugin.getServer(),
                messages,
                Objects.requireNonNull(entries, "entries"),
                contests::all,
                world -> worlds.find(world).isPresent(),
                () -> settings.current().bars(),
                Clock.systemUTC());
        this.bossBars = bars;
        this.barTick = scheduler.globalTimer(BAR_TICK, BAR_TICK, handle -> bars.tick());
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
        EditGuard editing = EditGuard.forServer();
        editing.install(new EditBoundaries(
                locations,
                worlds,
                Objects.requireNonNull(resolvedPlots, "the resolver is built with the stores"),
                edit -> tellThemTheEditStopped(scheduler, refusals, edit),
                Objects.requireNonNull(freeze, "the freeze is built with the stores")::isFrozen,
                () -> settings.current().protection().forbiddenBlocks()));
        this.editGuard = editing;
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
                (viewer, line) -> styler().tokens(messages.expandLine(viewer, line), messages.localeOf(viewer)));
        this.signs = wearing;
        this.signSweep = scheduler.globalTimer(SIGN_SWEEP, SIGN_SWEEP, handle -> wearing.sweep());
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

    private net.kyori.adventure.audience.Audience readerOf(java.util.UUID player) {
        org.bukkit.entity.Player online = plugin.getServer().getPlayer(player);
        return online == null ? net.kyori.adventure.audience.Audience.empty() : online;
    }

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
                PluginHealth.generatingAhead(() -> ahead == null ? java.util.List.of() : ahead.progress()),
                PluginHealth.galleryRows(() ->
                        featuring == null ? java.util.Optional.empty() : java.util.Optional.of(featuring.taken())),
                PluginHealth.worldEdits(
                        () -> {
                            EditGuard guard = editGuard;
                            if (guard == null || !guard.isAvailable()) {
                                return PluginHealth.noWorldEditor();
                            }
                            long guarded = worlds.all().stream()
                                    .filter(com.uxplima.plots.domain.world.PlotWorldSpec::guardEdits)
                                    .count();
                            return PluginHealth.worldEditor(guard.pluginName(), guarded, worlds.count());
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

    void shutdown() {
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
            try {
                faweRegions.close();
            } catch (Exception failure) {
                plugin.getSLF4JLogger().warn("Could not take the plots off FastAsyncWorldEdit", failure);
            }
            faweRegions = null;
        }
        if (editGuard != null) {
            editGuard.uninstall();
            editGuard = null;
        }
        if (aheadTick != null) {
            aheadTick.cancel();
            aheadTick = null;
        }
        if (ahead != null) {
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
            boardSigns.takeEverythingDown();
            boardSigns = null;
        }
        boardPosts = null;
        if (signs != null) {
            signs.takeEverythingDown();
            signs = null;
        }
        if (feelingTick != null) {
            feelingTick.cancel();
            feelingTick = null;
        }
        if (feeling != null) {
            feeling.stop();
            feeling = null;
        }
        if (barTick != null) {
            barTick.cancel();
            barTick = null;
        }
        if (bossBars != null) {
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

    private Database openDatabase() {
        StorageSettings storage = settings.current().storage();
        Database opened = storage.open(plugin.getDataFolder().toPath(), plugin.getName());
        this.storageOpened = storage;
        Consumer<Database> migrate =
                into -> SchemaMigrations.apply(storage, into, getClass().getClassLoader());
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

    private Set<Locale> foundLocales() {
        return languages.locales();
    }

    private Languages readLanguages() {
        return Languages.load(
                plugin.getDataFolder().toPath().resolve(MESSAGES),
                settings.current().defaultLocale(),
                getClass().getClassLoader(),
                MESSAGES);
    }

    private void reportLanguageProblems() {
        for (String problem : languages.problems()) {
            plugin.getSLF4JLogger().warn(problem);
        }
    }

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
            plugin.getSLF4JLogger().warn("Cannot read theme.conf. The shipped palette is used.", unreadableTheme);
            return Theme.defaults();
        }
    }

    private MessageCatalog styledCatalog() {
        Map<Locale, Map<String, String>> entries = languages.entries();
        return styler().style(
                        languages.catalog(),
                        List.of(Keys.values()),
                        entries,
                        settings.current().defaultLocale());
    }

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
            lanes.global(() -> {
                standing.takeEverythingDown();
                standing.redraw();
            });
        }
    }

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

    private boolean fastAsyncWorldEditRefusesEveryEdit() {
        EditGuard guard = editGuard;
        return guard != null
                && faweRegions == null
                && guard.isAvailable()
                && "FastAsyncWorldEdit".equals(guard.pluginName())
                && FastAsyncWorldEditSettings.restrictsToRegions(
                        plugin.getDataFolder().toPath().resolveSibling("FastAsyncWorldEdit"));
    }

    private int worldsReachable() {
        SqlAcrossServers known = whereEverythingIs;
        return known == null ? 0 : known.worldsKnown();
    }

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
            plugin.getSLF4JLogger().warn("config.conf could not be brought up to date: {}", unreadable.getMessage());
        }
    }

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
            plugin.getSLF4JLogger()
                    .warn("The feature files could not be brought up to date: {}", unreadable.getMessage());
        }
    }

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
        WrittenOnce examples = new WrittenOnce(dataFolder);
        for (String folder : List.of(WORLDS, CATALOGUES, ContestFiles.FOLDER)) {
            for (String file : ClasspathFiles.list(getClass().getClassLoader(), folder)) {
                if (examples.shouldWrite(folder + "/" + file)) {
                    plugin.saveResource(folder + "/" + file, false);
                }
            }
        }
        for (String file : ClasspathFiles.list(getClass().getClassLoader(), DesignFiles.FOLDER)) {
            String resource = DesignFiles.FOLDER + "/" + file;
            if (file.endsWith(DesignFiles.SUFFIX)
                    && examples.shouldWrite(resource)
                    && !Files.exists(dataFolder.resolve(resource))) {
                plugin.saveResource(resource, false);
            }
        }
        examples.save();
        for (String window : ClasspathFiles.list(getClass().getClassLoader(), MENUS)) {
            saveIfAbsent(dataFolder, MENUS + "/" + window);
        }
        if (EditorLayouts.moveOldFolder(dataFolder)) {
            plugin.getSLF4JLogger().info("Moved the editor layouts from editors/ to {}/.", EditorLayouts.FOLDER);
        }
        for (String editor : ClasspathFiles.list(getClass().getClassLoader(), EditorLayouts.FOLDER)) {
            saveIfAbsent(dataFolder, EditorLayouts.FOLDER + "/" + editor);
        }
        LanguageFiles.extractShipped(getClass().getClassLoader(), MESSAGES, dataFolder.resolve(MESSAGES));
    }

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
