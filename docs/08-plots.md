# uxmPlots

> What the plugin does, how it does it, and every knob an operator has.
> Read `01-architecture.md` first for the layers this describes.

## 1. What a player sees

A player walks into a plot world, types `/plot claim`, and the ground under them is theirs.
From there the plugin is a builder's whole life on that server: name it, trust somebody,
ban somebody, flag it, lay a floor, put a biome on it, draw its edge in the air, take a
picture of it, put the picture back, rent it out, sell it, merge it with the next one,
enter it in a contest, and read what everybody else built.

Nothing in that list is a second plugin. A server buys this one and a creative server is
finished.

## 2. The world is the unit, not the server

**Nothing about a world is global.** Each world is one file under `worlds/`, and it carries
its own plot size, road size, road material, border and wall materials, block layers,
biome, flag defaults, entity limits, claim price, starter template, forced game mode,
pregeneration plan and the gate its plots start behind.

That last one is the rule in miniature. A staff world wants nobody arriving unannounced; a
creative world wants the gallery working on the first day. Both are right, and a plugin
that decided it once for the server would be wrong on one of them. `ClaimPlot` asks the
world it is standing in, and `NothingAboutAWorldIsGlobalTest` holds the whole list against
`PlotWorldSpec`.

A world's shape is the part that cannot change once it is generated. `WorldShapes` settles
a file against what the chunks actually hold, so an operator who edits the plot size of a
world that is already on the ground keeps their plots and loses the edit, rather than the
other way round.

## 3. What a plot remembers, and what is worked out

Stored: the owner, the name, the members and their grades, the bans, the flags the owner
disagreed with, the listing and the personality.

Worked out every time: the level, the rating, the trend, the price of the next plot, the
freeze, the phase a contest is in and whether an entry may be touched.

The split is deliberate. A stored number is a number some sweep has to keep right, and the
sweep is what breaks. A level is four map reads and some arithmetic over things already in
memory, so it is never wrong and nothing has to repair it after a crash.

Flags are stored as disagreements only. A plot holds the flags whose value its owner
changed, so an operator who changes a world default reaches every plot that never
disagreed with it.

Moving a server from its SQLite file to a network database takes its rows along. Set
`storage.type` to the network database and `storage.copy-from-file = true`, and restart once: the
plugin copies the rows of the file into the empty tables, and the log says how many. Tables that
already hold rows are left alone, so a later start copies nothing twice.

## 4. The level ladder is ours alone

A plot climbs on votes, visits, tips and places taken in contests. **Nothing an owner does
raises their own plot**, because a level that could be farmed by its owner says nothing
about the build.

Requirement 76 says nothing here touches uxmLevels and a server may own only one of the
two. Both products say *level* and mean different things: that one levels a player, this
one levels a plot. `APlotsLevelIsOursAloneTest` holds both halves, the name and the
arithmetic, and the second half is the one that matters: nothing in the ladder reads a
level, an experience total or an experience bar off the player.

## 5. Money

Every price in every file names the currency it is in, and `currencies.conf` says what
backs each one: an item, experience, a placeholder with two commands, or Vault. The shape
is the one uxmAuction already uses, so an operator who runs both writes one file twice
rather than learning two.

Nothing is priced by default. Every shipped price is zero or absent, and
`EveryShippedPriceWorksBareTest` holds that the plugin works on a server with no economy
plugin installed at all.

A tip, a sale, a rent and a contest pot all go through one till. A refund puts back what
was taken, in the currency it was taken in, and no exchange rate exists anywhere in this
plugin.

## 6. Contests

A contest is one file under `contests/`, and everything it is is in that file: its name,
theme, description, schedule, entry mode, entry fee, capacity, judging, reward ladder,
effect lists and what happens to its plots afterwards.

The schedule is worked out from the clock rather than counted down, so a restart needs no
catching up and a contest that opened on Tuesday is not news on Thursday.
`ContestWatch` looks every thirty seconds, tells Discord what changed, and plays that
contest's own effect lists to the players on the server.

Three clauses are worth knowing before reading the code:

* **An entry is frozen from the moment building ends until judging closes.** No edit, no
  restore, no template, no reset. Without it an entrant repairs their build while people
  vote on it, which is the oldest way to win a contest in this market. It stays frozen past
  the close until the run is settled and the picture of what won has been taken, so the
  build in the hall of fame is the build people voted on.
* **A team on handed out ground is asked, never joined.** The plot a contest hands out is
  nobody's, so it cannot say who may build on it. Somebody already on the entry types
  `/contest invite`, and only the player asked may join, onto that entry. On an own plot
  contest the plot's trust answers instead, and an invitation is refused there.
* **A contest never destroys a plot.** Ground handed out from a pool goes back to the pool
  or stays with its entrant, and the file says which. Nothing is deleted either way.

## 7. The gallery

Every claimed plot that is not hidden is in it, with its rating, its visits, its tags and
its tips. It is filtered by tag, held to one world, searched by plot name or owner name,
and sorted by rating, visits, trending, newest, oldest or tips.

The rating order is weighted by how many people voted, so one friend's five does not
outrank a build forty people rated four. An operator who wants the plain average sets the
confidence to zero.

Hiding and closing are two decisions. A closed plot is still in the gallery with its
rating and its visits, because tying them together makes an owner choose between privacy
and credit.

## 8. Effects are the operator's, everywhere

Every interaction fires an effect list: any number of messages, titles, subtitles, action
bars, boss bars, sounds, particles and commands, in the order the operator wrote them.
Never one line this plugin decided.

`Effects` is the one place a list runs, and it wires **every** seam the action engine
offers: the player, the target, the item store, the broadcast audience, the console sink,
the player sink, the delay `[bossbar]` needs and the wallet. A seam nobody wires is a verb
the operator wrote that does not happen, and it is invisible from a file that reads
correctly. `EverySeamTheEffectEngineOffersIsWiredTest` finds the seams by reflection over
the library's own builder, so a seam added to the library is asked for here the day it
lands.

An empty list is not a mistake. It means the operator wants this plugin's own line, which
is the one thing here that is in the player's own language.

## 9. Bedrock

Every window draws a native Floodgate form. A menu a Bedrock player cannot use properly is
unfinished, and it is not a feature to be asked about. See `../../../uxm-briefs/docs/13-bedrock.md`.

## 10. Folia

Everything schedules through the uxmLib `Scheduler` port. The rule that costs the most
thought is which lane: the async lane owns no region, so it may not read a tick, a world
clock, the online roster or anything about a player. `AsyncLaneAsksNoRegionTest` walks the
bytecode from every `async` call and fails the build when work on that lane can reach one.

Block work goes through `PlotWorkQueue`, one queue per plot, batched inside one chunk and
paced against a TPS floor the operator sets.

Money moves where it lives. An item or experience is inside a player and moves on that player's
lane; a database currency moves on the async lane. `Payments` picks the lane from the currency,
a use case that moves money says what moves through the `Wallets` port, and
`MoneyMovesWhereItLivesTest` holds everything else to it. An effect list is read where it is
asked for and run on the player's own lane, because a `[give-money]` line is a write to an
inventory.

## 11. The windows

Every window is a file under `menus/`, drawn through the menu engine, which is also what makes
it a native form for a Bedrock player. A tile is a blank name and one lore line,
`tile:<colour> @<key> fact fact`, and each fact is a `label` and a `value` in the message files:
`EveryTileFactIsWrittenTest` reads the library's grammar and holds every shipped tile to it.

| File | What it is | Opened from |
|------|------------|-------------|
| `panel.conf` | one plot: its facts, its level, and the doors to the rest | `/plot` on a plot |
| `flags.conf` | every flag of the plot as a switch | the panel |
| `members.conf` | who builds here and who is kept off, and the shared session | the panel, `/plot members` |
| `member.conf` | one member's four grades as switches, remove and ban | the members window |
| `sessions.conf` | every building session open to join | `/plot sessions` |
| `gallery.conf` | every build, sorted, filtered and searched, and a random visit | `/plot browse` |
| `guestbook.conf` | a plot's notes | `/plot guestbook` |
| `shop.conf` | the decoration shop, over a plot when opened from its panel | `/plot shop`, the panel |
| `board.conf` | the boards | `/plot leaderboard` |
| `contest.conf` | the contests, running and upcoming | `/contest` |
| `scorecard.conf` | a voter's score for one entry, by category | each stop of `/contest tour` |
| `hall.conf` | every contest ever closed and the build that won | the contest window |
| `staff.conf` | the report queue | `/uxmplots reports` |
| `inactive.conf` | the plots nobody has come back to | `/uxmplots inactive`, the queue |
| `bench.conf` | what staff may do to the plot they stand on | `/uxmplots staff`, the queue |

A button that opens a staff window, or does a staff verb, asks for the node its command asks
for, as the button's view and as the click's requirement, through `plots:holds:<node>`.

The world and contest editors are windows too, laid out by `editors/world.conf` and
`editors/contest.conf`. Every setting a world or a contest holds as one value has a button there
or a written reason in `EveryOneValueSettingHasAButtonTest`.

## 12. A merged build is one build

Merging opens the road between two plots so the owner can build across it. From then on
everything the plugin does to the build does it to the whole of it, and nothing is done by
the square somebody happens to be standing on.

- **The ground.** The strip a merge opens is the road and the wall of each plot facing it,
  worked out by `PlotGrid` and nothing wider: a merge never touches either build. The square
  of road where four plots meet is opened by the plot that closes the square in. A road
  block belongs to the build when every plot round it is one build, so its owner builds
  there, a guest does not, a world editor is held to the same rule, and water flows across.
- **What happens to it.** A reset, a clear, a floor, a wall, a border, the ground and a
  biome all go over every piece: the plots, the opened roads and the crossings. A wall
  follows the edge of the whole build, worked out by `BuildShape`, and never runs across a
  road the merge opened.
- **Pictures.** A picture of a merged build is every piece of it, kept as one set under its
  root. A reset photographs the whole build first, so the roads can be put back. A restore
  is refused when the build no longer has the shape it had when the picture was taken, so
  a picture never writes over a plot that has left the build.
- **Counting.** The redstone limit counts the build once. The entity cap is counted over the
  whole build, once for every plot of land it holds, so merging neither buys room nor takes
  it away. Presence notes the build rather than the square, so a visitor walking across it
  can still rate it.
- **Contests.** An entry is written on the build's root and the freeze reads every square
  as the build. A winner is archived whole; a viewing plot holds one square, so it shows
  the one the entry was made from and says the build is larger.
- **What it gathers.** Its votes, tips, guestbook, reports, build sessions, tenancies and
  places in the gallery rows are kept on the build, whichever square they came from, so one
  voter rates it once and a paid place is drawn whatever square it was bought from.
- **Changing hands.** A sale, a hand-over by staff and a release break the group up and put
  the roads and the crossings back, as the owner's own unmerge does.

## 13. Where to look

| Question | File |
|----------|------|
| What a world offers | `domain/world/PlotWorldSpec.java` |
| What a plot is | `domain/Plot.java` |
| What raises a level | `application/PlotLevels.java` |
| What a contest is | `domain/contest/ContestSpec.java` |
| What an effect list can do | `adapter/outbound/Effects.java` |
| What the gallery answers | `domain/gallery/` |
| Every rule the brief asks for | `src/test/java/com/uxplima/plots/architecture/` |

The guards in `architecture/` are the readable index of what this plugin promises. Each one
names the requirement it holds and says what goes wrong when it does not.
