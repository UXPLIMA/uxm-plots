package com.uxplima.plots.adapter.inbound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.outbound.BoardPosts;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.board.BoardRow;
import com.uxplima.uxmlib.packet.display.HologramAppearance;
import com.uxplima.uxmlib.packet.display.HologramPackets;
import com.uxplima.uxmlib.packet.display.PacketHologram;
import com.uxplima.uxmlib.packet.display.PacketHologramClicks;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BoardSigns {

    private static final float BOX_WIDTH = 4.0f;

    private static final float BOX_HEIGHT = 0.3f;

    private final Server server;
    private final Scheduler scheduler;
    private final HologramPackets packets;
    private final PacketHologramClicks clicks;
    private final BoardPosts posts;
    private final Leaderboards boards;
    private final BiConsumer<Player, PlotId> takeThemThere;
    private final UnaryOperator<String> paint;

    private final Map<String, List<Line>> up = new HashMap<>();

    public BoardSigns(
            Server server,
            Scheduler scheduler,
            HologramPackets packets,
            PacketHologramClicks clicks,
            BoardPosts posts,
            Leaderboards boards,
            BiConsumer<Player, PlotId> takeThemThere,
            UnaryOperator<String> paint) {
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.packets = Objects.requireNonNull(packets, "packets");
        this.clicks = Objects.requireNonNull(clicks, "clicks");
        this.posts = Objects.requireNonNull(posts, "posts");
        this.boards = Objects.requireNonNull(boards, "boards");
        this.takeThemThere = Objects.requireNonNull(takeThemThere, "takeThemThere");
        this.paint = Objects.requireNonNull(paint, "paint");
    }

    public void redraw() {
        for (BoardPosts.Post post : posts.all()) {
            draw(post);
        }
        List<String> gone = new ArrayList<>(up.keySet());
        posts.all().forEach(post -> gone.remove(post.id()));
        gone.forEach(this::takeDown);
    }

    public void takeEverythingDown() {
        new ArrayList<>(up.keySet()).forEach(this::takeDown);
    }

    public int standing() {
        int count = 0;
        for (List<Line> lines : up.values()) {
            count += lines.size();
        }
        return count;
    }

    private void draw(BoardPosts.Post post) {
        World world = server.getWorld(post.world());
        if (world == null) {
            return;
        }
        List<BoardRow> board = boards.top(post.board());
        List<Line> standing = up.computeIfAbsent(post.id(), key -> new ArrayList<>());
        int wanted = post.lines() + (post.header().isBlank() ? 0 : 1);
        while (standing.size() > wanted) {
            remove(standing.remove(standing.size() - 1));
        }
        for (int at = 0; at < wanted; at++) {
            boolean isHeader = !post.header().isBlank() && at == 0;
            int place = isHeader ? 0 : at + (post.header().isBlank() ? 1 : 0);
            BoardRow row = place >= 1 && place <= board.size() ? board.get(place - 1) : null;
            Component words = isHeader ? Text.mini(paint.apply(post.header())) : lineOf(post, place, row);
            Location where = new Location(world, post.x(), post.y() - at * post.lineHeight(), post.z());
            if (at < standing.size()) {
                standing.get(at).show(words, row == null ? null : row.plot());
            } else {
                standing.add(hang(words, where, row == null ? null : row.plot()));
            }
        }
    }

    private Component lineOf(BoardPosts.Post post, int place, @org.jspecify.annotations.Nullable BoardRow row) {
        if (row == null) {
            return Component.empty();
        }
        String filled = paint.apply(post.format())
                .replace("%place%", String.valueOf(place))
                .replace("%name%", row.name())
                .replace("%score%", row.value());
        return Text.mini(filled);
    }

    private Line hang(Component words, Location where, @org.jspecify.annotations.Nullable PlotId plot) {
        Line line = new Line(words, plot);
        PacketHologram hologram = PacketHologram.show(
                packets, scheduler, where, HologramAppearance.defaults(), viewer -> List.of(line.words));
        hologram.setClickBox(BOX_WIDTH, BOX_HEIGHT);
        clicks.register(hologram, (player, attack) -> line.clicked(player));
        line.hologram = hologram;
        return line;
    }

    private void takeDown(String post) {
        List<Line> standing = up.remove(post);
        if (standing != null) {
            standing.forEach(this::remove);
        }
    }

    private void remove(Line line) {
        PacketHologram hologram = line.hologram;
        if (hologram != null) {
            clicks.unregister(hologram);
            hologram.remove();
        }
    }

    private final class Line {

        private @org.jspecify.annotations.Nullable PacketHologram hologram;

        private volatile Component words;

        private volatile @org.jspecify.annotations.Nullable PlotId drawnFrom;

        private Line(Component words, @org.jspecify.annotations.Nullable PlotId drawnFrom) {
            this.words = words;
            this.drawnFrom = drawnFrom;
        }

        private void show(Component words, @org.jspecify.annotations.Nullable PlotId plot) {
            this.drawnFrom = plot;
            this.words = words;
        }

        private void clicked(Player who) {
            PlotId going = drawnFrom;
            if (going != null) {
                takeThemThere.accept(who, going);
            }
        }
    }
}
