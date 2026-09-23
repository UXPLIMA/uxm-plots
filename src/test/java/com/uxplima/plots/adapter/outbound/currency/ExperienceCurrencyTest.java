package com.uxplima.plots.adapter.outbound.currency;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * Experience as money, counted in points along Mojang's curve, and moved exactly.
 *
 * <p>A level is not a fixed amount, so a price is in points, and the points a player holds are worked out from
 * their level and the fraction of the way to the next. Each of the curve's three ranges is read here at a level
 * whose total is known, and a take is read back to the point: a payment that left a player a level richer or
 * poorer than the price is money that moved and was never charged.
 */
final class ExperienceCurrencyTest {

    private static final CurrencyId XP = new CurrencyId("experience");

    private ServerMock server;
    private PlayerMock player;
    private ExperienceCurrency experience;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        experience = new ExperienceCurrency(XP, server);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a level on each of the curve's three ranges holds the points Mojang's table gives it")
    void theCurveIsMojangs() {
        assertThat(pointsAtLevel(10)).isEqualTo(160);
        assertThat(pointsAtLevel(16)).isEqualTo(352);
        assertThat(pointsAtLevel(17)).isEqualTo(394);
        assertThat(pointsAtLevel(30)).isEqualTo(1395);
        assertThat(pointsAtLevel(31)).isEqualTo(1507);
        assertThat(pointsAtLevel(32)).isEqualTo(1628);
        assertThat(pointsAtLevel(40)).isEqualTo(2920);
    }

    @Test
    @DisplayName("a take leaves exactly the price gone, across a level boundary")
    void aTakeIsExact() {
        player.setLevel(30);

        assertThat(experience.take(player.getUniqueId(), points(395))).isTrue();

        assertThat(experience.balanceOf(player.getUniqueId())).isEqualTo(points(1000));
    }

    @Test
    @DisplayName("a take the player cannot cover takes nothing")
    void aShortTakeTakesNothing() {
        player.setLevel(10);

        assertThat(experience.take(player.getUniqueId(), points(161))).isFalse();
        assertThat(experience.balanceOf(player.getUniqueId())).isEqualTo(points(160));
    }

    @Test
    @DisplayName("somebody who is not online holds nothing and can be neither charged nor paid")
    void anAbsentPlayer() {
        UUID away = UUID.randomUUID();

        assertThat(experience.balanceOf(away)).isEqualTo(points(0));
        assertThat(experience.take(away, points(1))).isFalse();
        assertThat(experience.give(away, points(1))).isFalse();
    }

    private int pointsAtLevel(int level) {
        player.setLevel(level);
        player.setExp(0.0f);
        return experience.balanceOf(player.getUniqueId()).toWhole();
    }

    private static Money points(long amount) {
        return new Money(XP, BigDecimal.valueOf(amount));
    }
}
