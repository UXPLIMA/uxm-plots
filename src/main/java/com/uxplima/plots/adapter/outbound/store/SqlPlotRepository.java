package com.uxplima.plots.adapter.outbound.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.PlotListing;
import com.uxplima.plots.domain.PlotName;
import com.uxplima.plots.domain.PlotTag;
import com.uxplima.plots.domain.TrustGrade;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.personality.Personality;
import com.uxplima.uxmlib.storage.sql.Database;
import com.uxplima.uxmlib.storage.sql.StorageSettings;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class SqlPlotRepository implements PlotRepository {

    private final String selectPlotsSql;
    private final String selectMembersSql;
    private final String selectBansSql;
    private final String selectFlagsSql;
    private final String selectListingsSql;
    private final String selectPersonalitiesSql;
    private final String deletePersonalitySql;
    private final String insertPersonalitySql;
    private final String selectTagsSql;

    private final String insertPlotSql;
    private final String updatePlotSql;
    private final String deletePlotSql;
    private final String deleteMembersSql;
    private final String deleteBansSql;
    private final String insertMemberSql;
    private final String insertBanSql;
    private final String deleteFlagsSql;
    private final String insertFlagSql;
    private final String deleteListingSql;
    private final String insertListingSql;
    private final String deleteTagsSql;
    private final String insertTagSql;

    private static final int NAME_COLUMN = 255;

    private final Database database;
    private final Logger logger;
    private final Map<PlotId, Plot> loaded = new ConcurrentHashMap<>();

    private final Map<PlotId, Object> monitors = new ConcurrentHashMap<>();

    public SqlPlotRepository(Database database, StorageSettings storage, Logger logger) {
        Objects.requireNonNull(storage, "storage");
        this.selectPlotsSql = "SELECT world, x, z, owner_id, plot_name, claimed_at FROM " + storage.table("plot");
        this.selectMembersSql = "SELECT world, x, z, player_id, grade FROM " + storage.table("member");
        this.selectBansSql = "SELECT world, x, z, player_id FROM " + storage.table("ban");
        this.selectFlagsSql = "SELECT world, x, z, flag, value FROM " + storage.table("flag");
        this.selectListingsSql = "SELECT world, x, z, policy, hidden FROM " + storage.table("listing");
        this.selectPersonalitiesSql =
                "SELECT world, x, z, music, ambience, time_of, weather, hologram FROM " + storage.table("personality");
        this.deletePersonalitySql =
                "DELETE FROM " + storage.table("personality") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertPersonalitySql = "INSERT INTO " + storage.table("personality")
                + " (world, x, z, music, ambience, time_of, weather, hologram) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        this.selectTagsSql = "SELECT world, x, z, tag FROM " + storage.table("tag");
        this.insertPlotSql = "INSERT INTO " + storage.table("plot")
                + " (world, x, z, owner_id, plot_name, claimed_at) VALUES (?, ?, ?, ?, ?, ?)";
        this.updatePlotSql = "UPDATE " + storage.table("plot")
                + " SET owner_id = ?, plot_name = ?, claimed_at = ? WHERE world = ? AND x = ? AND z = ?";
        this.deletePlotSql = "DELETE FROM " + storage.table("plot") + " WHERE world = ? AND x = ? AND z = ?";
        this.deleteMembersSql = "DELETE FROM " + storage.table("member") + " WHERE world = ? AND x = ? AND z = ?";
        this.deleteBansSql = "DELETE FROM " + storage.table("ban") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertMemberSql =
                "INSERT INTO " + storage.table("member") + " (world, x, z, player_id, grade) VALUES (?, ?, ?, ?, ?)";
        this.insertBanSql = "INSERT INTO " + storage.table("ban") + " (world, x, z, player_id) VALUES (?, ?, ?, ?)";
        this.deleteFlagsSql = "DELETE FROM " + storage.table("flag") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertFlagSql =
                "INSERT INTO " + storage.table("flag") + " (world, x, z, flag, value) VALUES (?, ?, ?, ?, ?)";
        this.deleteListingSql = "DELETE FROM " + storage.table("listing") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertListingSql =
                "INSERT INTO " + storage.table("listing") + " (world, x, z, policy, hidden) VALUES (?, ?, ?, ?, ?)";
        this.deleteTagsSql = "DELETE FROM " + storage.table("tag") + " WHERE world = ? AND x = ? AND z = ?";
        this.insertTagSql = "INSERT INTO " + storage.table("tag") + " (world, x, z, tag) VALUES (?, ?, ?, ?)";
        this.database = Objects.requireNonNull(database, "database");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    public void load() {
        Map<PlotId, UUID> owners = new LinkedHashMap<>();
        Map<PlotId, String> names = new LinkedHashMap<>();
        Map<PlotId, Instant> claimed = new LinkedHashMap<>();
        Map<PlotId, Map<UUID, Set<TrustGrade>>> members = new LinkedHashMap<>();
        Map<PlotId, Set<UUID>> bans = new LinkedHashMap<>();
        Map<PlotId, Map<PlotFlag, Boolean>> flags = new LinkedHashMap<>();
        Map<PlotId, VisitPolicy> policies = new LinkedHashMap<>();
        Set<PlotId> hidden = new LinkedHashSet<>();
        Map<PlotId, Set<PlotTag>> tags = new LinkedHashMap<>();
        Map<PlotId, Personality> personalities = new LinkedHashMap<>();

        database.inTransaction(sql -> {
            sql.query(selectPlotsSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                owners.put(id, UUID.fromString(row.getString("owner_id")));
                String name = row.getString("plot_name");
                if (name != null && !name.isBlank()) {
                    names.put(id, name);
                }
                claimed.put(id, Instant.ofEpochMilli(row.getLong("claimed_at")));
                return id;
            });
            sql.query(selectMembersSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                UUID player = UUID.fromString(row.getString("player_id"));
                TrustGrade.parse(row.getString("grade"))
                        .ifPresent(grade -> members.computeIfAbsent(id, key -> new LinkedHashMap<>())
                                .computeIfAbsent(player, key -> new LinkedHashSet<>())
                                .add(grade));
                return id;
            });
            sql.query(selectBansSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                bans.computeIfAbsent(id, key -> new LinkedHashSet<>()).add(UUID.fromString(row.getString("player_id")));
                return id;
            });
            sql.query(selectFlagsSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                boolean value = row.getInt("value") != 0;
                PlotFlag.parse(row.getString("flag"))
                        .ifPresent(flag -> flags.computeIfAbsent(id, key -> new LinkedHashMap<>())
                                .put(flag, value));
                return id;
            });
            sql.query(selectListingsSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                VisitPolicy.parse(row.getString("policy")).ifPresent(policy -> policies.put(id, policy));
                if (row.getInt("hidden") != 0) {
                    hidden.add(id);
                }
                return id;
            });
            sql.query(selectPersonalitiesSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                personalities.put(
                        id,
                        new Personality(
                                row.getString("music"),
                                row.getString("ambience"),
                                row.getString("time_of"),
                                row.getString("weather"),
                                row.getString("hologram")));
                return id;
            });
            sql.query(selectTagsSql, statement -> {}, row -> {
                PlotId id = idOf(row);
                PlotTag.parse(row.getString("tag"))
                        .ifPresent(tag -> tags.computeIfAbsent(id, key -> new LinkedHashSet<>())
                                .add(tag));
                return id;
            });
        });

        loaded.clear();
        for (Map.Entry<PlotId, UUID> entry : owners.entrySet()) {
            PlotId id = entry.getKey();
            loaded.put(
                    id,
                    new Plot(
                            id,
                            entry.getValue(),
                            nameOf(names.get(id)),
                            claimed.getOrDefault(id, Instant.EPOCH),
                            withoutTheOwner(members.getOrDefault(id, Map.of()), entry.getValue()),
                            without(bans.getOrDefault(id, Set.of()), entry.getValue()),
                            flags.getOrDefault(id, Map.of()),
                            new PlotListing(
                                    policies.getOrDefault(id, VisitPolicy.DEFAULT),
                                    hidden.contains(id),
                                    tags.getOrDefault(id, Set.of())),
                            personalities.getOrDefault(id, Personality.PLAIN)));
        }
    }

    public int size() {
        return loaded.size();
    }

    @Override
    public <T> T locked(PlotId id, java.util.function.Supplier<T> work) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(work, "work");
        synchronized (monitors.computeIfAbsent(id, plot -> new Object())) {
            return work.get();
        }
    }

    @Override
    public Optional<Plot> find(PlotId id) {
        Objects.requireNonNull(id, "id");
        return Optional.ofNullable(loaded.get(id));
    }

    @Override
    public List<Plot> named(String name) {
        Objects.requireNonNull(name, "name");
        String wanted = name.strip();
        if (wanted.isEmpty()) {
            return List.of();
        }
        return loaded.values().stream()
                .filter(plot -> plot.displayName()
                        .map(held -> held.value().equalsIgnoreCase(wanted))
                        .orElse(false))
                .sorted(java.util.Comparator.comparing(plot -> plot.id().toString()))
                .toList();
    }

    @Override
    public List<Plot> all() {
        return List.copyOf(loaded.values());
    }

    @Override
    public List<Plot> ownedBy(UUID owner) {
        Objects.requireNonNull(owner, "owner");
        List<Plot> found = new ArrayList<>();
        for (Plot plot : loaded.values()) {
            if (plot.isOwner(owner)) {
                found.add(plot);
            }
        }
        found.sort(Comparator.comparing(Plot::claimedAt)
                .thenComparing(plot -> plot.id().toString()));
        return List.copyOf(found);
    }

    @Override
    public int countIn(UUID owner, String world) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(world, "world");
        int count = 0;
        for (Plot plot : loaded.values()) {
            if (plot.isOwner(owner) && plot.id().world().equals(world)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public int countEverywhere(UUID owner) {
        Objects.requireNonNull(owner, "owner");
        int count = 0;
        for (Plot plot : loaded.values()) {
            if (plot.isOwner(owner)) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void save(Plot plot) {
        Objects.requireNonNull(plot, "plot");
        boolean existed = loaded.containsKey(plot.id());
        database.inTransaction(sql -> {
            if (existed) {
                sql.update(updatePlotSql, statement -> {
                    statement.setString(1, plot.owner().toString());
                    statement.setString(2, writtenName(plot));
                    statement.setLong(3, plot.claimedAt().toEpochMilli());
                    statement.setString(4, plot.id().world());
                    statement.setInt(5, plot.id().x());
                    statement.setInt(6, plot.id().z());
                });
            } else {
                sql.update(insertPlotSql, statement -> {
                    statement.setString(1, plot.id().world());
                    statement.setInt(2, plot.id().x());
                    statement.setInt(3, plot.id().z());
                    statement.setString(4, plot.owner().toString());
                    statement.setString(5, writtenName(plot));
                    statement.setLong(6, plot.claimedAt().toEpochMilli());
                });
            }
            sql.update(deleteMembersSql, statement -> bindId(statement, plot.id()));
            sql.update(deleteBansSql, statement -> bindId(statement, plot.id()));
            sql.update(deleteFlagsSql, statement -> bindId(statement, plot.id()));
            sql.update(deleteListingSql, statement -> bindId(statement, plot.id()));
            sql.update(deletePersonalitySql, statement -> bindId(statement, plot.id()));
            sql.update(deleteTagsSql, statement -> bindId(statement, plot.id()));
            for (Map.Entry<UUID, Set<TrustGrade>> member : plot.members().entrySet()) {
                for (TrustGrade grade : member.getValue()) {
                    sql.update(insertMemberSql, statement -> {
                        bindId(statement, plot.id());
                        statement.setString(4, member.getKey().toString());
                        statement.setString(5, grade.key());
                    });
                }
            }
            for (UUID banned : plot.banned()) {
                sql.update(insertBanSql, statement -> {
                    bindId(statement, plot.id());
                    statement.setString(4, banned.toString());
                });
            }
            for (Map.Entry<PlotFlag, Boolean> flag : plot.flags().entrySet()) {
                sql.update(insertFlagSql, statement -> {
                    bindId(statement, plot.id());
                    statement.setString(4, flag.getKey().key());
                    statement.setInt(5, Boolean.TRUE.equals(flag.getValue()) ? 1 : 0);
                });
            }
            PlotListing listing = plot.listing();
            if (listing.policy() != VisitPolicy.DEFAULT || listing.hidden()) {
                sql.update(insertListingSql, statement -> {
                    bindId(statement, plot.id());
                    statement.setString(4, listing.policy().id());
                    statement.setInt(5, listing.hidden() ? 1 : 0);
                });
            }
            Personality personality = plot.personality();
            if (!personality.isPlain()) {
                sql.update(insertPersonalitySql, statement -> {
                    bindId(statement, plot.id());
                    statement.setString(4, personality.music());
                    statement.setString(5, personality.ambience());
                    statement.setString(6, personality.time());
                    statement.setString(7, personality.weather());
                    statement.setString(8, personality.hologram());
                });
            }
            for (PlotTag tag : listing.tags()) {
                sql.update(insertTagSql, statement -> {
                    bindId(statement, plot.id());
                    statement.setString(4, tag.id());
                });
            }
        });
        loaded.put(plot.id(), plot);
    }

    @Override
    public void delete(PlotId id) {
        Objects.requireNonNull(id, "id");
        database.inTransaction(sql -> {
            sql.update(deleteMembersSql, statement -> bindId(statement, id));
            sql.update(deleteBansSql, statement -> bindId(statement, id));
            sql.update(deleteFlagsSql, statement -> bindId(statement, id));
            sql.update(deleteListingSql, statement -> bindId(statement, id));
            sql.update(deletePersonalitySql, statement -> bindId(statement, id));
            sql.update(deleteTagsSql, statement -> bindId(statement, id));
            sql.update(deletePlotSql, statement -> bindId(statement, id));
        });
        loaded.remove(id);
    }

    private static void bindId(java.sql.PreparedStatement statement, PlotId id) throws SQLException {
        statement.setString(1, id.world());
        statement.setInt(2, id.x());
        statement.setInt(3, id.z());
    }

    private static PlotId idOf(ResultSet row) throws SQLException {
        return PlotId.of(row.getString("world"), row.getInt("x"), row.getInt("z"));
    }

    private @Nullable String writtenName(Plot plot) {
        return plot.displayName().map(PlotName::value).orElse(null);
    }

    private @Nullable PlotName nameOf(@Nullable String written) {
        if (written == null) {
            return null;
        }
        try {
            return PlotName.of(written, NAME_COLUMN);
        } catch (IllegalArgumentException unreadable) {
            logger.warn("A stored plot name could not be read back and was dropped: {}", unreadable.getMessage());
            return null;
        }
    }

    private static Map<UUID, Set<TrustGrade>> withoutTheOwner(Map<UUID, Set<TrustGrade>> members, UUID owner) {
        if (!members.containsKey(owner)) {
            return members;
        }
        Map<UUID, Set<TrustGrade>> copy = new LinkedHashMap<>(members);
        copy.remove(owner);
        return copy;
    }

    private static Set<UUID> without(Set<UUID> banned, UUID owner) {
        if (!banned.contains(owner)) {
            return banned;
        }
        Set<UUID> copy = new LinkedHashSet<>(banned);
        copy.remove(owner);
        return copy;
    }
}
