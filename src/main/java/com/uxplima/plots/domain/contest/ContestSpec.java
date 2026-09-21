package com.uxplima.plots.domain.contest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.Nullable;

/**
 * One contest, as the file writes it.
 *
 * <p>The file is the contest. There is no half of it in the code and no half of it in a database: an
 * operator reads one file and knows what will happen, and the in game editor writes that same file. A
 * plugin whose contests are half in a table is a plugin where the thing an operator sees and the thing
 * that runs are two different objects.
 *
 * <p>Everything about who won lives elsewhere. This is what was asked for; the entries, the votes and the
 * result are what happened.
 *
 * @param id the file's own name, which is how everything else refers to it
 * @param name what a player reads
 * @param theme what they are building
 * @param description the longer words
 * @param hideThemeUntilBuilding whether the theme is kept back until building opens
 * @param hideBuilderUntilResult whether an entry is judged without its builder's name on it
 * @param mode what an entrant enters with
 * @param entryFee what it costs to enter, or nothing when it is free
 * @param capacity how many entries it takes, or zero for no limit
 * @param schedule when it does each of its five things
 * @param judging how it decides
 */
public record ContestSpec(
        String id,
        String name,
        String theme,
        String description,
        boolean hideThemeUntilBuilding,
        boolean hideBuilderUntilResult,
        EntryMode mode,
        @Nullable Money entryFee,
        int capacity,
        ContestSchedule schedule,
        Judging judging) {

    public ContestSpec {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(theme, "theme");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(schedule, "schedule");
        Objects.requireNonNull(judging, "judging");
        if (!looksLikeAnId(id)) {
            throw new IllegalArgumentException("not a contest id: " + id);
        }
        if (name.isBlank()) {
            throw new IllegalArgumentException("the contest " + id + " has no name a player could read");
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("a contest cannot hold " + capacity + " entries");
        }
        if (judging.juryVotes() && !judging.namesAJury()) {
            throw new IllegalArgumentException("the contest " + id
                    + " gives the jury a share of the score and names no jury, so every entry would score"
                    + " short of what it earned");
        }
    }

    /** Whether there is a limit on how many may enter. */
    public boolean hasCapacity() {
        return capacity > 0;
    }

    /** What it costs to enter, when it costs anything. */
    public Optional<Money> fee() {
        return Optional.ofNullable(entryFee);
    }

    /**
     * The theme, when it may be read at {@code now}.
     *
     * <p>A hidden theme is the difference between a contest people prepare for and one people turn up to.
     * It is empty rather than a placeholder, so whatever draws it decides what to say instead, in the
     * reader's own language.
     */
    public String themeAt(Instant now) {
        Objects.requireNonNull(now, "now");
        if (!hideThemeUntilBuilding) {
            return theme;
        }
        return schedule.phaseAt(now) == ContestPhase.ANNOUNCED ? "" : theme;
    }

    /** Whether the builder behind an entry may be named at {@code now}. */
    public boolean namesTheBuilderAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return !hideBuilderUntilResult || schedule.phaseAt(now) == ContestPhase.CLOSED;
    }

    /** Which phase it is in. */
    public ContestPhase phaseAt(Instant now) {
        return schedule.phaseAt(now);
    }

    /** A fee in a currency, read from what a file wrote. */
    public static Optional<Money> feeOf(String currency, double amount) {
        Objects.requireNonNull(currency, "currency");
        if (amount <= 0.0d) {
            return Optional.empty();
        }
        return CurrencyId.parse(currency).map(id -> new Money(id, BigDecimal.valueOf(amount)));
    }

    private static boolean looksLikeAnId(String candidate) {
        if (candidate.isEmpty() || candidate.length() > 64) {
            return false;
        }
        String lowered = candidate.toLowerCase(Locale.ROOT);
        if (!lowered.equals(candidate)) {
            return false;
        }
        for (int index = 0; index < candidate.length(); index++) {
            char character = candidate.charAt(index);
            boolean allowed = (character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || character == '-';
            if (!allowed) {
                return false;
            }
        }
        return candidate.charAt(0) != '-' && candidate.charAt(candidate.length() - 1) != '-';
    }
}
