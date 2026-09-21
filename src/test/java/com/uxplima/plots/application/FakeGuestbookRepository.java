package com.uxplima.plots.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.plots.application.port.GuestbookRepository;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.PlotId;

/**
 * A guestbook in a list.
 *
 * <p>Hand written rather than mocked, and it sorts the way the real one does: pinned first, then newest.
 * A fake that handed the notes back in the order they were written would let a test pass that the server
 * fails, because the use case reads the first note of the list when it makes room.
 */
final class FakeGuestbookRepository implements GuestbookRepository {

    private final List<GuestbookNote> rows = new ArrayList<>();

    /** Which plots were told to forget everything, so a test can prove abandoning reaches here. */
    final List<PlotId> forgotten = new ArrayList<>();

    @Override
    public List<GuestbookNote> of(PlotId plot) {
        List<GuestbookNote> found = new ArrayList<>(
                rows.stream().filter(note -> note.plot().equals(plot)).toList());
        found.sort(Comparator.comparing(GuestbookNote::pinned)
                .reversed()
                .thenComparing(Comparator.comparing(GuestbookNote::when).reversed()));
        return List.copyOf(found);
    }

    @Override
    public Optional<Instant> lastWrote(PlotId plot, UUID author) {
        return rows.stream()
                .filter(note -> note.plot().equals(plot) && note.author().equals(author))
                .map(GuestbookNote::when)
                .max(Comparator.naturalOrder());
    }

    @Override
    public void save(GuestbookNote note) {
        rows.removeIf(other -> other.plot().equals(note.plot()) && other.is(note.author(), note.when()));
        rows.add(note);
    }

    @Override
    public void remove(PlotId plot, UUID author, Instant when) {
        rows.removeIf(note -> note.plot().equals(plot) && note.is(author, when));
    }

    @Override
    public void forget(PlotId plot) {
        forgotten.add(plot);
        rows.removeIf(note -> note.plot().equals(plot));
    }

    /** How many notes are held, whichever plot they are on. */
    int size() {
        return rows.size();
    }
}
