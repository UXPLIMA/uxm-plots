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

/** The operator surface: reload the configuration, and report what the plugin is running. */
@FromConfig(value = AdminCommand.KEY, fallbackName = "uxmplots", description = "Administer the plugin")
public final class AdminCommand {

    /** The key this command is named under in {@code commands.conf}. */
    public static final String KEY = "uxmplots";

    private final PluginSettings settings;
    private final Messages messages;
    private final String version;

    private final Scheduler scheduler;
    private final Supplier<List<HealthCheck>> health;
    private final Supplier<InactivePlots> inactive;
    private final java.util.function.Function<java.util.UUID, String> names;
    /** What turns what somebody typed into a plot, by id or by the name its owner gave it. */
    private final com.uxplima.plots.adapter.inbound.PlotsByName byName;

    /** Deciding a report, which a command and a window both do and neither of them writes twice. */
    private final Supplier<com.uxplima.plots.adapter.inbound.ReportDesk> desk;

    /** Opens the world editor, once the windows exist. */
    private final java.util.function.BiConsumer<org.bukkit.entity.Player, String> worldEditor;

    /** Pins and unpins the build a staff member is standing in. */
    private final java.util.function.BiConsumer<org.bukkit.entity.Player, Boolean> pinning;

    /** Plants a board where a staff member is standing, and takes one down again. */
    private final Planting planting;

    /** The report queue as a window, which is the only way a Bedrock member of staff reaches it. */
    private final java.util.function.Consumer<org.bukkit.entity.Player> queueWindow;

    /** The marked plots as a window, for the same reason and on the same bench. */
    private final java.util.function.Consumer<org.bukkit.entity.Player> inactiveWindow;

    /** Every plot world the plugin is running, read on the async lane when asked. */
    private final Supplier<List<ListWorlds.Row>> worldRows;

    /** Generating the worlds ahead of their players, once it has been built. */
    private final Supplier<java.util.Optional<GenerateAhead>> ahead;

    /** Lists, saves and imports the designs worlds are drawn with. */
    private final com.uxplima.plots.adapter.inbound.DesignDesk designs;

    /** The staff bench as a window, over whatever plot the member of staff stands on. */
    private final java.util.function.Consumer<org.bukkit.entity.Player> benchWindow;

    /** What a member of staff may do to any plot, whoever owns it. */
    private final com.uxplima.plots.adapter.inbound.StaffBench.Verbs bench;

    /**
     * The second time a reset or a take-back is typed, which is the one that does it.
     *
     * <p>A player's clear, reset and abandon ask twice, and the bench window asks twice. The commands
     * that do the same to somebody else's plot asked nothing, so one slip of a staff member's hand reset a
     * stranger's build.
     */
    private final com.uxplima.plots.adapter.inbound.Confirmations confirmations =
            new com.uxplima.plots.adapter.inbound.Confirmations();

    /**
     * Planting a board, and taking one down.
     *
     * <p>Its own shape rather than a two argument consumer carrying both words in one string. Two things
     * packed into one argument is a thing somebody unpacks wrongly a year later, and the compiler has no
     * opinion about it.
     */
    @FunctionalInterface
    public interface Planting {

        /** Plant {@code board} under {@code name}, or take {@code name} down when the board is blank. */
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

    /**
     * The bare command answers in our own words.
     *
     * <p>A root with no executor is answered by the server itself, in its own English and its own red. Every
     * line a person reads is ours, so the root says what the command is and where the rest of it is written.
     */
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
            // The previous snapshot stays in place, so the server keeps running on the last good
            // configuration. The console carries the reason; the operator only needs to know it failed.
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

    /**
     * The report queue, oldest first.
     *
     * <p>Oldest first because a report nobody has looked at for a week is the one a player is still
     * waiting on, and the one filed this morning can wait its turn.
     */
    @FromConfig(value = "reports", fallbackName = "reports", description = "Read the report queue")
    @Permission("uxmplots.admin.reports")
    public void reports(Sender sender) {
        // A player gets the window. Requirement eighty asks for a menu and requirement eighty five makes
        // it the only way a Bedrock member of staff reaches the queue at all: typing a plot's coordinates
        // on a phone is not a workflow. A console has no inventory, so it keeps the list.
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

    /**
     * Decide the oldest open report on a plot.
     *
     * <p>The oldest rather than one named by its moment, because a member of staff standing in a build
     * looking at what is wrong with it does not have a timestamp in front of them. Two people who reported
     * the same plot are two reports, and the queue shows the second the moment the first is decided.
     *
     * <p>The decision first and the plot last, so the plot can be the rest of the line: a plot's id holds a
     * colon and a semicolon, which end a single word, and a name may hold a space.
     */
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
        // The name is looked up in the plot store, so this reads storage and belongs on the async lane.
        scheduler.async(() ->
                byName.of(staff, written).ifPresent(plot -> desk.get().decideOldestOn(staff, plot, wanted.get())));
    }

    /**
     * Every plot world the plugin is running: its plot and road sizes, how many plots are claimed, and
     * whether it generates ahead. The list the plugin read, not the folder, so a file that did not parse is
     * missing here and its reason is in the console.
     */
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

    /** Every design in {@code designs/}, and the worlds drawn with each. */
    @FromConfig(value = "design-list", fallbackName = "design list", description = "Read every design")
    @Permission("uxmplots.admin.design")
    public void designList(Sender sender) {
        designs.list(sender.bukkit());
    }

    /**
     * Save the plot you stand on and half a road round it as a design, keeping what differs from the plain
     * world.
     */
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

    /** Bring a PlotSquared road template from {@code designs/} in as a design, and a world file for it. */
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

    /** Write the world file that draws a world with a design, so the next start creates it. */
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

    /**
     * Stop a world generating ahead of its players, for the evening a server needs every tick.
     *
     * <p>Until it is started again or the server restarts. The world file is where the lasting answer lives,
     * and a stop that outlived a restart would be a setting nobody can see.
     */
    @FromConfig(value = "pregen-stop", fallbackName = "pregen stop", description = "Stop a world generating ahead")
    @Permission("uxmplots.admin.pregen")
    public void pregenStop(Sender sender, @Arg("world") String world) {
        pregen(sender, world, true);
    }

    /** Start a world generating ahead again, from where it got to. */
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

    /**
     * The staff bench as a window: reset, photograph, take back or unlock the plot you are standing on.
     *
     * <p>The node is the report queue's, because the bench is the third part of the same staff window and the
     * queue's door to it asks that node. Each button inside asks the node of its own command again.
     */
    @FromConfig(
            value = "staff",
            fallbackName = "staff",
            description = "Open the staff bench over the plot you stand on")
    @Permission("uxmplots.admin.reports")
    @PlayerOnly
    public void staff(Sender sender) {
        benchWindow.accept(sender.player().orElseThrow());
    }

    /**
     * Every plot whose owner has stopped coming, longest away first.
     *
     * <p>Longest first because that is the order somebody works through it: the plot nobody has touched
     * for a year is the one worth freeing, and the one that expired this morning can wait.
     */
    @FromConfig(
            value = "inactive",
            fallbackName = "inactive",
            description = "Read every plot whose owner has stopped coming")
    @Permission("uxmplots.admin.inactive")
    public void inactive(Sender sender) {
        // A player gets the window, for the reason the report queue gets one: requirement seventy eight
        // says the marked plot is a decision somebody makes, and a list with no verb on it is not a
        // decision anybody can make. A console has no inventory, so it keeps the list.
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

    /**
     * Set a plot world up in game.
     *
     * <p>The window edits the world's own file and nothing else, so an operator who writes worlds in a
     * text editor and an operator who clicks them together are editing the same thing. What it does not
     * offer is the grid, the ground, the walls, the road and the biome: those are already in the chunks,
     * and a different plot size needs a new world.
     */
    @FromConfig(value = "world", fallbackName = "world", description = "Set a plot world up in game")
    @Permission("uxmplots.admin.world")
    @PlayerOnly
    public void world(Sender sender, @Arg("world") String world) {
        worldEditor.accept(sender.player().orElseThrow(), world);
    }

    /**
     * Put the build you are standing in on the gallery's pinned row, or take it off.
     *
     * <p>Standing in it rather than naming it: somebody deciding a build is worth showing is looking at
     * it. The pinned row is the staff's own and it is not the ranking, so pinning a build says it is
     * worth a look and never that it is better than the ones below it.
     */
    @FromConfig(value = "pin", fallbackName = "pin", description = "Put a build on the gallery's pinned row")
    @Permission("uxmplots.admin.pin")
    @PlayerOnly
    public void pin(Sender sender) {
        pinning.accept(sender.player().orElseThrow(), Boolean.TRUE);
    }

    /** Take it off the pinned row. */
    @FromConfig(value = "unpin", fallbackName = "unpin", description = "Take a build off the pinned row")
    @Permission("uxmplots.admin.pin")
    @PlayerOnly
    public void unpin(Sender sender) {
        pinning.accept(sender.player().orElseThrow(), Boolean.FALSE);
    }

    /**
     * The bench: five things a member of staff may do to the plot they are standing on.
     *
     * <p>Every one of them exists already as something an owner may do to their own. What was missing is
     * the person who may do it to somebody else's, which on a server of any size is the whole job. Each
     * carries its own node, so an operator can hand out the picture and keep back the delete.
     *
     * <p>Standing on the plot rather than naming it. A member of staff dealing with a plot is looking at
     * it, and a coordinate typed from memory is the wrong plot reset.
     */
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

    /** Take a picture of the plot you are standing on, whoever owns it. */
    @FromConfig(value = "snapshot", fallbackName = "snapshot", description = "Take a picture of any plot")
    @Permission("uxmplots.admin.snapshot")
    @PlayerOnly
    public void snapshot(Sender sender) {
        bench.snapshot(sender.player().orElseThrow());
    }

    /** Hand the plot you are standing on to somebody else, with everything on it. */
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

    /**
     * Take the plot you are standing on back from its owner.
     *
     * <p>The row goes and the blocks stay. Deleting a plot and taking the build down are two decisions,
     * and a bench that did both would be a bench nobody dares use.
     */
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

    /**
     * Whether this is the second time {@code verb} was typed standing on the same block.
     *
     * <p>The block rather than the verb alone: a member of staff who asked on one plot and walked to the
     * next must be asked again about the next, or the first plot's question answers for the second.
     */
    private boolean confirmed(org.bukkit.entity.Player staff, String verb) {
        org.bukkit.@org.jspecify.annotations.Nullable Location at = staff.getLocation();
        if (at == null) {
            return false;
        }
        return confirmations.confirmed(
                staff.getUniqueId(),
                "admin-" + verb + ":" + staff.getWorld().getName() + ":" + at.getBlockX() + ":" + at.getBlockZ());
    }

    /**
     * Let go of a contest lock on the plot you are standing on, or put it back.
     *
     * <p>One word both ways. Somebody who has finished repairing a griefed entry types the same thing
     * they typed to start, which is one fewer word to remember at the moment they are least likely to.
     */
    @FromConfig(
            value = "unlock",
            fallbackName = "unlock",
            description = "Let go of a contest lock on a plot, or put it back")
    @Permission("uxmplots.admin.unlock")
    @PlayerOnly
    public void unlock(Sender sender) {
        bench.unlock(sender.player().orElseThrow());
    }

    /**
     * Switch the redstone on the plot you are standing on back on, before its pause runs out.
     *
     * <p>A node of its own rather than the one that hears about a pause: being told a plot was switched off
     * and deciding it may run again are two jobs, and a server may give the first to every helper.
     */
    @FromConfig(
            value = "redstone",
            fallbackName = "redstone",
            description = "Switch a plot's redstone back on before its pause runs out")
    @Permission("uxmplots.admin.redstone")
    @PlayerOnly
    public void redstone(Sender sender) {
        bench.redstone(sender.player().orElseThrow());
    }

    /**
     * End the phase a contest is in, so the next one starts now.
     *
     * <p>A contest by name rather than the plot they are standing on, because a contest is not anywhere. It
     * is the one verb on the bench that is about a file instead of a square of ground.
     */
    @FromConfig(value = "phase", fallbackName = "phase", description = "End the phase a contest is in")
    @Permission("uxmplots.admin.phase")
    public void phase(Sender sender, @Arg("contest") String contest) {
        bench.endPhase(sender.bukkit(), contest);
    }

    /**
     * Plant a board where you are standing.
     *
     * <p>Standing where it goes rather than typing coordinates, because an operator deciding where a
     * board belongs is looking at the spot. What gets written is a line in {@code boards.conf}, which is
     * where they move it a block higher afterwards.
     *
     * <p>The name is how they take it down again. Planting under a name that already stands replaces it,
     * which is what somebody who has just moved two blocks means.
     */
    @FromConfig(
            value = "board-plant",
            fallbackName = "board plant",
            description = "Plant a board where you are standing")
    @Permission("uxmplots.admin.board")
    @PlayerOnly
    public void plant(Sender sender, @Arg("board") String board, @Arg("name") String name) {
        planting.plant(sender.player().orElseThrow(), board, name);
    }

    /** Take one down. */
    @FromConfig(value = "board-uproot", fallbackName = "board uproot", description = "Take a board down")
    @Permission("uxmplots.admin.board")
    @PlayerOnly
    public void uproot(Sender sender, @Arg("name") String name) {
        planting.plant(sender.player().orElseThrow(), "", name);
    }

    /**
     * Say how this plugin is, in one line per thing that can be wrong.
     *
     * <p>Everything this plugin could not read at boot went to the console and nowhere else, so an operator
     * who was not watching it had no way to ask again. The checks are read only and one of them opens a
     * connection, so the whole run is on the lane and only the answer comes back.
     */
    @FromConfig(value = "doctor", fallbackName = "doctor", description = "Ask how this plugin is")
    @Permission("uxmplots.admin.doctor")
    public void doctor(Sender sender) {
        messages.send(sender.bukkit(), Keys.DOCTOR_HEADER);
        scheduler.async(() -> say(sender, HealthReport.run(health.get())));
    }

    /** One line per check, and a closing line that says whether anything needs an operator. */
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
