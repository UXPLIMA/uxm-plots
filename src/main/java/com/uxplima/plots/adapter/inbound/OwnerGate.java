package com.uxplima.plots.adapter.inbound;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.RequireOwner;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Run something on a plot, but only if it belongs to the player and nothing else is already rewriting it.
 *
 * <p>Resetting, taking a picture and putting one back are the owner's alone, and each of them can be
 * reached from a command and from a button. Without this the same four refusals would be written twice, and
 * the copy that drifts is the one nobody is looking at.
 */
@NullMarked
public final class OwnerGate {

    /** What runs once the gate is open. */
    @FunctionalInterface
    public interface Allowed {
        void run(Player player, PlotId plot, PlotWorldSpec world);
    }

    private final Messages messages;
    private final RequireOwner owner;
    private final PlotOperations operations;
    private final PlotWorlds worlds;

    public OwnerGate(Messages messages, RequireOwner owner, PlotOperations operations, PlotWorlds worlds) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.owner = Objects.requireNonNull(owner, "owner");
        this.operations = Objects.requireNonNull(operations, "operations");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
    }

    /**
     * Open the gate, or say why it is shut.
     *
     * <p>Called from the async lane, because the ownership question reads the storage.
     */
    public void run(Player player, PlotId plot, Allowed verb) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(verb, "verb");

        if (operations.isBusy(plot)) {
            messages.send(player, Keys.PLOT_BUSY);
            return;
        }
        Optional<PlotWorldSpec> world = worlds.find(plot.world());
        if (world.isEmpty()) {
            messages.send(player, Keys.PLOT_NOT_A_PLOT_WORLD);
            return;
        }
        switch (owner.run(player.getUniqueId(), plot)) {
            case RequireOwner.Outcome.NotClaimed none -> messages.send(player, Keys.PLOT_NOT_CLAIMED);
            case RequireOwner.Outcome.NotTheOwner theirs -> messages.send(player, Keys.PLOT_OWNER_ONLY);
            case RequireOwner.Outcome.Allowed allowed -> verb.run(player, plot, world.get());
        }
    }
}
