package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.ClaimedWalls;
import com.uxplima.plots.adapter.inbound.Payments;
import com.uxplima.plots.application.AbandonPlot;
import com.uxplima.plots.application.ClaimPlot;
import com.uxplima.plots.application.PriceOfNextPlot;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * A plot given up is photographed first, and a stranger cannot make it be.
 *
 * <p>Requirement twenty six takes a picture before any delete. The blocks stay when a plot is given up, but the
 * next owner holds them from the moment they claim and can take the old build down by hand before any reset
 * photographs it. So the picture comes first and the plot goes only once it is written. And ownership is asked
 * before the picture: a forced picture pushes the oldest forced one out, so a stranger who could trigger one by
 * typing abandon on somebody's plot could push out the only good picture the owner had.
 */
final class PictureBeforeAbandonTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);

    private final UUID ownerId = UUID.randomUUID();
    private final AbandonPlot abandon = Mockito.mock(AbandonPlot.class);
    private final List<String> order = new ArrayList<>();
    private final List<AbandonPlot.Outcome> told = new ArrayList<>();
    private final Player owner = Mockito.mock(Player.class);

    private boolean pictureWritten = true;
    private PlotPurchases purchases;

    @BeforeEach
    void setUp() {
        Mockito.when(owner.getUniqueId()).thenReturn(ownerId);
        Mockito.when(owner.locale()).thenReturn(Locale.ENGLISH);
        Mockito.when(abandon.refusal(Mockito.any(), Mockito.any())).thenReturn(Optional.empty());
        Mockito.when(abandon.run(Mockito.any(), Mockito.any())).thenAnswer(asked -> {
            order.add("given up");
            return new AbandonPlot.Outcome.Abandoned(Plot.claimedBy(PLOT, ownerId, Instant.EPOCH));
        });
        PriceOfNextPlot prices = Mockito.mock(PriceOfNextPlot.class);
        Mockito.when(prices.forRefund(Mockito.any(), Mockito.any())).thenReturn(new PriceOfNextPlot.Answer.Free());
        Messages messages = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));
        purchases = new PlotPurchases(
                Mockito.mock(ClaimPlot.class),
                abandon,
                prices,
                new Payments(new DirectScheduler()),
                Mockito.mock(PlotReplies.class),
                messages,
                plot -> {},
                Mockito.mock(ClaimedWalls.class),
                (plot, written, failed) -> {
                    order.add("photographed " + plot);
                    (pictureWritten ? written : failed).run();
                },
                NOPLogger.NOP_LOGGER);
    }

    @Test
    @DisplayName("the plot is photographed, and given up only after the picture is written")
    void pictureFirst() {
        purchases.abandon(owner, PLOT, told::add);

        assertThat(order).containsExactly("photographed " + PLOT, "given up");
        assertThat(told).singleElement().isInstanceOf(AbandonPlot.Outcome.Abandoned.class);
    }

    @Test
    @DisplayName("a picture that could not be written leaves the plot where it was")
    void noPictureNoAbandon() {
        pictureWritten = false;

        purchases.abandon(owner, PLOT, told::add);

        Mockito.verify(abandon, Mockito.never()).run(Mockito.any(), Mockito.any());
        assertThat(told).isEmpty();
    }

    @Test
    @DisplayName("somebody who does not own the plot is refused before any picture is taken")
    void aStrangerTakesNoPicture() {
        Mockito.when(abandon.refusal(Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(
                        new AbandonPlot.Outcome.NotTheOwner(Plot.claimedBy(PLOT, UUID.randomUUID(), Instant.EPOCH))));

        purchases.abandon(owner, PLOT, told::add);

        assertThat(order).isEmpty();
        assertThat(told).singleElement().isInstanceOf(AbandonPlot.Outcome.NotTheOwner.class);
    }
}
