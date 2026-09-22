package com.uxplima.plots.adapter.inbound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.outbound.BoardPosts;
import com.uxplima.plots.application.Leaderboards;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.board.BoardRow;
import com.uxplima.uxmlib.hologram.ClickableHologram;
import com.uxplima.uxmlib.hologram.HologramInteractions;
import com.uxplima.uxmlib.hologram.HologramSpec;
import com.uxplima.uxmlib.text.Text;
import org.jspecify.annotations.NullMarked;

/**
 * The boards standing in the world, one hologram per line, each of them clickable.
 *
 * <p>The second of the three places a board reaches, and the only one a player meets without asking for
 * it: a post at a spawn is read by everybody who walks past, which is what a board is for.
 *
 * <p><b>A click takes somebody to the build they clicked, not to the place they clicked.</b> A board is
 * rebuilt on a timer, so whoever is third a minute from now may not be whoever is third on the sign in
 * front of them. The plot each line was drawn from is remembered when the line is drawn, and the click
 * reads that. Looking the place up again at click time would send a player to a build they never saw,
 * occasionally, and only on a server busy enough for the board to move.
 *
 * <p>One hologram per line rather than one for the whole board, because one box over a block of text can
 * only mean one thing and a board is ten different things stacked up.
 *
 * <p>Every line is redrawn rather than respawned, so a post does not flicker for whoever is reading it.
 */
@NullMarked
public final class BoardSigns {

    /** How wide and tall one line's click box is, in blocks. */
    private static final float BOX_WIDTH = 4.0f;

    private static final float BOX_HEIGHT = 0.3f;

    private final Server server;
    private final HologramInteractions interactions;
    private final BoardPosts posts;
    private final Leaderboards boards;
    private final BiConsumer<Player, PlotId> takeThemThere;

    /** What is standing, by post and then by line. */
    private final Map<String, List<Line>> up = new HashMap<>();

    public BoardSigns(
            Server server,
            HologramInteractions interactions,
            BoardPosts posts,
            Leaderboards boards,
            BiConsumer<Player, PlotId> takeThemThere) {
        this.server = Objects.requireNonNull(server, "server");
        this.interactions = Objects.requireNonNull(interactions, "interactions");
        this.posts = Objects.requireNonNull(posts, "posts");
        this.boards = Objects.requireNonNull(boards, "boards");
        this.takeThemThere = Objects.requireNonNull(takeThemThere, "takeThemThere");
    }

    /**
     * Draw every post again.
     *
     * <p>Called on the global region on a timer, after the boards have been rebuilt. Cheap: a line whose
     * words have not changed is set to the same words, and the whole of this is a handful of posts.
     */
    public void redraw() {
        for (BoardPosts.Post post : posts.all()) {
            draw(post);
        }
        // A post the operator took out of the file stops standing, which is what taking it out means.
        List<String> gone = new ArrayList<>(up.keySet());
        posts.all().forEach(post -> gone.remove(post.id()));
        gone.forEach(this::takeDown);
    }

    /** Take every post down, which the shutdown does. */
    public void takeEverythingDown() {
        new ArrayList<>(up.keySet()).forEach(this::takeDown);
    }

    /** How many lines are standing, which the doctor reports. */
    public int standing() {
        int count = 0;
        for (List<Line> lines : up.values()) {
            count += lines.size();
        }
        return count;
    }

    /** One post: a header, then one clickable line per place the board holds. */
    private void draw(BoardPosts.Post post) {
        World world = server.getWorld(post.world());
        if (world == null) {
            // Not loaded yet, or renamed. The next pass finds it, and a post in a world that is gone is
            // simply not drawn rather than reported every second.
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
            Component words = isHeader ? Text.mini(post.header()) : lineOf(post, place, row);
            Location where = new Location(world, post.x(), post.y() - at * post.lineHeight(), post.z());
            if (at < standing.size()) {
                standing.get(at).show(words, row == null ? null : row.plot());
            } else {
                standing.add(hang(words, where, row == null ? null : row.plot()));
            }
        }
    }

    /** One place, in the operator's own words. */
    private Component lineOf(BoardPosts.Post post, int place, @org.jspecify.annotations.Nullable BoardRow row) {
        if (row == null) {
            return Component.empty();
        }
        // The same grammar the plot signs use: the operator's own words with this plugin's tokens in
        // them, substituted and then read as MiniMessage. One grammar for every line an operator writes
        // into a hologram, so what they learn on one file works on the other.
        String filled = post.format()
                .replace("%place%", String.valueOf(place))
                .replace("%name%", row.name())
                .replace("%score%", row.value());
        return Text.mini(filled);
    }

    /** Hang one line, with a box over it that answers a click. */
    private Line hang(Component words, Location where, @org.jspecify.annotations.Nullable PlotId plot) {
        Line line = new Line(plot);
        line.hologram = interactions.clickable(
                HologramSpec.of(List.of(words)), where, BOX_WIDTH, BOX_HEIGHT, click -> line.clicked(click.player()));
        return line;
    }

    private void takeDown(String post) {
        List<Line> standing = up.remove(post);
        if (standing != null) {
            standing.forEach(this::remove);
        }
    }

    private void remove(Line line) {
        ClickableHologram hologram = line.hologram;
        if (hologram != null) {
            interactions.forget(hologram);
            hologram.remove();
        }
    }

    /**
     * One line of one post, and the build it was drawn from.
     *
     * <p>The plot is held here and nowhere else. This is the whole of the rule: a click reads the build
     * this line was drawn with, so somebody who clicks the third line goes to the build they are looking
     * at rather than to whoever is third by the time their click arrives.
     */
    private final class Line {

        private @org.jspecify.annotations.Nullable ClickableHologram hologram;

        private @org.jspecify.annotations.Nullable PlotId drawnFrom;

        private Line(@org.jspecify.annotations.Nullable PlotId drawnFrom) {
            this.drawnFrom = drawnFrom;
        }

        private void show(Component words, @org.jspecify.annotations.Nullable PlotId plot) {
            this.drawnFrom = plot;
            ClickableHologram held = hologram;
            if (held != null) {
                held.text().setText(words);
            }
        }

        private void clicked(Player who) {
            PlotId going = drawnFrom;
            if (going != null) {
                takeThemThere.accept(who, going);
            }
        }
    }
}
