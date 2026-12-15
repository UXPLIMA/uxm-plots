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

@NullMarked
public final class ContestWords {

    public static final List<String> FIELDS =
            List.of("name", "id", "phase", "phase_word", "left", "time_left", "entered", "entries");

    private static final Set<ContestPhase> RUNNING =
            EnumSet.of(ContestPhase.BUILDING, ContestPhase.LOCKED, ContestPhase.JUDGING);

    private final Supplier<List<ContestSpec>> contests;
    private final ContestEntryRepository entries;
    private final Clock clock;
    private final Messages messages;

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
