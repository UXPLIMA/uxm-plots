package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * A word a window writes is about the row under it, and otherwise about the plot the window was opened on.
 *
 * <p>A gallery tile drawn on a row is about that row's build, even in a window opened over some other plot; a
 * panel tile with no row is about the plot the panel is for. A window about neither reads the word as nothing,
 * rather than as a stranger's plot.
 */
final class PlotTokensTest {

    private static final PlotId OPENED_ON = PlotId.of("creative", 0, 0);
    private static final PlotId ON_THE_ROW = PlotId.of("creative", 5, 5);

    private final PlotWords words = Mockito.mock(PlotWords.class);
    private final MenuBindings bindings = new MenuBindings();
    private final GalleryCard row = Mockito.mock(GalleryCard.class);
    private final Player viewer = Mockito.mock(Player.class);

    private PlotTokens tokens;

    @BeforeEach
    void setUp() {
        Mockito.when(words.names()).thenReturn(List.of("plot_name"));
        Mockito.when(words.of(OPENED_ON, "plot_name")).thenReturn("Lighthouse");
        Mockito.when(words.of(row, "plot_name")).thenReturn("Windmill");
        Mockito.when(row.id()).thenReturn(ON_THE_ROW);
        tokens = new PlotTokens(words);
        tokens.register(bindings);
    }

    @Test
    @DisplayName("every word the vocabulary has is a name a window can write")
    void everyWordIsRegistered() {
        assertThat(bindings.placeholder("plot_name")).isPresent();
    }

    @Test
    @DisplayName("a tile on a row is about the row, even in a window opened over another plot")
    void theRowWins() {
        MenuContext tile = MenuContext.of(viewer, OPENED_ON, 0).withEntry(row);

        assertThat(said(tile)).isEqualTo("Windmill");
        assertThat(tokens.cardOf(tile)).contains(row);
    }

    @Test
    @DisplayName("a tile with no row is about the plot the window was opened on")
    void otherwiseTheWindowsPlot() {
        assertThat(said(MenuContext.of(viewer, OPENED_ON, 0))).isEqualTo("Lighthouse");
    }

    @Test
    @DisplayName("a window about no plot writes the word as nothing")
    void aboutNothing() {
        Mockito.when(words.cardOf(Mockito.any())).thenReturn(Optional.empty());

        assertThat(said(MenuContext.of(viewer, null, 0))).isEmpty();
        assertThat(tokens.cardOf(MenuContext.of(viewer, "not a plot", 0))).isEmpty();
    }

    private String said(MenuContext context) {
        return bindings.placeholder("plot_name").orElseThrow().apply(context);
    }
}
