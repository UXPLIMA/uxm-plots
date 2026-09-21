package com.uxplima.plots.application.port;

import java.util.List;
import java.util.UUID;

import com.uxplima.plots.domain.shop.Unlock;
import org.jspecify.annotations.NullMarked;

/**
 * What each player owns for good.
 *
 * <p>There is no way to take one back. An operator who wants to stop offering something takes it out of the
 * catalogue, which stops it being sold and stops it being used, and the rows stay: putting the entry back
 * finds everybody who paid for it. Refunding somebody by deleting what they bought is a shop taking money
 * and then taking the thing as well.
 */
@NullMarked
public interface UnlockRepository {

    /** Everything one player owns, oldest first. */
    List<Unlock> of(UUID player);

    /** Whether they own one thing, which is the question asked on every use. */
    boolean has(UUID player, String kind, String entry);

    /** Write one. Doing it twice writes nothing the second time. */
    void save(Unlock unlock);
}
