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

/**
 * Making a plot sound and look like whatever its owner chose, for the people standing in it.
 *
 * <p><b>Nothing here touches the world.</b> Not the time, not the weather, not a block. Every one of the
 * four is sent to a player, so a plot with a thunderstorm on it is a thunderstorm for whoever is standing
 * in it and dry sunshine one square away. A plot that changed the world's weather would be a plot that
 * rained on the farm next door, and there is no undoing that once two plots disagree.
 *
 * <p>What each player is currently being sent is held in memory and worked out from where they are, which
 * this asks the presence tracker rather than the server. Walking off a plot puts everything back: the hour
 * goes, the sky goes, the music stops. Logging out puts it back too, because a player's time and weather
 * overrides are the server's and they do not survive the session anyway.
 *
 * <p>A name the catalogue no longer holds is nothing at all. The operator took the entry off the list, and
 * the plot quietly stops playing it rather than the plugin complaining once a second for ever.
 */
@NullMarked
public final class PlotFeeling {

    /**
     * What somebody is currently being sent, so nothing is sent twice and everything is taken back once.
     *
     * @param playedAt when the music was last sent, which is what a loop counts from
     * @param overrides what actually reached the player, which is what leaving takes back
     */
    private record Sent(PlotId plot, Personality personality, java.time.Instant playedAt, Overrides overrides) {}

    /**
     * What this plugin put on one player, remembered as it was sent.
     *
     * <p>Taking it back used to work the list out again from the catalogue. An operator who took an hour off
     * the list while somebody stood in a plot set to it left that player at that hour everywhere they went
     * for the rest of the session: the catalogue no longer knew there was an hour to take back. What was
     * sent is what goes back, whatever the catalogue says by then.
     *
     * @param disc the sound that was started, which is the one that has to be stopped even when the
     *     catalogue now names another
     */
    private record Overrides(boolean time, boolean weather, net.kyori.adventure.key.@Nullable Key disc) {

        private Overrides playing(net.kyori.adventure.key.@Nullable Key started) {
            return started == null ? this : new Overrides(time, weather, started);
        }
    }

    /** How far out from a player the ambience is drawn, which is far enough to be around them. */
    private static final double AMBIENCE_SPREAD = 3.0d;

    /** The three skies a plot may have. Anything else in a file is not a sky. */
    private static final String CLEAR = "clear";

    private static final String RAIN = "rain";
    private static final String STORM = "storm";

    private final Server server;
    private final Standing standing;
    private final PlotRepository plots;
    private final PersonalityCatalogue catalogue;
    private final Supplier<Integer> ambienceCount;

    /** Handed in, so a loop is proved by moving a clock rather than by waiting for one. */
    private final java.time.Clock clock;

    private final Logger logger;

    /** Who is being sent what. Lost on a restart, which is right: none of it outlives a session anyway. */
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

    /**
     * Bring everybody's hour, sky, music and air into line with where they are standing.
     *
     * <p>Runs on the global region, because it reads the roster and sends to players. Cheap: one map read
     * per player online, and nothing at all for the ones standing where they were.
     */
    public void tick() {
        for (Player player : server.getOnlinePlayers()) {
            UUID who = player.getUniqueId();
            Personality wanted = personalityAt(standing.at(who).orElse(null));
            PlotId where = standing.at(who).orElse(null);
            Sent already = sent.get(who);
            if (already != null
                    && Objects.equals(already.plot(), where)
                    && already.personality().equals(wanted)) {
                // Standing where they were, and the owner has changed nothing. The ambience is still drawn,
                // because particles do not last, and a sound loop is sent again when its length has run
                // out. A disc is not: it plays for minutes and sending it again would start it over.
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
        // Anybody who has gone. Their overrides went with their session, so there is nothing to take back
        // and this is only stopping the map from growing with everybody who has ever logged in.
        sent.keySet().removeIf(who -> server.getPlayer(who) == null);
    }

    /** Put everything back for everybody, which shutting down does. */
    public void stop() {
        for (Map.Entry<UUID, Sent> held : Map.copyOf(sent).entrySet()) {
            Player player = server.getPlayer(held.getKey());
            if (player != null) {
                takeBack(player, held.getValue().overrides());
            }
        }
        sent.clear();
    }

    /** How many people are being sent something, which the doctor reports. */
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

    /** Send what this plot is, and say what reached the player, which is what leaving takes back. */
    private Overrides send(Player player, Personality personality) {
        Optional<Long> hour = entryValue(personality, Kind.TIME).flatMap(this::ticksOf);
        // The false is the whole point: the player's own hour, not the world's, and it does not move with the
        // world's. A plot set to noon is noon here all night.
        hour.ifPresent(at -> player.setPlayerTime(at, false));
        Optional<org.bukkit.WeatherType> sky =
                entryValue(personality, Kind.WEATHER).flatMap(this::skyOf);
        sky.ifPresent(player::setPlayerWeather);
        net.kyori.adventure.key.@Nullable Key disc = sendMusic(player, personality);
        drawAmbience(player, personality);
        return new Overrides(hour.isPresent(), sky.isPresent(), disc);
    }

    /**
     * Play whatever this plot sounds like, to this one player.
     *
     * <p>Sent as a record rather than as a generic sound, so a player who has turned the music slider down
     * has turned this down with it. A plot's disc is music and should answer to the music slider.
     *
     * <p>Its own method because two things send it now: arriving, and a loop coming round again.
     */
    private net.kyori.adventure.key.@Nullable Key sendMusic(Player player, Personality personality) {
        Optional<net.kyori.adventure.key.Key> disc =
                entryValue(personality, Kind.MUSIC).flatMap(PlotFeeling::keyOf);
        disc.ifPresent(key -> player.playSound(net.kyori.adventure.sound.Sound.sound(key, Source.RECORD, 1.0f, 1.0f)));
        return disc.orElse(null);
    }

    /**
     * Whether this plot's sound is one that needs sending again, and whether its length has run out.
     *
     * <p><b>A disc is not looped.</b> It runs for minutes; sending it again every few seconds would be a
     * plot where the first note plays over and over and the tune never arrives. Only an entry the operator
     * gave a length to comes round again, and the length is how long the sound is.
     */
    private boolean loopIsDue(Personality personality, java.time.Instant playedAt) {
        return entry(personality, Kind.MUSIC)
                .map(music -> music.dueAgain(playedAt, clock.instant()))
                .orElse(false);
    }

    /** Take back what was sent, and only that: an hour another plugin set is not this plugin's to reset. */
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
        // Speed 1, which is what the overload without one always drew with, so an ambience looks as it did.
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

    /** What the catalogue says this plot's choice means, or nothing when it no longer offers it. */
    private Optional<String> entryValue(Personality personality, Kind kind) {
        return entry(personality, kind).map(PersonalityCatalogue.Entry::value);
    }

    /** The whole entry, which the loop needs because a length is not a value. */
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

    /** A sound name as the file writes it, or nothing when it is not a name at all. */
    private static Optional<net.kyori.adventure.key.Key> keyOf(String written) {
        try {
            return Optional.of(net.kyori.adventure.key.Key.key(written.trim().toLowerCase(Locale.ROOT)));
        } catch (net.kyori.adventure.key.InvalidKeyException notAKey) {
            return Optional.empty();
        }
    }

    /** The ambience's particle and the data it needs, as the catalogue writes it, such as dust #ff0000. */
    private Optional<ParticleOptions> particleOf(String written, org.bukkit.Location around) {
        Optional<ParticleOptions> read = WrittenParticles.read(written, around);
        if (read.isEmpty()) {
            logger.warn("event=personality_particle_unreadable value={}", written);
        }
        return read;
    }
}
