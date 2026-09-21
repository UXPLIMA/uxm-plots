package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.NullMarked;

/**
 * Who the owner lets in.
 *
 * <p>This is not the trust list and it is not the ban list. Trust says what somebody may do once they are
 * inside; this says whether they arrive at all. An owner who is halfway through a build wants to stop the
 * gallery sending strangers to it without banning anybody and without untrusting the friend helping.
 *
 * <p>It is separate from being listed. A closed plot still appears in the gallery with its rating and its
 * visits, because hiding a build is a different decision from locking its gate, and a product that ties
 * them together makes an owner choose between privacy and credit.
 */
@NullMarked
public enum VisitPolicy {

    /** Anybody may come. */
    OPEN,

    /** The owner, the members and nobody else. */
    TRUSTED,

    /** The owner alone. */
    CLOSED;

    /** What a plot has until its owner says otherwise. */
    public static final VisitPolicy DEFAULT = OPEN;

    /** Read what somebody typed, or nothing when it names no policy. */
    public static Optional<VisitPolicy> parse(String raw) {
        Objects.requireNonNull(raw, "raw");
        String wanted = raw.trim().toUpperCase(Locale.ROOT);
        for (VisitPolicy policy : values()) {
            if (policy.name().equals(wanted)) {
                return Optional.of(policy);
            }
        }
        return Optional.empty();
    }

    /** The id a file and a command write, which is the name lowered. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Whether {@code player} may arrive at {@code plot}.
     *
     * <p>A ban wins over every policy, including an open one. Staff who hold the bypass are not asked here:
     * that is the caller's question, because the same answer is needed in several places and a permission
     * read does not belong in the domain.
     */
    public boolean admits(Plot plot, UUID player) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(player, "player");
        if (plot.isOwner(player)) {
            return true;
        }
        if (plot.isBanned(player)) {
            return false;
        }
        return switch (this) {
            case OPEN -> true;
            case TRUSTED -> plot.isMember(player);
            case CLOSED -> false;
        };
    }
}
