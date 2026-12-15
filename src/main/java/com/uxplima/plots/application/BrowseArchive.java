package com.uxplima.plots.application;

import java.util.List;
import java.util.Objects;

import com.uxplima.plots.application.port.ArchiveRepository;
import com.uxplima.plots.domain.archive.HallQuery;
import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class BrowseArchive {

    private final ArchiveRepository archive;

    public BrowseArchive(ArchiveRepository archive) {
        this.archive = Objects.requireNonNull(archive, "archive");
    }

    public List<ArchivedBuild> run(HallQuery query) {
        Objects.requireNonNull(query, "query");
        List<ArchivedBuild> all = archive.all();
        java.util.Map<String, java.time.Instant> closed = new java.util.HashMap<>();
        for (ArchivedBuild build : all) {
            closed.merge(build.contest(), build.archivedAt(), (one, other) -> one.isBefore(other) ? one : other);
        }
        return all.stream()
                .filter(query::matches)
                .sorted(query.sort().best(build -> closed.get(build.contest())))
                .toList();
    }

    public List<String> contests() {
        return archive.all().stream().map(ArchivedBuild::contest).distinct().toList();
    }
}
