package com.uxplima.plots.adapter.inbound;

import java.util.Objects;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * What a flag is called where somebody reads it rather than types it.
 *
 * <p>A flag's key is what a world file writes and a command takes, and it stays English because it is typed. The
 * flags window and the line a visitor reads when a flag stops them used to show that key too, so a Turkish visitor
 * was told "item-frame-use" was off. Each flag has a name of its own under {@code plot.flag-name.} in every
 * language file, each a key carrying its English name, so a file that leaves one out reads the English one.
 */
@NullMarked
public final class FlagNames {

    private FlagNames() {}

    /** A flag's name in the reader's language, as plain text. */
    public static String of(Messages messages, Audience reader, PlotFlag flag) {
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Objects.requireNonNull(flag, "flag");
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, keyOf(flag)));
    }

    /** What a flag does, in the reader's language, as plain text: the line under its name in the flags window. */
    public static String description(Messages messages, Audience reader, PlotFlag flag) {
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(reader, "reader");
        Objects.requireNonNull(flag, "flag");
        return PlainTextComponentSerializer.plainText().serialize(messages.render(reader, descriptionKeyOf(flag)));
    }

    /** The key a flag's name is under. A switch over every flag, so a new flag does not compile without one. */
    private static Keys keyOf(PlotFlag flag) {
        return switch (flag) {
            case BREAK -> Keys.PLOT_FLAG_NAME_BREAK;
            case PLACE -> Keys.PLOT_FLAG_NAME_PLACE;
            case PVP -> Keys.PLOT_FLAG_NAME_PVP;
            case PVE -> Keys.PLOT_FLAG_NAME_PVE;
            case EXPLOSIONS -> Keys.PLOT_FLAG_NAME_EXPLOSIONS;
            case FIRE_SPREAD -> Keys.PLOT_FLAG_NAME_FIRE_SPREAD;
            case VEHICLE_USE -> Keys.PLOT_FLAG_NAME_VEHICLE_USE;
            case TNT_PLACING -> Keys.PLOT_FLAG_NAME_TNT_PLACING;
            case ICE_FORM -> Keys.PLOT_FLAG_NAME_ICE_FORM;
            case SNOW_FORM -> Keys.PLOT_FLAG_NAME_SNOW_FORM;
            case GRASS_GROW -> Keys.PLOT_FLAG_NAME_GRASS_GROW;
            case CROP_GROW -> Keys.PLOT_FLAG_NAME_CROP_GROW;
            case VINE_GROW -> Keys.PLOT_FLAG_NAME_VINE_GROW;
            case LEAF_DECAY -> Keys.PLOT_FLAG_NAME_LEAF_DECAY;
            case WATER_FLOW -> Keys.PLOT_FLAG_NAME_WATER_FLOW;
            case LAVA_FLOW -> Keys.PLOT_FLAG_NAME_LAVA_FLOW;
            case REDSTONE -> Keys.PLOT_FLAG_NAME_REDSTONE;
            case PRESSURE_PLATE -> Keys.PLOT_FLAG_NAME_PRESSURE_PLATE;
            case DOOR -> Keys.PLOT_FLAG_NAME_DOOR;
            case LEVER -> Keys.PLOT_FLAG_NAME_LEVER;
            case BUTTONS -> Keys.PLOT_FLAG_NAME_BUTTONS;
            case ITEM_DROP -> Keys.PLOT_FLAG_NAME_ITEM_DROP;
            case ITEM_PICKUP -> Keys.PLOT_FLAG_NAME_ITEM_PICKUP;
            case MOB_SPAWNING -> Keys.PLOT_FLAG_NAME_MOB_SPAWNING;
            case ENTRY -> Keys.PLOT_FLAG_NAME_ENTRY;
            case HOSTILE_DAMAGE -> Keys.PLOT_FLAG_NAME_HOSTILE_DAMAGE;
            case HUNGER -> Keys.PLOT_FLAG_NAME_HUNGER;
            case FALL_DAMAGE -> Keys.PLOT_FLAG_NAME_FALL_DAMAGE;
            case FLY -> Keys.PLOT_FLAG_NAME_FLY;
            case ITEM_FRAME_USE -> Keys.PLOT_FLAG_NAME_ITEM_FRAME_USE;
            case ARMOUR_STAND_USE -> Keys.PLOT_FLAG_NAME_ARMOUR_STAND_USE;
            case PORTAL_USE -> Keys.PLOT_FLAG_NAME_PORTAL_USE;
            case CHAT -> Keys.PLOT_FLAG_NAME_CHAT;
            case HOLOGRAM -> Keys.PLOT_FLAG_NAME_HOLOGRAM;
        };
    }

    /** The key a flag's description is under, a switch for the same reason. */
    private static Keys descriptionKeyOf(PlotFlag flag) {
        return switch (flag) {
            case BREAK -> Keys.PLOT_FLAG_DESCRIPTION_BREAK;
            case PLACE -> Keys.PLOT_FLAG_DESCRIPTION_PLACE;
            case PVP -> Keys.PLOT_FLAG_DESCRIPTION_PVP;
            case PVE -> Keys.PLOT_FLAG_DESCRIPTION_PVE;
            case EXPLOSIONS -> Keys.PLOT_FLAG_DESCRIPTION_EXPLOSIONS;
            case FIRE_SPREAD -> Keys.PLOT_FLAG_DESCRIPTION_FIRE_SPREAD;
            case VEHICLE_USE -> Keys.PLOT_FLAG_DESCRIPTION_VEHICLE_USE;
            case TNT_PLACING -> Keys.PLOT_FLAG_DESCRIPTION_TNT_PLACING;
            case ICE_FORM -> Keys.PLOT_FLAG_DESCRIPTION_ICE_FORM;
            case SNOW_FORM -> Keys.PLOT_FLAG_DESCRIPTION_SNOW_FORM;
            case GRASS_GROW -> Keys.PLOT_FLAG_DESCRIPTION_GRASS_GROW;
            case CROP_GROW -> Keys.PLOT_FLAG_DESCRIPTION_CROP_GROW;
            case VINE_GROW -> Keys.PLOT_FLAG_DESCRIPTION_VINE_GROW;
            case LEAF_DECAY -> Keys.PLOT_FLAG_DESCRIPTION_LEAF_DECAY;
            case WATER_FLOW -> Keys.PLOT_FLAG_DESCRIPTION_WATER_FLOW;
            case LAVA_FLOW -> Keys.PLOT_FLAG_DESCRIPTION_LAVA_FLOW;
            case REDSTONE -> Keys.PLOT_FLAG_DESCRIPTION_REDSTONE;
            case PRESSURE_PLATE -> Keys.PLOT_FLAG_DESCRIPTION_PRESSURE_PLATE;
            case DOOR -> Keys.PLOT_FLAG_DESCRIPTION_DOOR;
            case LEVER -> Keys.PLOT_FLAG_DESCRIPTION_LEVER;
            case BUTTONS -> Keys.PLOT_FLAG_DESCRIPTION_BUTTONS;
            case ITEM_DROP -> Keys.PLOT_FLAG_DESCRIPTION_ITEM_DROP;
            case ITEM_PICKUP -> Keys.PLOT_FLAG_DESCRIPTION_ITEM_PICKUP;
            case MOB_SPAWNING -> Keys.PLOT_FLAG_DESCRIPTION_MOB_SPAWNING;
            case ENTRY -> Keys.PLOT_FLAG_DESCRIPTION_ENTRY;
            case HOSTILE_DAMAGE -> Keys.PLOT_FLAG_DESCRIPTION_HOSTILE_DAMAGE;
            case HUNGER -> Keys.PLOT_FLAG_DESCRIPTION_HUNGER;
            case FALL_DAMAGE -> Keys.PLOT_FLAG_DESCRIPTION_FALL_DAMAGE;
            case FLY -> Keys.PLOT_FLAG_DESCRIPTION_FLY;
            case ITEM_FRAME_USE -> Keys.PLOT_FLAG_DESCRIPTION_ITEM_FRAME_USE;
            case ARMOUR_STAND_USE -> Keys.PLOT_FLAG_DESCRIPTION_ARMOUR_STAND_USE;
            case PORTAL_USE -> Keys.PLOT_FLAG_DESCRIPTION_PORTAL_USE;
            case CHAT -> Keys.PLOT_FLAG_DESCRIPTION_CHAT;
            case HOLOGRAM -> Keys.PLOT_FLAG_DESCRIPTION_HOLOGRAM;
        };
    }
}
