package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

/**
 * What has been kept from the contests that are over.
 *
 * <p>There is no way to take something out. That is not an oversight and it is not a thing to add later:
 * an archive with a delete is a history, and a history is something an argument can be won by editing.
 */
@NullMarked
public interface ArchiveRepository {

    /** Everything kept, newest contest first. */
    List<ArchivedBuild> all();

    /** What one contest kept, best place first. */
    List<ArchivedBuild> of(String contest);

    /** One build, when it was kept. */
    Optional<ArchivedBuild> at(String contest, int place);

    /**
     * Keep one.
     *
     * <p>Doing it twice for the same contest and place writes nothing the second time. The settlement is
     * already once-only, and this is the second lock on it: a server restarted in the middle of archiving
     * finishes the job rather than filling the disk with the same build.
     */
    void keep(ArchivedBuild build);
}
