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

/**
 * What a plot costs in one world, and what the next one costs.
 *
 * <p>A climbing price is the one lever an operator has against a player who claims forty plots and builds
 * on two. A flat price makes hoarding free; a price that climbs makes the fortieth plot a decision. So the
 * curve is here rather than a single number, and which curve is the world's own: a beginners' world wants a
 * gentle one and a builders' world wants a steep one, and they are different files.
 *
 * <p>Three shapes and no more. Flat, which is every competitor. Linear, where each plot costs a fixed
 * amount more than the last. Geometric, where each costs a multiple of the last, which is the one that
 * actually stops hoarding: at a step of 2 the eleventh plot costs a thousand times the first.
 *
 * <p>Requirement sixty nine says the price may climb, so a curve that falls is refused rather than
 * obeyed. Only geometric can fall and it does it from one word: the shipped file writes {@code step = 0.0}
 * beside a flat curve, and an operator who charges a hundred and changes the one word to
 * {@code geometric} has written a world whose second plot and every plot after it is free. The price block
 * looks filled in, the first claim is charged, and nothing about it reads as wrong until somebody notices
 * that nobody has paid for anything in a month.
 *
 * <p>The refund is a share rather than an amount, because it has to mean the same thing whatever the plot
 * cost. A player who paid for their fifth plot and gives it back gets a share of what *that* plot cost,
 * which is what they paid, and not a share of the first price.
 *
 * @param first what the first plot in this world costs
 * @param step what the curve climbs by: added for linear, multiplied for geometric, ignored for flat
 * @param curve which of the three shapes
 * @param currency which money, or null to use whichever the currency file puts first
 * @param refundShare how much of what they paid comes back when they give the plot up, from 0 to 1
 */
@NullMarked
public record PlotPrice(
        BigDecimal first,
        BigDecimal step,
        PlotPrice.Curve curve,
        @org.jspecify.annotations.Nullable CurrencyId currency,
        BigDecimal refundShare) {

    /** How a price climbs with each plot already held. */
    public enum Curve {

        /** Every plot costs the same. */
        FLAT,

        /** Each plot costs {@code step} more than the last. */
        LINEAR,

        /** Each plot costs {@code step} times the last. */
        GEOMETRIC;

        /**
         * Whether a later plot would cost less than the first under this shape with this step.
         *
         * <p>Only geometric can do it, and it does it from one word. The shipped file writes
         * {@code step = 0.0} beside {@code curve = "flat"}, so an operator who charges a hundred and
         * changes the one word to {@code geometric} has written a world where the first plot costs a
         * hundred and every plot after it is free. Nothing about that reads as wrong: the price block
         * looks filled in, the first claim is charged, and the giveaway starts on the second.
         *
         * <p>A step of exactly one is flat and allowed. Below one is a discount for holding more, which
         * is the opposite of what the curve is for, and zero is the whole estate for the price of one
         * plot.
         */
        public boolean fallsWith(BigDecimal step) {
            Objects.requireNonNull(step, "step");
            return this == GEOMETRIC && step.compareTo(BigDecimal.ONE) < 0;
        }

        /** Read what a world file wrote, or nothing when it names no shape. */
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

    /** A world that charges nothing, which is what a world file with no price block means. */
    public static final PlotPrice FREE =
            new PlotPrice(BigDecimal.ZERO, BigDecimal.ZERO, Curve.FLAT, null, BigDecimal.ZERO);

    /** How many places a worked out price is kept to, and how many the maths carries. */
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
        // A world that charges has to charge. A curve that falls is a world handing out everything after
        // the first plot, which is the one mistake here that costs the operator money rather than a line
        // in a console. A world that charges nothing is left alone: a shape that does nothing on a free
        // world is a word somebody typed, not a giveaway.
        if (first.signum() > 0 && curve.fallsWith(step)) {
            throw new IllegalArgumentException("a " + curve.name().toLowerCase(Locale.ROOT) + " price stepped by "
                    + step + " makes every plot after the first cheaper than it");
        }
    }

    /** Whether this world charges for a plot at all. */
    public boolean isFree() {
        return first.signum() == 0;
    }

    /**
     * What the next plot costs somebody who already holds {@code owned} of them here.
     *
     * <p>Counted in this world alone. A player's plots in a beginners' world must not make their first plot
     * in a builders' world expensive: the two worlds are two files and neither knows about the other.
     */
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

    /**
     * What comes back when somebody gives up the plot they most recently paid for.
     *
     * <p>{@code owned} is what they hold before giving it up, so the price of the one they are handing back
     * is the price at {@code owned - 1}: the fifth plot cost what the fifth plot cost, and a refund worked
     * out at the sixth price would hand back more than they paid.
     */
    public BigDecimal refundFor(int owned) {
        if (owned < 1) {
            throw new IllegalArgumentException("nothing to give back when they hold " + owned);
        }
        return forNumber(owned - 1).multiply(refundShare, MATHS).setScale(Money.PLACES, RoundingMode.HALF_UP);
    }

    /** Which money this world prices in, when it names one. */
    public Optional<CurrencyId> currencyId() {
        return Optional.ofNullable(currency);
    }
}
