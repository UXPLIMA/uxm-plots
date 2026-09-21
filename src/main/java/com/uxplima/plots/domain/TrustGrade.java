package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.NullMarked;

/**
 * What one member may do on somebody else's plot.
 *
 * <p>The grades are granted one by one and not as a ladder, which is the point. A builder who may place
 * blocks has no reason to be able to open the owner's chests, and a co-owner who manages the member list has
 * no reason to be able to delete the plot. Every product in this market grants one flat "trusted" and then
 * has to explain why a friend emptied a shulker.
 *
 * <p>{@link #SETTINGS} is the widest and it is still not ownership. Abandoning a plot, selling it, entering
 * it in a contest and restoring a snapshot over it stay with the owner, because each one destroys or gives
 * away what everybody else built.
 */
@NullMarked
public enum TrustGrade {

    /** Place and break blocks. */
    BUILD,

    /** Use doors, buttons, levers, item frames, armour stands and vehicles. */
    INTERACT,

    /** Open chests, barrels, hoppers, furnaces and anything else that holds items. */
    CONTAINER,

    /** Change the plot's flags, its decoration, its visit policy and its member list. */
    SETTINGS;

    /** Every grade, which is what the owner holds and what a full grant gives. */
    public static final Set<TrustGrade> ALL = Set.of(values());

    /** What a member is given when a grant names no grade, which is the one most people mean. */
    public static final Set<TrustGrade> DEFAULT = Set.of(BUILD, INTERACT);

    /** The name an operator writes in a file and a player types in a command. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Read a grade back out of what somebody typed, or empty when it is not one. */
    public static Optional<TrustGrade> parse(String text) {
        for (TrustGrade grade : values()) {
            if (grade.key().equalsIgnoreCase(text.trim())) {
                return Optional.of(grade);
            }
        }
        return Optional.empty();
    }
}
