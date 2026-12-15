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

public final class SqlGuestbookRepository implements GuestbookRepository {

    private final String selectAllSql;
    private final String deleteOneSql;
    private final String deletePlotSql;
    private final String insertSql;

    private static final int NOTE_COLUMN = 256;

    private static final List<String> NOTHING_FORBIDDEN = List.of();

    private final Database database;
    private final Logger logger;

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
