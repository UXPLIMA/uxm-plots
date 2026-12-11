# Using the plugin

uxmPlots runs plot worlds for creative and building servers: a grid of plots and roads, claiming and trust, a gallery with ratings and visits, guestbooks and tips, shared building sessions, contests with judging and a hall of fame, plot levels, a cosmetic shop, renting and selling, snapshots, and protection against griefing and crash items.

## Install

1. Put the jar in `plugins/`.
2. Start the server once. The plugin writes its files into `plugins/uxmPlots/` and, with `create-world = true` in `worlds/creative.conf`, creates the world `creative` with its own generator.
3. Adjust the world file and `config.conf`, then run `/uxmplots reload`.

On Folia a world cannot be created while the server runs: add it to the worlds section of `bukkit.yml` with `generator: uxmPlots`, as the log says. WorldEdit or FastAsyncWorldEdit, an economy, PlaceholderAPI and Discord are optional.

## Files

| File | What it holds |
|---|---|
| `config.conf` | everything that is not one world, one contest or one catalogue (sections below) |
| `protection.conf`, `rating.conf`, `contests.conf`, `network.conf` | the settings of the four largest features, each under its own block name; a block an earlier release kept in `config.conf` moves here on the first start |
| `worlds/<world>.conf` | one plot world; the file name is the world name |
| `contests/<id>.conf` | one contest; the file name is the id |
| `catalogues/shop.conf`, `personality.conf`, `tags.conf` | what the shop sells, the sounds and looks a plot may wear, and the tags |
| `currencies.conf` | the currencies prices, fees, rents and tips are paid in |
| `levels.conf` | what raises a plot's level, and what a level is worth |
| `discord.conf` | webhook lines for plot and contest events |
| `hologram.conf`, `text-input.conf` | the plot hologram and typed input |
| `editor/`, `menus/*.conf`, `commands.conf`, `messages/`, `theme.conf` | in-game editors, windows, commands, words, colours |

Every shipped file is commented in full; this page is the map.

## A plot world

| Key | Meaning |
|---|---|
| `create-world` | create the world on start when the server does not have it |
| `plot-size`, `road-size` | plot width and road width in blocks; a road of `0` puts plots against each other |
| `origin.x`, `origin.z` | shift the whole grid, for example to keep spawn on a road |
| `bottom-y`, `layers` | the ground from the bottom up, as `"<material> <depth>"`; the last layer is the plot floor |
| `walls` | `body`, `unclaimed-top` and `claimed-top`; the top tells passers-by which plots are free |
| `walls-editable` | `false` keeps the wall, the outermost ring of each plot, out of everybody's hands, owners included; `true` lets whoever may build on a plot break and build on its wall, for builds joined to the road |
| `road-material`, `biome` | the road surface and the biome painted over the world |
| `design` | a design from `designs/` laid over every plot and its roads; see [Designs](#designs) |
| `max-plots-per-player` | this world's own limit; `0` leaves only the total limit |
| `visit-policy` | what a new plot starts as: `open`, `trusted` or `closed`; owners change it with `/plot visiting` |

The grid, layers, walls, road, biome and design are written by the generator. Changing them after the world exists is refused, because existing plots would no longer match. Plots are numbered from the origin: with plots of 64 and roads of 7, plot `0;0` covers blocks 0 to 63 and plot `1;0` starts at 71. A plot id is written `world:x;z`, such as `creative:-3;5`.

## Designs

A design is one plot and its share of the roads, built by hand and laid over every plot of a world: pavements, lamps, crossings, trees, a river between the plots, an island under each one, a castle round it. Nothing is turned or mirrored to fill the other roads, so a design can be lopsided on purpose.

**Shipped designs.** Five come with the plugin and are written to `designs/` on the first start:

| Design | Plot | Road | What it is |
|---|---|---|---|
| `classic` | 64 | 7 | a smooth stone road with lanterns at the crossings |
| `castle` | 48 | 32 | a castle wall round every plot, with a keep at each crossing |
| `floating` | 64 | 48 | every plot an island in the sky, with trees, and small islands over the roads |
| `sea` | 64 | 40 | every plot an island with a beach, a warm sea for roads and a lighthouse at each crossing |
| `city` | 64 | 29 | pavements, trees, lamps, two lanes each way and a roundabout at each crossing |

Run `/uxmplots design world <design>` to use one: it writes `worlds/<design>.conf` with the ground, walls, road and biome the design was drawn for, and the next start creates the world. It does nothing when that file already exists or the server already has a world of that name. A design is made for its own plot and road sizes; for others, build your own and save it.

**Making one.** Decorate the roads round one plot, halfway across each, and the ground under it if the design reaches there, then stand on the plot and run `/uxmplots design save <name>`. Everything that differs from the plain world is kept and nothing else, so a plot that was claimed or a ground nobody touched does not end up in the design. A design a world is drawn with is not written over; save the new one under a new name.

**From PlotSquared.** Put a road template, the `.template` file a PlotSquared server exports, in `designs/` and run `/uxmplots design import <file> <name>`. Its side road, intersection and plot schematics are laid out the way PlotSquared lays them, its plots and roads become the same cell here, with the walls inside the plot, and its heights are PlotSquared's. When there is no `worlds/<name>.conf` yet, one is written with the template's sizes, ground, walls, road, biome and the design, which creates the world on the next start. Templates made for 1.13 and later are read; the older `.schematic` format is not.

A design is a Sponge schematic in `designs/<name>.schem`, which WorldEdit and other structure tools open. It is one cell wide and one cell long, a cell being `plot-size` plus `road-size`, and it carries a note of the grid it was made for and of the layer that sits at the ground. A file without that note, or made for another grid, is refused by name and the world's roads are drawn plain.

- **Only what differs.** A structure void in a design leaves that block to the plain world. Air is the design's own, so a design can cut a river into the ground.
- **The ground moves it.** A design is placed by the world's ground, not by a height, so it fits a world whose layers are deeper or shallower than the one it was made in.
- **Claim markers.** In the plain world the block on top of the wall shows whether a plot is taken. In a design, any block of the world's `unclaimed-top` on a plot's edge is a marker and turns into `claimed-top` when the plot is claimed. A design that puts something else there has no marker.
- **Resets and merges.** A reset or a clear puts the design back. A merge fills the road between two plots with what the design has in the middle of a plot, and closes the build with what it has at a plot's corner. An unmerge puts the road back as the design has it.
- **Signs, chests and entities.** Block entities, such as the text on a sign or what a chest holds, are laid when a chunk is made and again after a reset or an unmerge. Entities, such as armour stands and item frames, are laid only when a chunk is made.
- **Biomes.** A design can give columns a biome of their own, such as a river between plots.

## Claiming and limits

`/plot claim` takes the plot you stand on, `/plot auto` finds the nearest free plot within `plots.auto-search-rings` rings (in `plots.auto-world` when you are outside every plot world). `/plot price` shows what your next plot costs.

A player's limits come from nodes: `uxmplots.limit.world.<n>` per world and `uxmplots.limit.total.<n>` across all worlds, the highest number held winning, or `unlimited`. Without a node the world's `max-plots-per-player` and `limits.default-total` apply. `/plot slots-buy` sells room for one more plot, when `slots` is set up.

## Merging

`/plot merge <side>` joins your plot with your neighbour on that side, rebuilding the road between them and, when four plots meet, the crossing. `/plot unmerge` splits them again. The `merge` section holds its rules.

## Config sections

| Section | What it decides |
|---|---|
| `plots` | name length and the auto claim search |
| `limits` | the limit node prefixes and the default total |
| `storage` | SQLite by default, or a shared `mysql`, `mariadb` or `postgresql` database |
| `protection` | what an untrusted player may do, and what they are told |
| `work` | how fast block rewrites (clear, reset, merge) run |
| `snapshots` | pictures of a plot that can be put back |
| `rating`, `visits` | what makes a rating and a visit count |
| `guestbook`, `tips` | notes visitors leave, and tipping the builder |
| `sessions` | owners opening a plot for others to build on for a while |
| `expiry` | what happens to plots whose owners stopped coming |
| `reports` | reporting a build and the staff queue |
| `leaderboards`, `follow` | boards on a wall, and following builders |
| `featured` | the pinned row staff fill and the sponsored row players buy, above the gallery ranking; neither moves the ranking |
| `contests`, `archive` | contest defaults, and the kept winning builds |
| `personality` | what a plot sounds and looks like to stand in |
| `merge` | how many plots may be held as one; `1` turns merging off |
| `crash-items` | items a client or server cannot survive, refused on a plot; every rule is off by default |
| `slots` | buying room for another plot |
| `network` | how servers on one database hear from each other |

## Windows

`/plot` on a plot opens its panel; anywhere else it opens the hub. Between them the windows reach every branch of `/plot` and `/contest`, so a player never has to learn a command:

| Window | File | What it offers |
|---|---|---|
| Panel | `menus/panel.conf` | the plot: claim it, flags, members, pictures, decoration, level, outline, chat, guestbook, tips, and the windows below |
| Hub | `menus/hub.conf` | the server: a free plot, your plots, slots, the gallery, a random plot, visiting by name, boards, contests, sessions, the market, following |
| Looks | `menus/looks.conf` | floor, wall, border, ground, biome and template, each from a list of what you may use |
| Settings | `menus/settings.conf` | the name, who may visit, listing, tags, a building session |
| Land | `menus/land.conf` | merging each way, unmerging, selling, renting, sponsoring, clearing, resetting and abandoning |
| Visitor | `menus/visitor.conf` | on somebody else's plot: rating, a tip, the guestbook, following the owner, buying or renting it, a report |
| Your plots | `menus/mine.conf` | every plot you own: a left click goes there, a right click opens its panel |
| Tips | `menus/tips.conf` | what the plot has been tipped, one tile per currency, and a tip button for a visitor |
| Level | `menus/level.conf` | every level a plot can reach, its points and what it gives, marked reached, next or ahead; opened by `/plot level` or the panel's level tile |
| Market | `menus/market.conf` | the plots for sale, then the plots to rent: a left click goes there, a right click buys or rents it after asking |

A button runs the command it stands for, under the name `commands.conf` gives it, and shows only to a player the command would let through: a branch switched off in `commands.conf`, or a node the player lacks, hides its button. A button that needs a typed value, such as a name or a price, asks for it in an anvil. A panel opened from your plots shows what is there, and asks you to go to the plot before a button changes it.

Every window follows one layout. The page arrows sit either side of the bottom centre, and the centre holds a feather that goes back to the window you came from; a window opened by a command has nothing behind it and leaves the centre empty. An empty list shows a barrier in the middle. Anything that cannot be undone, such as a reset or putting a picture back, asks once in a yes and no window. Each flag has its own item, set in the `placeholders` block of `menus/flags.conf`, and says what it does under its name. A tile that answers a left and a right click names each on a line of its own.

The pictures window lists every picture a build has kept, newest first, with when it was taken and whether you, the timer or the plugin before a change took it. A click puts that one back.

## Contests

A contest file sets its phases and times, worked out from the clock so a restart loses nothing. Players enter with `/contest enter <contest> [team]`, invite teammates, then judge with `/contest tour` and `/contest vote`. Staff end a phase early with `/uxmplots phase <contest>`. Winners go to the archive and `/contest hall`.

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/contest edit <contest>` | `uxmplots.contest.edit` | build and change a contest in game |
| `/contest enter <contest> [team]` | `uxmplots.contest.enter` | read what contests are running |
| `/contest entries <contest>` | `uxmplots.contest` | read what is entered in a contest |
| `/contest hall` | `uxmplots.contest.hall` | read the hall of fame |
| `/contest info <contest>` | `uxmplots.contest` | read one contest |
| `/contest invite <contest> <player>` | `uxmplots.contest.enter` | ask somebody onto your contest team |
| `/contest join <contest>` | `uxmplots.contest.enter` | join a team on a contest entry |
| `/contest leave <contest>` | `uxmplots.contest.enter` | take your build out of a contest |
| `/contest scores <contest>` | `uxmplots.contest` | read what a contest has scored so far |
| `/contest tour [contest]` | `uxmplots.contest.vote` | walk the entries you have not judged |
| `/contest vote [contest] [stars]` | `uxmplots.contest.vote` | walk the entries, or score the one you stand in |
| `/plot abandon` | `uxmplots.abandon` | give a plot of yours back |
| `/plot auto` | `uxmplots.claim` | take the next free plot and go to it |
| `/plot ban <player>` | `uxmplots.ban` | keep somebody off a plot of yours |
| `/plot biome <biome>` | `uxmplots.biome` | put one of the world's biomes on a plot of yours |
| `/plot biome list` | `uxmplots.biome` | read the biomes this world offers |
| `/plot border list` | `uxmplots.border` | read the borders this world offers |
| `/plot border <pattern>` | `uxmplots.border` | lay a border on the wall of a plot of yours |
| `/plot browse` | `uxmplots.browse` | open the gallery |
| `/plot buy [kind] [entry]` | `uxmplots.shop`; with no kind, `uxmplots.sell` | buy something a plot may wear, or with no kind the plot you stand on from the market |
| `/plot chat` | `uxmplots.chat` | talk to the people standing in this plot |
| `/plot claim` | `uxmplots.claim` | take the plot you are standing on |
| `/plot clear` | `uxmplots.clear` | take down what you built, keeping the ground |
| `/plot feel <kind> [choice]` | `uxmplots.feel` | choose what a plot of yours sounds and looks like |
| `/plot feel list <kind>` | `uxmplots.feel` | read what one kind has on offer |
| `/plot flag <flag> [value]` | `uxmplots.flag` | read and change the flags on a plot of yours |
| `/plot flags` | `uxmplots.flag` | read every flag and what it does |
| `/plot floor list` | `uxmplots.floor` | read the floors this world offers |
| `/plot floor <pattern>` | `uxmplots.floor` | lay one of the world's floors on a plot of yours |
| `/plot following` | `uxmplots.follow` | read who you follow |
| `/plot follow <player>` | `uxmplots.follow` | follow a builder and hear what they build |
| `/plot ground list` | `uxmplots.ground` | read the grounds this world offers |
| `/plot ground <pattern>` | `uxmplots.ground` | fill what a plot of yours is made of under its floor |
| `/plot guestbook` | `uxmplots.guestbook` | read a plot's guestbook |
| `/plot hide [value]` | `uxmplots.hide` | keep a plot of yours out of the gallery |
| `/plot home [number]` | `uxmplots.home` | go to a plot of your own |
| `/plot info` | `uxmplots.info` | read who owns the plot you are standing on |
| `/plot leaderboard show <board>` | `uxmplots.leaderboard` | read one board in full |
| `/plot leaderboard` | `uxmplots.leaderboard` | read one of the boards |
| `/plot level` | `uxmplots.level` | open the level window: every level, what each gives, and how far this plot has climbed |
| `/plot market` | `uxmplots.sell` | open the market: the plots for sale and to rent |
| `/plot members` | `uxmplots.trust` | see who builds here and who is kept off |
| `/plot merge <side>` | `uxmplots.merge` | hold plots of yours as one |
| `/plot mute <player>` | `uxmplots.follow` | keep following somebody without hearing about it |
| `/plot name [name]` | `uxmplots.name` | write a name on a plot of yours |
| `/plot outline` | `uxmplots.outline` | draw the edge of a plot in the air for a few seconds |
| `/plot owned` | `uxmplots.shop` | read what you have bought from the shop |
| `/plot price` | `uxmplots.claim` | read what your next plot costs |
| `/plot random` | `uxmplots.visit` | go to a plot nobody sent you to |
| `/plot rate part <part> <stars>` | `uxmplots.rate` | rate one part of a build |
| `/plot rate <stars>` | `uxmplots.rate` | say what you think of somebody else's plot |
| `/plot rent cancel` | `uxmplots.rent` | stop offering a plot of yours to rent |
| `/plot renting mine` | `uxmplots.rent` | read what you rent and rent out |
| `/plot renting` | `uxmplots.rent` | open the market, which lists the plots to rent with the plots for sale |
| `/plot rent [price] [currency] [days]` | `uxmplots.rent` | put a plot of yours up to rent, or take one |
| `/plot report <reason>` | `uxmplots.report` | say there is something wrong with a build |
| `/plot reset` | `uxmplots.reset` | put a plot of yours back as it was generated |
| `/plot sell cancel` | `uxmplots.sell` | take a plot of yours off the market |
| `/plot sell <price> [currency]` | `uxmplots.sell` | put a plot of yours up for sale |
| `/plot session close` | `uxmplots.session` | close a building session |
| `/plot session join` | `uxmplots.session` | join somebody's building session |
| `/plot session leave` | `uxmplots.session` | leave a building session |
| `/plot session open <minutes>` | `uxmplots.session` | open a plot of yours for others to build on |
| `/plot sessions` | `uxmplots.session` | see the sessions you can join |
| `/plot session` | `uxmplots.session` | read the sessions that are open |
| `/plot shop [kind]` | `uxmplots.shop` | read what a plot may wear |
| `/plot sign <note>` | `uxmplots.guestbook` | leave a line in somebody's guestbook |
| `/plot slots buy` | `uxmplots.slots` | buy room for another plot |
| `/plot slots` | `uxmplots.slots` | read how much room you have, and buy more |
| `/plot snapshot list` | `uxmplots.snapshot` | read the pictures you have taken |
| `/plot snapshot restore <name>` | `uxmplots.snapshot` | put one of your pictures back |
| `/plot snapshot` | `uxmplots.snapshot` | take a picture of a plot of yours |
| `/plot sponsor buy` | `uxmplots.sponsor` | buy a sponsored place in the gallery |
| `/plot sponsor` | `uxmplots.sponsor` | read what a sponsored place in the gallery costs |
| `/plot tags` | `uxmplots.tag` | read the words a plot wears |
| `/plot tag <tag>` | `uxmplots.tag` | put a word on a plot of yours |
| `/plot template [name]` | `uxmplots.template` | put a layout the operator keeps down on a plot of yours |
| `/plot template save [as]` | `uxmplots.template.save` | keep a plot as a layout |
| `/plot tip <amount> [currency]` | `uxmplots.tip` | tip the builder of a plot you are standing in |
| `/plot tips` | `uxmplots.tip` | read what a plot has been tipped |
| `/plot tp <plot>` | `uxmplots.visit` | go to a plot by its coordinates |
| `/plot trust <player> [grades]` | `uxmplots.trust` | let somebody build on a plot of yours |
| `/plot unban <player>` | `uxmplots.ban` | let somebody back in |
| `/plot unfollow <player>` | `uxmplots.follow` | stop following a builder |
| `/plot unmerge` | `uxmplots.merge` | split a plot of yours back up |
| `/plot unmute <player>` | `uxmplots.follow` | hear from somebody you follow again |
| `/plot untrust <player>` | `uxmplots.trust` | take that away again |
| `/plot visiting <policy>` | `uxmplots.visiting` | say who may come to a plot of yours |
| `/plot visit <target>` | `uxmplots.visit` | go to somebody's plot, or to a plot |
| `/plot wall list` | `uxmplots.wall` | read the walls this world offers |
| `/plot wall <pattern>` | `uxmplots.wall` | build the ring around a plot of yours |
| `/uxmplots board plant <board> <name>` | `uxmplots.admin.board` | plant a board where you are standing |
| `/uxmplots board uproot <name>` | `uxmplots.admin.board` | take a board down |
| `/uxmplots delete` | `uxmplots.admin.delete` | take any plot back from its owner |
| `/uxmplots design list` | `uxmplots.admin.design` | read every design and the worlds drawn with it |
| `/uxmplots design save <name>` | `uxmplots.admin.design` | save the plot you stand on and its roads as a design |
| `/uxmplots design import <file> <name>` | `uxmplots.admin.design` | bring a PlotSquared road template in as a design |
| `/uxmplots design world <design>` | `uxmplots.admin.design` | write a world drawn with a design, created on the next start |
| `/uxmplots doctor` | `uxmplots.admin.doctor` | ask how this plugin is |
| `/uxmplots inactive` | `uxmplots.admin.inactive` | read every plot whose owner has stopped coming |
| `/uxmplots owner <player>` | `uxmplots.admin.owner` | hand any plot to somebody else |
| `/uxmplots phase <contest>` | `uxmplots.admin.phase` | end the phase a contest is in |
| `/uxmplots pin` | `uxmplots.admin.pin` | put a build on the gallery's pinned row |
| `/uxmplots pregen start <world>` | `uxmplots.admin.pregen` | start a world generating ahead again |
| `/uxmplots pregen stop <world>` | `uxmplots.admin.pregen` | stop a world generating ahead |
| `/uxmplots redstone` | `uxmplots.admin.redstone` | switch a plot's redstone back on before its pause runs out |
| `/uxmplots reload` | `uxmplots.admin.reload` | read the configuration again |
| `/uxmplots report <decision> <plot>` | `uxmplots.admin.report` | decide a report |
| `/uxmplots reports` | `uxmplots.admin.reports` | read the report queue |
| `/uxmplots reset` | `uxmplots.admin.reset` | put any plot back as the generator made it |
| `/uxmplots snapshot` | `uxmplots.admin.snapshot` | take a picture of any plot |
| `/uxmplots staff` | `uxmplots.admin.reports` | open the staff bench over the plot you stand on |
| `/uxmplots unlock` | `uxmplots.admin.unlock` | let go of a contest lock on a plot, or put it back |
| `/uxmplots unpin` | `uxmplots.admin.pin` | take a build off the pinned row |
| `/uxmplots version` | `uxmplots.admin.version` | read the version this server runs |
| `/uxmplots world list` | `uxmplots.admin.world` | read every plot world this server runs |
| `/uxmplots world <world>` | `uxmplots.admin.world` | set a plot world up in game |

`/plot visit <target>` takes a player name or a plot id. `/plot trust <player> [grades]` takes optional grades of trust. The names and aliases come from `commands.conf`. The [reference](reference.md) lists the default aliases and every permission.

## Placeholders

| Placeholder | Value |
|---|---|
| `%uxmplots_plot_id%` | where the plot is, such as creative:-3;5 |
| `%uxmplots_plot_world%` | the world it is in |
| `%uxmplots_plot_owner%` | who owns it, or empty on a free plot |
| `%uxmplots_plot_name%` | what the owner called it, or empty |
| `%uxmplots_plot_title%` | what the owner called it, or the owner's name when it has none |
| `%uxmplots_plot_members%` | how many players are trusted on it |
| `%uxmplots_plot_banned%` | how many are banned from it |
| `%uxmplots_plot_rating%` | the average out of five, or empty when unrated |
| `%uxmplots_plot_votes%` | how many people have rated it |
| `%uxmplots_plot_visits%` | how many different people have been there |
| `%uxmplots_plot_tags%` | the words it wears, separated by commas |
| `%uxmplots_plot_age_days%` | how many days ago it was claimed |
| `%uxmplots_plot_level%` | how far the plot has climbed |
| `%uxmplots_plot_level_points%` | what it has earned altogether |
| `%uxmplots_plot_level_next%` | points to the next level, or empty at the top |
| `%uxmplots_plot_tips%` | what it has been tipped, in every money anybody has tipped it in, or empty when nobody has |
| `%uxmplots_plot_honours%` | how many contests it has taken an honoured place in, or empty when none |
| `%uxmplots_plot_honours_best%` | the best place it has taken, or empty when none |
| `%uxmplots_plot_note_author%` | who wrote the guestbook note its owner pinned, or empty when none is pinned |
| `%uxmplots_plot_note%` | the guestbook note its owner pinned, or empty when none is pinned |
| `%uxmplots_contest_name%` | the running contest, which is the one building, locked or being judged, and of several the first by id; empty between contests |
| `%uxmplots_contest_id%` | its id, as its file is called |
| `%uxmplots_contest_phase%` | the phase it is in, as its id |
| `%uxmplots_contest_phase_word%` | the same, in the reader's language |
| `%uxmplots_contest_left%` | whole minutes until that phase ends |
| `%uxmplots_contest_time_left%` | the same, written out in the reader's language |
| `%uxmplots_contest_entered%` | true when this player has entered it |
| `%uxmplots_contest_entries%` | how many entries it holds |
| `%uxmplots_contest_<id>_<field>%` | any of those eight, for the contest of that id rather than the running one |
| `%uxmplots_owned%` | how many plots this player holds anywhere |
| `%uxmplots_owned_here%` | how many they hold in the world they are standing in |
| `%uxmplots_limit%` | how many they may hold anywhere, or empty when uncapped |
| `%uxmplots_in_plot%` | `true` or `false` |
| `%uxmplots_is_owner%` | whether they own the plot they are standing in |
| `%uxmplots_board_<board>_<place>_name%` | what that line is called |
| `%uxmplots_board_<board>_<place>_value%` | what it scored |
| `%uxmplots_board_<board>_<place>_plot%` | where the plot is |

The `plot_` family answers about the plot the reader stands in.

## Troubleshooting

- **A world will not start.** On Folia, add it to `bukkit.yml` with `generator: uxmPlots`.
- **A change to a world file is refused.** The world exists and its grid or layers would no longer match.
- **A WorldEdit edit leaves blocks unchanged.** Blocks outside the plot the player may build on are not written; `uxmplots.bypass` lifts this for staff.
- **`/plot auto` finds nothing.** Raise `plots.auto-search-rings`, or the world is full.
