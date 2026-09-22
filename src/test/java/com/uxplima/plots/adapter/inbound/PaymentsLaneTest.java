package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.Location;
import org.bukkit.entity.Entity;

import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.scheduler.TaskHandle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * Money moves on the lane the currency lives on, and a Treasury balance never on a region's.
 *
 * <p>An item or experience lives in the player and moves on the player's own lane. A database balance moves on
 * the async lane. A Treasury balance is neither: its API takes a player, so the player is found first, and it
 * waits on its economy for every answer, so it moves on the async lane once they are.
 */
final class PaymentsLaneTest {

    /** A handle to a task that has already run, which nobody here cancels. */
    private static final TaskHandle NONE = new TaskHandle() {
        @Override
        public void cancel() {}

        @Override
        public boolean isCancelled() {
            return false;
        }
    };

    /** The lane the scheduler is running a task on right now. */
    private String lane = "caller";

    private final List<String> movedOn = new ArrayList<>();

    private final Scheduler lanes = new Scheduler() {
        private TaskHandle on(String name, Runnable task) {
            String before = lane;
            lane = name;
            try {
                task.run();
            } finally {
                lane = before;
            }
            return NONE;
        }

        @Override
        public TaskHandle global(Runnable task) {
            return on("global", task);
        }

        @Override
        public TaskHandle globalLater(Duration delay, Runnable task) {
            return on("global", task);
        }

        @Override
        public TaskHandle globalTimer(Duration delay, Duration period, Consumer<TaskHandle> task) {
            return NONE;
        }

        @Override
        public TaskHandle region(Location location, Runnable task) {
            return on("region", task);
        }

        @Override
        public TaskHandle regionLater(Location location, Duration delay, Runnable task) {
            return on("region", task);
        }

        @Override
        public TaskHandle regionTimer(Location location, Duration delay, Duration period, Consumer<TaskHandle> task) {
            return NONE;
        }

        @Override
        public TaskHandle entity(Entity entity, Runnable task) {
            return on("entity", task);
        }

        @Override
        public TaskHandle entityLater(Entity entity, Duration delay, Runnable task) {
            return on("entity", task);
        }

        @Override
        public TaskHandle entityTimer(Entity entity, Duration delay, Duration period, Consumer<TaskHandle> task) {
            return NONE;
        }

        @Override
        public TaskHandle async(Runnable task) {
            return on("async", task);
        }

        @Override
        public TaskHandle asyncLater(Duration delay, Runnable task) {
            return on("async", task);
        }

        @Override
        public TaskHandle asyncTimer(Duration delay, Duration period, Consumer<TaskHandle> task) {
            return NONE;
        }
    };

    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** A currency that says where it may move and notes the lane every movement ran on. */
    private Currency money(boolean paysOffline, boolean livesInThePlayer) {
        CurrencyId id = new CurrencyId("test");
        return new Currency() {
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
                return paysOffline;
            }

            @Override
            public boolean livesInThePlayer() {
                return livesInThePlayer;
            }

            @Override
            public boolean isWhole() {
                return false;
            }

            @Override
            public Money balanceOf(UUID who) {
                movedOn.add(lane);
                return Money.zero(id);
            }

            @Override
            public boolean take(UUID who, Money amount) {
                movedOn.add(lane);
                return true;
            }

            @Override
            public boolean give(UUID who, Money amount) {
                movedOn.add(lane);
                return true;
            }
        };
    }

    private void payAndCharge(Currency currency) {
        Payments payments = new Payments(lanes);
        Money one = new Money(currency.id(), BigDecimal.ONE);
        payments.payMaybeAway(player.getUniqueId(), server, currency, one, paid -> {});
        payments.chargeMaybeAway(player.getUniqueId(), server, currency, one, taken -> {});
        payments.balanceMaybeAway(player.getUniqueId(), server, currency, held -> {});
    }

    @Test
    @DisplayName("money that lives in the player moves on the player's own lane")
    void insideThePlayer() {
        payAndCharge(money(false, true));

        assertThat(movedOn).containsOnly("entity");
    }

    @Test
    @DisplayName("a database balance moves on the async lane")
    void inADatabase() {
        payAndCharge(money(true, false));

        assertThat(movedOn).containsOnly("async");
    }

    @Test
    @DisplayName("a Treasury balance is found through the player and moved on the async lane, never a region's")
    void treasury() {
        payAndCharge(money(false, false));

        assertThat(movedOn)
                .describedAs("it waits on its economy for every answer, and a region's thread must not wait")
                .containsOnly("async")
                .hasSize(3);
    }
}
