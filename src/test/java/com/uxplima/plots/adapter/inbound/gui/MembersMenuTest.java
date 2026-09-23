package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.application.BanFromPlot;
import com.uxplima.plots.application.BuildSessions;
import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.application.LiftBan;
import com.uxplima.plots.application.RevokeTrust;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * The members window lists everybody on a plot, and says what each may do in the reader's own language.
 *
 * <p>A member's row showed their grades as the keys a command takes, so a Turkish owner read "build, interact"
 * under every name. Those keys are English on purpose, because they are typed; a window is read, so each grade is
 * its own word out of the catalogue now.
 */
final class MembersMenuTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    private final UUID member = UUID.randomUUID();
    private final UUID banned = UUID.randomUUID();
    private final MenuBindings bindings = new MenuBindings();

    private Player owner;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        Locale turkish = Locale.forLanguageTag("tr");
        owner = Mockito.mock(Player.class);
        Mockito.when(owner.locale()).thenReturn(turkish);
        Plot held = Plot.claimedBy(PLOT, UUID.randomUUID(), Instant.EPOCH)
                .withMember(member, Set.of(TrustGrade.INTERACT, TrustGrade.BUILD))
                .withBan(banned);
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(Mockito.any())).thenReturn(Optional.empty());
        Mockito.when(plots.find(PLOT)).thenReturn(Optional.of(held));
        ConfigurationNode shipped = HoconConfigurationLoader.builder()
                .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                .build()
                .load();
        Messages messages = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(turkish, shipped), turkish), LocaleSource.ofDefault(turkish));
        new MembersMenu(
                bindings,
                Mockito.mock(Windows.class),
                plots,
                new MembersMenu.Verbs(
                        Mockito.mock(GrantTrust.class),
                        Mockito.mock(RevokeTrust.class),
                        Mockito.mock(BanFromPlot.class),
                        Mockito.mock(LiftBan.class),
                        new PlotReplies(
                                messages,
                                new PlayerDirectory(server),
                                (plot, flag) -> false,
                                plot -> false,
                                NOPLogger.NOP_LOGGER,
                                branch -> "/plot " + branch)),
                Mockito.mock(BuildSessions.class),
                new DirectScheduler(),
                player -> player.toString(),
                Clock.systemUTC());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("every member with their grades, then everybody banned")
    void theRows() {
        List<Object> rows =
                List.copyOf(bindings.list(MembersMenu.LIST).orElseThrow().apply(MenuContext.of(owner, PLOT, 0)));

        assertThat(rows)
                .containsExactly(
                        new MembersMenu.Row(PLOT, member, Set.of(TrustGrade.BUILD, TrustGrade.INTERACT), false),
                        new MembersMenu.Row(PLOT, banned, Set.of(), true));
    }

    @Test
    @DisplayName("a member's grades read in the reader's language, not as the keys a command takes")
    void theGradesAreWords() {
        MenuContext row = MenuContext.of(owner, PLOT, 0)
                .withEntry(new MembersMenu.Row(PLOT, member, Set.of(TrustGrade.INTERACT, TrustGrade.BUILD), false));

        String grades = bindings.placeholder("member_grades").orElseThrow().apply(row);

        assertThat(grades).isEqualTo("insa, etkilesim");
    }
}
