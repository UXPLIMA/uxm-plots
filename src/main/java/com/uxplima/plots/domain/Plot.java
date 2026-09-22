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

/**
 * One claimed plot: who owns it, what it is called, who may do what on it, and who may not come in.
 *
 * <p>An unclaimed plot has no record at all. The grid already says where every plot is, so storing a row
 * for each one would be storing millions of rows to say nothing, and every product in this market that
 * pre-generates a world learns that the hard way.
 *
 * <p>It is immutable and every change hands back a new one. A plot is read on a move event, which fires
 * several times a second for every player on the server, and a value that cannot change while it is being
 * read needs no lock to be read from a region thread.
 *
 * @param id which plot this is, which never changes
 * @param owner the player who claimed it
 * @param name what the owner called it, or null when they have not
 * @param claimedAt when it was claimed, which the expiry and the gallery both read
 * @param members who may do what, each grade granted on its own
 * @param banned who may not come in, whatever else they hold
 * @param flags the switches the owner has thrown, holding only the ones they changed
 * @param listing who may come, whether the gallery shows it, and what it calls itself
 */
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

    /** A plot the moment it is claimed: an owner, no name, nobody trusted and nobody banned. */
    public static Plot claimedBy(PlotId id, UUID owner, Instant when) {
        return claimedBy(id, owner, when, VisitPolicy.DEFAULT);
    }

    /**
     * The same, with the gate the world it stands in starts its plots behind.
     *
     * <p>This is the one product code uses. Nothing about a world is global, and which gate a plot is
     * born behind is a thing a staff world and a creative world answer differently: the first wants
     * nobody arriving until the builder says so, the second wants the gallery working on the first day.
     * A claim that took the plainest answer would be this plugin deciding that for every world there is.
     */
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

    /**
     * What this plot says about {@code flag}, when it says anything.
     *
     * <p>Empty means the owner has not touched it, and the world's own default answers instead. Storing
     * only what was changed is what lets an operator change a world default and have it reach every plot
     * that never disagreed with it.
     */
    public Optional<Boolean> flag(PlotFlag flag) {
        return Optional.ofNullable(flags.get(Objects.requireNonNull(flag, "flag")));
    }

    /** The same plot with {@code flag} set, or back to the world's default when {@code value} is null. */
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

    /** What the owner called it, when they called it anything. */
    public Optional<PlotName> displayName() {
        return Optional.ofNullable(name);
    }

    public boolean isOwner(UUID player) {
        return owner.equals(player);
    }

    public boolean isBanned(UUID player) {
        return banned.contains(player);
    }

    /**
     * Whether {@code player} holds {@code grade} here.
     *
     * <p>The owner holds every grade and a banned player holds none, whatever the member list says. The ban
     * is checked first on purpose: an owner who bans somebody they had trusted expects the ban to win, and
     * making them remember to untrust as well is a rule nobody remembers under pressure.
     */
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

    /** What {@code player} may do here, which is what a menu draws and what an info line reads. */
    public Set<TrustGrade> gradesOf(UUID player) {
        if (isOwner(player)) {
            return TrustGrade.ALL;
        }
        if (isBanned(player)) {
            return Set.of();
        }
        return Set.copyOf(members.getOrDefault(player, Set.of()));
    }

    /** Whether {@code player} is on the member list at all, whatever grades they hold. */
    public boolean isMember(UUID player) {
        return members.containsKey(player);
    }

    /** The same plot under a new name, or with its name taken off when {@code renamed} is null. */
    public Plot renamedTo(@Nullable PlotName renamed) {
        return new Plot(id, owner, renamed, claimedAt, members, banned, flags, listing, personality);
    }

    /**
     * The same plot with {@code player} holding exactly {@code grades}.
     *
     * <p>Exactly, rather than added to what they had: a grant that added would make taking one grade away
     * a different verb, and two verbs where one would do is two chances to get it wrong. An empty set takes
     * the member off the list.
     */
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

    /**
     * The same plot with {@code player} banned from it.
     *
     * <p>A ban takes them off the member list as well. Leaving them on it would keep a row that says
     * nothing, and it would come back the moment the ban was lifted, which is not what anybody meant.
     */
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

    /** The same plot with {@code player} allowed in again. It gives back no grade they used to hold. */
    public Plot withoutBan(UUID player) {
        Objects.requireNonNull(player, "player");
        Set<UUID> bans = new LinkedHashSet<>(banned);
        bans.remove(player);
        return new Plot(id, owner, name, claimedAt, members, bans, flags, listing, personality);
    }

    /**
     * The same plot under a new owner, with the member list and the bans carried over.
     *
     * <p>A sale hands over what was built and everybody who was working on it. Two people move: the new
     * owner comes off the member list, because owning is not a grade, and the old owner is not put onto it.
     * A seller who kept build rights on a plot they sold is a surprise nobody asked for, and the buyer can
     * grant them back in one command if that is what both of them wanted.
     */
    public Plot ownedBy(UUID newOwner, Instant when) {
        Objects.requireNonNull(newOwner, "newOwner");
        Objects.requireNonNull(when, "when");
        Map<UUID, Set<TrustGrade>> changed = new LinkedHashMap<>(members);
        changed.remove(newOwner);
        Set<UUID> bans = new LinkedHashSet<>(banned);
        bans.remove(newOwner);
        return new Plot(id, newOwner, name, when, changed, bans, flags, listing, personality);
    }

    /** The same plot presenting itself differently: a tag added, the gate closed, the gallery told to look away. */
    public Plot withListing(PlotListing changed) {
        Objects.requireNonNull(changed, "changed");
        return new Plot(id, owner, name, claimedAt, members, banned, flags, changed, personality);
    }

    /** The same plot feeling different to stand in: a disc, an ambience, an hour, a sky. */
    public Plot withPersonality(Personality changed) {
        Objects.requireNonNull(changed, "changed");
        return new Plot(id, owner, name, claimedAt, members, banned, flags, listing, changed);
    }

    /** Whether {@code player} may arrive here, which is the policy and the ban list together. */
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
