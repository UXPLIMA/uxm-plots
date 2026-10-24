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

/**
 * The other servers, through a table they all read.
 *
 * <p>The transport for a network that already shares a database and would rather not run a second thing
 * to keep the boards in step. It is slower than a Redis channel by exactly the poll interval, and that is
 * the whole of the trade: a plot claimed on one server is known on the others a second or two later, which
 * for a board, a contest and a claim is nobody's problem.
 *
 * <p>Which rows are this server's own is {@link Inbox}'s decision and how far through the numbered list it
 * has read is {@link Backlog}'s. Both are in the domain rather than here, because they are the two things
 * that are wrong in production and right in every test anybody thinks to write. This class reads rows and
 * writes rows.
 *
 * <p>Nothing here blocks a caller. Telling is one insert on the async lane and hearing is a timer.
 */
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

    /** Which rows are ours. */
    private final Inbox inbox;

    /** How far through the table we have read. Rebuilt at boot, once its newest id is known. */
    private volatile Backlog backlog;

    /** What a row is given for an id, which has to be unique across every server writing here. */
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

    /**
     * Find where the table is up to, and start from there.
     *
     * <p>Called once, at boot, off the main thread. Everything before this point is already in the
     * database this server has just loaded, so replaying it would be a week of re-reads finding the same
     * rows.
     */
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

    /**
     * Read what the others have said since last time, and sweep what is old.
     *
     * <p>Runs on the async lane, on a timer. Cheap: an indexed read of the rows past one number, which on
     * a quiet estate is none at all.
     */
    public void poll() {
        List<Heard> arrived = new ArrayList<>();
        long from = backlog.seen();
        database.inTransaction(sql -> {
            sql.query(sinceSql, statement -> statement.setLong(1, from), row -> {
                long id = row.getLong("id");
                // A kind this release does not know is dropped here rather than carried as a string. An
                // older jar reading a newer estate's message skips it rather than throwing over it.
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
        // The mark moves for every row, our own included, and then our own are dropped. A message skipped
        // for being this server's own is still a message that has been dealt with.
        for (Heard one : inbox.notMine(backlog.unseen(arrived))) {
            tellEverybody(one.what(), one.about());
        }
    }

    /** The newest change this server has dealt with, which the doctor reports as a sign of life. */
    public long lastSeen() {
        return backlog.seen();
    }

    @Override
    public String name() {
        return "sql";
    }

    /**
     * Let the table go.
     *
     * <p>The connection is the plugin's own pool and is closed with it, and the timer that polls belongs
     * to whoever started it. What is held here is the list of listeners, and they are closures over the
     * stores: a poll already in flight when the plugin goes down would hand a row to one of them and it
     * would read a pool that is closing.
     */
    @Override
    public void close() {
        listeners.clear();
    }

    private void tellEverybody(Change what, String about) {
        for (BiConsumer<Change, String> listener : listeners) {
            try {
                listener.accept(what, about);
            } catch (RuntimeException broken) {
                // One listener failing must not cost the others their message, and must not stop the
                // poll: the next pass would read the same rows again and fail in the same place for ever.
                logger.warn("event=change_listener_failed kind={} about={}", what.id(), about, broken);
            }
        }
    }
}
