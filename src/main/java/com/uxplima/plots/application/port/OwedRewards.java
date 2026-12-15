package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.plots.domain.Money;

public interface OwedRewards {

    record Owed(UUID player, Money amount, String contest, int place) {

        public Owed {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(contest, "contest");
        }
    }

    void owe(Owed owed);

    List<Owed> takeAll(UUID player);
}
