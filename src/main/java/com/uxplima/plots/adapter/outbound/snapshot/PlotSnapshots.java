package com.uxplima.plots.adapter.outbound.snapshot;

import java.io.IOException;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.adapter.outbound.ReadableDates;
import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.adapter.outbound.work.PlotWorkQueue;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.snapshot.BlockSnapshot;
import com.uxplima.plots.domain.snapshot.SnapshotKind;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class PlotSnapshots {

    private final PlotOperations operations;
    private final SnapshotFiles files;
    private final Scheduler scheduler;
    private final Messages messages;
    private final Supplier<PluginSettings.SnapshotRules> rules;
    private final Clock clock;
    private final Logger logger;

    private final java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf;

    private final java.util.function.UnaryOperator<PlotId> buildOf;

    public PlotSnapshots(
            PlotOperations operations,
            SnapshotFiles files,
            Scheduler scheduler,
            Messages messages,
            Supplier<PluginSettings.SnapshotRules> rules,
            Clock clock,
            Logger logger,
            java.util.function.Function<PlotId, java.util.Set<PlotId>> squaresOf,
            java.util.function.UnaryOperator<PlotId> buildOf) {
        this.squaresOf = Objects.requireNonNull(squaresOf, "squaresOf");
        this.buildOf = Objects.requireNonNull(buildOf, "buildOf");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.files = Objects.requireNonNull(files, "files");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.rules = Objects.requireNonNull(rules, "rules");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void take(Player player, PlotId plot, PlotWorldSpec world) {
        PlotId root = buildOf.apply(plot);
        photograph(
                plot,
                world,
                SnapshotKind.TAKEN,
                name -> messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_TAKEN,
                        Text.placeholder("index", String.valueOf(1)),
                        Text.placeholder(
                                "count", String.valueOf(files.list(root).size()))),
                () -> messages.send(player, Keys.PLOT_SNAPSHOT_FAILED));
    }

    private void photograph(
            PlotId plot,
            PlotWorldSpec world,
            SnapshotKind kind,
            java.util.function.Consumer<String> written,
            Runnable failed) {
        PlotId root = buildOf.apply(plot);
        List<com.uxplima.plots.domain.PlotBounds> pieces = world.grid()
                .piecesOf(squaresOf(plot).stream().map(PlotId::coordinates).toList());
        java.time.Instant at = clock.instant();
        java.util.concurrent.atomic.AtomicReferenceArray<BlockSnapshot> taken =
                new java.util.concurrent.atomic.AtomicReferenceArray<>(pieces.size());
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(pieces.size());
        java.util.concurrent.atomic.AtomicBoolean broken = new java.util.concurrent.atomic.AtomicBoolean();
        Runnable once = () -> {
            if (broken.compareAndSet(false, true)) {
                failed.run();
            }
        };
        for (int index = 0; index < pieces.size(); index++) {
            int slot = index;
            boolean queued = operations
                    .snapshotOf(plot, pieces.get(index), world, snapshot -> taken.set(slot, snapshot), outcome -> {
                        if (!outcome.finished()) {
                            logger.warn("event=snapshot_unfinished plot={} kind={}", root, kind.id());
                            once.run();
                            return;
                        }
                        if (left.decrementAndGet() == 0 && !broken.get()) {
                            writeSet(root, taken, at, kind, written, once);
                        }
                    })
                    .isPresent();
            if (!queued) {
                once.run();
                return;
            }
        }
    }

    private void writeSet(
            PlotId root,
            java.util.concurrent.atomic.AtomicReferenceArray<BlockSnapshot> taken,
            java.time.Instant at,
            SnapshotKind kind,
            java.util.function.Consumer<String> written,
            Runnable failed) {
        scheduler.async(() -> {
            List<BlockSnapshot> pieces = new java.util.ArrayList<>(taken.length());
            for (int index = 0; index < taken.length(); index++) {
                pieces.add(Objects.requireNonNull(taken.get(index), "a finished piece has a picture"));
            }
            try {
                String name = files.writeSet(root, pieces, at, kind, caps());
                written.accept(name);
            } catch (IOException unwritable) {
                logger.warn("event=snapshot_unwritable plot={}", root, unwritable);
                failed.run();
            }
        });
    }

    public void resetKeepingAPicture(Player player, PlotId plot, PlotWorldSpec world) {
        rewriteKeepingAPicture(new Rewriting(player, plot, squaresOf(plot), world, false));
    }

    private List<PlotId> squaresOf(PlotId plot) {
        return squaresOf.apply(plot).stream()
                .sorted(java.util.Comparator.comparingInt(
                                (PlotId square) -> square.coordinates().x())
                        .thenComparingInt(square -> square.coordinates().z()))
                .toList();
    }

    private record Rewriting(
            Player player, PlotId asked, List<PlotId> squares, PlotWorldSpec world, boolean clearing) {}

    private void rewriteKeepingAPicture(Rewriting run) {
        if (!rules.get().beforeReset()) {
            rewrite(run, 0, 0L);
            return;
        }
        photograph(
                run.asked(),
                run.world(),
                SnapshotKind.FORCED,
                name -> rewrite(run, 0, 0L),
                () -> messages.send(run.player(), Keys.PLOT_SNAPSHOT_FAILED));
    }

    private void openTheRoads(Rewriting run, long changed) {
        List<PlotId> squares = run.squares();
        for (int one = 0; one < squares.size(); one++) {
            for (int other = one + 1; other < squares.size(); other++) {
                if (nextDoor(squares.get(one), squares.get(other))) {
                    operations.openTheSeam(
                            run.asked(), squares.get(one), squares.get(other), squares, run.world(), done -> {});
                }
            }
        }
        for (com.uxplima.plots.domain.PlotCoordinates corner : com.uxplima.plots.domain.PlotGrid.crossingsAmong(
                squares.stream().map(PlotId::coordinates).toList())) {
            operations.openTheCrossing(
                    run.asked(), new PlotId(run.asked().world(), corner), squares, run.world(), done -> {});
        }
        messages.send(
                run.player(),
                run.clearing() ? Keys.PLOT_CLEAR_DONE : Keys.PLOT_RESET_DONE,
                Text.placeholder("plot", run.asked().toString()),
                Text.placeholder("changed", String.valueOf(changed)));
    }

    private static boolean nextDoor(PlotId one, PlotId other) {
        return Math.abs(one.coordinates().x() - other.coordinates().x())
                        + Math.abs(one.coordinates().z() - other.coordinates().z())
                == 1;
    }

    public void clearKeepingAPicture(Player player, PlotId plot, PlotWorldSpec world) {
        rewriteKeepingAPicture(new Rewriting(player, plot, squaresOf(plot), world, true));
    }

    public List<SnapshotFiles.Stored> pictures(PlotId plot) {
        return files.list(buildOf.apply(Objects.requireNonNull(plot, "plot")));
    }

    public static String size(long bytes) {
        return kilobytes(bytes);
    }

    public void list(Player player, PlotId plot) {
        scheduler.async(() -> {
            List<SnapshotFiles.Stored> held = files.list(buildOf.apply(plot));
            if (held.isEmpty()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_NONE);
                return;
            }
            messages.send(player, Keys.PLOT_SNAPSHOT_HEADER);
            for (int at = 0; at < held.size(); at++) {
                SnapshotFiles.Stored one = held.get(at);
                messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_LINE,
                        Text.placeholder("index", String.valueOf(at + 1)),
                        Text.placeholder("name", one.name()),
                        Text.placeholder(
                                "when",
                                ReadableDates.moment(
                                        one.takenAt(), messages.localeOf(player), java.time.ZoneId.systemDefault())),
                        Text.placeholder("size", kilobytes(one.bytes())));
            }
        });
    }

    public void restore(
            Player player,
            PlotId plot,
            PlotWorldSpec world,
            String written,
            Predicate<String> confirmedFor,
            String again) {
        scheduler.async(() -> {
            PlotId root = buildOf.apply(plot);
            List<SnapshotFiles.Stored> held = files.list(root);
            String name = named(held, written);
            java.util.Optional<SnapshotFiles.Stored> stored =
                    held.stream().filter(one -> one.name().equals(name)).findFirst();
            if (stored.isEmpty()) {
                messages.send(player, Keys.PLOT_SNAPSHOT_UNKNOWN, Text.placeholder("name", written));
                return;
            }
            List<BlockSnapshot> pieces;
            try {
                pieces = files.readSet(root, name).orElse(null);
            } catch (IOException unreadable) {
                logger.warn("event=snapshot_unreadable plot={} name={}", root, name, unreadable);
                messages.send(player, Keys.PLOT_SNAPSHOT_FAILED);
                return;
            }
            if (pieces == null) {
                messages.send(player, Keys.PLOT_SNAPSHOT_UNKNOWN, Text.placeholder("name", name));
                return;
            }
            List<com.uxplima.plots.domain.PlotBounds> now = world.grid()
                    .piecesOf(squaresOf(plot).stream().map(PlotId::coordinates).toList());
            if (!now.equals(pieces.stream().map(BlockSnapshot::bounds).toList())) {
                messages.send(player, Keys.PLOT_SNAPSHOT_OTHER_SHAPE, Text.placeholder("name", name));
                return;
            }
            if (!confirmedFor.test(name)) {
                messages.send(
                        player,
                        Keys.PLOT_SNAPSHOT_ASK,
                        Text.placeholder("name", name),
                        Text.placeholder(
                                "when",
                                ReadableDates.moment(
                                        stored.get().takenAt(),
                                        messages.localeOf(player),
                                        java.time.ZoneId.systemDefault())),
                        Text.placeholder("command", again));
                return;
            }
            messages.send(player, Keys.PLOT_SNAPSHOT_RESTORING, Text.placeholder("name", name));
            java.util.function.Consumer<PlotWorkQueue.Outcome> tally = tally(player, root, pieces.size());
            for (BlockSnapshot piece : pieces) {
                operations.restore(plot, world, piece, tally);
            }
        });
    }

    static String named(List<SnapshotFiles.Stored> held, String written) {
        if (!written.isEmpty() && written.chars().allMatch(Character::isDigit) && written.length() < 6) {
            int number = Integer.parseInt(written);
            if (number >= 1 && number <= held.size()) {
                return held.get(number - 1).name();
            }
        }
        return written;
    }

    private java.util.function.Consumer<PlotWorkQueue.Outcome> tally(Player player, PlotId root, int pieces) {
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(pieces);
        java.util.concurrent.atomic.AtomicLong changed = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicBoolean broken = new java.util.concurrent.atomic.AtomicBoolean();
        return outcome -> {
            if (!outcome.finished()) {
                if (broken.compareAndSet(false, true)) {
                    messages.send(player, Keys.PLOT_RESET_FAILED);
                }
                return;
            }
            changed.addAndGet(outcome.blocksChanged());
            if (left.decrementAndGet() == 0 && !broken.get()) {
                messages.send(
                        player,
                        Keys.PLOT_RESET_DONE,
                        Text.placeholder("plot", root.toString()),
                        Text.placeholder("changed", String.valueOf(changed.get())));
            }
        };
    }

    private void rewrite(Rewriting run, int index, long changed) {
        java.util.function.Consumer<PlotWorkQueue.Outcome> next = outcome -> {
            if (!outcome.finished()) {
                messages.send(run.player(), run.clearing() ? Keys.PLOT_CLEAR_FAILED : Keys.PLOT_RESET_FAILED);
                return;
            }
            if (index + 1 == run.squares().size()) {
                openTheRoads(run, changed + outcome.blocksChanged());
                return;
            }
            rewrite(run, index + 1, changed + outcome.blocksChanged());
        };
        PlotId square = run.squares().get(index);
        if (run.clearing()) {
            operations.clear(square, run.world(), next);
        } else {
            operations.reset(square, run.world(), true, next);
        }
    }

    public void takeQuietly(PlotId plot, PlotWorldSpec world, Runnable then, Runnable failed) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(then, "then");
        Objects.requireNonNull(failed, "failed");
        photograph(plot, world, SnapshotKind.FORCED, name -> then.run(), failed);
    }

    public void takeOnTheTimer(PlotId plot, PlotWorldSpec world) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(world, "world");
        photograph(
                plot,
                world,
                SnapshotKind.SCHEDULED,
                name -> {},
                () -> logger.warn("event=snapshot_unfinished plot={} reason=scheduled", plot));
    }

    private SnapshotFiles.Caps caps() {
        return new SnapshotFiles.Caps(rules.get().keep(), rules.get().keepAutomatic());
    }

    private static String kilobytes(long bytes) {
        return Math.max(1L, bytes / 1024L) + " kB";
    }
}
