package com.uxplima.plots.domain.world;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlotPrice(
        BigDecimal first,
        BigDecimal step,
        PlotPrice.Curve curve,
        @org.jspecify.annotations.Nullable CurrencyId currency,
        BigDecimal refundShare) {

    public enum Curve {
        FLAT,

        LINEAR,

        GEOMETRIC;

        public boolean fallsWith(BigDecimal step) {
            Objects.requireNonNull(step, "step");
            return this == GEOMETRIC && step.compareTo(BigDecimal.ONE) < 0;
        }

        public static Optional<Curve> parse(String raw) {
            Objects.requireNonNull(raw, "raw");
            String wanted = raw.trim().toUpperCase(Locale.ROOT);
            for (Curve shape : values()) {
                if (shape.name().equals(wanted)) {
                    return Optional.of(shape);
                }
            }
            return Optional.empty();
        }
    }

    public static final PlotPrice FREE =
            new PlotPrice(BigDecimal.ZERO, BigDecimal.ZERO, Curve.FLAT, null, BigDecimal.ZERO);

    private static final MathContext MATHS = new MathContext(16, RoundingMode.HALF_UP);

    public PlotPrice {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(curve, "curve");
        Objects.requireNonNull(refundShare, "refundShare");
        if (first.signum() < 0) {
            throw new IllegalArgumentException("a plot cannot cost " + first);
        }
        if (step.signum() < 0) {
            throw new IllegalArgumentException("a price cannot climb by " + step);
        }
        if (refundShare.signum() < 0 || refundShare.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("a refund share is between 0 and 1, got " + refundShare);
        }
        if (first.signum() > 0 && curve.fallsWith(step)) {
            throw new IllegalArgumentException("a " + curve.name().toLowerCase(Locale.ROOT) + " price stepped by "
                    + step + " makes every plot after the first cheaper than it");
        }
    }

    public boolean isFree() {
        return first.signum() == 0;
    }

    public BigDecimal forNumber(int owned) {
        if (owned < 0) {
            throw new IllegalArgumentException("nobody holds " + owned + " plots");
        }
        BigDecimal climbed =
                switch (curve) {
                    case FLAT -> first;
                    case LINEAR -> first.add(step.multiply(BigDecimal.valueOf(owned), MATHS), MATHS);
                    case GEOMETRIC -> first.multiply(step.pow(owned, MATHS), MATHS);
                };
        return climbed.setScale(Money.PLACES, RoundingMode.HALF_UP);
    }

    public BigDecimal refundFor(int owned) {
        if (owned < 1) {
            throw new IllegalArgumentException("nothing to give back when they hold " + owned);
        }
        return forNumber(owned - 1).multiply(refundShare, MATHS).setScale(Money.PLACES, RoundingMode.HALF_UP);
    }

    public Optional<CurrencyId> currencyId() {
        return Optional.ofNullable(currency);
    }
}
