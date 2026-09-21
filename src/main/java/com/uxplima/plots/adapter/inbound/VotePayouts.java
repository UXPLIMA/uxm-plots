package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.VoteRewards;
import org.jspecify.annotations.NullMarked;

/**
 * Handing a voter whatever the operator decided a vote is worth.
 *
 * <p>Two effect lists and no line of our own: one for a vote that earned something and one for a voter
 * who has used the day up. Either of them empty turns that half off, which is how a server that would
 * rather nobody counted their votes says so.
 *
 * <p>A voter past the cap is still a voter. Their vote counts exactly as much as the first one they cast;
 * the only thing the cap stops is the paying. A cap that threw the vote away would be a cap that decides
 * the contest.
 */
@NullMarked
public final class VotePayouts {

    private final VoteRewards rewards;
    private final Effects effects;
    private final Supplier<List<String>> paid;
    private final Supplier<List<String>> capped;

    public VotePayouts(
            VoteRewards rewards, Effects effects, Supplier<List<String>> paid, Supplier<List<String>> capped) {
        this.rewards = Objects.requireNonNull(rewards, "rewards");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.paid = Objects.requireNonNull(paid, "paid");
        this.capped = Objects.requireNonNull(capped, "capped");
    }

    /**
     * Pay for a vote that was not there before.
     *
     * <p>Only a new vote. Somebody who changed their mind about an entry has not looked at a second build,
     * and paying them for it would make changing a vote back and forth the fastest way to earn.
     */
    public void forVote(Player voter) {
        Objects.requireNonNull(voter, "voter");
        switch (rewards.earn(voter.getUniqueId())) {
            case VoteRewards.Outcome.Earned earned ->
                effects.run(
                        voter,
                        paid.get(),
                        Map.of(
                                "today", String.valueOf(earned.today()),
                                "cap", String.valueOf(earned.perDay())));
            case VoteRewards.Outcome.Capped over ->
                effects.run(voter, capped.get(), Map.of("cap", String.valueOf(over.perDay())));
            case VoteRewards.Outcome.Off off -> {
                // The operator pays nobody for voting. Nothing is counted and nothing is said.
            }
        }
    }
}
