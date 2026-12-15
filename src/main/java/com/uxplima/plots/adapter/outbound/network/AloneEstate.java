package com.uxplima.plots.adapter.outbound.network;

import java.util.function.BiConsumer;

import com.uxplima.plots.application.port.Estate;
import com.uxplima.plots.domain.network.Change;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class AloneEstate implements Estate {

    @Override
    public void tell(Change what, String about) {}

    @Override
    public void listen(BiConsumer<Change, String> onChange) {}

    @Override
    public String name() {
        return "none";
    }

    @Override
    public void close() {}
}
