package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * One switch an owner may throw on their own plot.
 *
 * <p>A flag is not a permission. Trust says who may act; a flag says what may happen at all, whoever is
 * acting. An owner who turns fire spread off is not saying their friends may not light fires, they are
 * saying fire does not spread here.
 *
 * <p>Each one carries the value it has when nobody has said otherwise, and those values are chosen for a
 * creative plot world rather than for a survival one: no player fights, no explosion, no fire spreading, no
 * hostile mob and no hunger. A server that wants a survival plot world writes its own defaults in the world
 * file and changes nothing here.
 *
 * <p>The list is closed on purpose. A flag exists because something in this plugin reads it, so a flag
 * nothing reads would be a switch that does nothing, which is worse than a missing feature: an operator
 * turns it and believes it.
 */
@NullMarked
public enum PlotFlag {

    /** Whether blocks may be broken here at all, whoever is trusted. */
    BREAK(true),

    /** Whether blocks may be placed here at all, whoever is trusted. */
    PLACE(true),

    /** Whether players may fight each other here. */
    PVP(false),

    /** Whether players may hurt animals and mobs here. */
    PVE(true),

    /** Whether an explosion may take blocks out. */
    EXPLOSIONS(false),

    /** Whether fire spreads from block to block. */
    FIRE_SPREAD(false),

    /** Whether a boat or a minecart may be used. */
    VEHICLE_USE(true),

    /** Whether TNT may be placed. */
    TNT_PLACING(true),

    /** Whether water freezes. */
    ICE_FORM(true),

    /** Whether snow settles. */
    SNOW_FORM(true),

    /** Whether dirt turns into grass. */
    GRASS_GROW(true),

    /** Whether crops grow. */
    CROP_GROW(true),

    /** Whether vines spread. */
    VINE_GROW(true),

    /** Whether leaves fall when the tree under them goes. */
    LEAF_DECAY(true),

    /** Whether water flows. */
    WATER_FLOW(true),

    /** Whether lava flows. */
    LAVA_FLOW(true),

    /** Whether redstone runs at all. */
    REDSTONE(true),

    /** Whether a pressure plate fires when somebody stands on it. */
    PRESSURE_PLATE(true),

    /** Whether a door, a gate or a trapdoor may be opened. */
    DOOR(true),

    /** Whether a lever may be pulled. */
    LEVER(true),

    /** Whether a button may be pressed. */
    BUTTONS(true),

    /** Whether items may be dropped. */
    ITEM_DROP(true),

    /** Whether items may be picked up. */
    ITEM_PICKUP(true),

    /** Whether mobs spawn on their own. */
    MOB_SPAWNING(false),

    /** Whether anybody but the owner and the members may come in. */
    ENTRY(true),

    /** Whether a hostile mob may hurt a player here. */
    HOSTILE_DAMAGE(false),

    /** Whether a player grows hungry here. */
    HUNGER(false),

    /** Whether a player takes damage from a fall here. */
    FALL_DAMAGE(false),

    /**
     * Whether anybody may fly here.
     *
     * <p>On, because a plot world is somewhere people build and building from the air is most of how it
     * is done. An owner turning it off is asking visitors to walk their build the way it is meant to be
     * seen, which is the one thing a gallery plot can ask for that a screenshot cannot.
     *
     * <p>Requirement thirteen names it and this plugin had thirty one of its thirty two. It is the only
     * one of them that is not about a block or a mob, so none of the listeners that read the others had a
     * place for it and nobody noticed it was missing.
     */
    FLY(true),

    /** Whether an item frame or a painting may be used. */
    ITEM_FRAME_USE(true),

    /** Whether an armour stand may be dressed. */
    ARMOUR_STAND_USE(true),

    /** Whether a portal may be used. */
    PORTAL_USE(true),

    /**
     * Whether the people standing here have a channel of their own.
     *
     * <p>On by default, because a plot with a dozen people building on it is a plot whose chat everybody
     * else on the server does not want. An owner who is running a shop rather than a build site turns it
     * off and everybody in it talks to the server as usual.
     */
    CHAT(true),

    /**
     * Whether this plot wears the sign the operator wrote.
     *
     * <p>On by default, because the sign is how a visitor knows whose build they are standing in and what
     * anybody thought of it. An owner who wants their entrance clear turns it off, and it is theirs to
     * turn off: a sign nobody asked for floating over somebody's gate is a sign they will ask staff to
     * remove one at a time.
     */
    HOLOGRAM(true);

    private final boolean shippedDefault;

    PlotFlag(boolean shippedDefault) {
        this.shippedDefault = shippedDefault;
    }

    /** The value this flag has when neither the plot nor its world says otherwise. */
    public boolean shippedDefault() {
        return shippedDefault;
    }

    /** The name an operator writes in a file and a player types in a command. */
    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Read a flag back out of what somebody typed, or empty when it is not one. */
    public static Optional<PlotFlag> parse(String text) {
        String wanted = text.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        for (PlotFlag flag : values()) {
            if (flag.key().equals(wanted)) {
                return Optional.of(flag);
            }
        }
        return Optional.empty();
    }
}
