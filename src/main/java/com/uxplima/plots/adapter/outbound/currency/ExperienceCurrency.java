package com.uxplima.plots.adapter.outbound.currency;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.Nullable;

/**
 * Money that is experience.
 *
 * <p>Counted in whole points, not in levels. A level is not a fixed amount: the seventh costs more than the
 * second, so a price of "three levels" costs a new player one afternoon and an old one nothing. Points are
 * the same size all the way up, which is the only way a price means one thing to everybody.
 *
 * <p>Like an item, it lives in the player: online only, on their own thread, and never paid to somebody who
 * is away. All three are told rather than worked around.
 */
public final class ExperienceCurrency implements Currency {

    private final CurrencyId id;
    private final Server server;

    public ExperienceCurrency(CurrencyId id, Server server) {
        this.id = Objects.requireNonNull(id, "id");
        this.server = Objects.requireNonNull(server, "server");
    }

    @Override
    public CurrencyId id() {
        return id;
    }

    @Override
    public boolean isReady() {
        return true;
    }

    @Override
    public boolean paysOffline() {
        return false;
    }

    @Override
    public boolean isWhole() {
        return true;
    }

    @Override
    public Money balanceOf(UUID player) {
        Objects.requireNonNull(player, "player");
        @Nullable Player online = server.getPlayer(player);
        return online == null ? Money.zero(id) : new Money(id, BigDecimal.valueOf(points(online)));
    }

    @Override
    public boolean take(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        @Nullable Player online = server.getPlayer(player);
        if (online == null || !amount.isWhole() || points(online) < amount.toWhole()) {
            return false;
        }
        setPoints(online, points(online) - amount.toWhole());
        return true;
    }

    @Override
    public boolean give(UUID player, Money amount) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(amount, "amount");
        @Nullable Player online = server.getPlayer(player);
        if (online == null || !amount.isWhole()) {
            return false;
        }
        online.giveExp(amount.toWhole());
        return true;
    }

    /**
     * How many points a player holds altogether.
     *
     * <p>Paper has no method for this: it offers the level and the fraction of the way to the next one, so
     * the total is worked out from the curve. The three ranges below are Mojang's own and they have not
     * changed since the levels were rebalanced.
     */
    private static int points(Player player) {
        int level = player.getLevel();
        int whole;
        if (level <= 16) {
            whole = level * level + 6 * level;
        } else if (level <= 31) {
            whole = (int) (2.5 * level * level - 40.5 * level + 360);
        } else {
            whole = (int) (4.5 * level * level - 162.5 * level + 2220);
        }
        return whole + Math.round(player.getExp() * player.getExpToLevel());
    }

    /**
     * Put a player at exactly this many points.
     *
     * <p>Wiped and given back rather than subtracted. Paper's own subtraction goes through the same curve in
     * reverse and is wrong at the boundaries, which is how a player ends a purchase with a level more than
     * they started.
     */
    private static void setPoints(Player player, int points) {
        player.setLevel(0);
        player.setExp(0.0f);
        player.setTotalExperience(0);
        player.giveExp(points);
    }
}
