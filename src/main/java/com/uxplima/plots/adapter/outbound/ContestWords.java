package com.uxplima.plots.adapter.outbound;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import net.kyori.adventure.audience.Audience;

import com.uxplima.plots.application.port.ContestEntryRepository;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * What a scoreboard may say about a contest: {@code %uxmplots_contest_<field>%} for the one running, and
 * {@code %uxmplots_contest_<id>_<field>%} for a contest by name.
 *
 * <p>The brief's list of placeholders names the running contest, its phase, the time left in it, whether the
 * player has entered and how many entries it holds, and the plugin answered none of them. A server that runs
 * a contest for a week wants it on every scoreboard, and the boss bar is the only place it was said.
 *
 * <p>The running contest is the one building, locked or being judged, and of several the first by id, so the
 * answer does not change from one read to the next while nothing changed. Everything is read from memory: a
 * scoreboard asks several times a second per player from whatever thread it is on.
 */
@NullMarked
public final class ContestWords {

    /** Every field a contest placeholder may ask for, which is also what the table of placeholders documents. */
    public static final List<String> FIELDS =
            List.of("name", "id", "phase", "phase_word", "left", "time_left", "entered", "entries");

    /** The phases a contest is running in: after it has been announced and before it has closed. */
    private static final Set<ContestPhase> RUNNING =
            EnumSet.of(ContestPhase.BUILDING, ContestPhase.LOCKED, ContestPhase.JUDGING);

    private final Supplier<List<ContestSpec>> contests;
    private final ContestEntryRepository entries;
    private final Clock clock;
    private final Messages messages;

    /** Who is reading, so a word is in their language: the player when they are here, the default when not. */
    private final Function<UUID, Audience> readers;

    public ContestWords(
            Supplier<List<ContestSpec>> contests,
            ContestEntryRepository entries,
            Clock clock,
            Messages messages,
            Function<UUID, Audience> readers) {
        this.contests = Objects.requireNonNull(contests, "contests");
        this.entries = Objects.requireNonNull(entries, "entries");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.readers = Objects.requireNonNull(readers, "readers");
    }

    /**
     * The answer to {@code contest_...} for this player, or null when it names no field this knows.
     *
     * <p>Empty rather than null when the field is known and there is no contest to answer it, so a scoreboard
     * line about a contest reads blank between contests instead of showing its own spelling.
     *
     * <p>A field may itself hold an underscore, {@code phase_word}, so the field is the longest one the asked
     * name ends in rather than whatever follows its last underscore.
     *
     * @param asked what came after {@code contest_}: a field, or an id and a field joined by an underscore
     */
    public @Nullable String answer(UUID player, String asked) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(asked, "asked");
        Optional<String> named = FIELDS.stream()
                .filter(one -> asked.equals(one) || asked.endsWith("_" + one))
                .max(Comparator.comparingInt(String::length));
        if (named.isEmpty()) {
            return null;
        }
        String field = named.get();
        Instant now = clock.instant();
        Optional<ContestSpec> contest = asked.equals(field)
                ? running(now)
                : contests.get().stream()
                        .filter(one -> one.id().equals(asked.substring(0, asked.length() - field.length() - 1)))
                        .findFirst();
        return contest.map(one -> field(one, field, player, now)).orElse("");
    }

    private String field(ContestSpec contest, String field, UUID player, Instant now) {
        return switch (field) {
            case "name" -> contest.name();
            case "id" -> contest.id();
            case "phase" -> contest.phaseAt(now).id();
            case "phase_word" -> PhaseWords.of(contest.phaseAt(now), messages, readers.apply(player));
            case "time_left" ->
                ReadableLengths.of(contest.schedule().phaseLeftAt(now), messages, readers.apply(player));
            case "left" ->
                String.valueOf(Math.max(0L, contest.schedule().phaseLeftAt(now).toMinutes()));
            case "entered" ->
                String.valueOf(entries.entryOf(contest.id(), player).isPresent());
            case "entries" -> String.valueOf(entries.of(contest.id()).size());
            default -> "";
        };
    }

    private Optional<ContestSpec> running(Instant now) {
        return contests.get().stream()
                .filter(contest -> RUNNING.contains(contest.phaseAt(now)))
                .min(Comparator.comparing(ContestSpec::id));
    }
}
