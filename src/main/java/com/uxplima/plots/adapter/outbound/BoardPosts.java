package com.uxplima.plots.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.domain.board.BoardKind;
import org.jspecify.annotations.NullMarked;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

@NullMarked
public final class BoardPosts {

    public static final String FILE = "boards.conf";

    @NullMarked
    public record Post(
            String id,
            BoardKind board,
            String world,
            double x,
            double y,
            double z,
            int lines,
            double lineHeight,
            String header,
            String format) {

        public Post {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(board, "board");
            Objects.requireNonNull(world, "world");
            Objects.requireNonNull(header, "header");
            Objects.requireNonNull(format, "format");
            lines = Math.max(1, lines);
        }
    }

    private static final String PLAINEST = "#%place% %name% - %score%";

    private static final String HEADER = """
            The boards standing in your world.

            A post is one board somewhere a player walks past. Plant one with the command, which writes
            it here from where you are standing, and edit it here afterwards when you want it a block
            higher or a line longer.

            format is one place of the board, in MiniMessage, with three words of this plugin's own in
            it: %place%, %name% and %score%. header is the line above them, or empty for none. The
            same grammar the plot signs use, so what you learn on one file works on the other.

            Clicking a line takes the player to the build on that line. It takes them to the build they
            clicked and not to the place they clicked: a board is rebuilt on a timer, so the plot at
            third place a minute from now may not be the one anybody is looking at.
            """;

    private final Path file;
    private final Consumer<String> problems;

    private volatile Map<String, Post> posts = Map.of();

    public BoardPosts(Path file, Consumer<String> problems) {
        this.file = Objects.requireNonNull(file, "file");
        this.problems = Objects.requireNonNull(problems, "problems");
        load();
    }

    public void load() {
        if (!Files.isRegularFile(file)) {
            posts = Map.of();
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            Map<String, Post> found = new LinkedHashMap<>();
            for (Map.Entry<Object, ? extends ConfigurationNode> written :
                    root.node("posts").childrenMap().entrySet()) {
                String id = String.valueOf(written.getKey());
                postOf(id, written.getValue()).ifPresent(post -> found.put(id, post));
            }
            posts = Map.copyOf(found);
        } catch (ConfigurateException unreadable) {
            problems.accept(FILE + " could not be read: " + unreadable.getMessage());
        }
    }

    public List<Post> all() {
        return List.copyOf(posts.values());
    }

    public int count() {
        return posts.size();
    }

    public boolean plant(Post post) {
        Objects.requireNonNull(post, "post");
        return edit(root -> {
            ConfigurationNode written = root.node("posts", post.id());
            written.node("board").set(post.board().id());
            written.node("world").set(post.world());
            written.node("x").set(post.x());
            written.node("y").set(post.y());
            written.node("z").set(post.z());
            written.node("lines").set(post.lines());
            written.node("line-height").set(post.lineHeight());
            written.node("header").set(post.header());
            written.node("format").set(post.format());
        });
    }

    public boolean uproot(String id) {
        Objects.requireNonNull(id, "id");
        if (!posts.containsKey(id)) {
            return false;
        }
        return edit(root -> root.node("posts").removeChild(id));
    }

    private boolean edit(Change change) {
        HologramLoader loader = new HologramLoader();
        try {
            CommentedConfigurationNode root = loader.read();
            change.apply(root);
            loader.write(root);
            load();
            return true;
        } catch (ConfigurateException unwritable) {
            problems.accept(FILE + " could not be written: " + unwritable.getMessage());
            return false;
        }
    }

    @FunctionalInterface
    private interface Change {

        void apply(CommentedConfigurationNode root) throws ConfigurateException;
    }

    private final class HologramLoader {

        private final HoconConfigurationLoader loader = HoconConfigurationLoader.builder()
                .path(file)
                .headerMode(org.spongepowered.configurate.loader.HeaderMode.PRESERVE)
                .defaultOptions(options -> options.header(HEADER))
                .build();

        private CommentedConfigurationNode read() throws ConfigurateException {
            return Files.isRegularFile(file) ? loader.load() : loader.createNode();
        }

        private void write(CommentedConfigurationNode root) throws ConfigurateException {
            loader.save(root);
        }
    }

    private Optional<Post> postOf(String id, ConfigurationNode node) {
        String named = node.node("board").getString("");
        BoardKind board = BoardKind.parse(named).orElse(null);
        if (board == null) {
            problems.accept(FILE + " has a post called " + id + " showing '" + named + "', which is not a board");
            return Optional.empty();
        }
        String world = node.node("world").getString("");
        if (world.isBlank()) {
            problems.accept(FILE + " has a post called " + id + " standing in no world");
            return Optional.empty();
        }
        return Optional.of(new Post(
                id.toLowerCase(Locale.ROOT),
                board,
                world,
                node.node("x").getDouble(0.0d),
                node.node("y").getDouble(70.0d),
                node.node("z").getDouble(0.0d),
                node.node("lines").getInt(10),
                node.node("line-height").getDouble(0.28d),
                node.node("header").getString(""),
                node.node("format").getString(PLAINEST)));
    }

    public static List<String> tokens() {
        return new ArrayList<>(List.of("place", "name", "score"));
    }
}
