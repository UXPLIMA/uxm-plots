<p align="center">
  <img src="docs/images/banner.jpg" alt="uxmPlots: plot worlds for creative and building servers" width="100%">
</p>

<p align="center">
  <a href="https://github.com/UXPLIMA/uxm-plots/releases/latest"><img alt="Release" src="https://img.shields.io/badge/dynamic/json?url=https%3A%2F%2Fraw.githubusercontent.com%2FUXPLIMA%2Fuxm-plots%2Fmain%2F.release-please-manifest.json&query=%24%5B%27.%27%5D&label=release&prefix=v&color=4c9a2a"></a>
  <a href="https://github.com/UXPLIMA/uxm-plots/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/UXPLIMA/uxm-plots/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Paper | Folia" src="https://img.shields.io/badge/Paper%20%7C%20Folia-26.2%2B-62b47a">
  <img alt="GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue">
</p>

**uxmPlots** runs plot worlds for creative and building servers. Players claim a plot, build on it with
friends and show it off in a gallery where others visit, rate and tip it. Contests turn building into an
event with teams, judging and a hall of fame. Every part of it is reached from windows in game, so a player
never has to learn a command.

**[Download](https://github.com/UXPLIMA/uxm-plots/releases/latest)** ·
**[Manual](https://docs.uxplima.com/minecraft/plugins/uxmplots)** ·
**[Report a bug](https://github.com/UXPLIMA/uxm-plots/issues)**

## What it does

### Worlds that look built, not generated

<img src="docs/images/designs.jpg" alt="The five shipped road designs: classic, castle, floating, sea and city" width="100%">

A plot world is a grid of plots and roads with the ground, walls, road and biome you choose. Lay a design
over it and every road gets pavements, lamps, trees or a river. Five come with the plugin: a classic stone
road, a castle wall round every plot, islands in the sky, islands in a warm sea and a city with roundabouts.
`/uxmplots design world <design>` turns one into a world. Decorate the roads round one plot to make your own,
or import a road template from a PlotSquared server.

### Everything from one window

<img src="docs/images/panel.jpg" alt="The plot panel: flags, members, looks, settings, pictures, land, decoration, level, outline, chat, guestbook, tips" width="100%">

`/plot` on a plot opens its panel; anywhere else it opens the hub. From there a player claims a plot, trusts
friends, picks the floor, wall, border and biome, takes pictures of the build and puts one back, merges plots
into one build, sells or rents a plot and reads its guestbook and tips. Every window is a file in `menus/` and
every line one in `messages/`, yours to change.

### A community around the builds

- A gallery sorted by what is trending, rating, visits or newest, with a pinned row for staff and a sponsored
  row players buy.
- Ratings by category, a guestbook, tips in any currency and followers who hear about new builds.
- Building sessions that open a plot to others for a while.
- Plot levels, earned by what people make of a build, and a shop of floors, walls, sounds and looks.
- Leaderboards on a wall, and reports that reach a staff queue.

### Contests

A contest runs its phases from the clock, so a restart loses nothing. Players enter alone or as a team,
build, then tour the entries and vote. Winners are kept in an archive and a hall of fame, and plot and contest
events can be announced on Discord.

### Safe to leave open

Untrusted players cannot touch a plot, WorldEdit cannot reach past one, and items that crash a client or a
server can be refused. Plots of players who stopped coming can expire. Merges, clears and resets are written a
little at a time so the server keeps its tick.

SQLite works out of the box; MySQL, MariaDB and PostgreSQL are a line in `config.conf`, and servers that share
a database hear each other's changes. Prices, rents and tips are paid through Vault, Treasury, items,
experience or a placeholder. PlaceholderAPI placeholders and every line in English, Turkish, German, Spanish,
French, Portuguese and Russian.

## Install

Download `uxmPlots-<version>.jar` from the [releases page](https://github.com/UXPLIMA/uxm-plots/releases/latest),
check it against `SHA256SUMS` and put it in `plugins/`. Paper or Folia 26.2 or later and Java 25 are required;
uxmLib is inside the jar. WorldEdit or FastAsyncWorldEdit, an economy, PlaceholderAPI and Discord are optional.
After the first start, run `/uxmplots doctor`: it checks the plugin and says ok, warn or fail for each part.

## Build

```sh
./gradlew build       # format check, static analysis, the shaded jar and its check
./gradlew runServer   # a local Paper server with the plugin
```

The jar is `build/libs/uxmPlots-<version>.jar`. More in [docs/README.md](docs/README.md).

By [UXPLIMA](https://github.com/UXPLIMA) · GPL-3.0
