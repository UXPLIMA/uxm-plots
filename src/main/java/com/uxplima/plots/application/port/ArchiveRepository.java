package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.contest.ArchivedBuild;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface ArchiveRepository {

    List<ArchivedBuild> all();

    Optional<ArchivedBuild> at(String contest, int place);

    void keep(ArchivedBuild build);
}
