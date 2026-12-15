package com.uxplima.plots.domain;

import java.util.Locale;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum PlotFlag {
    BREAK(true),

    PLACE(true),

    PVP(false),

    PVE(true),

    EXPLOSIONS(false),

    FIRE_SPREAD(false),

    VEHICLE_USE(true),

    TNT_PLACING(true),

    ICE_FORM(true),

    SNOW_FORM(true),

    GRASS_GROW(true),

    CROP_GROW(true),

    VINE_GROW(true),

    LEAF_DECAY(true),

    WATER_FLOW(true),

    LAVA_FLOW(true),

    REDSTONE(true),

    PRESSURE_PLATE(true),

    DOOR(true),

    LEVER(true),

    BUTTONS(true),

    ITEM_DROP(true),

    ITEM_PICKUP(true),

    MOB_SPAWNING(false),

    ENTRY(true),

    HOSTILE_DAMAGE(false),

    HUNGER(false),

    FALL_DAMAGE(false),

    FLY(true),

    ITEM_FRAME_USE(true),

    ARMOUR_STAND_USE(true),

    PORTAL_USE(true),

    CHAT(true),

    HOLOGRAM(true);

    private final boolean shippedDefault;

    PlotFlag(boolean shippedDefault) {
        this.shippedDefault = shippedDefault;
    }

    public boolean shippedDefault() {
        return shippedDefault;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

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
