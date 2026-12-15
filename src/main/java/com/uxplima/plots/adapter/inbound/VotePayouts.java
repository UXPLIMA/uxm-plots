package com.uxplima.plots.adapter.inbound;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.VoteRewards;
import org.jspecify.annotations.NullMarked;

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
            case VoteRewards.Outcome.Off off -> {}
        }
    }
}
