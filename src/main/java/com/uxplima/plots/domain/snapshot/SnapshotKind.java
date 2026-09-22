package com.uxplima.plots.domain.snapshot;

import java.util.Locale;
import java.util.Objects;

import org.jspecify.annotations.NullMarked;

/**
 * Who asked for a picture, which is what decides whose room it takes.
 *
 * <p>The distinction exists for one reason and it is worth stating plainly. A plot keeps a handful of
 * pictures and the oldest is dropped when a new one arrives. Without a kind, every automatic picture takes
 * the room of a picture somebody chose to keep, so **a run of resets drops every good one** and what is
 * left is a folder of pictures of an empty plot. The snapshot that was worth having is the one the cap
 * throws away, which is the exact opposite of what the cap is for.
 *
 * <p>So the ones nobody asked for are counted apart from the ones somebody did. An owner with five
 * pictures of their build still has five after the plugin has taken ten of its own.
 */
@NullMarked
public enum SnapshotKind {

    /** Somebody asked for it. These are the ones worth having and nothing automatic may drop one. */
    TAKEN,

    /** A timer took it because somebody had been building, so there is a picture of yesterday. */
    SCHEDULED,

    /** The plugin took it before writing over the plot, so there is a way back from a mistake. */
    FORCED;

    /**
     * Whether nobody asked for this one.
     *
     * <p>This is what the cap counts on, and it is deliberately not one bucket per kind. A scheduled
     * picture and a forced one are both the plugin taking one on its own: two buckets would double the
     * disk an operator pays for and neither would protect anything the other did not.
     */
    public boolean automatic() {
        return this != TAKEN;
    }

    /** The word that goes in the file name. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Read the kind out of a name, defaulting to the one that is never dropped automatically.
     *
     * <p>A file whose name says nothing reads as taken rather than forced. It is the safe way round: a
     * picture the plugin keeps by mistake costs an operator some disk, and one it drops by mistake costs
     * somebody their build.
     */
    public static SnapshotKind of(String name) {
        Objects.requireNonNull(name, "name");
        String lowered = name.toLowerCase(Locale.ROOT);
        for (SnapshotKind kind : values()) {
            if (kind != TAKEN && lowered.endsWith("-" + kind.id())) {
                return kind;
            }
        }
        return TAKEN;
    }
}
