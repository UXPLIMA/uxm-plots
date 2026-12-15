package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.application.GenerateAhead;
import com.uxplima.plots.application.InactivePlots;
import com.uxplima.plots.application.ListWorlds;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.command.Sender;
import com.uxplima.uxmlib.command.annotation.annotations.Arg;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.PlayerOnly;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthReport;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

@FromConfig(value = AdminCommand.KEY, fallbackName = "uxmplots", description = "Administer the plugin")
public final class AdminCommand {

    public static final String KEY = "uxmplots";

    private final PluginSettings settings;
    private final Messages messages;
    private final String version;

    private final Scheduler scheduler;
    private final Supplier<List<HealthCheck>> health;
    private final Supplier<InactivePlots> inactive;
    private final java.util.function.Function<java.util.UUID, String> names;
    private final com.uxplima.plots.adapter.inbound.PlotsByName byName;

    private final Supplier<com.uxplima.plots.adapter.inbound.ReportDesk> desk;

    private final java.util.function.BiConsumer<org.bukkit.entity.Player, String> worldEditor;

    private final java.util.function.BiConsumer<org.bukkit.entity.Player, Boolean> pinning;

    private final Planting planting;

    private final java.util.function.Consumer<org.bukkit.entity.Player> queueWindow;

    private final java.util.function.Consumer<org.bukkit.entity.Player> inactiveWindow;

    private final Supplier<List<ListWorlds.Row>> worldRows;

    private final Supplier<java.util.Optional<GenerateAhead>> ahead;

    private final com.uxplima.plots.adapter.inbound.DesignDesk designs;

    private final java.util.function.Consumer<org.bukkit.entity.Player> benchWindow;

    private final com.uxplima.plots.adapter.inbound.StaffBench.Verbs bench;

    private final com.uxplima.plots.adapter.inbound.Confirmations confirmations =
            new com.uxplima.plots.adapter.inbound.Confirmations();

    @FunctionalInterface
    public interface Planting {

        void plant(org.bukkit.entity.Player staff, String board, String name);
    }

    public AdminCommand(
            PluginSettings settings,
            Messages messages,
            String version,
            Scheduler scheduler,
            Supplier<List<HealthCheck>> health,
            Supplier<InactivePlots> inactive,
            java.util.function.Function<java.util.UUID, String> names,
            Supplier<com.uxplima.plots.adapter.inbound.ReportDesk> desk,
            java.util.function.BiConsumer<org.bukkit.entity.Player, String> worldEditor,
            java.util.function.BiConsumer<org.bukkit.entity.Player, Boolean> pinning,
            Planting planting,
            java.util.function.Consumer<org.bukkit.entity.Player> queueWindow,
            java.util.function.Consumer<org.bukkit.entity.Player> inactiveWindow,
            java.util.function.Consumer<org.bukkit.entity.Player> benchWindow,
            Supplier<java.util.Optional<GenerateAhead>> ahead,
            Supplier<List<ListWorlds.Row>> worldRows,
            com.uxplima.plots.adapter.inbound.StaffBench.Verbs bench,
            com.uxplima.plots.adapter.inbound.PlotsByName byName,
            com.uxplima.plots.adapter.inbound.DesignDesk designs) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.version = Objects.requireNonNull(version, "version");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.health = Objects.requireNonNull(health, "health");
        this.inactive = Objects.requireNonNull(inactive, "inactive");
        this.names = Objects.requireNonNull(names, "names");
        this.desk = Objects.requireNonNull(desk, "desk");
        this.byName = Objects.requireNonNull(byName, "byName");
        this.worldEditor = Objects.requireNonNull(worldEditor, "worldEditor");
        this.pinning = Objects.requireNonNull(pinning, "pinning");
        this.planting = Objects.requireNonNull(planting, "planting");
        this.queueWindow = Objects.requireNonNull(queueWindow, "queueWindow");
        this.inactiveWindow = Objects.requireNonNull(inactiveWindow, "inactiveWindow");
        this.benchWindow = Objects.requireNonNull(benchWindow, "benchWindow");
        this.ahead = Objects.requireNonNull(ahead, "ahead");
        this.worldRows = Objects.requireNonNull(worldRows, "worldRows");
        this.bench = Objects.requireNonNull(bench, "bench");
        this.designs = Objects.requireNonNull(designs, "designs");
    }

    @Subcommand("")
    @Permission("uxmplots.admin.version")
    public void root(Sender sender) {
        messages.send(sender.bukkit(), Keys.USAGE);
    }

    @FromConfig(value = "reload", fallbackName = "reload", description = "Read the configuration again")
    @Permission("uxmplots.admin.reload")
    public void reload(Sender sender) {
        long startedAt = System.nanoTime();
        try {
            settings.reload();
        } catch (RuntimeException reloadFailed) {
            messages.send(sender.bukkit(), Keys.RELOAD_FAILED);
            throw reloadFailed;
        }
        long millis = (System.nanoTime() - startedAt) / 1_000_000L;
        messages.send(sender.bukkit(), Keys.RELOADED, Text.placeholder("ms", String.valueOf(millis)));
    }

    @FromConfig(value = "version", fallbackName = "version", description = "Read the version this server runs")
    @Permission("uxmplots.admin.version")
    public void version(Sender sender) {
        messages.send(sender.bukkit(), Keys.VERSION, Text.placeholder("version", version));
    }

    @FromConfig(value = "reports", fallbackName = "reports", description = "Read the report queue")
    @Permission("uxmplots.admin.reports")
    public void reports(Sender sender) {
        java.util.Optional<org.bukkit.entity.Player> staff = sender.player();
        if (staff.isPresent()) {
            queueWindow.accept(staff.get());
            return;
        }
        scheduler.async(() -> {
            java.util.List<com.uxplima.plots.domain.report.Report> waiting =
                    desk.get().open();
            messages.send(sender.bukkit(), Keys.ADMIN_REPORTS_HEADER);
            if (waiting.isEmpty()) {
                messages.send(sender.bukkit(), Keys.ADMIN_REPORTS_NONE);
                return;
            }
            for (com.uxplima.plots.domain.report.Report report : waiting) {
                messages.send(
                        sender.bukkit(),
                        Keys.ADMIN_REPORTS_LINE,
                        Text.placeholder("plot", report.plot().toString()),
                        Text.placeholder("who", names.apply(report.reporter())),
                        Text.placeholder("reason", report.reason().value()));
            }
        });
    }

    @FromConfig(value = "report", fallbackName = "report", description = "Decide a report")
    @Permission("uxmplots.admin.report")
    @PlayerOnly
    public void report(
            Sender sender, @Arg("decision") String decision, @Arg(value = "plot", greedy = true) String written) {
        org.bukkit.entity.Player staff = sender.player().orElseThrow();
        java.util.Optional<com.uxplima.plots.domain.report.ReportState> wanted =
                com.uxplima.plots.domain.report.ReportState.parse(decision);
        if (wanted.isEmpty() || wanted.get().isOpen()) {
            messages.send(staff, Keys.ADMIN_REPORT_UNKNOWN_DECISION);
            return;
        }
        scheduler.async(() ->
                byName.of(staff, written).ifPresent(plot -> desk.get().decideOldestOn(staff, plot, wanted.get())));
    }

    @FromConfig(
            value = "world-list",
            fallbackName = "world list",
            description = "Read every plot world this server runs")
    @Permission("uxmplots.admin.world")
    public void worldList(Sender sender) {
        scheduler.async(() -> {
            List<ListWorlds.Row> rows = worldRows.get();
            messages.send(sender.bukkit(), Keys.ADMIN_WORLD_LIST_HEADER);
            if (rows.isEmpty()) {
                messages.send(sender.bukkit(), Keys.ADMIN_WORLD_LIST_NONE);
                return;
            }
            for (ListWorlds.Row row : rows) {
                messages.send(
                        sender.bukkit(),
                        row.generatingAhead() ? Keys.ADMIN_WORLD_LIST_LINE_AHEAD : Keys.ADMIN_WORLD_LIST_LINE,
                        Text.placeholder("world", row.world()),
                        Text.placeholder("plot", String.valueOf(row.plotSize())),
                        Text.placeholder("road", String.valueOf(row.roadSize())),
                        Text.placeholder("claimed", String.valueOf(row.claimed())));
            }
        });
    }

    @FromConfig(value = "design-list", fallbackName = "design list", description = "Read every design")
    @Permission("uxmplots.admin.design")
    public void designList(Sender sender) {
        designs.list(sender.bukkit());
    }

    @FromConfig(
            value = "design-save",
            fallbackName = "design save",
            description = "Save the plot you stand on and its roads as a design")
    @Permission("uxmplots.admin.design")
    @PlayerOnly
    public void designSave(
            Sender sender,
            @Arg("name") @com.uxplima.uxmlib.command.annotation.SuggestUsing(ListedSuggestions.DESIGNS) String name) {
        designs.save(sender.player().orElseThrow(), name);
    }

    @FromConfig(
            value = "design-import",
            fallbackName = "design import",
            description = "Bring a PlotSquared road template in as a design")
    @Permission("uxmplots.admin.design")
    public void designImport(
            Sender sender,
            @Arg("file") @com.uxplima.uxmlib.command.annotation.SuggestUsing(ListedSuggestions.TEMPLATES) String file,
            @Arg("name") String name) {
        designs.importTemplate(sender.bukkit(), file, name);
    }

    @FromConfig(
            value = "design-world",
            fallbackName = "design world",
            description = "Write a world drawn with a design, created on the next start")
    @Permission("uxmplots.admin.design")
    public void designWorld(
            Sender sender,
            @Arg("design") @com.uxplima.uxmlib.command.annotation.SuggestUsing(ListedSuggestions.DESIGNS)
                    String design) {
        designs.world(sender.bukkit(), design);
    }

    @FromConfig(value = "pregen-stop", fallbackName = "pregen stop", description = "Stop a world generating ahead")
    @Permission("uxmplots.admin.pregen")
    public void pregenStop(Sender sender, @Arg("world") String world) {
        pregen(sender, world, true);
    }

    @FromConfig(
            value = "pregen-start",
            fallbackName = "pregen start",
            description = "Start a world generating ahead again")
    @Permission("uxmplots.admin.pregen")
    public void pregenStart(Sender sender, @Arg("world") String world) {
        pregen(sender, world, false);
    }

    private void pregen(Sender sender, String world, boolean stopping) {
        ahead.get().ifPresent(generating -> {
            switch (generating.stop(world, stopping)) {
                case GenerateAhead.Change.Stopped done ->
                    messages.send(sender.bukkit(), Keys.ADMIN_PREGEN_STOPPED, Text.placeholder("world", done.world()));
                case GenerateAhead.Change.Started done ->
                    messages.send(sender.bukkit(), Keys.ADMIN_PREGEN_STARTED, Text.placeholder("world", done.world()));
                case GenerateAhead.Change.Off off ->
                    messages.send(sender.bukkit(), Keys.ADMIN_PREGEN_OFF, Text.placeholder("world", off.world()));
                case GenerateAhead.Change.NoSuchWorld none ->
                    messages.send(sender.bukkit(), Keys.WORLD_EDITOR_NO_SUCH, Text.placeholder("world", none.world()));
            }
        });
    }

    @FromConfig(
            value = "staff",
            fallbackName = "staff",
            description = "Open the staff bench over the plot you stand on")
    @Permission("uxmplots.admin.reports")
    @PlayerOnly
    public void staff(Sender sender) {
        benchWindow.accept(sender.player().orElseThrow());
    }

    @FromConfig(
            value = "inactive",
            fallbackName = "inactive",
            description = "Read every plot whose owner has stopped coming")
    @Permission("uxmplots.admin.inactive")
    public void inactive(Sender sender) {
        java.util.Optional<org.bukkit.entity.Player> staff = sender.player();
        if (staff.isPresent()) {
            inactiveWindow.accept(staff.get());
            return;
        }
        scheduler.async(() -> {
            java.util.List<InactivePlots.Dormant> expired = inactive.get().expired();
            messages.send(sender.bukkit(), Keys.ADMIN_INACTIVE_HEADER);
            if (!settings.current().expiry().isOn()) {
                messages.send(sender.bukkit(), Keys.ADMIN_INACTIVE_OFF);
                return;
            }
            if (expired.isEmpty()) {
                messages.send(sender.bukkit(), Keys.ADMIN_INACTIVE_NONE);
                return;
            }
            java.time.Instant now = java.time.Instant.now();
            for (InactivePlots.Dormant dormant : expired) {
                messages.send(
                        sender.bukkit(),
                        Keys.ADMIN_INACTIVE_LINE,
                        Text.placeholder("plot", dormant.plot().id().toString()),
                        Text.placeholder("owner", names.apply(dormant.plot().owner())),
                        Text.placeholder(
                                "days",
                                String.valueOf(java.time.Duration.between(dormant.lastSeen(), now)
                                        .toDays())));
            }
        });
    }

    @FromConfig(value = "world", fallbackName = "world", description = "Set a plot world up in game")
    @Permission("uxmplots.admin.world")
    @PlayerOnly
    public void world(Sender sender, @Arg("world") String world) {
        worldEditor.accept(sender.player().orElseThrow(), world);
    }

    @FromConfig(value = "pin", fallbackName = "pin", description = "Put a build on the gallery's pinned row")
    @Permission("uxmplots.admin.pin")
    @PlayerOnly
    public void pin(Sender sender) {
        pinning.accept(sender.player().orElseThrow(), Boolean.TRUE);
    }

    @FromConfig(value = "unpin", fallbackName = "unpin", description = "Take a build off the pinned row")
    @Permission("uxmplots.admin.pin")
    @PlayerOnly
    public void unpin(Sender sender) {
        pinning.accept(sender.player().orElseThrow(), Boolean.FALSE);
    }

    @FromConfig(value = "reset", fallbackName = "reset", description = "Put any plot back as the generator made it")
    @Permission("uxmplots.admin.reset")
    @PlayerOnly
    public void reset(Sender sender) {
        org.bukkit.entity.Player staff = sender.player().orElseThrow();
        if (!confirmed(staff, "reset")) {
            messages.send(staff, Keys.ADMIN_RESET_ASK);
            return;
        }
        bench.reset(staff);
    }

    @FromConfig(value = "snapshot", fallbackName = "snapshot", description = "Take a picture of any plot")
    @Permission("uxmplots.admin.snapshot")
    @PlayerOnly
    public void snapshot(Sender sender) {
        bench.snapshot(sender.player().orElseThrow());
    }

    @FromConfig(value = "owner", fallbackName = "owner", description = "Hand any plot to somebody else")
    @Permission("uxmplots.admin.owner")
    @PlayerOnly
    public void owner(
            Sender sender,
            @Arg("player")
                    @com.uxplima.uxmlib.command.annotation.SuggestUsing(
                            com.uxplima.uxmlib.command.annotation.PlayerNames.KEY)
                    String named) {
        bench.handOver(sender.player().orElseThrow(), named);
    }

    @FromConfig(value = "delete", fallbackName = "delete", description = "Take any plot back from its owner")
    @Permission("uxmplots.admin.delete")
    @PlayerOnly
    public void delete(Sender sender) {
        org.bukkit.entity.Player staff = sender.player().orElseThrow();
        if (!confirmed(staff, "delete")) {
            messages.send(staff, Keys.ADMIN_DELETE_ASK);
            return;
        }
        bench.delete(staff);
    }

    private boolean confirmed(org.bukkit.entity.Player staff, String verb) {
        org.bukkit.@org.jspecify.annotations.Nullable Location at = staff.getLocation();
        if (at == null) {
            return false;
        }
        return confirmations.confirmed(
                staff.getUniqueId(),
                "admin-" + verb + ":" + staff.getWorld().getName() + ":" + at.getBlockX() + ":" + at.getBlockZ());
    }

    @FromConfig(
            value = "unlock",
            fallbackName = "unlock",
            description = "Let go of a contest lock on a plot, or put it back")
    @Permission("uxmplots.admin.unlock")
    @PlayerOnly
    public void unlock(Sender sender) {
        bench.unlock(sender.player().orElseThrow());
    }

    @FromConfig(
            value = "redstone",
            fallbackName = "redstone",
            description = "Switch a plot's redstone back on before its pause runs out")
    @Permission("uxmplots.admin.redstone")
    @PlayerOnly
    public void redstone(Sender sender) {
        bench.redstone(sender.player().orElseThrow());
    }

    @FromConfig(value = "phase", fallbackName = "phase", description = "End the phase a contest is in")
    @Permission("uxmplots.admin.phase")
    public void phase(Sender sender, @Arg("contest") String contest) {
        bench.endPhase(sender.bukkit(), contest);
    }

    @FromConfig(
            value = "board-plant",
            fallbackName = "board plant",
            description = "Plant a board where you are standing")
    @Permission("uxmplots.admin.board")
    @PlayerOnly
    public void plant(Sender sender, @Arg("board") String board, @Arg("name") String name) {
        planting.plant(sender.player().orElseThrow(), board, name);
    }

    @FromConfig(value = "board-uproot", fallbackName = "board uproot", description = "Take a board down")
    @Permission("uxmplots.admin.board")
    @PlayerOnly
    public void uproot(Sender sender, @Arg("name") String name) {
        planting.plant(sender.player().orElseThrow(), "", name);
    }

    @FromConfig(value = "doctor", fallbackName = "doctor", description = "Ask how this plugin is")
    @Permission("uxmplots.admin.doctor")
    public void doctor(Sender sender) {
        messages.send(sender.bukkit(), Keys.DOCTOR_HEADER);
        scheduler.async(() -> say(sender, HealthReport.run(health.get())));
    }

    private void say(Sender sender, HealthReport report) {
        for (HealthReport.Entry entry : report.entries()) {
            messages.send(
                    sender.bukkit(),
                    switch (entry.result().status()) {
                        case OK -> Keys.DOCTOR_OK;
                        case WARN -> Keys.DOCTOR_WARN;
                        case FAIL -> Keys.DOCTOR_FAIL;
                    },
                    Text.placeholder("check", entry.name()),
                    Text.placeholder("said", entry.result().message()));
        }
        messages.send(sender.bukkit(), report.hasFailure() ? Keys.DOCTOR_UNWELL : Keys.DOCTOR_WELL);
    }
}
