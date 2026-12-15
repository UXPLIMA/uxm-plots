package com.uxplima.plots.adapter.outbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.Location;

import com.uxplima.uxmlib.particle.ParticleOptions;

public final class WrittenParticles {

    private WrittenParticles() {}

    public static Optional<ParticleOptions> read(String written, Location at) {
        Objects.requireNonNull(written, "written");
        Objects.requireNonNull(at, "at");
        String value = written.strip();
        int space = value.indexOf(' ');
        String name = (space < 0 ? value : value.substring(0, space)).replace('-', '_');
        return ParticleOptions.parse(space < 0 ? name : name + value.substring(space), at);
    }

    public static boolean names(String written) {
        Objects.requireNonNull(written, "written");
        String value = written.strip();
        int space = value.indexOf(' ');
        return ParticleOptions.named((space < 0 ? value : value.substring(0, space)).replace('-', '_'))
                .isPresent();
    }
}
