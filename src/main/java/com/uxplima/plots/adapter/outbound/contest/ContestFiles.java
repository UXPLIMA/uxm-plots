package com.uxplima.plots.adapter.outbound.contest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.uxplima.plots.domain.PlotCoordinates;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.Afterwards;
import com.uxplima.plots.domain.contest.ContestSchedule;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.FreshPlots;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class ContestFiles {

    public static final String FOLDER = "contests";

    private static final String SUFFIX = ".conf";

    private record Snapshot(
            Map<String, ContestSpec> byId,
            List<ContestSpec> inOrder,
            Map<String, RewardLadder> ladders,
            Map<String, ContestEffects> effects) {}

    private static final DateTimeFormatter WRITTEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Path folder;
    private final ZoneId zone;
    private final Consumer<String> problems;
    private final Clock clock;

    private volatile Snapshot snapshot = new Snapshot(Map.of(), List.of(), Map.of(), Map.of());

    public ContestFiles(Path folder, ZoneId zone, Consumer<String> problems) {
        this(folder, Clock.system(zone), problems);
    }

    public ContestFiles(Path folder, Clock clock, Consumer<String> problems) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.zone = clock.getZone();
        this.problems = Objects.requireNonNull(problems, "problems");
        reload();
    }

    public void reload() {
        Map<String, ContestSpec> found = new LinkedHashMap<>();
        Map<String, RewardLadder> ladders = new LinkedHashMap<>();
        Map<String, ContestEffects> fanfares = new LinkedHashMap<>();
        if (!Files.isDirectory(folder)) {
            snapshot = new Snapshot(Map.of(), List.of(), Map.of(), Map.of());
            return;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(SUFFIX))
                    .sorted()
                    .toList()) {
                readOne(file).ifPresent(read -> {
                    found.put(read.contest().id(), read.contest());
                    ladders.put(read.contest().id(), read.ladder());
                    fanfares.put(read.contest().id(), read.effects());
                });
            }
        } catch (IOException unreadable) {
            problems.accept("the contests folder at " + folder + " could not be listed: " + unreadable.getMessage());
        }
        snapshot =
                new Snapshot(Map.copyOf(found), List.copyOf(found.values()), Map.copyOf(ladders), Map.copyOf(fanfares));
    }

    public List<ContestSpec> all() {
        return snapshot.inOrder();
    }

    public Optional<ContestSpec> find(String id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(snapshot.byId().get(id));
    }

    public int count() {
        return snapshot.inOrder().size();
    }

    public RewardLadder ladderOf(String id) {
        Objects.requireNonNull(id, "id");
        return snapshot.ladders().getOrDefault(id, RewardLadder.NOTHING);
    }

    public ContestEffects effectsOf(String id) {
        Objects.requireNonNull(id, "id");
        return snapshot.effects().getOrDefault(id, ContestEffects.NOTHING);
    }

    private record Read(ContestSpec contest, RewardLadder ladder, ContestEffects effects) {}

    private Optional<Read> readOne(Path file) {
        String fileName = file.getFileName().toString();
        String id = fileName.substring(0, fileName.length() - SUFFIX.length());
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            return Optional.of(new Read(
                    new ContestSpec(
                            id,
                            root.node("name").getString(id),
                            root.node("theme").getString(""),
                            root.node("description").getString(""),
                            root.node("hide-theme-until-building").getBoolean(false),
                            root.node("hide-builder-until-result").getBoolean(false),
                            mode(root, fileName),
                            fresh(root, fileName),
                            ContestSpec.feeOf(
                                            root.node("entry-fee", "currency").getString(""),
                                            root.node("entry-fee", "amount").getDouble(0.0d))
                                    .orElse(null),
                            root.node("capacity").getInt(0),
                            schedule(root, file, fileName),
                            judging(root)),
                    RewardLadder.read(root, problems),
                    ContestEffects.read(root, fileName, problems)));
        } catch (IOException unreadable) {
            problems.accept(fileName + " could not be read: " + unreadable.getMessage());
        } catch (IllegalArgumentException wrong) {
            problems.accept(fileName + " describes no contest we can run: " + wrong.getMessage());
        }
        return Optional.empty();
    }

    private EntryMode mode(ConfigurationNode root, String fileName) {
        String written = root.node("entry-mode").getString("own-plot");
        return EntryMode.parse(written).orElseGet(() -> {
            problems.accept(fileName + " names the entry mode '" + written + "', which is not one we know, so"
                    + " entrants use a plot they already own");
            return EntryMode.OWN_PLOT;
        });
    }

    private @org.jspecify.annotations.Nullable FreshPlots fresh(ConfigurationNode root, String fileName) {
        ConfigurationNode written = root.node("fresh-plots");
        if (written.virtual()) {
            return null;
        }
        String world = written.node("world").getString("");
        if (world.isBlank()) {
            problems.accept(
                    fileName + " names a pool of fresh plots and no world for it, so it hands out" + " nothing");
            return null;
        }
        Optional<PlotCoordinates> from = coordinates(written.node("from").getString(""));
        Optional<PlotCoordinates> to = coordinates(written.node("to").getString(""));
        if (from.isEmpty() || to.isEmpty()) {
            problems.accept(fileName + " names a pool of fresh plots whose corners are not plot coordinates"
                    + " like '0;0', so it hands out nothing");
            return null;
        }
        String after = written.node("afterwards").getString(Afterwards.DEFAULT.id());
        Afterwards afterwards = Afterwards.parse(after).orElseGet(() -> {
            problems.accept(fileName + " says its plots are '" + after + "' afterwards, which is neither"
                    + " return-to-the-pool nor leave-with-the-entrant, so they go back to the pool");
            return Afterwards.DEFAULT;
        });
        return new FreshPlots(world, from.get(), to.get(), afterwards);
    }

    private static Optional<PlotCoordinates> coordinates(String written) {
        return PlotId.parse("x:" + written).map(PlotId::coordinates);
    }

    private ContestSchedule schedule(ConfigurationNode root, Path file, String fileName) {
        ConfigurationNode written = root.node("schedule");
        String repeating = written.node("repeat").getString("once");
        Repeat repeat = Repeat.parse(repeating).orElseGet(() -> {
            problems.accept(fileName + " repeats '" + repeating + "', which is not weekly, monthly or once, so"
                    + " it runs once");
            return Repeat.ONCE;
        });
        return new ContestSchedule(
                announcedAt(written.node("announced-at").getString(""), file, fileName),
                Duration.ofHours(written.node("building-hours").getLong(72L)),
                Duration.ofHours(written.node("locked-hours").getLong(12L)),
                Duration.ofHours(written.node("judging-hours").getLong(48L)),
                repeat);
    }

    private Instant announcedAt(String written, Path file, String fileName) {
        if (written.isBlank()) {
            LocalDateTime now = LocalDateTime.now(clock).withSecond(0).withNano(0);
            stamp(file, fileName, now.format(WRITTEN));
            return now.atZone(zone).toInstant();
        }
        try {
            return LocalDateTime.parse(written.trim().replace(' ', 'T'))
                    .atZone(zone)
                    .toInstant();
        } catch (DateTimeParseException unreadable) {
            problems.accept(fileName + " says it is announced at '" + written
                    + "', which is not a date and a time like 2026-10-01 18:00, so it reads as long ago");
            return Instant.EPOCH;
        }
    }

    private void stamp(Path file, String fileName, String when) {
        String line = System.lineSeparator() + "# Announced the first time this server read the contest."
                + System.lineSeparator() + "schedule.announced-at = \"" + when + "\"" + System.lineSeparator();
        try {
            Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException unwritable) {
            problems.accept(fileName + " names no announcement, so it starts now, but that moment could not be"
                    + " written into it and it starts again at the next reload: " + unwritable.getMessage());
        }
    }

    private Judging judging(ConfigurationNode root) {
        ConfigurationNode written = root.node("judging");
        Set<UUID> jury = new LinkedHashSet<>();
        for (ConfigurationNode named : written.node("jury").childrenList()) {
            readUuid(named.getString("")).ifPresent(jury::add);
        }
        List<String> categories = new ArrayList<>();
        for (ConfigurationNode named : written.node("categories").childrenList()) {
            String category = named.getString("").trim();
            if (!category.isEmpty()) {
                categories.add(category);
            }
        }
        return new Judging(
                written.node("public-share").getDouble(1.0d),
                written.node("jury-share").getDouble(0.0d),
                Duration.ofSeconds(written.node("must-have-stood-for-seconds").getLong(60L)),
                written.node("jury-permission").getString(""),
                jury,
                categories);
    }

    private Optional<UUID> readUuid(String written) {
        try {
            return Optional.of(UUID.fromString(written.trim()));
        } catch (IllegalArgumentException notAnId) {
            if (!written.isBlank()) {
                problems.accept("'" + written + "' is on a contest jury and is not a player id");
            }
            return Optional.empty();
        }
    }
}
