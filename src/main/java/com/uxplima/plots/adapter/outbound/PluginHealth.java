package com.uxplima.plots.adapter.outbound;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

/**
 * The things that can be wrong with this plugin, each answering in one line.
 *
 * <p>Everything this plugin could not read at boot went to the console and nowhere else. An operator who
 * was not watching it, or who is not the person with access to it, had no way to ask again, and the only
 * way to find out was to notice.
 *
 * <p>Each check takes what it reads as a supplier rather than the object it reads from, so the checks are
 * this plugin's own rules and the wiring stays in the composition root. Every one is read only, and a
 * storage check opens a connection, which is why the whole run is on the async lane.
 */
public final class PluginHealth {

    private PluginHealth() {}

    /**
     * Whether {@code config.conf} was read into a snapshot at all.
     *
     * <p>It is the first thing to fail and the last thing anybody suspects. A file that did not parse
     * leaves the plugin on its compiled defaults, which is a server running settings nobody wrote and no
     * line anywhere saying so. The check reads one value out of the live snapshot rather than a flag, so
     * it answers about the object the rest of the plugin is actually using.
     */
    public static HealthCheck configuration(IntSupplier nameMaxLength) {
        return check("configuration", () -> {
            int limit = nameMaxLength.getAsInt();
            return limit < 1
                    ? HealthResult.fail("the configuration did not read: a plot name may be " + limit
                            + " characters long, which is not a length")
                    : HealthResult.ok("read, and a plot name takes " + limit + " characters");
        });
    }

    /**
     * How many plot worlds were read.
     *
     * <p>None is a failure and not a warning. A plot plugin with no world is a plugin whose every command
     * refuses, and the usual cause is one line in one file rather than anything an operator would look for.
     */
    public static HealthCheck worlds(IntSupplier read) {
        return worlds(read, () -> 0);
    }

    /**
     * The same, on a server in a network, where a plot world may live on another server.
     *
     * <p>A server that holds no plot world and reaches one elsewhere is a lobby or a hub, and it is well: a plot
     * command sends the player to the server the world is on. It read as a failure on every such server.
     *
     * @param reachable how many plot worlds the network knows of, this server's own among them
     */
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

    /**
     * Whether every world is running on the shape its file asks for.
     *
     * <p>A warning rather than a failure. A world whose file was edited after it was generated runs on
     * what is in the ground, which is correct and is the whole point, but the operator is looking at a
     * file that does not describe their server. Named one by one, because the fix is to put one file back
     * or to make one new world, and neither is findable from a count.
     */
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

    /**
     * Whether everything the shop sells is something a plot can actually wear.
     *
     * <p>A price list and the thing it prices live in two files on purpose: a world says what a floor is
     * made of, and the shop says what it costs. The price of that is a name that has to match, and a name
     * that does not is money taken for an unlock nothing will ever read.
     *
     * <p>Nobody finds this from inside the game. The shop draws the row, the wallet takes the money, the
     * unlock is written, and the floor is still not on the list when they type the command. It looks like
     * the purchase failed and it did not.
     */
    public static HealthCheck shopOffers(Supplier<List<String>> soldButUnknown) {
        return shopOffers(soldButUnknown, () -> false);
    }

    /**
     * The same, on a server that holds no plot world of its own: the worlds that offer what is sold are on other
     * servers, and a shop here is selling for them.
     */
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

    /**
     * What the plugin is holding in memory that nobody would otherwise see.
     *
     * <p>Four numbers, each of them a thing this plugin keeps between ticks and none of them visible from
     * inside the game. A set that grows and is never drained, a lock somebody lifted and forgot, a roster
     * that outlived the players in it: each reads as the plugin behaving oddly and none of them reads as
     * itself.
     *
     * <p>One line rather than four checks, because an operator reading a doctor wants a shape and not a
     * spreadsheet. Any of them being surprising is what sends them looking.
     *
     * @param waitingToBePhotographed plots built on since the last scheduled sweep
     * @param heldOpenByStaff contest entries a member of staff has unlocked by hand
     * @param beingFollowed players whose position is being tracked for the plots they stand in
     */
    public static HealthCheck whatIsHeld(
            Supplier<Integer> waitingToBePhotographed,
            Supplier<Integer> heldOpenByStaff,
            Supplier<Integer> beingFollowed) {
        return check(
                "what is held",
                () -> HealthResult.ok(waitingToBePhotographed.get() + " plots waiting for a picture, "
                        + heldOpenByStaff.get() + " unlocked by hand, " + beingFollowed.get() + " players followed"));
    }

    /**
     * Whether this server is still hearing from the rest of the estate.
     *
     * <p>A network that has stopped talking looks exactly like a network with nothing to say. Every plot
     * still works, every command still answers, and the only symptom is that a plot claimed on one server
     * is claimable again on another an hour later. <b>The mark is the sign of life</b>: an operator who can
     * see it has not moved knows where to look, and one who cannot spends the afternoon on the wrong
     * plugin.
     *
     * @param lastSeen the newest change this server has dealt with, or nothing on a server on its own
     */
    public static HealthCheck estate(Supplier<java.util.Optional<Long>> lastSeen) {
        return check(
                "estate",
                () -> lastSeen.get()
                        .map(mark -> HealthResult.ok("the last change this server dealt with is number " + mark))
                        .orElseGet(() -> HealthResult.ok("this server is on its own, so there is nothing to hear")));
    }

    /**
     * Whether anything on this server reads a guestbook note before it is written.
     *
     * <p>Worth a line because a hook is invisible from inside the game. An operator who installed a
     * filtering plugin and sees nothing here has installed it and it is not registering itself, and there
     * is no other way to find that out short of typing something rude on somebody's plot.
     */
    public static HealthCheck noteFilter(Supplier<java.util.Optional<String>> filteredBy) {
        return check(
                "guestbook filter",
                () -> filteredBy
                        .get()
                        .map(plugin -> HealthResult.ok("notes are read by " + plugin + " before they are written"))
                        .orElseGet(() -> HealthResult.ok("nothing is filtering notes, so they are written as typed")));
    }

    /**
     * Which worlds put people into a game mode.
     *
     * <p>Never a failure and never a warning. It is here because it is the setting an operator forgets
     * they wrote: somebody arrives in a world and finds themselves in creative, and the only place that
     * says why is one line in one world file. One line in the doctor answers it in a second.
     */
    public static HealthCheck gameModes(Supplier<Optional<String>> forcing) {
        return check(
                "game modes",
                () -> forcing.get()
                        .map(said -> HealthResult.ok(said))
                        .orElseGet(() -> HealthResult.ok("no world changes anybody's game mode")));
    }

    /**
     * How far each world has got generating ahead.
     *
     * <p>Never a failure. A job that is waiting for the server is a job doing exactly what it was built to
     * do, and saying so is the point: an operator who turned it on three weeks ago and forgot has one
     * place to see that it is still running and how much is left.
     */
    public static HealthCheck generatingAhead(Supplier<List<String>> progress) {
        return check("generating ahead", () -> {
            List<String> said = progress.get();
            return said.isEmpty()
                    ? HealthResult.ok("no world generates ahead of its players")
                    : HealthResult.ok(String.join(", ", said));
        });
    }

    /**
     * How full the gallery's two rows are.
     *
     * <p>Never a failure. It is here because a paid row that has been full for a month is a row nobody
     * can buy into, and the operator finds that out from a player complaining rather than from anything
     * they could look at.
     */
    public static HealthCheck galleryRows(Supplier<String> said) {
        return check("gallery rows", () -> HealthResult.ok(said.get()));
    }

    /**
     * Whether a world editor is here, and whether its edits are being held.
     *
     * <p>Never a failure. A server with no editor needs no boundary, and the answer an operator wants is
     * which of the two they are: an edit that walks over a plot is the loudest complaint this plugin can
     * produce, and the first thing to ask is whether anything was ever guarding it.
     */
    public static HealthCheck worldEdits(Supplier<String> said) {
        return worldEdits(said, () -> false);
    }

    /**
     * The same, warning when FastAsyncWorldEdit's own rule refuses every edit a player makes in a plot world.
     *
     * <p>Its {@code region-restrictions} switch allows an edit only inside a region a protection plugin registered with
     * it. This plugin names the plot a player may build on, and when that could not be registered, with the switch on
     * as it ships, a player's every edit is refused without a word to them.
     */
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

    /**
     * What the world edits line says about the editor that is installed.
     *
     * <p>The same sentence for either editor. The guard is only reported available when it really holds
     * the editor that is installed: FastAsyncWorldEdit's edits are asked chunk by chunk from inside its own
     * queue, and a FastAsyncWorldEdit the library cannot ride along with is reported as no editor at all,
     * which is the line above this one rather than a count of worlds that would hold nothing.
     */
    public static String worldEditSaying(String editor, long guarded, long worlds) {
        return editor + " is here, and " + guarded + " of " + worlds + " worlds hold its edits inside a plot";
    }

    /**
     * How many boards are standing in the world, and how many lines they are.
     *
     * <p>Never a failure. A post in a world the server has not loaded is not drawn and says nothing about
     * itself, so the count is the only place an operator can see that the board they planted last month
     * is not up.
     */
    public static HealthCheck boardPosts(IntSupplier planted, IntSupplier lines) {
        return check("boards standing", () -> {
            int posts = planted.getAsInt();
            return posts == 0
                    ? HealthResult.ok("no board is planted in the world")
                    : HealthResult.ok(posts + " planted, " + lines.getAsInt() + " lines standing");
        });
    }

    /**
     * How many plots have won something.
     *
     * <p>Never a failure. It is here because an operator who prices no place at all has a board and a
     * hologram line that are empty on every plot, and nothing else anywhere says why.
     */
    public static HealthCheck honours(IntSupplier honoured) {
        return check("honours", () -> {
            int plots = honoured.getAsInt();
            return plots == 0
                    ? HealthResult.ok("no plot has won an honoured place yet")
                    : HealthResult.ok(plots + " plots have won something");
        });
    }

    /**
     * Whether the database answers at all.
     *
     * <p>It is the one failure that is every other symptom at once: no plot loads, no claim is written and
     * the window that would have said so is the window that cannot draw. The check opens a connection,
     * which is why the whole doctor run is on the async lane.
     */
    public static HealthCheck storage(BooleanSupplier answers) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok("the storage answered")
                        : HealthResult.fail("the storage did not answer, so nothing can be read or written"));
    }

    /**
     * How many claimed plots are held in memory.
     *
     * <p>None is not a failure: a server that has just installed this has no plots and that is correct. It
     * is worth reporting because it is the number an operator checks when they suspect the plugin is
     * pointed at the wrong database, and it is the one number nothing else shows them.
     */
    public static HealthCheck plots(IntSupplier loaded) {
        return check("plots", () -> HealthResult.ok(loaded.getAsInt() + " claimed and loaded"));
    }

    /**
     * How many plots the redstone counter is watching.
     *
     * <p>It reads as a number rather than as a fault, because there is no wrong answer: it is the plots
     * that have changed a redstone block lately. It is here because an operator hunting a slow server has
     * no other way to see that this plugin is counting at all.
     */
    public static HealthCheck redstone(IntSupplier watching) {
        return check("redstone", () -> HealthResult.ok(watching.getAsInt() + " plots being counted"));
    }

    /**
     * How many plots are having their blocks rewritten right now.
     *
     * <p>Zero is the usual answer and is not a fault. It is reported because a reset that never finishes is
     * otherwise invisible: the plot looks half done and nothing anywhere says a job is still running.
     */
    public static HealthCheck work(IntSupplier busy) {
        return check("work", () -> HealthResult.ok(busy.getAsInt() + " plots being worked on"));
    }

    /**
     * How many windows were read.
     *
     * <p>A window is a file an operator edits on a live server, and a file that did not parse is a menu
     * that does not open with no line anywhere saying why. None is a failure: a plugin whose windows are
     * all gone has buttons that answer in chat instead of drawing.
     */
    public static HealthCheck windows(IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail("no window was read, so nothing this plugin draws will open")
                    : HealthResult.ok(count + " read");
        });
    }

    /**
     * How many visit rows are held.
     *
     * <p>Not a fault at any number. It is here because a gallery that sorts by who has seen what is only as
     * good as this, and an operator who suspects it is not counting has no other way to look.
     */
    public static HealthCheck visits(IntSupplier loaded) {
        return check("visits", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    /**
     * How many words a plot may wear.
     *
     * <p>A warning rather than a failure when there are none: a server can run without tags, and only the
     * gallery is poorer for it. It is still worth saying, because an empty catalogue is almost always a
     * file an operator edited into a shape Configurate could not read.
     */
    public static HealthCheck tags(IntSupplier offered) {
        return check("tags", () -> {
            int count = offered.getAsInt();
            return count == 0
                    ? HealthResult.warn(
                            "no tag was read, so no plot can say what it is and the gallery" + " cannot be filtered")
                    : HealthResult.ok(count + " offered");
        });
    }

    /** How many guestbook notes are loaded. */
    public static HealthCheck notes(IntSupplier loaded) {
        return check("guestbook", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    /**
     * How many ways to pay are declared, and how many of them can be used.
     *
     * <p>A warning rather than a failure when none is ready: a server can run with no economy, and only
     * the things that cost money are poorer for it. Zero declared is a failure, because a file that
     * declares nothing means every price on the server names a currency that does not exist.
     */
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

    /** How many tip totals are loaded. */
    public static HealthCheck tips(IntSupplier loaded) {
        return check("tips", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    /**
     * Whether anybody is listening to what this plugin says about a plot.
     *
     * <p>A warning rather than a failure. Our placeholders read as nothing when PlaceholderAPI is not on
     * the server, every other part of the plugin works, and nothing else anywhere shows it: an operator
     * whose scoreboard is blank has no way to tell that from a placeholder they spelled wrong.
     */
    public static HealthCheck placeholders(BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok("published")
                        : HealthResult.warn("PlaceholderAPI is not on this server, so our placeholders publish"
                                + " nothing: every other part of the plugin works"));
    }

    /** How many plots are open for building right now, which is a live number and never a stored one. */
    public static HealthCheck sessions(IntSupplier running) {
        return check("sessions", () -> HealthResult.ok(running.getAsInt() + " open"));
    }

    /**
     * How many contests are written.
     *
     * <p>A warning at none rather than a failure: a server may run this plugin for its plots alone, and
     * the shipped file is one an operator is expected to delete or rewrite.
     */
    public static HealthCheck contests(IntSupplier read) {
        return check("contests", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.warn("no contest was read, so nothing is announced and nothing can be entered")
                    : HealthResult.ok(count + " read");
        });
    }

    /** How many contest entries are loaded. */
    public static HealthCheck entries(IntSupplier loaded) {
        return check("entries", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    /** How many contest votes are loaded. */
    public static HealthCheck contestVotes(IntSupplier loaded) {
        return check("contest votes", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    /** How many contest places are recorded, which is the only stored half of a contest. */
    public static HealthCheck contestResults(IntSupplier loaded) {
        return check("contest results", () -> HealthResult.ok(loaded.getAsInt() + " loaded"));
    }

    /** How many levels a plot may climb, which is what the ladder file says. */
    public static HealthCheck levels(IntSupplier highest) {
        return check("levels", () -> HealthResult.ok(highest.getAsInt() + " on the ladder"));
    }

    /**
     * How many reports are waiting for somebody.
     *
     * <p>A warning past a queue an operator could work through in a sitting, because a report queue nobody
     * clears is a queue players stop filing into.
     */
    public static HealthCheck reports(IntSupplier waiting) {
        return check("reports", () -> {
            int open = waiting.getAsInt();
            return open > 25
                    ? HealthResult.warn(open + " waiting, which is more than anybody works through in a sitting")
                    : HealthResult.ok(open + " waiting");
        });
    }

    /**
     * How many plot worlds the estate knows about, anywhere.
     *
     * <p>Includes this server's own, so a server on its own reads the number of worlds it runs. It is
     * the line that tells an operator whether the other servers are talking: a network where this reads
     * one is a network that is not one.
     */
    public static HealthCheck estateWorlds(IntSupplier known) {
        return check("estate worlds", () -> HealthResult.ok(known.getAsInt() + " reachable"));
    }

    /**
     * Which transport this server hears the others on, and whether the wire is up.
     *
     * <p>A server on its own reads "none" and is well. A server that named a transport and has no wire is
     * a server whose boards are quietly a week out of date, which is exactly the failure nothing else
     * would ever show.
     */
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

    /**
     * How many Discord events have somewhere to go.
     *
     * <p>Zero is not a warning. It is the shipped file, where every address is empty, and a server that
     * does not use Discord is most servers.
     *
     * <p>The second number is how many contests the phase watch is holding, which is the one part of
     * this that runs whether or not anything is wired: it is what notices a contest opening.
     *
     * <p>No address is ever printed here or anywhere else. A webhook URL is a credential: anybody holding
     * one can post into that channel as the server for ever, and an operator pasting a console line into
     * a support thread must not be handing it out.
     */
    public static HealthCheck discord(IntSupplier wired, int howMany, IntSupplier watched) {
        return check(
                "discord",
                () -> HealthResult.ok(wired.getAsInt() + " of " + howMany + " events wired, " + watched.getAsInt()
                        + " contests watched"));
    }

    /**
     * How many players have bought room for another plot.
     *
     * <p>Only ever climbs, because nothing takes a bought slot back. An operator who wants to undo a
     * purchase gives them a node, which is what nodes are for.
     */
    public static HealthCheck slots(IntSupplier buyers) {
        return check("slots", () -> HealthResult.ok(buyers.getAsInt() + " players have bought one"));
    }

    /**
     * How many of the crash item rules are switched on.
     *
     * <p>Zero is not a warning. It is the shipped file and it is a decision: a server that wants none of
     * this leaves them all off, and the check costs one boolean on the busiest event it has.
     */
    public static HealthCheck crashItems(IntSupplier on, int howMany) {
        return check("crash items", () -> HealthResult.ok(on.getAsInt() + " of " + howMany + " rules on"));
    }

    /**
     * How many layouts the operator keeps.
     *
     * <p>Counted off the folder rather than off anything held, so an operator who drops a file in gets a
     * number that includes it without a reload.
     */
    public static HealthCheck templates(IntSupplier kept) {
        return check("templates", () -> HealthResult.ok(kept.getAsInt() + " layouts kept"));
    }

    /**
     * How many plots are part of a merge.
     *
     * <p>Counted as plots rather than as groups, because that is the number that matters: it is how much
     * of the world is being held as somebody else's single plot.
     */
    public static HealthCheck merges(IntSupplier joined) {
        return check("merges", () -> HealthResult.ok(joined.getAsInt() + " plots held as one"));
    }

    /**
     * How many plots are up to rent, and how many tenancies are held.
     *
     * <p>The second number only ever climbs, and that is right: a tenancy that has run out is kept, so a
     * tenant who comes back next month is offered a renewal rather than a fresh start. An operator
     * reading it as a leak is reading it as the wrong thing.
     */
    public static HealthCheck lettings(IntSupplier offered, IntSupplier tenancies) {
        return check(
                "lettings",
                () -> HealthResult.ok(offered.getAsInt() + " up to rent, " + tenancies.getAsInt() + " tenancies"));
    }

    /**
     * How many plots are on the market.
     *
     * <p>The one number here that can go down in the ordinary course of things, because a sign is not part
     * of a plot's history: it is a thing its owner said this week.
     */
    public static HealthCheck market(IntSupplier listed) {
        return check("market", () -> HealthResult.ok(listed.getAsInt() + " plots for sale"));
    }

    /**
     * How much the shop offers and how much players have bought.
     *
     * <p>Both numbers only ever climb, because nothing deletes an unlock and an operator who takes an
     * entry off the catalogue leaves every row that paid for it. An operator who reads a large second
     * number and a small first one has taken something off the list that people had bought, which is worth
     * knowing before somebody asks why their disc has gone.
     */
    public static HealthCheck shop(IntSupplier offered, IntSupplier owned) {
        return check("shop", () -> HealthResult.ok(offered.getAsInt() + " on offer, " + owned.getAsInt() + " owned"));
    }

    /**
     * How many lines the sign says, and how many signs are in the air.
     *
     * <p>The second number is the one worth reading, and what makes it worth reading is that it is bounded
     * by how many players are online rather than by how many plots exist. An operator who sees it climb
     * with the estate has found a defect this plugin exists to not have.
     *
     * <p>The third is the library's own count of what it is tracking, and it is here to disagree. The two
     * are the same thing counted from two sides, so they match or something has been let go of without
     * being removed, which is an entity nothing owns ticking in a chunk nobody is in.
     *
     * @param lines how many lines the operator wrote
     * @param standing how many signs this plugin thinks are up
     * @param tracked how many the library is tracking
     */
    public static HealthCheck signs(IntSupplier lines, IntSupplier standing, IntSupplier tracked) {
        return check("signs", () -> {
            if (lines.getAsInt() == 0) {
                return HealthResult.ok("none written, so no plot wears one");
            }
            int up = standing.getAsInt();
            int held = tracked.getAsInt();
            String said = lines.getAsInt() + " lines, " + up + " in the air";
            return up == held
                    ? HealthResult.ok(said)
                    : HealthResult.warn(said + ", and the library is tracking " + held + ": one of them has"
                            + " been let go of without being removed");
        });
    }

    /**
     * What an owner may choose about how their plot feels, and how many people are being sent something.
     *
     * <p>Zero on offer is not a warning. It is a server that wants none of this, which the brief says every
     * one of these has to be able to be, and it is what deleting the catalogue file means.
     */
    public static HealthCheck personality(IntSupplier offered, IntSupplier feeling) {
        return check(
                "personality",
                () -> HealthResult.ok(offered.getAsInt() + " on offer, " + feeling.getAsInt() + " being sent"));
    }

    /**
     * How many contest bars are on screens.
     *
     * <p>One per contest and language rather than per player, so this is a small number on every server and
     * an operator who reads a large one has found something worth asking about.
     */
    public static HealthCheck bars(IntSupplier showing) {
        return check("contest bars", () -> HealthResult.ok(showing.getAsInt() + " on screens"));
    }

    /**
     * How many of the set-aside viewing plots this plugin will use.
     *
     * <p>Two zeros, and they mean opposite things. An operator who named none is an operator who decided
     * not to have this, which is the default. An operator who named ten and has none usable has named plots
     * somebody owns or plots in a world this server does not run, and nothing else will ever tell them: the
     * hall of fame keeps working and quietly stops showing anything. Only the second is a warning.
     *
     * @param named how many the operator wrote down
     * @param usable how many of those this plugin will actually write over
     */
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

    /**
     * How many builds are kept for good.
     *
     * <p>Only ever climbs, because nothing here deletes one. An operator watching it stay at zero after a
     * contest has closed is watching an archive that is not being written, which is the failure worth
     * noticing: it is silent, and it is only found out about a year later when somebody opens the hall of
     * fame.
     */
    public static HealthCheck archive(IntSupplier kept) {
        return check("archive", () -> HealthResult.ok(kept.getAsInt() + " builds kept"));
    }

    /**
     * How many follows are loaded, and how many plots the level watch is keeping an eye on.
     *
     * <p>The second number is the one worth reading. It is the size of the sweep that runs on a timer, and
     * it grows with the social graph rather than with the world, so an operator who sees it climb past what
     * their server can carry raises {@code follow.watch-seconds} rather than wondering what is slow.
     */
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
