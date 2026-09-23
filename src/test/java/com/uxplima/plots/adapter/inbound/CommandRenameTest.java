package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.adapter.inbound.command.AdminCommand;
import com.uxplima.plots.adapter.outbound.PluginSettings;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.command.annotation.AnnotatedCommands;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import com.uxplima.uxmlib.command.annotation.ParamResolvers;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Proves the rename all the way to the command tree.
 *
 * <p>uxmLib proves that the file is read. This proves that the value reaches the node the server would
 * register, which is the part a reader cannot check by eye. The template once shipped a
 * {@code commands.conf} that nothing read: it was documented, it looked correct in review, and every
 * command kept its compiled-in label. This test is what makes that failure impossible to repeat.
 *
 * <p>Keep it in every plugin built from this template.
 */
final class CommandRenameTest {

    /** A bench that does nothing, because this test is about the name of a command and not its work. */
    private static com.uxplima.plots.adapter.inbound.StaffBench.Verbs bench() {
        return new com.uxplima.plots.adapter.inbound.StaffBench.Verbs() {

            @Override
            public void reset(org.bukkit.entity.Player staff) {}

            @Override
            public void snapshot(org.bukkit.entity.Player staff) {}

            @Override
            public void handOver(org.bukkit.entity.Player staff, String named) {}

            @Override
            public void delete(org.bukkit.entity.Player staff) {}

            @Override
            public void unlock(org.bukkit.entity.Player staff) {}

            @Override
            public void endPhase(org.bukkit.entity.Player staff, String contest) {}

            @Override
            public void redstone(org.bukkit.entity.Player staff) {}
        };
    }

    @Test
    @DisplayName("the built command node takes its label from commands.conf")
    void nodeTakesTheConfiguredLabel(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("commands.conf");
        Files.writeString(file, """
                commands {
                  uxmplots {
                    name    = "renamed"
                    aliases = ["rn"]
                  }
                }
                """, StandardCharsets.UTF_8);

        ConfiguredCommands commands = ConfiguredCommands.load(file);
        ParamResolvers resolvers = ParamResolvers.withDefaults().replacer(FromConfig.class, commands.replacer());

        // The two collaborators the inactive list needs are never reached: this builds the command node
        // and reads its label, which is the whole of what a rename is.
        AdminCommand handler = adminIn(folder);

        assertThat(AnnotatedCommands.buildNode(handler, resolvers).getLiteral()).isEqualTo("renamed");
    }

    @Test
    @DisplayName("a branch takes its label from the file too, and a branch turned off leaves the tree")
    void abranchTakesTheConfiguredLabel(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("commands.conf");
        Files.writeString(file, """
                commands {
                  uxmplots {
                    name = "uxmplots"
                    subcommands {
                      doctor { name = "health", aliases = ["how"] }
                      reload { enabled = false }
                    }
                  }
                }
                """, StandardCharsets.UTF_8);

        ConfiguredCommands commands = ConfiguredCommands.load(file);
        ParamResolvers resolvers = ParamResolvers.withDefaults().replacer(FromConfig.class, commands.replacer());

        // The root was already proved. This is the half that was compiled in until today: a hundred and
        // four branches carried a bare @Subcommand, so an operator who renamed one in the file got the
        // old word, and enabled = false left it in the tree. Neither said anything.
        List<String> branches = AnnotatedCommands.buildNode(adminIn(folder), resolvers).getChildren().stream()
                .map(com.mojang.brigadier.tree.CommandNode::getName)
                .toList();

        assertThat(branches).contains("health", "how");
        assertThat(branches)
                .describedAs("a branch the file turns off leaves the command tree entirely, which is what"
                        + " a server that already has a command by that name wants")
                .doesNotContain("reload");
    }

    /** The operator command, built with collaborators that do nothing: this is about labels. */
    private static AdminCommand adminIn(Path folder) throws IOException {
        return new AdminCommand(
                settingsIn(folder),
                messages(),
                "test",
                new DirectScheduler(),
                List::of,
                () -> new com.uxplima.plots.application.InactivePlots(
                        new NoPlots(),
                        player -> java.time.Instant.EPOCH,
                        () -> com.uxplima.plots.domain.expiry.Dormancy.DEFAULT,
                        java.time.Clock.systemUTC()),
                player -> "",
                () -> new com.uxplima.plots.adapter.inbound.ReportDesk(
                        () -> new com.uxplima.plots.application.Reports(
                                new NoPlots(),
                                new NoReports(),
                                () -> new com.uxplima.plots.application.Reports.Rules(
                                        120, List.of(), java.time.Duration.ZERO),
                                java.time.Clock.systemUTC()),
                        player -> {},
                        words -> {},
                        messages()),
                (player, world) -> {},
                (player, on) -> {},
                (player, board, name) -> {},
                player -> {},
                player -> {},
                player -> {},
                java.util.Optional::empty,
                List::of,
                bench(),
                new com.uxplima.plots.adapter.inbound.PlotsByName(new NoPlots(), messages()));
    }

    private static PluginSettings settingsIn(Path folder) throws IOException {
        Path config = folder.resolve("config.conf");
        Files.writeString(config, "language { default = \"en\" }\n", StandardCharsets.UTF_8);
        return new PluginSettings(config, folder);
    }

    private static Messages messages() {
        return new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));
    }

    /** A server with nothing claimed on it, which is all a rename needs to be true. */
    private static final class NoPlots implements com.uxplima.plots.application.port.PlotRepository {

        @Override
        public java.util.Optional<com.uxplima.plots.domain.Plot> find(com.uxplima.plots.domain.PlotId id) {
            return java.util.Optional.empty();
        }

        @Override
        public java.util.List<com.uxplima.plots.domain.Plot> named(String name) {

            return java.util.List.of();
        }

        @Override
        public List<com.uxplima.plots.domain.Plot> all() {
            return List.of();
        }

        @Override
        public List<com.uxplima.plots.domain.Plot> ownedBy(java.util.UUID owner) {
            return List.of();
        }

        @Override
        public int countIn(java.util.UUID owner, String world) {
            return 0;
        }

        @Override
        public int countEverywhere(java.util.UUID owner) {
            return 0;
        }

        @Override
        public void save(com.uxplima.plots.domain.Plot plot) {
            throw new UnsupportedOperationException("nothing here claims a plot");
        }

        @Override
        public void delete(com.uxplima.plots.domain.PlotId id) {
            throw new UnsupportedOperationException("nothing here abandons a plot");
        }
    }

    /** A server nobody has reported anything on, which is all a rename needs to be true. */
    private static final class NoReports implements com.uxplima.plots.application.port.ReportRepository {

        @Override
        public List<com.uxplima.plots.domain.report.Report> open() {
            return List.of();
        }

        @Override
        public java.util.Optional<com.uxplima.plots.domain.report.Report> openBy(
                com.uxplima.plots.domain.PlotId plot, java.util.UUID reporter) {
            return java.util.Optional.empty();
        }

        @Override
        public java.util.Optional<java.time.Instant> lastFiledBy(java.util.UUID reporter) {
            return java.util.Optional.empty();
        }

        @Override
        public java.util.Optional<com.uxplima.plots.domain.report.Report> find(
                com.uxplima.plots.domain.PlotId plot, java.util.UUID reporter, java.time.Instant filedAt) {
            return java.util.Optional.empty();
        }

        @Override
        public void save(com.uxplima.plots.domain.report.Report report) {
            throw new UnsupportedOperationException("nothing here files a report");
        }

        @Override
        public void forget(com.uxplima.plots.domain.PlotId plot) {
            throw new UnsupportedOperationException("nothing here forgets a report");
        }
    }
}
