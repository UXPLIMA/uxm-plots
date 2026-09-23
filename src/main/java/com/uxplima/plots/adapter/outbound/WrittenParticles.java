package com.uxplima.plots.adapter.outbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;

import com.uxplima.uxmlib.particle.ParticleOptions;

/**
 * A particle as an operator writes one in a file: its name, then the data it needs.
 *
 * <p>{@code heart}, {@code dust #ff0000}, {@code block oak_log}. A particle that needs data was drawn with none, and
 * the server refuses that particle outright, so a border written as {@code dust} threw on its first draw. The name
 * may use a dash where the server uses an underscore, as the files always allowed.
 */
public final class WrittenParticles {

    private WrittenParticles() {}

    /** The particle and its data, placed at {@code at}, or empty when the name or the data cannot be read. */
    public static Optional<ParticleOptions> read(String written, Location at) {
        Objects.requireNonNull(written, "written");
        Objects.requireNonNull(at, "at");
        String value = written.strip();
        int space = value.indexOf(' ');
        String name = (space < 0 ? value : value.substring(0, space)).replace('-', '_');
        return ParticleOptions.parse(space < 0 ? name : name + value.substring(space), at);
    }

    /** Whether the name at the front of {@code written} is a particle this server has. */
    public static boolean names(String written) {
        Objects.requireNonNull(written, "written");
        String value = written.strip();
        int space = value.indexOf(' ');
        return ParticleOptions.named((space < 0 ? value : value.substring(0, space)).replace('-', '_'))
                .isPresent();
    }
}
