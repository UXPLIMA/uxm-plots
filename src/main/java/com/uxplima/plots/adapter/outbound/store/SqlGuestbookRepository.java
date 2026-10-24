package com.uxplima.plots.adapter.outbound.store;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.uxplima.plots.application.port.GuestbookRepository;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.slf4j.Logger;

/**
 * Keeps guestbook notes in SQL, with all of them held in memory.
 *
 * <p>The same reasoning as the ratings. A book is read whenever somebody opens the window on a plot, the
 * plugin holds every plot anyway, and a note is a short line: a server with a hundred thousand of them
 * holds a few megabytes. Reading a book is then a map lookup rather than a query on the thread of whoever
 * pressed a button.
 *
 * <p>The notes of one plot are kept in a list that is read far more often than it is written, which is
 * exactly what a copy on write list is for: reading one never locks and never sees a half written book,
 * and the cost of a copy is paid by the one player writing rather than by every player reading.
 *
 * <p>The list is not kept sorted. It is sorted on the way out, because the order the window wants (the
 * pinned one first, then the newest) is not the order a book is written in, and keeping it sorted would
 * mean re-sorting on every write for a read that already has to walk it.
 *
 * <p>A text that no longer passes the rules is dropped on the way in rather than thrown over. An operator
 * who adds a word to the forbidden list has not asked for a server that will not start.
 */
public final class SqlGuestbookRepository implements GuestbookRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String deletePlotSql;
    private final String insertSql;

    /** How long the column is, which is what a row longer than it is cut to on the way in. */
    private static final int NOTE_COLUMN = 256;

    /**
     * What a note read off a row is checked against.
     *
     * <p>The operator's own rules are not applied here and must not be. A word they added this morning
     * would silently delete every note that ever held it, and an operator who edits a list has not asked to
     * erase what visitors wrote. Only the characters are checked, which is what stops a row written by hand
     * from carrying markup into a window.
     */
    private static final List<String> NOTHING_FORBIDDEN = List.of();

    private final Database database;
    private final Logger logger;

    /** Every note, by plot, in the order the rows came back. Sorted on the way out. */
    private final Map<PlotId, List<GuestbookNote>> loaded = new ConcurrentHashMap<>();

    public SqlGuestbookRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectAllSql = "SELECT world, x, z, author_id, written_at, note, pinned FROM " + storage.table("note");
        this.deleteOneSql = "DELETE FROM " + storage.table("note")
                + " WHERE world = ? AND x = ? AND z = ? AND author_id = ? AND written_at = ?";
        this.deletePlotSql = "DELETE FROM " + storage.table("note") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertSql = "INSERT INTO " + storage.table("note")
                + " (world, x, z, author_id, written_at, note, pinned) VALUES (?, ?, ?, ?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Read every note into memory. Called once, at boot, off the main thread. */
    public void load() {
        Map<PlotId, List<GuestbookNote>> found = new LinkedHashMap<>();
        database.inTransaction(sql -> sql.query(selectAllSql, statement -> {}, row -> {
            noteOf(row)
                    .ifPresent(note -> found.computeIfAbsent(note.plot(), key -> new ArrayList<>())
                            .add(note));
            return row.getString("world");
        }));
        loaded.clear();
        found.forEach((plot, notes) -> loaded.put(plot, new CopyOnWriteArrayList<>(notes)));
    }

    /** How many notes are held, which the doctor reports. */
    public int size() {
        int count = 0;
        for (List<GuestbookNote> notes : loaded.values()) {
            count += notes.size();
        }
        return count;
    }

    @Override
    public List<GuestbookNote> of(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        List<GuestbookNote> held = new ArrayList<>(loaded.getOrDefault(plot, List.of()));
        held.sort(Comparator.comparing(GuestbookNote::pinned)
                .reversed()
                .thenComparing(Comparator.comparing(GuestbookNote::when).reversed()));
        return List.copyOf(held);
    }

    @Override
    public Optional<Instant> lastWrote(PlotId plot, UUID author) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(author, "author");
        return loaded.getOrDefault(plot, List.of()).stream()
                .filter(note -> note.author().equals(author))
                .map(GuestbookNote::when)
                .max(Comparator.naturalOrder());
    }

    @Override
    public void save(GuestbookNote note) {
        Objects.requireNonNull(note, "note");
        database.inTransaction(sql -> {
            // Written as a delete and an insert rather than an upsert. Pinning rewrites a row that is
            // already there and signing writes one that is not, and one shape that covers both is one less
            // place for a dialect to behave differently.
            sql.update(deleteOneSql, statement -> bindOne(statement, note.plot(), note.author(), note.when()));
            sql.update(insertSql, statement -> {
                bindId(statement, note.plot());
                statement.setString(4, note.author().toString());
                statement.setLong(5, note.when().toEpochMilli());
                statement.setString(6, cut(note.text().value()));
                statement.setInt(7, note.pinned() ? 1 : 0);
            });
        });
        loaded.compute(note.plot(), (key, held) -> {
            List<GuestbookNote> notes = held == null ? new CopyOnWriteArrayList<>() : held;
            notes.removeIf(other -> other.is(note.author(), note.when()));
            notes.add(note);
            return notes;
        });
    }

    @Override
    public void remove(PlotId plot, UUID author, Instant when) {
        Objects.requireNonNull(plot, "plot");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(when, "when");
        database.inTransaction(sql -> sql.update(deleteOneSql, statement -> bindOne(statement, plot, author, when)));
        List<GuestbookNote> held = loaded.get(plot);
        if (held != null) {
            held.removeIf(note -> note.is(author, when));
        }
    }

    @Override
    public void forget(PlotId plot) {
        Objects.requireNonNull(plot, "plot");
        database.inTransaction(sql -> sql.update(deletePlotSql, statement -> bindId(statement, plot)));
        loaded.remove(plot);
    }

    private static void bindId(PreparedStatement statement, PlotId plot) throws SQLException {
        statement.setString(1, plot.world());
        statement.setInt(2, plot.x());
        statement.setInt(3, plot.z());
    }

    private static void bindOne(PreparedStatement statement, PlotId plot, UUID author, Instant when)
            throws SQLException {
        bindId(statement, plot);
        statement.setString(4, author.toString());
        statement.setLong(5, when.toEpochMilli());
    }

    private static String cut(String written) {
        return written.length() <= NOTE_COLUMN ? written : written.substring(0, NOTE_COLUMN);
    }

    private Optional<GuestbookNote> noteOf(ResultSet row) throws SQLException {
        String world = row.getString("world");
        try {
            return Optional.of(new GuestbookNote(
                    PlotId.of(world, row.getInt("x"), row.getInt("z")),
                    UUID.fromString(row.getString("author_id")),
                    NoteText.of(row.getString("note"), NOTE_COLUMN, NOTHING_FORBIDDEN),
                    Instant.ofEpochMilli(row.getLong("written_at")),
                    row.getInt("pinned") != 0));
        } catch (IllegalArgumentException unreadable) {
            logger.warn("event=note_unreadable world={} reason={}", world, unreadable.getMessage());
            return Optional.empty();
        }
    }
}
