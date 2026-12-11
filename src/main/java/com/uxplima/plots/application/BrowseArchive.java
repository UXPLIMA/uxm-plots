package com.uxplima.plots.application;

import java.util.List;
import java.util.Objects;

import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.domain.archive.HallQuery;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

/**
 * Reading the hall of fame.
 *
 * <p>The whole archive is filtered and sorted here rather than asked for a page at a time, which is the
 * same call the gallery makes and for a smaller reason: a server that runs a contest a week for five years
 * has about a thousand rows, all in memory. A query pushed into SQL would be a query, an index and a
 * migration to save a walk over a thousand records.
 */
@NullMarked
public final class BrowseArchive {

    private final ArchiveRepository archive;

    public BrowseArchive(ArchiveRepository archive) {
        this.archive = Objects.requireNonNull(archive, "archive");
    }

    /** Everything the query asks for, best first by whatever the query means by best. */
    public List<ArchivedBuild> run(HallQuery query) {
        Objects.requireNonNull(query, "query");
        List<ArchivedBuild> all = archive.all();
        // When each contest closed: the first of its builds to be kept.
        java.util.Map<String, java.time.Instant> closed = new java.util.HashMap<>();
        for (ArchivedBuild build : all) {
            closed.merge(build.contest(), build.archivedAt(), (one, other) -> one.isBefore(other) ? one : other);
        }
        return all.stream()
                .filter(query::matches)
                .sorted(query.sort().best(build -> closed.get(build.contest())))
                .toList();
    }

    /** Which contests the archive holds anything for, newest first, which is what a filter button walks. */
    public List<String> contests() {
        return archive.all().stream().map(ArchivedBuild::contest).distinct().toList();
    }
}
