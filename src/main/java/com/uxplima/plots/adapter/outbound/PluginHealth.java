package com.uxplima.plots.adapter.outbound;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.uxplima.plots.application.FeaturePlots;
import com.uxplima.plots.application.GenerateAhead;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class PluginHealth {

    private PluginHealth() {}

    public static HealthCheck configuration(IntSupplier nameMaxLength) {
        return check("configuration", () -> {
            int limit = nameMaxLength.getAsInt();
            return limit < 1
                    ? HealthResult.fail(Keys.DOCTOR_CONFIGURATION_BAD, "limit", limit)
                    : HealthResult.ok(Keys.DOCTOR_CONFIGURATION_READ, "limit", limit);
        });
    }

    public static HealthCheck worlds(IntSupplier read) {
        return worlds(read, () -> 0);
    }

    public static HealthCheck worlds(IntSupplier read, IntSupplier reachable) {
        return check("worlds", () -> {
            int count = read.getAsInt();
            if (count > 0) {
                return HealthResult.ok(Keys.DOCTOR_WORLDS_READ, "count", count);
            }
            int elsewhere = reachable.getAsInt();
            return elsewhere > 0
                    ? HealthResult.ok(Keys.DOCTOR_WORLDS_ELSEWHERE, "elsewhere", elsewhere)
                    : HealthResult.fail(Keys.DOCTOR_WORLDS_NONE);
        });
    }

    public static HealthCheck worldShapes(Supplier<List<String>> refused) {
        return check("world shapes", () -> {
            List<String> named = refused.get();
            return named.isEmpty()
                    ? HealthResult.ok(Keys.DOCTOR_WORLD_SHAPES_FINE)
                    : HealthResult.warn(Keys.DOCTOR_WORLD_SHAPES_CHANGED, "named", String.join(", ", named));
        });
    }

    public static HealthCheck shopOffers(Supplier<List<String>> soldButUnknown) {
        return shopOffers(soldButUnknown, () -> false);
    }

    public static HealthCheck shopOffers(
            Supplier<List<String>> soldButUnknown, java.util.function.BooleanSupplier worldsAreElsewhere) {
        return check("shop offers", () -> {
            if (worldsAreElsewhere.getAsBoolean()) {
                return HealthResult.ok(Keys.DOCTOR_SHOP_OFFERS_ELSEWHERE);
            }
            List<String> named = soldButUnknown.get();
            return named.isEmpty()
                    ? HealthResult.ok(Keys.DOCTOR_SHOP_OFFERS_FINE)
                    : HealthResult.warn(Keys.DOCTOR_SHOP_OFFERS_UNUSABLE, "named", String.join(", ", named));
        });
    }

    public static HealthCheck whatIsHeld(
            Supplier<Integer> pictures, Supplier<Integer> unlocked, Supplier<Integer> followed) {
        return check(
                "what is held",
                () -> HealthResult.ok(
                        Keys.DOCTOR_WHAT_IS_HELD_COUNT,
                        "pictures",
                        pictures.get(),
                        "unlocked",
                        unlocked.get(),
                        "followed",
                        followed.get()));
    }

    public static HealthCheck estate(Supplier<java.util.Optional<Long>> lastSeen) {
        return check(
                "estate",
                () -> lastSeen.get()
                        .map(mark -> HealthResult.ok(Keys.DOCTOR_ESTATE_LAST, "mark", mark))
                        .orElseGet(() -> HealthResult.ok(Keys.DOCTOR_ESTATE_ALONE)));
    }

    public static HealthCheck noteFilter(Supplier<java.util.Optional<String>> filteredBy) {
        return check(
                "guestbook filter",
                () -> filteredBy
                        .get()
                        .map(plugin -> HealthResult.ok(Keys.DOCTOR_GUESTBOOK_FILTER_FILTERED, "plugin", plugin))
                        .orElseGet(() -> HealthResult.ok(Keys.DOCTOR_GUESTBOOK_FILTER_NONE)));
    }

    public static HealthCheck gameModes(Supplier<Optional<String>> forcing) {
        return check(
                "game modes",
                () -> forcing.get()
                        .map(said -> HealthResult.ok(said))
                        .orElseGet(() -> HealthResult.ok(Keys.DOCTOR_GAME_MODES_NONE)));
    }

    public static HealthCheck generatingAhead(Supplier<List<GenerateAhead.Progress>> progress) {
        return check("generating ahead", () -> {
            List<GenerateAhead.Progress> worlds = progress.get();
            return worlds.isEmpty()
                    ? HealthResult.ok(Keys.DOCTOR_GENERATING_AHEAD_NONE)
                    : HealthResult.ok(
                            Keys.DOCTOR_GENERATING_AHEAD_PROGRESS,
                            "worlds",
                            joined(worlds.stream()
                                    .map(world -> world.world() + " " + world.done() + "/" + world.total())),
                            "stopped",
                            joined(worlds.stream()
                                    .filter(GenerateAhead.Progress::stopped)
                                    .map(GenerateAhead.Progress::world)),
                            "waiting",
                            joined(worlds.stream()
                                    .filter(world -> world.waiting() && !world.stopped())
                                    .map(GenerateAhead.Progress::world)));
        });
    }

    private static String joined(Stream<String> names) {
        String all = names.collect(Collectors.joining(", "));
        return all.isEmpty() ? "-" : all;
    }

    public static HealthCheck galleryRows(Supplier<Optional<FeaturePlots.Taken>> taken) {
        return check(
                "gallery rows",
                () -> taken.get()
                        .map(rows -> HealthResult.ok(
                                Keys.DOCTOR_GALLERY_ROWS_TAKEN,
                                "pinned",
                                rows.pinned(),
                                "pinned-slots",
                                rows.pinnedSlots(),
                                "sponsored",
                                rows.sponsored(),
                                "sponsored-slots",
                                rows.sponsoredSlots()))
                        .orElseGet(() -> HealthResult.ok(Keys.DOCTOR_GALLERY_ROWS_NOT_READY)));
    }

    public static HealthCheck worldEdits(
            Supplier<HealthResult> held, java.util.function.BooleanSupplier refusedEverywhere) {
        return check(
                "world edits",
                () -> refusedEverywhere.getAsBoolean()
                        ? HealthResult.warn(Keys.DOCTOR_WORLD_EDITS_REFUSED)
                        : held.get());
    }

    public static HealthResult noWorldEditor() {
        return HealthResult.ok(Keys.DOCTOR_WORLD_EDITS_ABSENT);
    }

    public static HealthResult worldEditor(String editor, long guarded, long worlds) {
        return HealthResult.ok(Keys.DOCTOR_WORLD_EDITS_HELD, "editor", editor, "guarded", guarded, "worlds", worlds);
    }

    public static HealthCheck boardPosts(IntSupplier planted, IntSupplier lines) {
        return check("boards standing", () -> {
            int posts = planted.getAsInt();
            return posts == 0
                    ? HealthResult.ok(Keys.DOCTOR_BOARDS_STANDING_NONE)
                    : HealthResult.ok(Keys.DOCTOR_BOARDS_STANDING_PLACED, "posts", posts, "lines", lines.getAsInt());
        });
    }

    public static HealthCheck honours(IntSupplier honoured) {
        return check("honours", () -> {
            int plots = honoured.getAsInt();
            return plots == 0
                    ? HealthResult.ok(Keys.DOCTOR_HONOURS_NONE)
                    : HealthResult.ok(Keys.DOCTOR_HONOURS_WON, "plots", plots);
        });
    }

    public static HealthCheck storage(BooleanSupplier answers, Supplier<String> where) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok(Keys.DOCTOR_STORAGE_ANSWERED, "where", where.get())
                        : HealthResult.fail(Keys.DOCTOR_STORAGE_SILENT));
    }

    public static HealthCheck plots(IntSupplier loaded) {
        return check("plots", () -> HealthResult.ok(Keys.DOCTOR_PLOTS_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck redstone(IntSupplier watching) {
        return check("redstone", () -> HealthResult.ok(Keys.DOCTOR_REDSTONE_WATCHED, "watching", watching.getAsInt()));
    }

    public static HealthCheck work(IntSupplier busy) {
        return check("work", () -> HealthResult.ok(Keys.DOCTOR_WORK_BUSY, "busy", busy.getAsInt()));
    }

    public static HealthCheck windows(IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail(Keys.DOCTOR_WINDOWS_NONE)
                    : HealthResult.ok(Keys.DOCTOR_WINDOWS_READ, "count", count);
        });
    }

    public static HealthCheck visits(IntSupplier loaded) {
        return check("visits", () -> HealthResult.ok(Keys.DOCTOR_VISITS_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck tags(IntSupplier offered) {
        return check("tags", () -> {
            int count = offered.getAsInt();
            return count == 0
                    ? HealthResult.warn(Keys.DOCTOR_TAGS_NONE)
                    : HealthResult.ok(Keys.DOCTOR_TAGS_READ, "count", count);
        });
    }

    public static HealthCheck notes(IntSupplier loaded) {
        return check("guestbook", () -> HealthResult.ok(Keys.DOCTOR_GUESTBOOK_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck currencies(IntSupplier declared, IntSupplier ready) {
        return check("currencies", () -> {
            int all = declared.getAsInt();
            int usable = ready.getAsInt();
            if (all == 0) {
                return HealthResult.fail(Keys.DOCTOR_CURRENCIES_NONE);
            }
            return usable == 0
                    ? HealthResult.warn(Keys.DOCTOR_CURRENCIES_NOT_READY, "all", all)
                    : HealthResult.ok(Keys.DOCTOR_CURRENCIES_READY, "usable", usable, "all", all);
        });
    }

    public static HealthCheck tips(IntSupplier loaded) {
        return check("tips", () -> HealthResult.ok(Keys.DOCTOR_TIPS_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck placeholders(BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok(Keys.DOCTOR_PLACEHOLDERS_PUBLISHED)
                        : HealthResult.warn(Keys.DOCTOR_PLACEHOLDERS_ABSENT));
    }

    public static HealthCheck sessions(IntSupplier running) {
        return check("sessions", () -> HealthResult.ok(Keys.DOCTOR_SESSIONS_OPEN, "running", running.getAsInt()));
    }

    public static HealthCheck contests(IntSupplier read) {
        return check("contests", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.warn(Keys.DOCTOR_CONTESTS_NONE)
                    : HealthResult.ok(Keys.DOCTOR_CONTESTS_READ, "count", count);
        });
    }

    public static HealthCheck entries(IntSupplier loaded) {
        return check("entries", () -> HealthResult.ok(Keys.DOCTOR_ENTRIES_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck contestVotes(IntSupplier loaded) {
        return check(
                "contest votes", () -> HealthResult.ok(Keys.DOCTOR_CONTEST_VOTES_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck contestResults(IntSupplier loaded) {
        return check(
                "contest results",
                () -> HealthResult.ok(Keys.DOCTOR_CONTEST_RESULTS_LOADED, "loaded", loaded.getAsInt()));
    }

    public static HealthCheck levels(IntSupplier highest) {
        return check("levels", () -> HealthResult.ok(Keys.DOCTOR_LEVELS_READ, "highest", highest.getAsInt()));
    }

    public static HealthCheck reports(IntSupplier waiting) {
        return check("reports", () -> {
            int open = waiting.getAsInt();
            return open > 25
                    ? HealthResult.warn(Keys.DOCTOR_REPORTS_MANY, "open", open)
                    : HealthResult.ok(Keys.DOCTOR_REPORTS_WAITING, "open", open);
        });
    }

    public static HealthCheck estateWorlds(IntSupplier known) {
        return check(
                "estate worlds", () -> HealthResult.ok(Keys.DOCTOR_ESTATE_WORLDS_REACHABLE, "known", known.getAsInt()));
    }

    public static HealthCheck estate(Supplier<String> transport, java.util.function.BooleanSupplier up) {
        return check("network", () -> {
            String named = transport.get();
            if ("none".equals(named)) {
                return HealthResult.ok(Keys.DOCTOR_NETWORK_ALONE);
            }
            return up.getAsBoolean()
                    ? HealthResult.ok(Keys.DOCTOR_NETWORK_UP, "named", named)
                    : HealthResult.warn(Keys.DOCTOR_NETWORK_DOWN, "named", named);
        });
    }

    public static HealthCheck discord(IntSupplier wired, int howMany, IntSupplier watched) {
        return check(
                "discord",
                () -> HealthResult.ok(
                        Keys.DOCTOR_DISCORD_COUNT,
                        "wired",
                        wired.getAsInt(),
                        "how-many",
                        howMany,
                        "watched",
                        watched.getAsInt()));
    }

    public static HealthCheck slots(IntSupplier buyers) {
        return check("slots", () -> HealthResult.ok(Keys.DOCTOR_SLOTS_BOUGHT, "buyers", buyers.getAsInt()));
    }

    public static HealthCheck crashItems(IntSupplier on, int howMany) {
        return check(
                "crash items",
                () -> HealthResult.ok(Keys.DOCTOR_CRASH_ITEMS_ON, "on", on.getAsInt(), "how-many", howMany));
    }

    public static HealthCheck templates(IntSupplier kept) {
        return check("templates", () -> HealthResult.ok(Keys.DOCTOR_TEMPLATES_SAVED, "kept", kept.getAsInt()));
    }

    public static HealthCheck merges(IntSupplier joined) {
        return check("merges", () -> HealthResult.ok(Keys.DOCTOR_MERGES_MERGED, "joined", joined.getAsInt()));
    }

    public static HealthCheck lettings(IntSupplier offered, IntSupplier tenancies) {
        return check(
                "lettings",
                () -> HealthResult.ok(
                        Keys.DOCTOR_LETTINGS_COUNT, "offered", offered.getAsInt(), "tenancies", tenancies.getAsInt()));
    }

    public static HealthCheck market(IntSupplier listed) {
        return check("market", () -> HealthResult.ok(Keys.DOCTOR_MARKET_LISTED, "listed", listed.getAsInt()));
    }

    public static HealthCheck shop(IntSupplier offered, IntSupplier owned) {
        return check(
                "shop",
                () -> HealthResult.ok(
                        Keys.DOCTOR_SHOP_COUNT, "offered", offered.getAsInt(), "owned", owned.getAsInt()));
    }

    public static HealthCheck signs(IntSupplier lines, IntSupplier standing) {
        return check("signs", () -> {
            if (lines.getAsInt() == 0) {
                return HealthResult.ok(Keys.DOCTOR_SIGNS_NONE);
            }
            return HealthResult.ok(Keys.DOCTOR_SIGNS_SHOWN, "lines", lines.getAsInt(), "standing", standing.getAsInt());
        });
    }

    public static HealthCheck personality(IntSupplier offered, IntSupplier feeling) {
        return check(
                "personality",
                () -> HealthResult.ok(
                        Keys.DOCTOR_PERSONALITY_COUNT, "offered", offered.getAsInt(), "feeling", feeling.getAsInt()));
    }

    public static HealthCheck bars(IntSupplier showing) {
        return check(
                "contest bars", () -> HealthResult.ok(Keys.DOCTOR_CONTEST_BARS_SHOWN, "showing", showing.getAsInt()));
    }

    public static HealthCheck viewing(IntSupplier named, IntSupplier usable) {
        return check("viewing", () -> {
            int wrote = named.getAsInt();
            int free = usable.getAsInt();
            if (wrote == 0) {
                return HealthResult.ok(Keys.DOCTOR_VIEWING_NONE);
            }
            return free == 0
                    ? HealthResult.warn(Keys.DOCTOR_VIEWING_UNUSABLE, "wrote", wrote)
                    : HealthResult.ok(Keys.DOCTOR_VIEWING_USABLE, "free", free, "wrote", wrote);
        });
    }

    public static HealthCheck archive(IntSupplier kept) {
        return check("archive", () -> HealthResult.ok(Keys.DOCTOR_ARCHIVE_SAVED, "kept", kept.getAsInt()));
    }

    public static HealthCheck follows(IntSupplier held, IntSupplier watched) {
        return check(
                "follows",
                () -> HealthResult.ok(
                        Keys.DOCTOR_FOLLOWS_COUNT, "held", held.getAsInt(), "watched", watched.getAsInt()));
    }

    private static HealthCheck check(String name, Supplier<HealthResult> answer) {
        return new HealthCheck() {

            @Override
            public String name() {
                return name;
            }

            @Override
            public HealthResult check() {
                return answer.get();
            }
        };
    }
}
