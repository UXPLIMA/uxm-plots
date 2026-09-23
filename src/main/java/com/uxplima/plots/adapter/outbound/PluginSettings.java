package com.uxplima.plots.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.uxplima.plots.adapter.inbound.ContestBossBar;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.BuyASlot;
import com.uxplima.plots.application.Guestbook;
import com.uxplima.plots.application.Reports;
import com.uxplima.plots.application.TipBuilder;
import com.uxplima.plots.application.VoteRewards;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.expiry.Dormancy;
import com.uxplima.plots.domain.safety.ItemLimits;
import com.uxplima.plots.domain.safety.ItemRule;
import com.uxplima.plots.domain.social.Milestone;
import com.uxplima.uxmlib.config.HoconConfig;
import com.uxplima.uxmlib.text.language.LanguageSettings;
import org.jspecify.annotations.Nullable;

/**
 * The typed view of {@code config.conf}. The file is read once on enable and once per reload, and the
 * result is swapped in as one immutable snapshot. A caller reads {@link #current()} on the hot path, so no
 * caller ever sees a half-applied reload.
 *
 * <p>Nothing in this plugin reads a configuration value by string path outside this class.
 */
public final class PluginSettings {

    /**
     * Add the keys this release ships to a file an operator already has.
     *
     * <p>It lives here because this is the one class that reads the configuration file, and the guard that
     * says so is the reason: a second class touching {@code HoconConfig} is a second place the file surface
     * can drift. Nothing a person wrote is changed, and the file as it was is kept beside it.
     *
     * @return whether anything was added, so the caller can say so once in the console
     */
    public static boolean bringUpToDate(Path file, ClassLoader resources) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(resources, "resources");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        return HoconConfig.load(file).mergeDefaults("config.conf", resources);
    }

    /** One immutable snapshot of the file. */
    public record Snapshot(
            LanguageSettings language,
            Plots plots,
            Limits limits,
            Storage storage,
            Protection protection,
            Work work,
            SnapshotRules snapshots,
            RatingRules rating,
            VisitRules visits,
            Guestbook.Rules guestbook,
            TipBuilder.Rules tips,
            BuildSessions.Rules sessions,
            Dormancy expiry,
            Reports.Rules reports,
            java.util.List<String> reportReward,
            Boards boards,
            Follows follows,
            Viewing viewing,
            Bars bars,
            Outline outline,
            int ambienceCount,
            int signRadius,
            int mergeFloor,
            Network network,
            BuyASlot.Rules slots,
            com.uxplima.plots.application.FeaturePlots.Rules featured,
            ItemLimits items,
            java.util.List<String> itemTaken,
            VoteRewards.Rules voteReward,
            java.util.List<String> votePaid,
            java.util.List<String> voteCapped) {

        public Snapshot {
            Objects.requireNonNull(language, "language");
            Objects.requireNonNull(plots, "plots");
            Objects.requireNonNull(limits, "limits");
            Objects.requireNonNull(storage, "storage");
            Objects.requireNonNull(protection, "protection");
            Objects.requireNonNull(work, "work");
            Objects.requireNonNull(snapshots, "snapshots");
            Objects.requireNonNull(rating, "rating");
            Objects.requireNonNull(visits, "visits");
            Objects.requireNonNull(guestbook, "guestbook");
            Objects.requireNonNull(tips, "tips");
            Objects.requireNonNull(sessions, "sessions");
            Objects.requireNonNull(expiry, "expiry");
            Objects.requireNonNull(reports, "reports");
            Objects.requireNonNull(reportReward, "reportReward");
            Objects.requireNonNull(boards, "boards");
            Objects.requireNonNull(follows, "follows");
            Objects.requireNonNull(viewing, "viewing");
            Objects.requireNonNull(bars, "bars");
            Objects.requireNonNull(outline, "outline");
            Objects.requireNonNull(voteReward, "voteReward");
            Objects.requireNonNull(votePaid, "votePaid");
            Objects.requireNonNull(voteCapped, "voteCapped");
        }

        /** The language every message falls back to. */
        public Locale defaultLocale() {
            return language.defaultLocale();
        }
    }

    /**
     * What a plot is allowed to be, whichever world it sits in.
     *
     * @param nameMaxLength how long the name an owner writes on their plot may be. It is drawn in a window
     *     and on a hologram, so a server whose screens are narrow lowers it.
     * @param autoSearchRings how far the auto claim looks for a free plot, in rings around where it starts
     * @param autoWorld the plot world an auto claim uses when the player is in none, blank for the first
     */
    public record Plots(int nameMaxLength, int autoSearchRings, String autoWorld) {

        public Plots {
            Objects.requireNonNull(autoWorld, "autoWorld");
            if (nameMaxLength < 1) {
                throw new IllegalArgumentException("plots.name-max-length must be at least 1, got: " + nameMaxLength);
            }
            if (autoSearchRings < 0) {
                throw new IllegalArgumentException(
                        "plots.auto-search-rings cannot be negative, got: " + autoSearchRings);
            }
        }
    }

    /**
     * Where the plot limits are read from.
     *
     * <p>Two prefixes and one default. This plugin never learns a rank name: the operator names the prefix
     * and grants {@code <prefix>.12} to whichever group they like. The per world default is the world file's
     * own, so it is not repeated here.
     *
     * @param worldNode the prefix a per world limit is granted under
     * @param totalNode the prefix a limit across every world is granted under
     * @param defaultTotal how many plots a player with no rung may hold in total, zero for no limit
     */
    public record Limits(String worldNode, String totalNode, int defaultTotal) {

        public Limits {
            Objects.requireNonNull(worldNode, "worldNode");
            Objects.requireNonNull(totalNode, "totalNode");
            if (defaultTotal < 0) {
                throw new IllegalArgumentException("limits.default-total cannot be negative, got: " + defaultTotal);
            }
        }
    }

    /**
     * Where the plots are kept.
     *
     * <p>The URL is handed to the builder exactly as it is written, because the builder reads it and
     * decides what kind of database it is. A SQLite file opened with the settings of a network backend
     * takes several connections against a database that allows one writer, with no write ahead journal
     * and no busy timeout, and it passes every test and then loses data on a server with players on it.
     *
     * @param jdbcUrl the URL, or the SQLite file in this plugin's folder when it is left empty
     * @param username the user, for a database that wants one
     * @param password the password, for a database that wants one
     * @param poolSize how many connections the pool may open
     */
    public record Storage(String jdbcUrl, String username, String password, int poolSize) {

        public Storage {
            Objects.requireNonNull(jdbcUrl, "jdbcUrl");
            Objects.requireNonNull(username, "username");
            Objects.requireNonNull(password, "password");
            if (poolSize < 1) {
                throw new IllegalArgumentException("storage.pool-size must be at least 1, got: " + poolSize);
            }
        }
    }

    /**
     * What a player who is not trusted may do, and what they are told when they may not.
     *
     * <p>Every refusal is a list of effects rather than a line, which is the family rule and not this
     * plugin's choice. An empty list is not an omission: it means the operator wants the line out of the
     * message catalogue, which is the only one that reaches a player in their own language. A list written
     * here is written once, in one language, and that is the trade an operator makes when they take the
     * wording over.
     *
     * @param buildOnRoads whether anybody may build on the road between plots
     * @param buildOnUnclaimed whether anybody may build on a plot nobody has taken
     * @param refusalCooldown how long to wait before telling the same player the same thing again
     * @param onRoad what a player is told when they touch a road
     * @param onUnclaimed what a player is told when they touch an unclaimed plot
     * @param onNotTrusted what a player is told when they touch somebody else's plot
     * @param onBanned what a player is told when they touch a plot that has banned them
     */
    public record Protection(
            boolean buildOnRoads,
            boolean buildOnUnclaimed,
            Duration refusalCooldown,
            List<String> onRoad,
            List<String> onUnclaimed,
            List<String> onNotTrusted,
            List<String> onBanned,
            List<String> onEdit,
            CrossBoundary crossBoundary,
            Redstone redstone,
            List<String> forbiddenBlocks) {

        public Protection {
            Objects.requireNonNull(crossBoundary, "crossBoundary");
            Objects.requireNonNull(redstone, "redstone");
            forbiddenBlocks = List.copyOf(forbiddenBlocks);
            Objects.requireNonNull(refusalCooldown, "refusalCooldown");
            if (refusalCooldown.isNegative()) {
                throw new IllegalArgumentException("protection.refusal-cooldown cannot be negative");
            }
            onRoad = List.copyOf(onRoad);
            onUnclaimed = List.copyOf(onUnclaimed);
            onNotTrusted = List.copyOf(onNotTrusted);
            onBanned = List.copyOf(onBanned);
        }
    }

    /**
     * The tricks that start outside a plot and land inside it.
     *
     * <p>Every one of these is a real way past a protection that only watches what a player does with their
     * own hands, and every product in this market that has been running long enough has a list like it. Each
     * switches off on its own, because a server that wants pistons across a boundary for a redstone world is
     * a server that knows what it is asking for.
     *
     * @param pistons a piston in one plot pushing a block into another
     * @param stickyPistons a sticky piston pulling a block out of one, which is the other half and the
     *     half that takes rather than gives
     * @param dispensers a dispenser placing or emptying across the line
     * @param droppers a dropper doing the same, which is a different block and a different switch
     * @param liquids water and lava flowing over the edge
     * @param fire fire spreading past the boundary
     * @param explosions an explosion taking blocks out of a plot it did not start in
     * @param doors a door or a trapdoor on a plot's edge, opened from outside it
     * @param treeGrowth a tree planted on one plot growing into the next
     * @param fallingBlocks sand or gravel landing on the other side
     * @param projectiles an arrow fired from outside setting off a button or a target inside
     * @param entityTeleport an enderman or anything else stepping across the line by teleport
     * @param portals a portal forming across the line
     */
    public record CrossBoundary(
            boolean pistons,
            boolean stickyPistons,
            boolean dispensers,
            boolean droppers,
            boolean liquids,
            boolean fire,
            boolean explosions,
            boolean doors,
            boolean treeGrowth,
            boolean fallingBlocks,
            boolean projectiles,
            boolean entityTeleport,
            boolean portals) {}

    /**
     * The rate a plot's redstone may run at before this plugin switches it off.
     *
     * <p>A lag machine is a redstone clock nobody meant to leave running, and it is invisible until the
     * server is already struggling. Counting the changes per plot and pausing the plot that is causing them
     * costs one counter and finds the plot by name, which is the part an operator cannot do for themselves.
     *
     * @param enabled whether to count at all
     * @param changesPerSecond how many redstone changes one plot may cause in a second
     * @param pause how long that plot's redstone stays off once it has gone over
     */
    public record Redstone(boolean enabled, int changesPerSecond, Duration pause, java.util.List<String> onPaused) {

        public Redstone {
            Objects.requireNonNull(pause, "pause");
            onPaused = java.util.List.copyOf(Objects.requireNonNull(onPaused, "onPaused"));
            if (changesPerSecond < 1) {
                throw new IllegalArgumentException(
                        "protection.redstone.changes-per-second must be at least 1, got: " + changesPerSecond);
            }
            if (pause.isNegative()) {
                throw new IllegalArgumentException("protection.redstone.pause cannot be negative");
            }
        }
    }

    /**
     * How fast this plugin rewrites blocks.
     *
     * <p>A reset of a sixty four block plot is about half a million blocks. Doing that in one go is a
     * server that stops for a second, so it goes a batch at a time and this is the batch. Raise it on a
     * server with nobody on it and lower it on one that is full.
     *
     * <p>A batch is not enough on its own. A batch is a fixed amount of work per turn and a server under
     * load is a server whose turns are already late, so the plugin also stops between batches while the
     * tick rate is under the floor. Nothing is cancelled and no cursor is lost: the job waits and goes on.
     *
     * @param blocksPerBatch how many blocks one batch looks at
     * @param tpsFloor the tick rate under which no batch runs at all
     * @param onHeld what a player is told the first time their job is held, as an effect list
     */
    public record Work(int blocksPerBatch, double tpsFloor, java.util.List<String> onHeld) {

        /**
         * The lowest floor an operator may set.
         *
         * <p>Under five ticks a second nothing on the server is working, and a plugin pushing half a
         * million block writes through it is a plugin making sure it stays that way. An operator who wants
         * the work to go through anyway is asking for a number that cannot be given.
         */
        public static final double LOWEST_FLOOR = 5.0d;

        public Work {
            Objects.requireNonNull(onHeld, "onHeld");
            onHeld = java.util.List.copyOf(onHeld);
            if (blocksPerBatch < 1) {
                throw new IllegalArgumentException("work.blocks-per-batch must be at least 1, got: " + blocksPerBatch);
            }
            tpsFloor = Math.max(LOWEST_FLOOR, tpsFloor);
        }
    }

    /**
     * How many pictures of a plot to keep, and when to take one without being asked.
     *
     * <p>The automatic one before a reset is the difference between a mistake and a disaster. A player who
     * reset the wrong plot has lost a month; a player who reset the wrong plot and can put it back has lost
     * a minute.
     *
     * <p><b>The two kinds are capped apart.</b> Counted together, every picture this plugin takes before
     * writing over a plot costs a picture somebody chose to keep, so a run of resets leaves a folder of
     * pictures of an empty plot. The one worth having is the one the cap throws away.
     *
     * @param keep how many pictures somebody asked for one plot keeps, oldest dropped first
     * @param keepAutomatic how many the plugin keeps of its own, counted apart from the above
     * @param beforeReset whether to take one automatically before a reset or a clear, which are the
     *     two verbs an owner can type that take a build down
     * @param scheduled the timer that photographs what has been built on
     */
    public record SnapshotRules(int keep, int keepAutomatic, boolean beforeReset, Scheduled scheduled) {

        public SnapshotRules {
            Objects.requireNonNull(scheduled, "scheduled");
            if (keep < 1) {
                throw new IllegalArgumentException("snapshots.keep must be at least 1, got: " + keep);
            }
            if (keepAutomatic < 1) {
                throw new IllegalArgumentException(
                        "snapshots.keep-automatic must be at least 1, got: " + keepAutomatic);
            }
        }
    }

    /**
     * The timer that photographs plots by itself.
     *
     * <p><b>Only what has been built on since the last picture.</b> A sweep that photographed every plot
     * would read every block of every plot on the server on a timer, and most of those reads would write a
     * file byte for byte the same as the one before it. What it costs is the whole server's disk and the
     * whole server's ticks, and what it buys is nothing at all.
     *
     * <p>The number per sweep is the brake. A server where two hundred plots were built on in ten minutes
     * would otherwise queue two hundred full plot reads at once, and the rest wait for the next sweep
     * rather than all arriving together.
     *
     * @param every how long between sweeps, or zero for a server that wants none of this
     * @param perSweep how many plots one sweep photographs at most
     */
    public record Scheduled(Duration every, int perSweep) {

        /** A server that has written nothing, which is every server until an operator writes a period. */
        public static final Scheduled OFF = new Scheduled(Duration.ZERO, 0);

        public Scheduled {
            Objects.requireNonNull(every, "every");
            if (every.isNegative()) {
                throw new IllegalArgumentException("snapshots.scheduled.every-minutes cannot be negative");
            }
        }

        /** Whether the operator asked for this at all. */
        public boolean on() {
            return !every.isZero() && perSweep > 0;
        }
    }

    /**
     * What makes a rating worth anything.
     *
     * <p>Every product in this market stores a rating and none of them checks that the voter ever stood in
     * the build. A plot rated five by one friend from a spawn point then outranks a plot rated four by
     * forty players who walked round it, and the front page becomes a list of who has friends.
     *
     * @param mustHaveStoodFor how long somebody has to have been standing in a plot before they may rate it
     * @param waitBeforeChanging how long before they may change what they said
     * @param trendingHalfLife how long it takes a vote or a visit to count half as much towards trending
     * @param trendingVisitWeight what one fresh visit is worth beside one star of one fresh vote. A server
     *     where building is the point and one where visiting is the point want different numbers, and
     *     neither of them is ours to choose
     * @param confidenceVotes how many votes a plot needs before its own average carries most of the weight
     *     in the gallery's rating order. Below it the average is pulled towards {@code confidenceAverage},
     *     so one friend saying five does not put a plot above every build on the server.
     * @param confidenceAverage what a plot with nothing said about it is assumed to be worth
     */
    public record RatingRules(
            Duration mustHaveStoodFor,
            Duration waitBeforeChanging,
            Duration trendingHalfLife,
            double trendingVisitWeight,
            int confidenceVotes,
            double confidenceAverage,
            java.util.List<String> categories) {

        public RatingRules {
            Objects.requireNonNull(mustHaveStoodFor, "mustHaveStoodFor");
            Objects.requireNonNull(waitBeforeChanging, "waitBeforeChanging");
            Objects.requireNonNull(trendingHalfLife, "trendingHalfLife");
            if (trendingHalfLife.isZero() || trendingHalfLife.isNegative()) {
                throw new IllegalArgumentException("rating.trending-half-life-days has to be a length of time");
            }
            if (trendingVisitWeight < 0.0d) {
                throw new IllegalArgumentException("rating.trending-visit-weight cannot be " + trendingVisitWeight);
            }
            if (confidenceVotes < 0) {
                throw new IllegalArgumentException("rating.confidence-votes cannot be " + confidenceVotes);
            }
        }
    }

    /**
     * What counts as somebody having been to a plot.
     *
     * <p>The headline number is how many different people have seen it rather than how many times a door
     * opened, because a count of entries is farmed by walking in and out of your own build.
     *
     * @param countAfter how long somebody has to stay before it is a visit rather than a corner cut
     * @param countAgainAfter how long before the same player counts again
     * @param sweepEvery how often to look at who is standing where
     */
    public record VisitRules(Duration countAfter, Duration countAgainAfter, Duration sweepEvery) {

        public VisitRules {
            Objects.requireNonNull(countAfter, "countAfter");
            Objects.requireNonNull(countAgainAfter, "countAgainAfter");
            Objects.requireNonNull(sweepEvery, "sweepEvery");
            if (sweepEvery.isZero() || sweepEvery.isNegative()) {
                throw new IllegalArgumentException("visits.sweep-every-seconds has to be a length of time");
            }
        }
    }

    private final Path file;

    /** Where a SQLite file goes when the operator names no URL. */
    private final Path dataFolder;

    // A volatile reference, not an AtomicReference. A reference assignment is already atomic, and volatile
    // gives the visibility that a reader on another region thread needs. AtomicReference would only add a
    // compare-and-set that nothing here uses, and its get() is nullable, which this field never is.
    private volatile Snapshot current;

    public PluginSettings(Path file, Path dataFolder) {
        this.file = Objects.requireNonNull(file, "file");
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.current = read();
    }

    public Snapshot current() {
        return current;
    }

    /** What runs at the end of every reload, in the order it was registered. */
    private final List<Runnable> afterReload = new ArrayList<>();

    /**
     * Run {@code action} after every reload, once the new snapshot is in place.
     *
     * <p>The words and the palette are read by the module rather than here, and they have to move at the same
     * moment as the numbers: a reload that repaints half of what a player sees is worse than one that repaints
     * none. See UI-STYLE.md section 14.2.
     */
    public void afterReload(Runnable action) {
        afterReload.add(Objects.requireNonNull(action, "action"));
    }

    /**
     * Re-read the file. A parse error propagates, and the previous snapshot stays in place, so the server
     * keeps running on the last configuration that was known to be good.
     */
    public void reload() {
        this.current = read();
        for (Runnable action : afterReload) {
            action.run();
        }
    }

    private Snapshot read() {
        HoconConfig config = HoconConfig.load(file);
        return new Snapshot(
                language(config),
                plots(config),
                limits(config),
                storage(config),
                protection(config),
                work(config),
                snapshots(config),
                rating(config),
                visits(config),
                guestbook(config),
                tips(config),
                sessions(config),
                expiry(config),
                reports(config),
                config.getList("reports.reward", String.class),
                boards(config),
                follows(config),
                viewing(config),
                bars(config),
                outline(config),
                config.getInt("personality.ambience-particles", 3),
                config.getInt("personality.sign-radius-plots", 2),
                config.getInt("merge.most-plots", 4),
                network(config),
                slots(config),
                featured(config),
                items(config),
                config.getList("crash-items.on-taken", String.class),
                voteReward(config),
                config.getList("contests.vote-reward.effects", String.class),
                config.getList("contests.vote-reward.when-capped", String.class));
    }

    private Storage storage(HoconConfig config) {
        String written = config.getString("storage.jdbc-url", "");
        String fallback = "jdbc:sqlite:" + dataFolder.resolve("plots.db");
        return new Storage(
                written.isBlank() ? fallback : written,
                config.getString("storage.username", ""),
                config.getString("storage.password", ""),
                config.getInt("storage.pool-size", 4));
    }

    private static Protection protection(HoconConfig config) {
        return new Protection(
                config.getBoolean("protection.build-on-roads", false),
                config.getBoolean("protection.build-on-unclaimed", false),
                Duration.ofMillis(config.getLong("protection.refusal-cooldown-ms", 2000L)),
                config.getList("protection.refusals.road", String.class),
                config.getList("protection.refusals.unclaimed", String.class),
                config.getList("protection.refusals.not-trusted", String.class),
                config.getList("protection.refusals.banned", String.class),
                config.getList("protection.refusals.edit", String.class),
                crossBoundary(config),
                redstone(config),
                config.getList("protection.forbidden-blocks", String.class));
    }

    private static CrossBoundary crossBoundary(HoconConfig config) {
        return new CrossBoundary(
                config.getBoolean("protection.cross-boundary.pistons", true),
                config.getBoolean("protection.cross-boundary.sticky-pistons", true),
                config.getBoolean("protection.cross-boundary.dispensers", true),
                config.getBoolean("protection.cross-boundary.droppers", true),
                config.getBoolean("protection.cross-boundary.liquids", true),
                config.getBoolean("protection.cross-boundary.fire", true),
                config.getBoolean("protection.cross-boundary.explosions", true),
                config.getBoolean("protection.cross-boundary.doors", true),
                config.getBoolean("protection.cross-boundary.tree-growth", true),
                config.getBoolean("protection.cross-boundary.falling-blocks", true),
                config.getBoolean("protection.cross-boundary.projectiles", true),
                config.getBoolean("protection.cross-boundary.entity-teleport", true),
                config.getBoolean("protection.cross-boundary.portals", true));
    }

    private static VisitRules visits(HoconConfig config) {
        return new VisitRules(
                Duration.ofSeconds(config.getLong("visits.count-after-seconds", 15L)),
                Duration.ofSeconds(config.getLong("visits.count-again-after-seconds", 3600L)),
                Duration.ofSeconds(config.getLong("visits.sweep-every-seconds", 10L)));
    }

    /**
     * What an operator has decided about a guestbook.
     *
     * <p>The forbidden words are theirs and nothing here ships a list. A plugin that decided which words a
     * server disallows would be a plugin imposing a culture on people who did not ask for one, and the list
     * that is right for a server of eight year olds is wrong for one of adults.
     */
    private static Guestbook.Rules guestbook(HoconConfig config) {
        return new Guestbook.Rules(
                config.getInt("guestbook.max-length", 120),
                config.getList("guestbook.forbidden-words", String.class),
                Duration.ofSeconds(config.getLong("guestbook.cooldown-seconds", 3600L)),
                config.getInt("guestbook.keep-per-plot", 50));
    }

    /**
     * What the operator has decided about tipping.
     *
     * <p>Both ends are theirs. The floor stops a tip of a penny costing two writes, and the ceiling is what
     * makes a mistyped number a refusal rather than somebody's savings changing hands.
     */
    private static TipBuilder.Rules tips(HoconConfig config) {
        return new TipBuilder.Rules(
                java.math.BigDecimal.valueOf(config.getDouble("tips.least", 1.0d)),
                java.math.BigDecimal.valueOf(config.getDouble("tips.most", 10000.0d)));
    }

    /**
     * What the operator has decided about a shared building session.
     *
     * <p>The length is the line between this feature and the trust list. An owner who wants a friend
     * building for a week wants a member, and a session that could run for a week would be a member list
     * that nobody can read.
     */
    private static BuildSessions.Rules sessions(HoconConfig config) {
        return new BuildSessions.Rules(
                Duration.ofMinutes(config.getLong("sessions.longest-minutes", 120L)),
                config.getInt("sessions.most-guests", 8));
    }

    /**
     * How long an owner may be away before their plot is anybody else's business.
     *
     * <p>The release is off in the shipped file and that is not timidity. A plugin that deletes a build
     * because somebody was ill for a month is a plugin that gets uninstalled the first time it happens, and
     * an operator who wants it can turn it on in one line.
     */
    private static Dormancy expiry(HoconConfig config) {
        return new Dormancy(
                Duration.ofDays(config.getLong("expiry.warn-after-days", 30L)),
                Duration.ofDays(config.getLong("expiry.expire-after-days", 90L)),
                Duration.ofHours(Math.max(1L, config.getLong("expiry.tell-every-hours", 24L))),
                config.getBoolean("expiry.release-automatically", false));
    }

    /**
     * What the operator has decided about reporting a build.
     *
     * <p>The reward for a report that turned out to be right is an effect list like every other, so an
     * operator who wants to pay in money writes a give-money line and one who wants to say thank you
     * writes a message. An empty list turns it off.
     */
    private static Reports.Rules reports(HoconConfig config) {
        return new Reports.Rules(
                config.getInt("reports.max-length", 120),
                config.getList("reports.forbidden-words", String.class),
                Duration.ofSeconds(config.getLong("reports.cooldown-seconds", 300L)));
    }

    /**
     * How often the boards are rebuilt, how long they are, and which money the tips board counts.
     *
     * @param refreshEvery how often every board is built again, which is the only thing that changes
     *     what one says
     * @param size how many lines a board holds
     * @param tipsCurrency which money the tips board counts, because there is no exchange rate here
     */
    public record Boards(
            Duration refreshEvery,
            int size,
            String tipsCurrency,
            java.util.List<Integer> honourPoints,
            String postFormat) {

        public Boards {
            Objects.requireNonNull(refreshEvery, "refreshEvery");
            Objects.requireNonNull(tipsCurrency, "tipsCurrency");
            if (refreshEvery.isZero() || refreshEvery.isNegative()) {
                throw new IllegalArgumentException("leaderboards.refresh-seconds has to be a length of time");
            }
            if (size < 1) {
                throw new IllegalArgumentException("a board cannot hold " + size + " lines");
            }
        }
    }

    /**
     * What a player is told about the builders they follow.
     *
     * <p>One effect list per milestone, and an empty list means the milestone is never announced. That is
     * how a milestone is turned off: there is no separate switch to disagree with the list.
     *
     * @param watchEvery how often the plots of followed builders are looked at to see whether one has
     *     levelled up. A level is worked out rather than stored, so there is no moment to subscribe to and
     *     somebody has to look.
     * @param maxFollowed how many builders one player may follow, because a notice is sent to a player and
     *     not to a list, and somebody following everybody is somebody who has muted the server
     */
    public record Follows(
            Duration watchEvery,
            int maxFollowed,
            java.util.List<String> onPublished,
            java.util.List<String> onPlaced,
            java.util.List<String> onLevelled) {

        public Follows {
            Objects.requireNonNull(watchEvery, "watchEvery");
            Objects.requireNonNull(onPublished, "onPublished");
            Objects.requireNonNull(onPlaced, "onPlaced");
            Objects.requireNonNull(onLevelled, "onLevelled");
            if (watchEvery.isZero() || watchEvery.isNegative()) {
                throw new IllegalArgumentException("follow.watch-seconds has to be a length of time");
            }
            if (maxFollowed < 1) {
                throw new IllegalArgumentException("nobody can follow " + maxFollowed + " builders");
            }
        }

        /** The lists keyed the way the notices ask for them. */
        public java.util.Map<Milestone, java.util.List<String>> lines() {
            return java.util.Map.of(
                    Milestone.PUBLISHED, onPublished,
                    Milestone.PLACED, onPlaced,
                    Milestone.LEVELLED, onLevelled);
        }
    }

    /**
     * How this server hears from the others.
     *
     * <p>{@code none} is on its own, which is most servers and what this ships as. {@code sql} is a table
     * everybody polls, for a network that already shares a database. {@code redis} is a channel.
     *
     * @param transport which of the three
     * @param name what this server calls itself on the wire, so it can skip its own messages. Empty and
     *     one is made up at boot, which is right for a server that never had two copies of a name
     * @param every how often the table is polled, which the other two transports ignore
     * @param keepFor how long a row is kept before it is swept
     */
    public record Network(
            String transport,
            String name,
            Duration every,
            Duration keepFor,
            String redisUri,
            String channel,
            Duration stale,
            Duration handoffWithin) {

        public Network {
            Objects.requireNonNull(transport, "transport");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(every, "every");
            Objects.requireNonNull(keepFor, "keepFor");
            Objects.requireNonNull(redisUri, "redisUri");
            Objects.requireNonNull(channel, "channel");
            Objects.requireNonNull(stale, "stale");
            Objects.requireNonNull(handoffWithin, "handoffWithin");
            if (every.isZero() || every.isNegative()) {
                throw new IllegalArgumentException("network.poll-seconds has to be a length of time");
            }
        }

        /** Whether this server is on its own, which is every server until an operator writes otherwise. */
        public boolean alone() {
            return !overSql() && !overRedis();
        }

        /** Whether the transport is the table everybody polls. */
        public boolean overSql() {
            return "sql".equalsIgnoreCase(transport);
        }

        /** Whether the transport is a channel, which also needs an address to reach it at. */
        public boolean overRedis() {
            return "redis".equalsIgnoreCase(transport) && !redisUri.isBlank();
        }
    }

    private static Network network(HoconConfig config) {
        return new Network(
                config.getString("network.transport", "none"),
                config.getString("network.server-name", ""),
                Duration.ofSeconds(config.getLong("network.poll-seconds", 2L)),
                Duration.ofMinutes(config.getLong("network.keep-minutes", 30L)),
                config.getString("network.redis-uri", ""),
                config.getString("network.channel", "uxmplots"),
                Duration.ofMinutes(config.getLong("network.server-stale-minutes", 3L)),
                Duration.ofSeconds(config.getLong("network.handoff-seconds", 60L)));
    }

    /**
     * The gallery's two rows: how many places each holds, how long a paid one lasts and what it costs.
     *
     * <p>A currency the file leaves empty means no place is for sale, whatever the count says. That is the
     * right answer for an operator who turned the row on and has not decided what it is worth.
     */
    private static com.uxplima.plots.application.FeaturePlots.Rules featured(HoconConfig config) {
        return new com.uxplima.plots.application.FeaturePlots.Rules(
                config.getInt("featured.pinned-slots", 9),
                config.getInt("featured.sponsored-slots", 9),
                java.time.Duration.ofHours(config.getLong("featured.sponsored-hours", 168L)),
                com.uxplima.plots.domain.CurrencyId.parse(config.getString("featured.sponsored-currency", ""))
                        .map(currency -> new com.uxplima.plots.domain.Money(
                                currency,
                                java.math.BigDecimal.valueOf(config.getDouble("featured.sponsored-price", 0.0d))))
                        .orElse(null));
    }

    /**
     * What a plot slot costs and how many anybody may buy.
     *
     * <p>The same price shape a world uses for a plot, because it is the same question: what does the
     * next one cost somebody who already holds some. A slot with no currency is not for sale, which is
     * what the shipped file says.
     */
    private static BuyASlot.Rules slots(HoconConfig config) {
        return new BuyASlot.Rules(
                new com.uxplima.plots.domain.world.PlotPrice(
                        java.math.BigDecimal.valueOf(config.getDouble("slots.first", 500.0d)),
                        java.math.BigDecimal.valueOf(config.getDouble("slots.step", 500.0d)),
                        com.uxplima.plots.domain.world.PlotPrice.Curve.parse(config.getString("slots.curve", "linear"))
                                .orElse(com.uxplima.plots.domain.world.PlotPrice.Curve.LINEAR),
                        com.uxplima.plots.domain.CurrencyId.parse(config.getString("slots.currency", ""))
                                .orElse(null),
                        java.math.BigDecimal.ZERO),
                config.getInt("slots.most", 0));
    }

    /**
     * Which crash item rules are asked, and what counts as too much.
     *
     * <p>A rule that is not switched on is not in the set, so it is never asked and costs nothing. That is
     * requirement twenty one: every one of these switches off on its own.
     */
    private static ItemLimits items(HoconConfig config) {
        java.util.Set<ItemRule> on = new java.util.LinkedHashSet<>();
        for (ItemRule rule : ItemRule.values()) {
            if (config.getBoolean("crash-items.rules." + rule.id(), false)) {
                on.add(rule);
            }
        }
        return new ItemLimits(
                on,
                config.getInt("crash-items.book-characters", 12_000),
                config.getInt("crash-items.book-pages", 50),
                config.getInt("crash-items.firework-explosions", 12),
                config.getInt("crash-items.potion-effects", 8),
                config.getInt("crash-items.potion-level", 10),
                config.getDouble("crash-items.attribute", 100.0d));
    }

    /**
     * The line in the air that shows where a plot ends.
     *
     * @param particle what it is drawn with, as the file writes it: a name, and the data a particle such as
     *     dust needs after it. No block is ever placed: a line of wool left behind by a server that stopped
     *     mid-draw is a line somebody has to dig out of their house
     * @param showFor how long it stays up altogether
     * @param every how often it is redrawn, because particles do not last
     */
    public record Outline(String particle, Duration showFor, Duration every) {

        public Outline {
            Objects.requireNonNull(particle, "particle");
            Objects.requireNonNull(showFor, "showFor");
            Objects.requireNonNull(every, "every");
            if (every.isZero() || every.isNegative()) {
                throw new IllegalArgumentException("personality.border.every-millis has to be a length of time");
            }
        }
    }

    private static Outline outline(HoconConfig config) {
        return new Outline(
                particleOf(config.getString("personality.border.particle", "END_ROD")),
                Duration.ofSeconds(config.getLong("personality.border.seconds", 8L)),
                Duration.ofMillis(config.getLong("personality.border.every-millis", 500L)));
    }

    /** What the border is drawn with, or the shipped end rod when the file names no particle the server has. */
    private static String particleOf(String written) {
        return WrittenParticles.names(written) ? written.strip() : "END_ROD";
    }

    /**
     * The bar across the top of the screen that counts a contest's phase down.
     *
     * @param enabled whether there is one at all. A server that runs one contest a year would rather not
     *     have a bar on every screen for the other eleven months
     * @param shownTo who sees it
     * @param phases which phases are worth a bar. Closed is never one of them, whatever a file says: a bar
     *     counting down to a contest that is over is a bar that never goes away
     * @param colour the bar's colour
     * @param overlay whether it is drawn solid or notched
     */
    public record Bars(
            boolean enabled,
            ContestBossBar.ShownTo shownTo,
            java.util.Set<ContestPhase> phases,
            net.kyori.adventure.bossbar.BossBar.Color colour,
            net.kyori.adventure.bossbar.BossBar.Overlay overlay) {

        public Bars {
            Objects.requireNonNull(shownTo, "shownTo");
            Objects.requireNonNull(phases, "phases");
            Objects.requireNonNull(colour, "colour");
            Objects.requireNonNull(overlay, "overlay");
            java.util.Set<ContestPhase> without = new java.util.LinkedHashSet<>(phases);
            without.remove(ContestPhase.CLOSED);
            phases = java.util.Set.copyOf(without);
        }
    }

    /**
     * Read the bar's settings, falling back on anything a file gets wrong rather than refusing to boot.
     *
     * <p>A colour nobody recognises is one word in one file, and one word in one file must never cost a
     * server its start.
     */
    private static Bars bars(HoconConfig config) {
        java.util.Set<ContestPhase> phases = new java.util.LinkedHashSet<>();
        for (String written : config.getList("contests.boss-bar.phases", String.class)) {
            ContestPhase.parse(written).ifPresent(phases::add);
        }
        if (phases.isEmpty()) {
            phases = java.util.Set.of(ContestPhase.ANNOUNCED, ContestPhase.BUILDING, ContestPhase.JUDGING);
        }
        return new Bars(
                config.getBoolean("contests.boss-bar.enabled", true),
                ContestBossBar.ShownTo.parse(config.getString("contests.boss-bar.show-to", "in-a-plot-world"))
                        .orElse(ContestBossBar.ShownTo.IN_A_PLOT_WORLD),
                phases,
                colourOf(config.getString("contests.boss-bar.colour", "blue")),
                overlayOf(config.getString("contests.boss-bar.style", "notched-10")));
    }

    private static net.kyori.adventure.bossbar.BossBar.Color colourOf(String written) {
        for (net.kyori.adventure.bossbar.BossBar.Color colour : net.kyori.adventure.bossbar.BossBar.Color.values()) {
            if (colour.name().equalsIgnoreCase(written.trim().replace('-', '_'))) {
                return colour;
            }
        }
        return net.kyori.adventure.bossbar.BossBar.Color.BLUE;
    }

    private static net.kyori.adventure.bossbar.BossBar.Overlay overlayOf(String written) {
        for (net.kyori.adventure.bossbar.BossBar.Overlay overlay :
                net.kyori.adventure.bossbar.BossBar.Overlay.values()) {
            if (overlay.name().equalsIgnoreCase(written.trim().replace('-', '_'))) {
                return overlay;
            }
        }
        return net.kyori.adventure.bossbar.BossBar.Overlay.NOTCHED_10;
    }

    /**
     * The ground set aside for looking at a build that was kept.
     *
     * <p>Named plot by plot rather than by an area, because a plugin that carved out its own area would be
     * a plugin deciding where a builder's world starts. An operator who wants ten viewing plots writes ten
     * ids, and they are ids they can walk to and check.
     *
     * @param plots the plots this plugin may write a viewing copy over. A plot somebody owns is refused,
     *     whatever this list says: a viewing copy pasted over a house is the worst thing this plugin could
     *     do to anybody.
     * @param hold how long one stays with the viewer before the ground goes back
     */
    public record Viewing(java.util.List<PlotId> plots, Duration hold) {

        public Viewing {
            Objects.requireNonNull(plots, "plots");
            Objects.requireNonNull(hold, "hold");
            plots = java.util.List.copyOf(plots);
            if (hold.isZero() || hold.isNegative()) {
                throw new IllegalArgumentException("archive.viewing.minutes has to be a length of time");
            }
        }
    }

    /**
     * Read the viewing plots, dropping anything that is not a plot id.
     *
     * <p>Dropped rather than thrown over. One mistyped id in a list of ten must cost that one plot and not
     * the plugin's boot, and the doctor counts what is usable, so an operator finds out from the line that
     * exists to tell them.
     */
    private Viewing viewing(HoconConfig config) {
        java.util.List<PlotId> found = new java.util.ArrayList<>();
        for (String written : config.getList("archive.viewing.plots", String.class)) {
            PlotId.parse(written).ifPresent(found::add);
        }
        return new Viewing(found, Duration.ofMinutes(config.getLong("archive.viewing.minutes", 10L)));
    }

    /**
     * How many votes a day are paid for, and whose day that is.
     *
     * <p>An empty timezone is the machine's own. A server and its players are often in different places,
     * and a cap that resets at four in the morning is a cap nobody understands.
     */
    private static VoteRewards.Rules voteReward(HoconConfig config) {
        String written = config.getString("contests.vote-reward.timezone", "");
        return new VoteRewards.Rules(
                config.getInt("contests.vote-reward.per-day", 10),
                written.isBlank() ? java.time.ZoneId.systemDefault() : java.time.ZoneId.of(written));
    }

    private static Follows follows(HoconConfig config) {
        return new Follows(
                Duration.ofSeconds(config.getLong("follow.watch-seconds", 300L)),
                config.getInt("follow.max-followed", 100),
                config.getList("follow.on-published", String.class),
                config.getList("follow.on-placed", String.class),
                config.getList("follow.on-levelled", String.class));
    }

    private static Boards boards(HoconConfig config) {
        return new Boards(
                Duration.ofSeconds(config.getLong("leaderboards.refresh-seconds", 60L)),
                config.getInt("leaderboards.size", 10),
                config.getString("leaderboards.tips-currency", ""),
                config.getList("leaderboards.honour-points", Integer.class),
                // Unstyled here and styled in the shipped file. A coloured default in code would be
                // shipped content that no operator can find to change.
                config.getString("leaderboards.post-format", "#%place% %name% - %score%"));
    }

    private static RatingRules rating(HoconConfig config) {
        return new RatingRules(
                Duration.ofSeconds(config.getLong("rating.must-have-stood-for-seconds", 30L)),
                Duration.ofSeconds(config.getLong("rating.wait-before-changing-seconds", 3600L)),
                Duration.ofDays(config.getLong("rating.trending-half-life-days", 7L)),
                config.getDouble("rating.trending-visit-weight", 0.5d),
                config.getInt("rating.confidence-votes", 5),
                config.getDouble("rating.confidence-average", 3.0d),
                config.getList("rating.categories", String.class));
    }

    private static SnapshotRules snapshots(HoconConfig config) {
        return new SnapshotRules(
                config.getInt("snapshots.keep", 5),
                config.getInt("snapshots.keep-automatic", 5),
                config.getBoolean("snapshots.before-reset", true),
                new Scheduled(
                        Duration.ofMinutes(config.getLong("snapshots.scheduled.every-minutes", 0L)),
                        config.getInt("snapshots.scheduled.per-sweep", 10)));
    }

    private static Work work(HoconConfig config) {
        return new Work(
                config.getInt("work.blocks-per-batch", 20000),
                config.getDouble("work.tps-floor", 17.0d),
                config.getList("work.held", String.class));
    }

    private static Redstone redstone(HoconConfig config) {
        return new Redstone(
                config.getBoolean("protection.redstone.enabled", true),
                config.getInt("protection.redstone.changes-per-second", 200),
                Duration.ofSeconds(config.getLong("protection.redstone.pause-seconds", 30L)),
                config.getList("protection.redstone.paused", String.class));
    }

    private static Plots plots(HoconConfig config) {
        return new Plots(
                config.getInt("plots.name-max-length", 32),
                config.getInt("plots.auto-search-rings", 16),
                config.getString("plots.auto-world", "").trim());
    }

    private static Limits limits(HoconConfig config) {
        return new Limits(
                config.getString("limits.world-node", "uxmplots.limit.world."),
                config.getString("limits.total-node", "uxmplots.limit.total."),
                config.getInt("limits.default-total", 0));
    }

    /**
     * How a player's language is answered.
     *
     * <p>The three keys are the same in every plugin of ours, and uxmLib holds the order they are read in.
     * See {@code docs/04-i18n.md}.
     */
    private static LanguageSettings language(HoconConfig config) {
        return new LanguageSettings(
                localeOf(config.getString("language.default", "en"), Locale.ENGLISH),
                config.getBoolean("language.follow-client", true),
                forcedLocale(config.getString("language.force", "")));
    }

    private static @Nullable Locale forcedLocale(String tag) {
        return tag.isBlank() ? null : localeOf(tag, Locale.ENGLISH);
    }

    private static Locale localeOf(String tag, Locale fallback) {
        Locale locale = Locale.forLanguageTag(tag.trim().replace('_', '-'));
        return locale.getLanguage().isEmpty() ? fallback : locale;
    }
}
