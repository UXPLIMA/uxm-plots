package com.uxplima.plots.adapter.outbound;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import com.uxplima.plots.domain.notice.Announcement;
import com.uxplima.uxmlib.discord.DiscordWebhook;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Telling a Discord channel that something happened.
 *
 * <p>One address and one line per event, each switchable, which is requirement eighty two. A server with
 * one webhook for everything is a server whose staff channel fills with plot claims until nobody reads it.
 *
 * <p><b>A webhook address is a credential and it is never written anywhere but the file it came from.</b>
 * Anybody holding one can post into that channel as the server, for ever, and there is no way to tell
 * where a leak came from afterwards. So it is never in a log line, never in an error, never in a message a
 * player can see. The library's own constructor puts a malformed URL into its exception message, which is
 * exactly the shape of leak this has to catch, so the exception is caught here and the file's own name is
 * reported instead.
 *
 * <p><b>Nothing waits for Discord.</b> The send is handed to the async lane and its answer is a console
 * line. A channel that is slow, rate limited or gone must never hold up a claim, a contest or a command:
 * an announcement is the least important thing this plugin does and it is talking to a machine on the
 * other side of the internet.
 */
@NullMarked
public final class Announcements {

    /** What the file is called under the plugin's folder. */
    public static final String FILE = "discord.conf";

    /** One event's address and line, read once and swapped whole. */
    private record Wired(DiscordWebhook webhook, String line) {}

    private final Path file;
    private final Scheduler scheduler;
    private final Consumer<String> problems;
    private final Logger logger;

    private volatile Map<Announcement, Wired> wired = new EnumMap<>(Announcement.class);

    public Announcements(Path file, Scheduler scheduler, Consumer<String> problems, Logger logger) {
        this.file = Objects.requireNonNull(file, "file");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.problems = Objects.requireNonNull(problems, "problems");
        this.logger = Objects.requireNonNull(logger, "logger");
        load();
    }

    /** Read the file again, replacing every address in one go. */
    public void load() {
        if (!Files.isRegularFile(file)) {
            wired = new EnumMap<>(Announcement.class);
            return;
        }
        try {
            ConfigurationNode root =
                    HoconConfigurationLoader.builder().path(file).build().load();
            Map<Announcement, Wired> read = new EnumMap<>(Announcement.class);
            for (Announcement event : Announcement.values()) {
                Wired one = wire(root.node(event.id()), event);
                if (one != null) {
                    read.put(event, one);
                }
            }
            // Swapped whole. A reader halfway through a half written map would send one event to the
            // address of another, which on a staff channel is a plot claim in front of the moderators.
            wired = read;
        } catch (IOException unreadable) {
            // The file's name and the kind of failure, never the failure's own words. A parse error from
            // a configuration reader quotes the line it could not read, and the line it could not read is
            // the one with the address on it.
            problems.accept(
                    FILE + " could not be read: " + unreadable.getClass().getSimpleName());
        }
    }

    /** How many events have somewhere to go, which the doctor reports. */
    public int wiredUp() {
        return wired.size();
    }

    /**
     * A moment as Discord writes one: {@code <t:1790241375:f>}, which every reader sees in their own time zone and
     * their own language.
     *
     * <p>A contest's dates went out as {@code 2026-09-24T10:20:00Z}, UTC in a format no player reads, in a channel
     * whose readers live in several zones.
     */
    public static String when(java.time.Instant moment) {
        Objects.requireNonNull(moment, "moment");
        return "<t:" + moment.getEpochSecond() + ":f>";
    }

    /**
     * Say something, if this event has an address.
     *
     * <p>The words come from the file with the caller's own written into them. Nothing here is a message
     * key: a Discord channel has one language, and it is whichever one the operator wrote in the file.
     *
     * <p>The future the send hands back is deliberately dropped. Everything that could have gone wrong is
     * reported in the callback attached to it, and there is nothing for a caller to do with the answer:
     * waiting for it is the one thing this must not do.
     */
    @SuppressWarnings("FutureReturnValueIgnored")
    public void say(Announcement event, Map<String, String> words) {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(words, "words");

        Wired one = wired.get(event);
        if (one == null) {
            return;
        }
        String line = one.line();
        for (Map.Entry<String, String> word : words.entrySet()) {
            line = line.replace("<" + word.getKey() + ">", word.getValue());
        }
        String said = line;
        // Handed to the async lane and never waited for. An announcement is the least important thing
        // this plugin does and it is talking to a machine on the other side of the internet.
        scheduler.async(
                () -> one.webhook().sendContent(said).whenComplete((status, failed) -> report(event, status, failed)));
    }

    /**
     * Say how it went, naming the event and never the address.
     *
     * <p>The failure carries the URL in its message on some paths, which is the leak this class exists to
     * not have, so the failure's own text is not printed. An operator with an event name and a status code
     * can fix anything that is wrong; an operator with a leaked address has a channel anybody can post to.
     */
    private void report(Announcement event, @Nullable Integer status, @Nullable Throwable failed) {
        if (failed != null) {
            logger.warn(
                    "event=discord_failed announcement={} reason={}",
                    event.id(),
                    failed.getClass().getSimpleName());
            return;
        }
        if (status != null && status >= 300) {
            logger.warn("event=discord_refused announcement={} status={}", event.id(), status);
        }
    }

    /**
     * One event's address and line, or nothing when it has none.
     *
     * <p>A malformed address is one line in the console naming the event, and never the address. The
     * library's constructor puts the URL into its exception message, which is the leak: a stack trace in a
     * console is a thing operators paste into support threads.
     */
    private @Nullable Wired wire(ConfigurationNode node, Announcement event) {
        String url = node.node("url").getString("");
        String line = node.node("message").getString("");
        if (url.isBlank() || line.isBlank() || !node.node("enabled").getBoolean(true)) {
            return null;
        }
        try {
            return new Wired(new DiscordWebhook(url), line);
        } catch (IllegalArgumentException malformed) {
            problems.accept(FILE + " has an address for " + event.id() + " that is not a web address");
            return null;
        }
    }
}
