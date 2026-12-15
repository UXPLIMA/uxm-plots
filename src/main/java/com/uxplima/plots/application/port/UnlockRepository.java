package com.uxplima.plots.application.port;

import java.util.List;
import java.util.UUID;

import com.uxplima.plots.domain.shop.Unlock;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface UnlockRepository {

    List<Unlock> of(UUID player);

    boolean has(UUID player, String kind, String entry);

    void save(Unlock unlock);
}
