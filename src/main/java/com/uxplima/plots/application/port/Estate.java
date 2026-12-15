package com.uxplima.plots.application.port;

import java.util.function.BiConsumer;

import com.uxplima.plots.domain.network.Change;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Estate {

    void tell(Change what, String about);

    void listen(BiConsumer<Change, String> onChange);

    default boolean healthy() {
        return true;
    }

    String name();

    void close();
}
