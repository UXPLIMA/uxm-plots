package com.uxplima.plots.domain.world;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * What a plot world does to the game mode of whoever walks into it.
 *
 * <p>A creative plot world beside a survival lobby is the ordinary shape of this market, and the operator
 * who runs one should not need a second plugin to make the two behave. A world says which mode it wants and
 * this plugin puts people into it.
 *
 * <p><b>The inventory is never touched, and that is a decision rather than an omission.</b> Splitting an
 * inventory per world is its own product, and a half built one loses items: a player who logs out in the
 * wrong world with the wrong inventory loaded has lost what they were carrying, and nothing gives it back.
 * Doing nothing to an inventory is a server where a creative world hands out blocks, which every operator
 * already knows how to answer. Doing half of it is a support thread.
 *
 * <p>What happens on the way in and on the way out is a list the operator writes, like every other
 * interaction in this plugin. An empty list means the shipped line in the reader's own language.
 *
 * @param mode which mode this world puts people into, or none at all
 * @param onEntering what fires when somebody is put into it
 * @param onLeaving what fires when somebody walks out of the world and is put back
 */
@NullMarked
public record ForcedGameMode(Mode mode, List<String> onEntering, List<String> onLeaving) {

    /** A world that leaves everybody's mode alone, which is what a world file with no block means. */
    public static final ForcedGameMode NONE = new ForcedGameMode(Mode.NONE, List.of(), List.of());

    public ForcedGameMode {
        Objects.requireNonNull(mode, "mode");
        onEntering = List.copyOf(Objects.requireNonNull(onEntering, "onEntering"));
        onLeaving = List.copyOf(Objects.requireNonNull(onLeaving, "onLeaving"));
    }

    /** Whether this world has an opinion about anybody's mode. */
    public boolean forces() {
        return mode != Mode.NONE;
    }

    /** The four the game has, and the answer for a world that wants none of them. */
    public enum Mode {

        /** Leave everybody as they are. */
        NONE,

        SURVIVAL,
        CREATIVE,
        ADVENTURE,
        SPECTATOR;

        /** The id a file writes, which is the name lowered. */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /**
         * Read what a file wrote, or nothing when it names no mode we know.
         *
         * <p>A blank reads as none, because that is what an operator means by leaving the line empty.
         */
        public static Optional<Mode> parse(String raw) {
            Objects.requireNonNull(raw, "raw");
            String wanted = raw.trim().toUpperCase(Locale.ROOT);
            if (wanted.isEmpty()) {
                return Optional.of(NONE);
            }
            for (Mode mode : values()) {
                if (mode.name().equals(wanted)) {
                    return Optional.of(mode);
                }
            }
            return Optional.empty();
        }
    }
}
