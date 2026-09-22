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

/**
 * The boards an operator has planted, which is {@code boards.conf}.
 *
 * <p>A post is one board standing somewhere in the world. Where it stands is an operator's decision made
 * while looking at the spot, so it is written by a command and read out of a file: the command puts them
 * where they are standing and the file is what they edit afterwards, when they want it a block higher.
 *
 * <p><b>The file is read before it is written and written back whole.</b> The same rule as every other
 * file this plugin edits: an operator's comments and the posts this release has never heard of are still
 * there afterwards.
 *
 * <p>The words are the operator's. A format line is MiniMessage with three of this plugin's own tokens in
 * it, so the shape of a line is a thing they change without us.
 */
@NullMarked
public final class BoardPosts {

    /** What the file is called under the plugin's folder. */
    public static final String FILE = "boards.conf";

    /**
     * One board standing somewhere.
     *
     * @param id what the operator calls it, which is how they take it down again
     * @param board which board it shows
     * @param world the world it stands in, by the name the server gives it
     * @param lines how many places it draws
     * @param lineHeight how far apart the lines are, in blocks
     * @param header the line above them, or blank for none
     * @param format one place, with {@code <place>}, {@code <name>} and {@code <score>} in it
     */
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

    /**
     * What a line reads as when nothing anywhere has said.
     *
     * <p>Deliberately unstyled. The styled line an operator actually gets is in {@code config.conf},
     * where they can change it; this is the last resort for a post written by hand with no format on it,
     * and a coloured last resort in code would be shipped content pretending not to be.
     */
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

    /** Read the file again, replacing what is held in one go. */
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
            // Swapped whole rather than edited, so a sweep halfway through a reload never draws a post
            // written half in the old file and half in the new one.
            posts = Map.copyOf(found);
        } catch (ConfigurateException unreadable) {
            problems.accept(FILE + " could not be read: " + unreadable.getMessage());
        }
    }

    /** Every post the operator has planted. */
    public List<Post> all() {
        return List.copyOf(posts.values());
    }

    /** How many are planted, which the doctor reports. */
    public int count() {
        return posts.size();
    }

    /**
     * Write one down, replacing whatever stood under that name.
     *
     * <p>The file is loaded first and saved back, so everything else in it survives. Blocks on a disk:
     * call it from the async lane.
     *
     * @return whether the file now holds it
     */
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

    /** Take one down. */
    public boolean uproot(String id) {
        Objects.requireNonNull(id, "id");
        if (!posts.containsKey(id)) {
            return false;
        }
        return edit(root -> root.node("posts").removeChild(id));
    }

    /** Load, change, save, reload. The one shape every write here takes. */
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

    /** What a write does to the tree, so every one of them is loaded and saved the same way. */
    @FunctionalInterface
    private interface Change {

        void apply(CommentedConfigurationNode root) throws ConfigurateException;
    }

    /** The loader, with the header the file carries when this plugin writes it for the first time. */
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

    /**
     * One post out of the file, or nothing when it does not describe one.
     *
     * <p>A post that names no world or a board this release does not know costs that one post and a line
     * in the console. An operator who renamed a world should lose the sign that stood in it, not every
     * other sign they planted.
     */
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

    /** Every word a format line may write, for the guard that asks whether each one is answered. */
    public static List<String> tokens() {
        return new ArrayList<>(List.of("place", "name", "score"));
    }
}
