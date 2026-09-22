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
 * @param fresh the ground it hands out, when it hands ground out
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
        @Nullable FreshPlots fresh,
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
        if (mode == EntryMode.FRESH_PLOT && fresh == null) {
            // Refused rather than quietly turned into a showcase. A contest that hands out plots and names
            // none of them is a contest nobody can enter, and the entrant reads a refusal that makes no
            // sense while the operator reads a file that looks right.
            throw new IllegalArgumentException("the contest " + id
                    + " hands out its own plots and says where none of them are, so nobody could enter it");
        }
        if (judging.juryVotes() && !judging.namesAJury()) {
            throw new IllegalArgumentException("the contest " + id
                    + " gives the jury a share of the score and names no jury, so every entry would score"
                    + " short of what it earned");
        }
    }

    /**
     * Whether there is a limit on how many may enter.
     *
     * <p>A contest that hands out ground always has one, whatever the file says: the ground runs out.
     */
    public boolean hasCapacity() {
        return capacity > 0 || fresh != null;
    }

    /**
     * How many entries it takes.
     *
     * <p>The smaller of what the file asked for and what the ground allows. An operator who writes a
     * capacity of fifty over a pool of nine has written fifty and has nine, and the ground is the one that
     * cannot be argued with.
     */
    public int room() {
        if (fresh == null) {
            return capacity;
        }
        return capacity > 0 ? Math.min(capacity, fresh.size()) : fresh.size();
    }

    /** The ground this contest hands out, when it hands any out. */
    public Optional<FreshPlots> ground() {
        return Optional.ofNullable(fresh);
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

    /**
     * When the run holding {@code now} was announced, which is what tells one run of this from another.
     *
     * <p>A contest that repeats is one file read again and again, so its id says which contest and says
     * nothing about which time round. Everything stored about a run is stored with a moment on it, and
     * this is the moment to compare against.
     */
    public Instant runStartedAt(Instant now) {
        return schedule.runStartedAt(now);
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
