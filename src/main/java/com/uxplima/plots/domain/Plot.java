package com.uxplima.plots.domain;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.uxplima.plots.domain.personality.Personality;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record Plot(
        PlotId id,
        UUID owner,
        @Nullable PlotName name,
        Instant claimedAt,
        Map<UUID, Set<TrustGrade>> members,
        Set<UUID> banned,
        Map<PlotFlag, Boolean> flags,
        PlotListing listing,
        Personality personality) {

    public Plot {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(claimedAt, "claimedAt");
        Objects.requireNonNull(members, "members");
        Objects.requireNonNull(banned, "banned");
        Objects.requireNonNull(flags, "flags");
        Objects.requireNonNull(listing, "listing");
        members = copyOfGrades(members);
        banned = Set.copyOf(banned);
        flags = Map.copyOf(flags);
        if (members.containsKey(owner)) {
            throw new IllegalArgumentException("the owner of " + id + " is also listed as a member of it");
        }
        if (banned.contains(owner)) {
            throw new IllegalArgumentException("the owner of " + id + " is also banned from it");
        }
    }

    public static Plot claimedBy(PlotId id, UUID owner, Instant when) {
        return claimedBy(id, owner, when, VisitPolicy.DEFAULT);
    }

    public static Plot claimedBy(PlotId id, UUID owner, Instant when, VisitPolicy policy) {
        Objects.requireNonNull(policy, "policy");
        return new Plot(
                id,
                owner,
                null,
                when,
                Map.of(),
                Set.of(),
                Map.of(),
                PlotListing.DEFAULT.withPolicy(policy),
                Personality.PLAIN);
    }

    public Optional<Boolean> flag(PlotFlag flag) {
        return Optional.ofNullable(flags.get(Objects.requireNonNull(flag, "flag")));
    }

    public Plot withFlag(PlotFlag flag, @Nullable Boolean value) {
        Objects.requireNonNull(flag, "flag");
        Map<PlotFlag, Boolean> changed = new java.util.LinkedHashMap<>(flags);
        if (value == null) {
            changed.remove(flag);
        } else {
            changed.put(flag, value);
        }
        return new Plot(id, owner, name, claimedAt, members, banned, changed, listing, personality);
    }

    public Optional<PlotName> displayName() {
        return Optional.ofNullable(name);
    }

    public boolean isOwner(UUID player) {
        return owner.equals(player);
    }

    public boolean isBanned(UUID player) {
        return banned.contains(player);
    }

    public boolean may(UUID player, TrustGrade grade) {
        Objects.requireNonNull(grade, "grade");
        if (isOwner(player)) {
            return true;
        }
        if (isBanned(player)) {
            return false;
        }
        return members.getOrDefault(player, Set.of()).contains(grade);
    }

    public Set<TrustGrade> gradesOf(UUID player) {
        if (isOwner(player)) {
            return TrustGrade.ALL;
        }
        if (isBanned(player)) {
            return Set.of();
        }
        return Set.copyOf(members.getOrDefault(player, Set.of()));
    }

    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }

    public Plot renamedTo(@Nullable PlotName renamed) {
        return new Plot(id, owner, renamed, claimedAt, members, banned, flags, listing, personality);
    }

    public Plot withMember(UUID player, Set<TrustGrade> grades) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(grades, "grades");
        if (isOwner(player)) {
            throw new IllegalArgumentException("the owner of " + id + " cannot be a member of it");
        }
        Map<UUID, Set<TrustGrade>> changed = new LinkedHashMap<>(members);
        if (grades.isEmpty()) {
            changed.remove(player);
        } else {
            changed.put(player, Set.copyOf(grades));
        }
        return new Plot(id, owner, name, claimedAt, changed, banned, flags, listing, personality);
    }

    public Plot withBan(UUID player) {
        Objects.requireNonNull(player, "player");
        if (isOwner(player)) {
            throw new IllegalArgumentException("the owner of " + id + " cannot be banned from it");
        }
        Map<UUID, Set<TrustGrade>> changed = new LinkedHashMap<>(members);
        changed.remove(player);
        Set<UUID> bans = new LinkedHashSet<>(banned);
        bans.add(player);
        return new Plot(id, owner, name, claimedAt, changed, bans, flags, listing, personality);
    }

    public Plot withoutBan(UUID player) {
        Objects.requireNonNull(player, "player");
        Set<UUID> bans = new LinkedHashSet<>(banned);
        bans.remove(player);
        return new Plot(id, owner, name, claimedAt, members, bans, flags, listing, personality);
    }

    public Plot ownedBy(UUID newOwner, Instant when) {
        Objects.requireNonNull(newOwner, "newOwner");
        Objects.requireNonNull(when, "when");
        Map<UUID, Set<TrustGrade>> changed = new LinkedHashMap<>(members);
        changed.remove(newOwner);
        Set<UUID> bans = new LinkedHashSet<>(banned);
        bans.remove(newOwner);
        return new Plot(id, newOwner, name, when, changed, bans, flags, listing, personality);
    }

    public Plot withListing(PlotListing changed) {
        Objects.requireNonNull(changed, "changed");
        return new Plot(id, owner, name, claimedAt, members, banned, flags, changed, personality);
    }

    public Plot withPersonality(Personality changed) {
        Objects.requireNonNull(changed, "changed");
        return new Plot(id, owner, name, claimedAt, members, banned, flags, listing, changed);
    }

    public boolean admits(UUID player) {
        return listing.policy().admits(this, player);
    }

    private static Map<UUID, Set<TrustGrade>> copyOfGrades(Map<UUID, Set<TrustGrade>> grades) {
        Map<UUID, Set<TrustGrade>> copy = new LinkedHashMap<>();
        for (Map.Entry<UUID, Set<TrustGrade>> entry : grades.entrySet()) {
            if (entry.getValue().isEmpty()) {
                throw new IllegalArgumentException("a member of " + entry.getKey() + " holds no grade at all");
            }
            copy.put(entry.getKey(), Set.copyOf(entry.getValue()));
        }
        return Map.copyOf(copy);
    }
}
