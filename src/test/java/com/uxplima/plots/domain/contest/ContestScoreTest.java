package com.uxplima.plots.domain.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The one number an entry is ranked by.
 *
 * <p>Requirement fifty four: judging is public, jury, or a weighted mix, and the weights are in the file.
 * The mix is the easy part. What decides whether a contest reads as fair is the two cases where one side
 * of it is not there.
 *
 * <p>A side nobody voted on is dropped rather than counted as zero, and its share goes to the other. A
 * contest whose jury has not finished would otherwise show every entry at half its score, and an entry
 * the jury had reached would beat one it had not for no reason anybody could read off the standing.
 *
 * <p><b>And a side the file gives no share to is not a side.</b> That is the same sentence from the other
 * end and it is the half that was never tested: a vote cast in a contest that weighs that side at nothing
 * is a vote worth nothing, and the reckoning has to say so plainly rather than multiply it by zero and
 * let it look counted. The door refuses such a vote now, and this is what would still be true if one ever
 * got past it.
 */
final class ContestScoreTest {

    private static final Judging PUBLIC_ONLY = judging(1.0d, 0.0d);
    private static final Judging JURY_ONLY = judging(0.0d, 1.0d);
    private static final Judging HALF_AND_HALF = judging(0.5d, 0.5d);

    @Test
    @DisplayName("a mix weighs the two sides by what the file says")
    void amixWeighsBothSides() {
        ContestScore both = new ContestScore(2, 8.0d, 1, 2.0d);

        // Four from the public, two from the jury, halves: three.
        assertThat(both.rankedBy(HALF_AND_HALF)).isEqualTo(3.0d, within(0.0001d));
    }

    @Test
    @DisplayName("a side nobody voted on is dropped, and its share goes to the other")
    void asideNobodyVotedOnIsDropped() {
        ContestScore publicOnly = new ContestScore(2, 8.0d, 0, 0.0d);

        assertThat(publicOnly.rankedBy(HALF_AND_HALF))
                .describedAs("half of four is two, and a jury that has not finished would put every entry"
                        + " on the board at half what it scored")
                .isEqualTo(4.0d, within(0.0001d));
    }

    @Test
    @DisplayName("a side the file gives no share to is not counted, even when it is the only side that voted")
    void asideWithNoShareIsNotCounted() {
        // The only case that tells the two rules apart, and the first version of this missed it. With
        // both sides voting, dropping a side and weighing it by a share of nothing come to the same
        // number, so a break that stopped asking the file passed. It is when the side with no share is
        // the only one that voted that the two part company: the jury has not judged yet, and the
        // standing would be the public vote this contest says it does not count.
        ContestScore publicOnly = new ContestScore(3, 15.0d, 0, 0.0d);

        assertThat(publicOnly.rankedBy(JURY_ONLY))
                .describedAs("fifteen from three is five, and a contest whose jury decides all of it does"
                        + " not rank anybody on a vote it ignores")
                .isZero();

        ContestScore juryOnly = new ContestScore(0, 0.0d, 2, 8.0d);
        assertThat(juryOnly.rankedBy(PUBLIC_ONLY))
                .describedAs("and the same from the other end, which is a staff member's vote on a"
                        + " contest that asked for no jury")
                .isZero();

        // And with both sides in, the share does the work on its own.
        assertThat(new ContestScore(3, 15.0d, 1, 2.0d).rankedBy(JURY_ONLY)).isEqualTo(2.0d, within(0.0001d));
    }

    @Test
    @DisplayName("an entry nobody judged scores nothing rather than an average of nothing")
    void anentryNobodyJudged() {
        assertThat(ContestScore.NONE.rankedBy(HALF_AND_HALF)).isZero();
        assertThat(ContestScore.NONE.judged()).isFalse();
    }

    @Test
    @DisplayName("the count is every opinion, because that is what says whether a score is worth drawing")
    void thecountIsEveryOpinion() {
        assertThat(new ContestScore(3, 12.0d, 2, 8.0d).votes()).isEqualTo(5);
    }

    private static Judging judging(double publicShare, double juryShare) {
        return new Judging(publicShare, juryShare, Duration.ofSeconds(60), "judge.node", Set.of(), List.of());
    }
}
