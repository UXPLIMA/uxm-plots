package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.FlagNames;
import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.application.SetFlag;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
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
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * A flag is named in the reader's language where it is read, and keeps its key where it is typed.
 *
 * <p>The flags window titled every row with the flag's key, so a Turkish owner read "fall-damage" and
 * "item-frame-use", and a visitor stopped by a flag was told the same. Each flag has a name in every language file
 * now; the window still offers the key for a file that wants to show what to type.
 */
final class FlagsMenuTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);
    private static final PlotWorldSpec SPEC = Worlds.of("creative");
    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private final MenuBindings bindings = new MenuBindings();

    private Player owner;
    private Messages turkish;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        owner = Mockito.mock(Player.class);
        Mockito.when(owner.locale()).thenReturn(TURKISH);
        turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                HoconConfigurationLoader.builder()
                                        .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));
        PlotRepository plots = Mockito.mock(PlotRepository.class);
        Mockito.when(plots.find(Mockito.any())).thenReturn(Optional.empty());
        new FlagsMenu(
                bindings,
                Mockito.mock(Windows.class),
                plots,
                worlds(),
                Mockito.mock(SetFlag.class),
                new PlotReplies(
                        turkish,
                        new PlayerDirectory(server),
                        (plot, flag) -> false,
                        plot -> false,
                        NOPLogger.NOP_LOGGER,
                        branch -> "/plot " + branch),
                new DirectScheduler(),
                (plot, flag) -> false);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a row is titled with the flag's name in the reader's language, and still offers its key")
    void aRowIsNamed() {
        MenuContext row = MenuContext.of(owner, PLOT, 0).withEntry(PlotFlag.FALL_DAMAGE);

        assertThat(bindings.placeholder("flag_name").orElseThrow().apply(row)).isEqualTo("düşme hasarı");
        assertThat(bindings.placeholder("flag_key").orElseThrow().apply(row)).isEqualTo("fall-damage");
    }

    @Test
    @DisplayName("a flag a language file does not name reads its English name, never nothing")
    void anUnnamedFlagReadsInEnglish() {
        Messages bare = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));

        assertThat(FlagNames.of(bare, owner, PlotFlag.ITEM_FRAME_USE)).isEqualTo("item frames");
    }

    private static PlotWorlds worlds() {
        return new PlotWorlds() {
            @Override
            public Optional<PlotWorldSpec> find(String world) {
                return SPEC.world().equals(world) ? Optional.of(SPEC) : Optional.empty();
            }

            @Override
            public List<PlotWorldSpec> all() {
                return List.of(SPEC);
            }
        };
    }
}
