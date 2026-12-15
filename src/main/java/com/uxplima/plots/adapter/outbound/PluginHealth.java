package com.uxplima.plots.adapter.outbound;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class PluginHealth {

    private PluginHealth() {}

    public static HealthCheck configuration(IntSupplier nameMaxLength) {
        return check("configuration", () -> {
            int limit = nameMaxLength.getAsInt();
            return limit < 1
                    ? HealthResult.fail("the configuration did not read: a plot name may be " + limit
                            + " characters long, which is not a length")
                    : HealthResult.ok("read, and a plot name takes " + limit + " characters");
        });
    }

    public static HealthCheck worlds(IntSupplier read) {
        return worlds(read, () -> 0);
    }

    public static HealthCheck worlds(IntSupplier read, IntSupplier reachable) {
        return check("worlds", () -> {
            int count = read.getAsInt();
            if (count > 0) {
                return HealthResult.ok(count + " read");
            }
            int elsewhere = reachable.getAsInt();
            return elsewhere > 0
                    ? HealthResult.ok("none on this server, " + elsewhere + " on the rest of the network")
                    : HealthResult.fail("no plot world was read, so every plot command has nowhere to answer about");
        });
    }

    public static HealthCheck worldShapes(Supplier<List<String>> refused) {
        return check("world shapes", () -> {
            List<String> named = refused.get();
            return named.isEmpty()
                    ? HealthResult.ok("every world runs on the shape its file asks for")
                    : HealthResult.warn(String.join(", ", named)
                            + " changed size after being generated, so each runs on what is in its ground"
                            + " and not on what its file says. A different size needs a new world");
        });
    }

    public static HealthCheck shopOffers(Supplier<List<String>> soldButUnknown) {
        return shopOffers(soldButUnknown, () -> false);
    }

    public static HealthCheck shopOffers(
            Supplier<List<String>> soldButUnknown, java.util.function.BooleanSupplier worldsAreElsewhere) {
        return check("shop offers", () -> {
            if (worldsAreElsewhere.getAsBoolean()) {
                return HealthResult.ok("the worlds that offer what is sold here are on other servers");
            }
            List<String> named = soldButUnknown.get();
            return named.isEmpty()
                    ? HealthResult.ok("everything on sale is something a plot can wear")
                    : HealthResult.warn(String.join(", ", named)
                            + " are on sale and no world offers them. Somebody who buys one pays for an"
                            + " unlock nothing reads, and it looks to them like the purchase failed");
        });
    }

    public static HealthCheck whatIsHeld(
            Supplier<Integer> waitingToBePhotographed,
            Supplier<Integer> heldOpenByStaff,
            Supplier<Integer> beingFollowed) {
        return check(
                "what is held",
                () -> HealthResult.ok(waitingToBePhotographed.get() + " plots waiting for a picture, "
                        + heldOpenByStaff.get() + " unlocked by hand, " + beingFollowed.get() + " players followed"));
    }

    public static HealthCheck estate(Supplier<java.util.Optional<Long>> lastSeen) {
        return check(
                "estate",
                () -> lastSeen.get()
                        .map(mark -> HealthResult.ok("the last change this server dealt with is number " + mark))
                        .orElseGet(() -> HealthResult.ok("this server is on its own, so there is nothing to hear")));
    }

    public static HealthCheck noteFilter(Supplier<java.util.Optional<String>> filteredBy) {
        return check(
                "guestbook filter",
                () -> filteredBy
                        .get()
                        .map(plugin -> HealthResult.ok("notes are read by " + plugin + " before they are written"))
                        .orElseGet(() -> HealthResult.ok("nothing is filtering notes, so they are written as typed")));
    }

    public static HealthCheck gameModes(Supplier<Optional<String>> forcing) {
        return check(
                "game modes",
                () -> forcing.get()
                        .map(said -> HealthResult.ok(said))
                        .orElseGet(() -> HealthResult.ok("no world changes anybody's game mode")));
    }

    public static HealthCheck generatingAhead(Supplier<List<String>> progress) {
        return check("generating ahead", () -> {
            List<String> said = progress.get();
            return said.isEmpty()
                    ? HealthResult.ok("no world generates ahead of its players")
                    : HealthResult.ok(String.join(", ", said));
        });
    }

    public static HealthCheck galleryRows(Supplier<String> said) {
        return check("gallery rows", () -> HealthResult.ok(said.get()));
    }

    public static HealthCheck worldEdits(Supplier<String> said) {
        return worldEdits(said, () -> false);
    }

    public static HealthCheck worldEdits(Supplier<String> said, java.util.function.BooleanSupplier refusedEverywhere) {
        return check(
                "world edits",
                () -> refusedEverywhere.getAsBoolean()
                        ? HealthResult.warn(
                                "FastAsyncWorldEdit refuses every edit outside a region registered with it, and"
                                        + " plots could not register one, so no player can edit in a plot world. Set"
                                        + " region-restrictions to false in its config.yml: this plugin holds an edit"
                                        + " inside the plot itself")
                        : HealthResult.ok(said.get()));
    }

    public static String worldEditSaying(String editor, long guarded, long worlds) {
        return editor + " is here, and " + guarded + " of " + worlds + " worlds hold its edits inside a plot";
    }

    public static HealthCheck boardPosts(IntSupplier planted, IntSupplier lines) {
        return check("boards standing", () -> {
            int posts = planted.getAsInt();
            return posts == 0
                    ? HealthResult.ok("no board is planted in the world")
                    : HealthResult.ok(posts + " planted, " + lines.getAsInt() + " lines standing");
        });
    }

    public static HealthCheck honours(IntSupplier honoured) {
        return check("honours", () -> {
            int plots = honoured.getAsInt();
            return plots == 0
                    ? HealthResult.ok("no plot has won an honoured place yet")
                    : HealthResult.ok(plots + " plots have won something");
        });
    }

    public static HealthCheck storage(BooleanSupplier answers, Supplier<String> where) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok(where.get())
                        : HealthResult.fail("the storage did not answer, so nothing can be read or written"));
    }

    public static HealthCheck plots(IntSupplier loaded) {
        return check("plots", () -> HealthResult.ok(loaded.getAsInt() + " claimed and loaded"));
    }

    public static HealthCheck redstone(IntSupplier watching) {
        return check("redstone", () -> HealthResult.ok(watching.getAsInt() + " plots being counted"));
    }

    public static HealthCheck work(IntSupplier busy) {
        return check("work", () -> HealthResult.ok(busy.getAsInt() + " plots being worked on"));
    }

    public static HealthCheck windows(IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail("no window was read, so nothing this plugin draws will open")
                    : HealthResult.ok(count + " read");
        });
    }

    public static HealthCheck visits(IntSupplier loaded) {
        return check("visits", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    public static HealthCheck tags(IntSupplier offered) {
        return check("tags", () -> {
            int count = offered.getAsInt();
            return count == 0
                    ? HealthResult.warn(
                            "no tag was read, so no plot can say what it is and the gallery" + " cannot be filtered")
                    : HealthResult.ok(count + " offered");
        });
    }

    public static HealthCheck notes(IntSupplier loaded) {
        return check("guestbook", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    public static HealthCheck currencies(IntSupplier declared, IntSupplier ready) {
        return check("currencies", () -> {
            int all = declared.getAsInt();
            int usable = ready.getAsInt();
            if (all == 0) {
                return HealthResult.fail(
                        "no currency was read, so every price names money this server" + " does not have");
            }
            return usable == 0
                    ? HealthResult.warn(all + " declared and none of them ready")
                    : HealthResult.ok(usable + " of " + all + " ready");
        });
    }

    public static HealthCheck tips(IntSupplier loaded) {
        return check("tips", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    public static HealthCheck placeholders(BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok("published")
                        : HealthResult.warn("PlaceholderAPI is not on this server, so our placeholders publish"
                                + " nothing: every other part of the plugin works"));
    }

    public static HealthCheck sessions(IntSupplier running) {
        return check("sessions", () -> HealthResult.ok(running.getAsInt() + " open"));
    }

    public static HealthCheck contests(IntSupplier read) {
        return check("contests", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.warn("no contest was read, so nothing is announced and nothing can be entered")
                    : HealthResult.ok(count + " read");
        });
    }

    public static HealthCheck entries(IntSupplier loaded) {
        return check("entries", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    public static HealthCheck contestVotes(IntSupplier loaded) {
        return check("contest votes", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    public static HealthCheck contestResults(IntSupplier loaded) {
        return check("contest results", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    public static HealthCheck levels(IntSupplier highest) {
        return check("levels", () -> HealthResult.ok(highest.getAsInt() + " on the ladder"));
    }

    public static HealthCheck reports(IntSupplier waiting) {
        return check("reports", () -> {
            int open = waiting.getAsInt();
            return open > 25
                    ? HealthResult.warn(open + " waiting, which is more than anybody works through in a sitting")
                    : HealthResult.ok(open + " waiting");
        });
    }

    public static HealthCheck estateWorlds(IntSupplier known) {
        return check("estate worlds", () -> HealthResult.ok(known.getAsInt() + " reachable"));
    }

    public static HealthCheck estate(Supplier<String> transport, java.util.function.BooleanSupplier up) {
        return check("network", () -> {
            String named = transport.get();
            if ("none".equals(named)) {
                return HealthResult.ok("this server is on its own");
            }
            return up.getAsBoolean()
                    ? HealthResult.ok(named + ", and the wire is up")
                    : HealthResult.warn(named + ", and the wire is down: the boards here will go stale");
        });
    }

    public static HealthCheck discord(IntSupplier wired, int howMany, IntSupplier watched) {
        return check(
                "discord",
                () -> HealthResult.ok(wired.getAsInt() + " of " + howMany + " events wired, " + watched.getAsInt()
                        + " contests watched"));
    }

    public static HealthCheck slots(IntSupplier buyers) {
        return check("slots", () -> HealthResult.ok(buyers.getAsInt() + " players have bought one"));
    }

    public static HealthCheck crashItems(IntSupplier on, int howMany) {
        return check("crash items", () -> HealthResult.ok(on.getAsInt() + " of " + howMany + " rules on"));
    }

    public static HealthCheck templates(IntSupplier kept) {
        return check("templates", () -> HealthResult.ok(kept.getAsInt() + " layouts kept"));
    }

    public static HealthCheck merges(IntSupplier joined) {
        return check("merges", () -> HealthResult.ok(joined.getAsInt() + " plots held as one"));
    }

    public static HealthCheck lettings(IntSupplier offered, IntSupplier tenancies) {
        return check(
                "lettings",
                () -> HealthResult.ok(offered.getAsInt() + " up to rent, " + tenancies.getAsInt() + " tenancies"));
    }

    public static HealthCheck market(IntSupplier listed) {
        return check("market", () -> HealthResult.ok(listed.getAsInt() + " plots for sale"));
    }

    public static HealthCheck shop(IntSupplier offered, IntSupplier owned) {
        return check("shop", () -> HealthResult.ok(offered.getAsInt() + " on offer, " + owned.getAsInt() + " owned"));
    }

    public static HealthCheck signs(IntSupplier lines, IntSupplier standing) {
        return check("signs", () -> {
            if (lines.getAsInt() == 0) {
                return HealthResult.ok("none written, so no plot wears one");
            }
            return HealthResult.ok(lines.getAsInt() + " lines, " + standing.getAsInt() + " in the air");
        });
    }

    public static HealthCheck personality(IntSupplier offered, IntSupplier feeling) {
        return check(
                "personality",
                () -> HealthResult.ok(offered.getAsInt() + " on offer, " + feeling.getAsInt() + " being sent"));
    }

    public static HealthCheck bars(IntSupplier showing) {
        return check("contest bars", () -> HealthResult.ok(showing.getAsInt() + " on screens"));
    }

    public static HealthCheck viewing(IntSupplier named, IntSupplier usable) {
        return check("viewing", () -> {
            int wrote = named.getAsInt();
            int free = usable.getAsInt();
            if (wrote == 0) {
                return HealthResult.ok("none set aside, so a kept build is not put up in place");
            }
            return free == 0
                    ? HealthResult.warn(wrote + " set aside and none usable: somebody owns them, or their"
                            + " world is not a plot world")
                    : HealthResult.ok(free + " of " + wrote + " set aside");
        });
    }

    public static HealthCheck archive(IntSupplier kept) {
        return check("archive", () -> HealthResult.ok(kept.getAsInt() + " builds kept"));
    }

    public static HealthCheck follows(IntSupplier held, IntSupplier watched) {
        return check("follows", () -> HealthResult.ok(held.getAsInt() + " held, " + watched.getAsInt() + " watched"));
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
