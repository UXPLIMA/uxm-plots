package com.uxplima.plots.adapter.inbound;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import net.kyori.adventure.sound.Sound.Source;

import com.uxplima.plots.adapter.outbound.PersonalityCatalogue;
import com.uxplima.plots.adapter.outbound.WrittenParticles;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.personality.Kind;
import com.uxplima.plots.domain.personality.Personality;
import com.uxplima.uxmlib.particle.ParticleOptions;
import com.uxplima.uxmlib.particle.Particles;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

@NullMarked
public final class PlotFeeling {

    private record Sent(PlotId plot, Personality personality, java.time.Instant playedAt, Overrides overrides) {}

    private record Overrides(boolean time, boolean weather, net.kyori.adventure.key.@Nullable Key disc) {

        private Overrides playing(net.kyori.adventure.key.@Nullable Key started) {
            return started == null ? this : new Overrides(time, weather, started);
        }
    }

    private static final double AMBIENCE_SPREAD = 3.0d;

    private static final String CLEAR = "clear";

    private static final String RAIN = "rain";
    private static final String STORM = "storm";

    private final Server server;
    private final Standing standing;
    private final PlotRepository plots;
    private final PersonalityCatalogue catalogue;
    private final Supplier<Integer> ambienceCount;

    private final java.time.Clock clock;

    private final Logger logger;

    private final Map<UUID, Sent> sent = new HashMap<>();

    public PlotFeeling(
            Server server,
            Standing standing,
            PlotRepository plots,
            PersonalityCatalogue catalogue,
            Supplier<Integer> ambienceCount,
            java.time.Clock clock,
            Logger logger) {
        this.server = Objects.requireNonNull(server, "server");
        this.standing = Objects.requireNonNull(standing, "standing");
        this.plots = Objects.requireNonNull(plots, "plots");
        this.catalogue = Objects.requireNonNull(catalogue, "catalogue");
        this.ambienceCount = Objects.requireNonNull(ambienceCount, "ambienceCount");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void tick() {
        for (Player player : server.getOnlinePlayers()) {
            UUID who = player.getUniqueId();
            Personality wanted = personalityAt(standing.at(who).orElse(null));
            PlotId where = standing.at(who).orElse(null);
            Sent already = sent.get(who);
            if (already != null
                    && Objects.equals(already.plot(), where)
                    && already.personality().equals(wanted)) {
                drawAmbience(player, wanted);
                if (loopIsDue(wanted, already.playedAt())) {
                    net.kyori.adventure.key.@Nullable Key started = sendMusic(player, wanted);
                    sent.put(
                            who,
                            new Sent(
                                    already.plot(),
                                    already.personality(),
                                    clock.instant(),
                                    already.overrides().playing(started)));
                }
                continue;
            }
            if (already != null) {
                takeBack(player, already.overrides());
            }
            if (where == null || !wanted.sendsAnything()) {
                sent.remove(who);
                continue;
            }
            sent.put(who, new Sent(where, wanted, clock.instant(), send(player, wanted)));
        }
        sent.keySet().removeIf(who -> server.getPlayer(who) == null);
    }

    public void stop() {
        for (Map.Entry<UUID, Sent> held : Map.copyOf(sent).entrySet()) {
            Player player = server.getPlayer(held.getKey());
            if (player != null) {
                takeBack(player, held.getValue().overrides());
            }
        }
        sent.clear();
    }

    public int feeling() {
        return sent.size();
    }

    private Personality personalityAt(@Nullable PlotId plot) {
        return plot == null
                ? Personality.PLAIN
                : plots.find(plot)
                        .map(com.uxplima.plots.domain.Plot::personality)
                        .orElse(Personality.PLAIN);
    }

    private Overrides send(Player player, Personality personality) {
        Optional<Long> hour = entryValue(personality, Kind.TIME).flatMap(this::ticksOf);
        hour.ifPresent(at -> player.setPlayerTime(at, false));
        Optional<org.bukkit.WeatherType> sky =
                entryValue(personality, Kind.WEATHER).flatMap(this::skyOf);
        sky.ifPresent(player::setPlayerWeather);
        net.kyori.adventure.key.@Nullable Key disc = sendMusic(player, personality);
        drawAmbience(player, personality);
        return new Overrides(hour.isPresent(), sky.isPresent(), disc);
    }

    private net.kyori.adventure.key.@Nullable Key sendMusic(Player player, Personality personality) {
        Optional<net.kyori.adventure.key.Key> disc =
                entryValue(personality, Kind.MUSIC).flatMap(PlotFeeling::keyOf);
        disc.ifPresent(key -> player.playSound(net.kyori.adventure.sound.Sound.sound(key, Source.RECORD, 1.0f, 1.0f)));
        return disc.orElse(null);
    }

    private boolean loopIsDue(Personality personality, java.time.Instant playedAt) {
        return entry(personality, Kind.MUSIC)
                .map(music -> music.dueAgain(playedAt, clock.instant()))
                .orElse(false);
    }

    private void takeBack(Player player, Overrides overrides) {
        if (overrides.time()) {
            player.resetPlayerTime();
        }
        if (overrides.weather()) {
            player.resetPlayerWeather();
        }
        net.kyori.adventure.key.@Nullable Key disc = overrides.disc();
        if (disc != null) {
            player.stopSound(net.kyori.adventure.sound.SoundStop.named(disc));
        }
    }

    private void drawAmbience(Player player, Personality personality) {
        org.bukkit.Location around = player.getLocation();
        if (around == null) {
            return;
        }
        entryValue(personality, Kind.AMBIENCE)
                .flatMap(written -> particleOf(written, around))
                .ifPresent(particle -> Particles.spawn(
                        player,
                        around,
                        particle,
                        ambienceCount.get(),
                        AMBIENCE_SPREAD,
                        AMBIENCE_SPREAD,
                        AMBIENCE_SPREAD,
                        1.0d));
    }

    private Optional<String> entryValue(Personality personality, Kind kind) {
        return entry(personality, kind).map(PersonalityCatalogue.Entry::value);
    }

    private Optional<PersonalityCatalogue.Entry> entry(Personality personality, Kind kind) {
        return personality.of(kind).flatMap(id -> catalogue.find(kind, id));
    }

    private Optional<Long> ticksOf(String written) {
        try {
            return Optional.of(Long.parseLong(written.trim()));
        } catch (NumberFormatException notATime) {
            logger.warn("event=personality_time_unreadable value={}", written);
            return Optional.empty();
        }
    }

    private Optional<org.bukkit.WeatherType> skyOf(String written) {
        return switch (written.trim().toLowerCase(Locale.ROOT)) {
            case CLEAR -> Optional.of(org.bukkit.WeatherType.CLEAR);
            case RAIN, STORM -> Optional.of(org.bukkit.WeatherType.DOWNFALL);
            default -> {
                logger.warn("event=personality_weather_unreadable value={}", written);
                yield Optional.empty();
            }
        };
    }

    private static Optional<net.kyori.adventure.key.Key> keyOf(String written) {
        try {
            return Optional.of(net.kyori.adventure.key.Key.key(written.trim().toLowerCase(Locale.ROOT)));
        } catch (net.kyori.adventure.key.InvalidKeyException notAKey) {
            return Optional.empty();
        }
    }

    private Optional<ParticleOptions> particleOf(String written, org.bukkit.Location around) {
        Optional<ParticleOptions> read = WrittenParticles.read(written, around);
        if (read.isEmpty()) {
            logger.warn("event=personality_particle_unreadable value={}", written);
        }
        return read;
    }
}
