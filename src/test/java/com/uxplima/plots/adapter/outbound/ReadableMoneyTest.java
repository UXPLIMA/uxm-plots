package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.junit.jupiter.api.Test;

class ReadableMoneyTest {

    private final CurrencyId diamonds = CurrencyId.parse("diamonds").orElseThrow();

    @Test
    void aWholeAmountReadsWithoutDecimalsOnASign() {
        assertThat(ReadableMoney.plain(new Money(diamonds, new BigDecimal("25"))))
                .isEqualTo("25 diamonds");
    }

    @Test
    void aPartAmountKeepsBothPlaces() {
        assertThat(ReadableMoney.plain(new Money(diamonds, new BigDecimal("2.5"))))
                .isEqualTo("2.50 diamonds");
    }
}
