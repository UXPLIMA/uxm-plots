# uxmPlots

Creative plot worlds with contests, voting and a gallery.

A player walks into a plot world, types `/plot claim`, and the ground under them is theirs.
From there they name it, trust and ban people, set its flags, lay a floor, wall and border,
put a biome on it, take a snapshot and restore it, merge it with the next one, rent it out
or sell it, and enter it in a contest. Everybody else can visit it, rate it, tip its builder,
sign its guestbook and find it in the gallery.

Each world is its own file under `worlds/`, with its own plot size, roads, materials, flags,
limits, price and starter template. A plot climbs a level ladder on votes, visits, tips and
contest places, and nothing its owner does raises it.

Paper 26.2 on Java 25, built on uxmLib, Folia ready, fully configurable, English and
Turkish out of the box, a native form for every window on Bedrock, and every command
renameable by the operator.

## Install

Drop the jar into `plugins/`. Nothing else is needed: uxmLib is shaded in, and the
default storage is a SQLite file the plugin creates itself. Set `storage.type` in
`config.conf` to mysql, mariadb or postgresql, name the server, and several servers share one
set of plots.

Every integration is optional: PlaceholderAPI, WorldEdit or FastAsyncWorldEdit (the plot
boundary is guarded when one is present), Vault, VaultUnlocked or Treasury for money, and
Floodgate or Geyser for Bedrock players.

## Commands

| Command | What it does |
|---------|--------------|
| `/plot` | Open the panel for the plot you stand on |
| `/plot claim`, `/plot auto`, `/plot abandon` | Take the plot you stand on, take the next free one, give one back |
| `/plot home`, `/plot visit <player>`, `/plot random` | Go to your plot, somebody else's, or any one |
| `/plot trust`, `/plot ban`, `/plot members` | Decide who builds and who stays out |
| `/plot name`, `/plot flag`, `/plot visiting`, `/plot hide` | Name a plot, set its flags, say who may come, keep it out of the gallery |
| `/plot floor`, `/plot wall`, `/plot border`, `/plot ground`, `/plot biome` | Change what a plot is made of |
| `/plot clear`, `/plot reset`, `/plot snapshot` | Take a build down, put the plot back as generated, keep and restore a snapshot |
| `/plot merge`, `/plot template` | Hold plots as one, lay down a layout the server keeps |
| `/plot sell`, `/plot rent`, `/plot market`, `/plot slots` | Sell, rent, browse the market, buy more room |
| `/plot rate`, `/plot tip`, `/plot guestbook`, `/plot report` | Rate a build, tip its builder, sign it, report it |
| `/plot browse`, `/plot leaderboard`, `/plot level`, `/plot follow` | The gallery, the boards, a plot's level, a builder's news |
| `/plot session`, `/plot chat` | Open a plot to others for a while, talk to the people in it |
| `/plot lang` | Choose the language you read this plugin in |
| `/contest` | Read, enter, join, vote on and tour the running contests, and the hall of fame |
| `/contest edit` | Build and change a contest in game |
| `/uxmplots doctor` | Check the configuration, the worlds, the currencies, the contests and the rest, one line each |
| `/uxmplots world` | Set a plot world up in game |
| `/uxmplots reports`, `/uxmplots inactive`, `/uxmplots staff` | The report queue, abandoned plots, the staff window |
| `/uxmplots reload`, `/uxmplots version` | Re-read the configuration, report the running version |

Every label above is the shipped default. `commands.conf` renames, aliases or disables
any of them, and lists every subcommand.

## Permissions

Every player verb has its own node under `uxmplots.`, such as `uxmplots.claim`,
`uxmplots.trust` or `uxmplots.contest.vote`, and is granted by default. The staff verbs sit
under `uxmplots.admin.*` and go to operators. `uxmplots.bypass` lets a player build on any
plot. `paper-plugin.yml` lists every node with what it grants.

How many plots a player may hold is read off whichever node they hold under the prefix set
in `config.conf`. The operator names the prefix and the number. No rank is named in the
plugin.

## Placeholders

With PlaceholderAPI installed:

| Placeholder | Value |
|-------------|-------|
| `%uxmplots_plot_id%`, `%uxmplots_plot_world%` | The plot the player stands in |
| `%uxmplots_plot_owner%`, `%uxmplots_plot_name%` | Its owner and name |
| `%uxmplots_plot_rating%`, `%uxmplots_plot_votes%`, `%uxmplots_plot_visits%` | What people think of it and how many came |
| `%uxmplots_plot_level%`, `%uxmplots_plot_level_points%`, `%uxmplots_plot_level_next%` | Its level ladder |
| `%uxmplots_owned%`, `%uxmplots_owned_here%`, `%uxmplots_limit%` | How many plots the player holds, here, and may hold |
| `%uxmplots_in_plot%`, `%uxmplots_is_owner%` | `true` or `false` |
| `%uxmplots_board_<board>_<place>_<name\|value\|plot>%` | One line of a board: `rating`, `trending`, `visits`, `tips`, `level`, `honours` |
| `%uxmplots_contest_<field>%` | The running contest: `id`, `name`, `phase`, `phase_word`, `time_left`, `left`, `entered`, `entries`. `contest_<id>_<field>` reads one contest by id |

An unknown placeholder is left in the text as written, so a typo shows itself.

## Build

```bash
./gradlew spotlessApply
./gradlew build          # compile, static analysis, format check, tests
./gradlew shadowJar      # the deployable jar
./gradlew runServer      # a Paper dev server
```

Read `docs/00-README.md` before you change anything, and `docs/08-plots.md` for everything
an operator can set.
