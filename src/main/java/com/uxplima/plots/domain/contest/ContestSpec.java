package com.uxplima.plots.domain.contest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.Nullable;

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
            throw new IllegalArgumentException("the contest " + id
                    + " hands out its own plots and says where none of them are, so nobody could enter it");
        }
        if (judging.juryVotes() && !judging.namesAJury()) {
            throw new IllegalArgumentException("the contest " + id
                    + " gives the jury a share of the score and names no jury, so every entry would score"
                    + " short of what it earned");
        }
    }

    public boolean hasCapacity() {
        return capacity > 0 || fresh != null;
    }

    public int room() {
        if (fresh == null) {
            return capacity;
        }
        return capacity > 0 ? Math.min(capacity, fresh.size()) : fresh.size();
    }

    public Optional<FreshPlots> ground() {
        return Optional.ofNullable(fresh);
    }

    public Optional<Money> fee() {
        return Optional.ofNullable(entryFee);
    }

    public String themeAt(Instant now) {
        Objects.requireNonNull(now, "now");
        if (!hideThemeUntilBuilding) {
            return theme;
        }
        return schedule.phaseAt(now) == ContestPhase.ANNOUNCED ? "" : theme;
    }

    public boolean namesTheBuilderAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return !hideBuilderUntilResult || schedule.phaseAt(now) == ContestPhase.CLOSED;
    }

    public Instant runStartedAt(Instant now) {
        return schedule.runStartedAt(now);
    }

    public ContestPhase phaseAt(Instant now) {
        return schedule.phaseAt(now);
    }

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
