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

@NullMarked
public final class Announcements {

    public static final String FILE = "discord.conf";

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
            wired = read;
        } catch (IOException unreadable) {
            problems.accept(
                    FILE + " could not be read: " + unreadable.getClass().getSimpleName());
        }
    }

    public int wiredUp() {
        return wired.size();
    }

    public static String when(java.time.Instant moment) {
        Objects.requireNonNull(moment, "moment");
        return "<t:" + moment.getEpochSecond() + ":f>";
    }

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
        scheduler.async(
                () -> one.webhook().sendContent(said).whenComplete((status, failed) -> report(event, status, failed)));
    }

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
