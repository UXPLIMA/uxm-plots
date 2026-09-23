package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.HashMap;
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
import com.uxplima.plots.application.GrantTrust;
import com.uxplima.plots.application.LiftBan;
import com.uxplima.plots.application.RevokeTrust;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ClickKind;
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

/**
 * A switch in the member window throws one grade and leaves the other three as the plot holds them now.
 *
 * <p>The window is opened on the row as it was, and a switch that worked from that row would write the other
 * grades back as they were when the window opened: two quick clicks on two switches would each undo the other.
 * So a click reads the plot again, and a switch is drawn off the plot and not off the row.
 */
final class MemberMenuTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    private final UUID ownerId = UUID.randomUUID();
    private final UUID member = UUID.randomUUID();
    private final Map<PlotId, Plot> held = new HashMap<>();
    private final MenuBindings bindings = new MenuBindings();

    private Player owner;

    /** The row the window was opened on, which goes stale the moment a switch is thrown. */
    private MembersMenu.Row opened;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        owner = Mockito.mock(Player.class);
        Mockito.when(owner.getUniqueId()).thenReturn(ownerId);
        Mockito.when(owner.locale()).thenReturn(Locale.ENGLISH);
        held.put(
                PLOT,
                Plot.claimedBy(PLOT, ownerId, Instant.EPOCH)
                        .withMember(member, Set.of(TrustGrade.BUILD, TrustGrade.INTERACT)));
        opened = new MembersMenu.Row(PLOT, member, Set.of(TrustGrade.BUILD, TrustGrade.INTERACT), false);
        PlotRepository plots = store();
        new MemberMenu(
                bindings,
                Mockito.mock(Windows.class),
                plots,
                new MembersMenu.Verbs(
                        new GrantTrust(plots),
                        Mockito.mock(RevokeTrust.class),
                        Mockito.mock(BanFromPlot.class),
                        Mockito.mock(LiftBan.class),
                        new PlotReplies(
                                new Messages(
                                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                                        LocaleSource.ofDefault(Locale.ENGLISH)),
                                new PlayerDirectory(server),
                                (plot, flag) -> false,
                                plot -> false,
                                NOPLogger.NOP_LOGGER,
                                branch -> "/plot " + branch)),
                new DirectScheduler(),
                UUID::toString);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a switch throws its own grade and leaves the other grades alone")
    void oneSwitchOneGrade() {
        press("build");

        assertThat(gradesOfTheMember()).containsExactly(TrustGrade.INTERACT);
    }

    @Test
    @DisplayName("two quick clicks on two switches both hold, although the window still shows the row it opened on")
    void twoClicksDoNotUndoEachOther() {
        press("build");
        press("container");

        assertThat(gradesOfTheMember()).containsExactlyInAnyOrder(TrustGrade.INTERACT, TrustGrade.CONTAINER);
    }

    @Test
    @DisplayName("a switch is drawn off the plot as it is now, not off the row the window opened on")
    void aSwitchShowsTheClick() {
        press("build");

        assertThat(bindings.placeholder("grade_build").orElseThrow().apply(window()))
                .isEqualTo("off");
        assertThat(bindings.placeholder("grade_interact").orElseThrow().apply(window()))
                .isEqualTo("on");
    }

    @Test
    @DisplayName("throwing the last grade off takes the member off the plot")
    void theLastGradeGoes() {
        press("build");
        press("interact");

        assertThat(plot().members()).doesNotContainKey(member);
    }

    private void press(String grade) {
        bindings.action("plots:grade")
                .orElseThrow()
                .accept(new MenuActionContext(window(), owner, ClickKind.LEFT, Map.of("value", grade)));
    }

    private MenuContext window() {
        return MenuContext.of(owner, opened, 0);
    }

    private Set<TrustGrade> gradesOfTheMember() {
        return plot().members().getOrDefault(member, Set.of());
    }

    private Plot plot() {
        return java.util.Objects.requireNonNull(held.get(PLOT), "the plot is claimed for every test");
    }

    private PlotRepository store() {
        return new PlotRepository() {
            @Override
            public Optional<Plot> find(PlotId id) {
                return Optional.ofNullable(held.get(id));
            }

            @Override
            public List<Plot> named(String name) {
                return List.of();
            }

            @Override
            public List<Plot> all() {
                return List.copyOf(held.values());
            }

            @Override
            public List<Plot> ownedBy(UUID owner) {
                return held.values().stream()
                        .filter(plot -> plot.isOwner(owner))
                        .toList();
            }

            @Override
            public int countIn(UUID owner, String world) {
                return ownedBy(owner).size();
            }

            @Override
            public int countEverywhere(UUID owner) {
                return ownedBy(owner).size();
            }

            @Override
            public void save(Plot plot) {
                held.put(plot.id(), plot);
            }

            @Override
            public void delete(PlotId id) {
                held.remove(id);
            }
        };
    }
}
