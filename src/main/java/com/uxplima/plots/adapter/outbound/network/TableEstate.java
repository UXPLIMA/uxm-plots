package com.uxplima.plots.adapter.outbound.network;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

import com.uxplima.plots.application.port.Estate;
import com.uxplima.plots.domain.network.Backlog;
import com.uxplima.plots.domain.network.Change;
import com.uxplima.plots.domain.network.Heard;
import com.uxplima.plots.domain.network.Inbox;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

@NullMarked
public final class TableEstate implements Estate {

    private final String newestSql;
    private final String sinceSql;
    private final String insertSql;
    private final String sweepSql;

    private final Database database;
    private final String me;
    private final Clock clock;
    private final Duration keepFor;
    private final Logger logger;

    private final Inbox inbox;

    private volatile Backlog backlog;

    private final AtomicLong nextId = new AtomicLong(0L);

    private final List<BiConsumer<Change, String>> listeners = new ArrayList<>();

    public TableEstate(
            Database database, StorageSettings storage, String me, Clock clock, Duration keepFor, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.newestSql = "SELECT MAX(id) AS newest FROM " + storage.table("change");
        this.sinceSql = "SELECT id, sender, kind, about FROM " + storage.table("change") + " WHERE id > ? ORDER BY id";
        this.insertSql =
                "INSERT INTO " + storage.table("change") + " (id, sent_at, sender, kind, about) VALUES (?, ?, ?, ?, ?)";
        this.sweepSql = "DELETE FROM " + storage.table("change") + " WHERE sent_at < ?";
        this.database = Objects.requireNonNull(database, "database");
        this.me = Objects.requireNonNull(me, "me");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.keepFor = Objects.requireNonNull(keepFor, "keepFor");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.inbox = new Inbox(me);
        this.backlog = new Backlog(-1L);
    }

    public void start() {
        long[] newest = {-1L};
        database.inTransaction(sql -> sql.query(newestSql, statement -> {}, row -> {
            newest[0] = row.getLong("newest");
            return newest[0];
        }));
        backlog = new Backlog(newest[0]);
        nextId.set(newest[0] + 1);
    }

    @Override
    public void tell(Change what, String about) {
        Objects.requireNonNull(what, "what");
        Objects.requireNonNull(about, "about");
        long id = nextId.getAndIncrement();
        long now = clock.instant().toEpochMilli();
        database.inTransaction(sql -> sql.update(insertSql, statement -> {
            statement.setLong(1, id);
            statement.setLong(2, now);
            statement.setString(3, me);
            statement.setString(4, what.id());
            statement.setString(5, about);
        }));
    }

    @Override
    public void listen(BiConsumer<Change, String> onChange) {
        Objects.requireNonNull(onChange, "onChange");
        listeners.add(onChange);
    }

    public void poll() {
        List<Heard> arrived = new ArrayList<>();
        long from = backlog.seen();
        database.inTransaction(sql -> {
            sql.query(sinceSql, statement -> statement.setLong(1, from), row -> {
                long id = row.getLong("id");
                String sender = row.getString("sender");
                String about = row.getString("about");
                Change.parse(row.getString("kind")).ifPresent(what -> arrived.add(new Heard(id, sender, what, about)));
                return id;
            });
            sql.update(
                    sweepSql,
                    statement ->
                            statement.setLong(1, clock.instant().minus(keepFor).toEpochMilli()));
        });
        for (Heard one : inbox.notMine(backlog.unseen(arrived))) {
            tellEverybody(one.what(), one.about());
        }
    }

    public long lastSeen() {
        return backlog.seen();
    }

    @Override
    public String name() {
        return "sql";
    }

    @Override
    public void close() {
        listeners.clear();
    }

    private void tellEverybody(Change what, String about) {
        for (BiConsumer<Change, String> listener : listeners) {
            try {
                listener.accept(what, about);
            } catch (RuntimeException broken) {
                logger.warn("event=change_listener_failed kind={} about={}", what.id(), about, broken);
            }
        }
    }
}
