package com.uxplima.plots.adapter.outbound.world;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.uxplima.plots.domain.world.PlotWorldSpec;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;
import org.spongepowered.configurate.loader.HeaderMode;

/**
 * What each world was generated with, kept in the world's own folder.
 *
 * <p>The grid, the ground, the walls, the road and the biome are written into chunks the moment a world is
 * made. A later edit to any of them does not change what is in the ground: it changes where this plugin
 * thinks the plots are, and on a world that already stands that means every plot boundary moves off the
 * walls that mark it, every road ends up inside somebody's plot, and every claim in the database points at
 * ground that is no longer the ground it named. Every plugin in this market writes that warning into its
 * configuration file and then lets the operator do it anyway.
 *
 * <p>This is the record that lets it be refused instead. The file goes in the world's own folder rather
 * than in a database, and that is the whole reason it works: an operator who copies a world to another
 * server copies the record with it, and a world restored from a backup is restored with the shape it was
 * backed up on. A row in our database would have been right on one server and wrong the moment anybody
 * moved anything.
 *
 * <p><b>A world with no folder is not generated, so its file is free to say anything.</b> That is the
 * whole of the escape: an operator who wants a different plot size makes a new world, which is what the
 * refusal tells them to do.
 *
 * <p>A world that has no record yet gets one written from its file. That is the upgrade path, and it is
 * the right one: a server that has been running for a year settles on the shape it has been running on,
 * not on whatever somebody typed since.
 */
public final class WorldShapes {

    /** What the record is called, inside the world's own folder. */
    public static final String FILE = "uxmplots-world.conf";

    private static final String HEADER = """
            This is what uxmPlots generated this world with. It is written once, when the world is
            first seen, and it is read on every start.

            Do not edit it. It is not a setting: it is a note of what is already in the ground. The
            settings live in the plugin's own worlds/ folder, and the plugin refuses a change to any
            of the lines below because changing them moves every plot boundary off the walls that
            mark it. A different plot size needs a new world.

            Delete this file only if you have deleted the world's region files as well.
            """;

    private final Path container;
    private final Consumer<String> problems;

    /**
     * @param container where the server keeps its worlds, which is a server setting and not ours
     */
    public WorldShapes(Path container, Consumer<String> problems) {
        this.container = Objects.requireNonNull(container, "container");
        this.problems = Objects.requireNonNull(problems, "problems");
    }

    /**
     * The spec this world actually runs on.
     *
     * <p>The file's own spec when the world is not generated, or when the two agree, or when there is
     * nothing to compare against yet. The generated shape when they disagree, with every other setting
     * still taken from the file: a price and a plot limit may change on a world that is already standing.
     */
    public PlotWorldSpec settle(PlotWorldSpec fromFile) {
        Objects.requireNonNull(fromFile, "fromFile");
        Path folder = container.resolve(fromFile.world());
        if (!Files.isDirectory(folder)) {
            return fromFile;
        }
        Path record = folder.resolve(FILE);
        if (!Files.isRegularFile(record)) {
            remember(record, fromFile);
            return fromFile;
        }
        Optional<PlotWorldSpec.Shape> generated = read(record, fromFile.world());
        if (generated.isEmpty()) {
            // Nothing is written over a record we could not read. A file we cannot parse may still be the
            // only note of what is in the ground, and overwriting it with today's numbers would settle the
            // very change this class exists to refuse.
            return fromFile;
        }
        List<String> changed = ShapeCodec.differences(generated.get(), fromFile.shape());
        if (changed.isEmpty()) {
            return fromFile;
        }
        problems.accept("the world " + fromFile.world() + " is already generated, so " + String.join(", ", changed)
                + " cannot change: the walls, the roads and every claim are already in the ground where the"
                + " old numbers put them. The world keeps running on what it was generated with. A different"
                + " size needs a new world.");
        return fromFile.withShape(generated.get());
    }

    /** What the record says, or nothing when it cannot be read. */
    private Optional<PlotWorldSpec.Shape> read(Path file, String world) {
        try {
            return Optional.of(ShapeCodec.read(
                    HoconConfigurationLoader.builder().path(file).build().load()));
        } catch (ConfigurateException unreadable) {
            problems.accept(world + "'s " + FILE + " could not be read: " + unreadable.getMessage());
        } catch (IllegalArgumentException wrong) {
            problems.accept(world + "'s " + FILE + " does not describe a world we can generate: " + wrong.getMessage());
        }
        return Optional.empty();
    }

    /** Write down what this world is generated with, the first time we see it standing. */
    private void remember(Path file, PlotWorldSpec spec) {
        // The header is the whole point of writing it as a file somebody can open: it has to say, in the
        // file itself, that this is not a setting. A node comment on the root is not a file header, so the
        // loader is told the header rather than the node.
        HoconConfigurationLoader loader = HoconConfigurationLoader.builder()
                .path(file)
                .headerMode(HeaderMode.PRESET)
                .defaultOptions(options -> options.header(HEADER))
                .build();
        try {
            CommentedConfigurationNode root = loader.createNode();
            ShapeCodec.write(root, spec.shape());
            loader.save(root);
        } catch (ConfigurateException unwritable) {
            // A world with no record is a world whose shape can still be changed under it, which is worth
            // saying out loud. It is not worth refusing to load the world over: the operator can fix a
            // folder permission, and until they do the plugin behaves exactly as it did before this.
            problems.accept("the world " + spec.world() + " could not be given its " + FILE + ", so a change to"
                    + " its size would not be noticed: " + unwritable.getMessage());
        }
    }
}
