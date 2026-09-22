package com.uxplima.plots.domain.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A pot pays out what was paid into it and never more.
 *
 * <p>Requirement fifty six says an entry fee builds a pot and the ladder shares it. A place is paid once, so
 * a team behind it divides its share. It used to be handed to every member whole: a team of four placed
 * first on half the pot was paid twice the pot, out of nothing.
 */
final class PotTest {

    private static final CurrencyId COINS = new CurrencyId("coins");

    private static final Pot HUNDRED = Pot.EMPTY.plus(new Money(COINS, new BigDecimal("100")));

    @Test
    @DisplayName("one builder behind a place takes the whole share")
    void oneTakesItAll() {
        assertThat(HUNDRED.shareOf(COINS, 0.5d, 1).amount()).isEqualByComparingTo("50");
    }

    @Test
    @DisplayName("a team divides the share rather than each taking it whole")
    void aTeamDividesIt() {
        assertThat(HUNDRED.shareOf(COINS, 0.5d, 4).amount()).isEqualByComparingTo("12.5");
    }

    @Test
    @DisplayName("a whole ladder paid to teams never pays out more than the pot holds")
    void neverMoreThanThePot() {
        BigDecimal paid = HUNDRED.shareOf(COINS, 0.5d, 4)
                .amount()
                .multiply(BigDecimal.valueOf(4))
                .add(HUNDRED.shareOf(COINS, 0.3d, 3).amount().multiply(BigDecimal.valueOf(3)))
                .add(HUNDRED.shareOf(COINS, 0.2d, 1).amount());

        assertThat(paid)
                .describedAs("teams of four and three stand behind the first two places of a ladder that shares"
                        + " the whole pot. Divided, it is paid out once and not seven times")
                .isLessThanOrEqualTo(new BigDecimal("100"));
    }

    @Test
    @DisplayName("refuses to divide among nobody")
    void amongNobody() {
        assertThatThrownBy(() -> HUNDRED.shareOf(COINS, 0.5d, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
