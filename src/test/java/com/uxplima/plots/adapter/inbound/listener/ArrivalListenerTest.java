package com.uxplima.plots.adapter.inbound.listener;

import java.util.function.BiConsumer;

import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;

import com.uxplima.plots.adapter.inbound.CrossServerVisits;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

/**
 * A join asks whether somebody was sent here for a plot, and asks off the join itself.
 *
 * <p>A join is the busiest moment a player has. The note is one read of the shared database, so it is asked on
 * the async lane and the join goes on without waiting for it.
 */
final class ArrivalListenerTest {

    @Test
    @DisplayName("a join hands the arrival to the async lane, and the lane asks for the note")
    void aJoinAsksOffTheJoin() {
        CrossServerVisits across = Mockito.mock(CrossServerVisits.class);
        Scheduler scheduler = Mockito.mock(Scheduler.class);
        @SuppressWarnings("unchecked")
        BiConsumer<Player, PlotId> takeThemThere = Mockito.mock(BiConsumer.class);
        Player arriving = Mockito.mock(Player.class);
        PlayerJoinEvent join = Mockito.mock(PlayerJoinEvent.class);
        Mockito.when(join.getPlayer()).thenReturn(arriving);

        java.util.function.Predicate<String> worldIsHere = world -> true;
        new ArrivalListener(across, scheduler, worldIsHere, takeThemThere).onJoin(join);

        ArgumentCaptor<Runnable> queued = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(scheduler).async(queued.capture());
        Mockito.verifyNoInteractions(across);
        queued.getValue().run();
        Mockito.verify(across).arrived(arriving, worldIsHere, takeThemThere);
    }
}
