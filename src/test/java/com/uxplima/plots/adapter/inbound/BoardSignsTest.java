package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.adapter.outbound.BoardPosts;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.board.BoardKind;
import com.uxplima.plots.domain.board.BoardRow;
import com.uxplima.uxmlib.packet.display.FakeHologramPackets;
import com.uxplima.uxmlib.packet.display.FakeRegionScheduler;
import com.uxplima.uxmlib.packet.display.HologramProbe;
import com.uxplima.uxmlib.packet.display.PacketHologramClicks;
import com.uxplima.uxmlib.packet.display.PacketLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockito.Mockito;

/**
 * A board line is sent to the players near its post, with a box they can click, and redrawn in place when the
 * board moves. The world holds no entity for it.
 */
final class BoardSignsTest {

    private final FakeHologramPackets packets = new FakeHologramPackets();
    private final FakeRegionScheduler scheduler = new FakeRegionScheduler();
    private final AtomicReference<List<BoardRow>> top = new AtomicReference<>();

    private World spawn;
    private Player reader;
    private BoardSigns boards;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        spawn = server.addSimpleWorld("spawn");
        reader = server.addPlayer();
        reader.teleport(new Location(spawn, 1, 64, 1));
        top.set(List.of(new BoardRow(1, PlotId.of("creative", 0, 0), "Castle", "9")));
        BoardPosts posts = Mockito.mock(BoardPosts.class);
        Mockito.when(posts.all())
                .thenReturn(List.of(new BoardPosts.Post(
                        "hall", BoardKind.RATING, "spawn", 0, 65, 0, 1, 0.3d, "", "%place%. %name% %score%")));
        Leaderboards leaders = Mockito.mock(Leaderboards.class);
        Mockito.when(leaders.top(BoardKind.RATING)).thenAnswer(asked -> top.get());
        boards = new BoardSigns(
                server, scheduler, packets, new PacketHologramClicks(scheduler), posts, leaders, (who, plot) -> {});
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a board line is sent with a box to click, and redrawn in place when the board moves")
    void aLineIsSentWithABoxAndRedrawnInPlace() {
        boards.redraw();
        scheduler.firstFrame();
        String first = textHeldBy(reader);
        top.set(List.of(new BoardRow(1, PlotId.of("creative", 1, 0), "Tower", "12")));
        boards.redraw();
        scheduler.tick();

        assertThat(first).isEqualTo("1. Castle 9");
        assertThat(textHeldBy(reader)).isEqualTo("1. Tower 12");
        List<Object> sent = flat(packets.packetsFor(reader));
        assertThat(sent.stream().filter(FakeHologramPackets.InteractionSize.class::isInstance))
                .describedAs("the line carries a box a player can click")
                .hasSize(1);
        assertThat(sent.stream().filter(FakeHologramPackets.Spawn.class::isInstance))
                .describedAs("one text and one box, sent once: a board that moved is redrawn, not respawned")
                .hasSize(2);
        assertThat(spawn.getEntitiesByClass(TextDisplay.class)).isEmpty();

        boards.takeEverythingDown();
        assertThat(new HologramProbe(packets).heldBy(reader)).isEmpty();
    }

    private String textHeldBy(Player viewer) {
        List<PacketLine> held = new HologramProbe(packets).heldBy(viewer);
        assertThat(held).hasSize(1);
        return PlainTextComponentSerializer.plainText().serialize(((PacketLine.Text) held.get(0)).text());
    }

    private static List<Object> flat(List<Object> packets) {
        List<Object> all = new ArrayList<>();
        for (Object packet : packets) {
            if (packet instanceof FakeHologramPackets.Bundle bundle) {
                all.addAll(flat(bundle.packets()));
            } else {
                all.add(packet);
            }
        }
        return all;
    }
}
