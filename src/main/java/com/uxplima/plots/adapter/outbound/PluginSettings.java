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
import com.uxplima.uxmlib.config.FeatureFiles;
import com.uxplima.uxmlib.config.HoconConfig;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import com.uxplima.uxmlib.text.language.LanguageSettings;
import org.jspecify.annotations.Nullable;

public final class PluginSettings {

    public static final List<String> FEATURE_FILES = List.of("protection", "rating", "contests", "network");

    public static boolean bringUpToDate(Path file, ClassLoader resources) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(resources, "resources");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        HoconConfig config = HoconConfig.load(file);
        boolean moved = renamed(config, "leaderboards", "leaderboard");
        moved = renamed(config, "contests.vote-reward.timezone", "contests.vote-reward.time-zone") || moved;
        boolean added = config.mergeDefaults("config.conf", resources);
        if (moved && !added) {
            config.save();
        }
        return moved || added;
    }

    static boolean renamed(HoconConfig config, String from, String to) {
        org.spongepowered.configurate.ConfigurationNode old = config.nodeAt((Object[]) from.split("\\."));
        org.spongepowered.configurate.ConfigurationNode now = config.nodeAt((Object[]) to.split("\\."));
        if (old.virtual() || !now.virtual()) {
            return false;
        }
        now.from(old);
        Objects.requireNonNull(old.parent(), "parent").removeChild(old.key());
        return true;
    }

    public record Snapshot(
            LanguageSettings language,
            Plots plots,
            Limits limits,
            StorageSettings storage,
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

        public Locale defaultLocale() {
            return language.defaultLocale();
        }
    }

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

    public record Limits(String worldNode, String totalNode, int defaultTotal) {

        public Limits {
            Objects.requireNonNull(worldNode, "worldNode");
            Objects.requireNonNull(totalNode, "totalNode");
            if (defaultTotal < 0) {
                throw new IllegalArgumentException("limits.default-total cannot be negative, got: " + defaultTotal);
            }
        }
    }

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

    public record Work(int blocksPerBatch, double tpsFloor, java.util.List<String> onHeld) {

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

    public record Scheduled(Duration every, int perSweep) {

        public static final Scheduled OFF = new Scheduled(Duration.ZERO, 0);

        public Scheduled {
            Objects.requireNonNull(every, "every");
            if (every.isNegative()) {
                throw new IllegalArgumentException("snapshots.scheduled.every-minutes cannot be negative");
            }
        }

        public boolean on() {
            return !every.isZero() && perSweep > 0;
        }
    }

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

    private volatile Snapshot current;

    public PluginSettings(Path file) {
        this.file = Objects.requireNonNull(file, "file");
        this.current = read();
    }

    public Snapshot current() {
        return current;
    }

    private final List<Runnable> afterReload = new ArrayList<>();

    public void afterReload(Runnable action) {
        afterReload.add(Objects.requireNonNull(action, "action"));
    }

    public void reload() {
        this.current = read();
        for (Runnable action : afterReload) {
            action.run();
        }
    }

    private Snapshot read() {
        HoconConfig config = HoconConfig.load(file);
        FeatureFiles.readInto(
                config, Objects.requireNonNull(file.toAbsolutePath().getParent(), "folder"), FEATURE_FILES);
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
                config.getInt("personality.ambience-particles", 20),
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

    private static StorageSettings storage(HoconConfig config) {
        return StorageSettings.read(config, "storage", "plots.db", "uxmplots_");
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

    private static Guestbook.Rules guestbook(HoconConfig config) {
        return new Guestbook.Rules(
                config.getInt("guestbook.max-length", 120),
                config.getList("guestbook.forbidden-words", String.class),
                Duration.ofSeconds(config.getLong("guestbook.cooldown-seconds", 3600L)),
                config.getInt("guestbook.keep-per-plot", 50));
    }

    private static TipBuilder.Rules tips(HoconConfig config) {
        return new TipBuilder.Rules(
                java.math.BigDecimal.valueOf(config.getDouble("tips.least", 1.0d)),
                java.math.BigDecimal.valueOf(config.getDouble("tips.most", 10000.0d)));
    }

    private static BuildSessions.Rules sessions(HoconConfig config) {
        return new BuildSessions.Rules(
                Duration.ofMinutes(config.getLong("sessions.longest-minutes", 120L)),
                config.getInt("sessions.most-guests", 8));
    }

    private static Dormancy expiry(HoconConfig config) {
        return new Dormancy(
                Duration.ofDays(config.getLong("expiry.warn-after-days", 30L)),
                Duration.ofDays(config.getLong("expiry.expire-after-days", 90L)),
                Duration.ofHours(Math.max(1L, config.getLong("expiry.tell-every-hours", 24L))),
                config.getBoolean("expiry.release-automatically", false));
    }

    private static Reports.Rules reports(HoconConfig config) {
        return new Reports.Rules(
                config.getInt("reports.max-length", 120),
                config.getList("reports.forbidden-words", String.class),
                Duration.ofSeconds(config.getLong("reports.cooldown-seconds", 300L)));
    }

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
                throw new IllegalArgumentException("leaderboard.refresh-seconds has to be a length of time");
            }
            if (size < 1) {
                throw new IllegalArgumentException("a board cannot hold " + size + " lines");
            }
        }
    }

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

        public java.util.Map<Milestone, java.util.List<String>> lines() {
            return java.util.Map.of(
                    Milestone.PUBLISHED, onPublished,
                    Milestone.PLACED, onPlaced,
                    Milestone.LEVELLED, onLevelled);
        }
    }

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

        public boolean alone() {
            return !overSql() && !overRedis();
        }

        public boolean overSql() {
            return "sql".equalsIgnoreCase(transport);
        }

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

    private static String particleOf(String written) {
        return WrittenParticles.names(written) ? written.strip() : "END_ROD";
    }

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

    private Viewing viewing(HoconConfig config) {
        java.util.List<PlotId> found = new java.util.ArrayList<>();
        for (String written : config.getList("archive.viewing.plots", String.class)) {
            PlotId.parse(written).ifPresent(found::add);
        }
        return new Viewing(found, Duration.ofMinutes(config.getLong("archive.viewing.minutes", 10L)));
    }

    private static VoteRewards.Rules voteReward(HoconConfig config) {
        String written = config.getString("contests.vote-reward.time-zone", "");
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
                Duration.ofSeconds(config.getLong("leaderboard.refresh-seconds", 60L)),
                config.getInt("leaderboard.size", 10),
                config.getString("leaderboard.tips-currency", ""),
                config.getList("leaderboard.honour-points", Integer.class),
                config.getString("leaderboard.post-format", "#%place% %name% - %score%"));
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
