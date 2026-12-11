# Changelog

## [0.3.0](https://github.com/UXPLIMA/uxm-plots/compare/uxm-plots-v0.2.0...uxm-plots-v0.3.0) (2026-12-11)


A server that already has `messages/` or `menus/` files keeps its own lines and windows. Many lines and windows
below are new or changed: move yours aside and let the plugin write fresh ones, or copy the new ones in from the
shipped files. The chat lists that windows replace (`plot.sale.*`, `plot.rent.*`, `plot.level.*`) are gone.

### Added

- Plot worlds can be drawn from designs: `designs/<name>.schem`, one cell of plot and road, named in a world file
  with `design = "<name>"`. `/uxmplots design list`, `design save <name>` (the cell round the nearest plot) and
  `design import <file> <name>` (a PlotSquared road template), under the new `uxmplots.admin.design`.
- Five original designs ship and are written to `designs/` on the first start: `classic` (plot 64, road 7),
  `castle` (48, 32), `floating` islands (64, 48), `sea` and islands (64, 40) and `city` (64, 29). A design fits
  only its own grid. `/uxmplots design world <design>` writes `worlds/<design>.conf` for it, and the next start
  creates the world.
- World file key `walls-editable`, default `false`: a plot's wall can no longer be broken, built on or written
  over with WorldEdit, and the refusal reads `refused.wall`. The world editor has a toggle.
- `/plot` opens the plot's panel on a plot and a new hub anywhere else. New windows reach every branch of the
  command: looks, settings, land, visitor, your plots, market (`/plot market`, `/plot renting`), level ladder
  (`/plot level`), tips, and every picture of a build with a click to put it back. A button is hidden from a
  player the command would refuse.
- Every flag has its own icon and a description line (`plot.flag-description.<flag>`, `%flag_description%`).

### Changed

- Builds on uxmLib 0.15.2 through uxm-gradle 0.13.2.
- Windows follow the UXM menu standard: `« Back` on a feather in the bottom centre, page arrows in slots 48 and
  50, a barrier for an empty list, owner-only tiles drawn for the owner only, and yes and no windows for reset,
  clear, abandon, buy and rent.
- A tile answering two clicks names each on its own line, its click word in the call to action colour.
- A merge opens every road and crossing between the plots it joins and keeps one closed wall round the whole build.
- A plot somebody is renting is off the market. Buy, rent and renew replies name the plot.

### Fixed

- Parting merged plots takes the merge's wall off the road ends, and in a floating world the rock it hung between
  the islands. A reset reaches down to the bottom of the world.
- Editor buttons no longer show an armour or tool icon's armour points or attack damage under their own lines.
- A chat text prompt closes the menu first.
- A contest phase can be ended from the console, and the staff bench phase log names the contest.
- A planted board has its title line; a still hologram faces the road; ambience particles are dense enough to see.
- Changes to one plot run one at a time, so none is lost; a player this server never met is named.
- Money that is whole reads without decimals on signs and tiles.
- Menus: shop rows show what the player can do with them and a bought tile reads as yours; editor settings are full
  tiles in plain words with no attribute icons; plot and choice tiles are titled by name; every yes and no title
  fits its chest; the hall stays open with no viewing ground and lists builds in place order; the contest window
  pages like every other list; scorecard stars are redrawn; the tips tile names its currency once.
- Messages: every option tile has a description; hall rows read "built by" and kept builds are not all called
  winners; a missing viewing ground is said.

## [0.2.0](https://github.com/UXPLIMA/uxm-plots/compare/uxm-plots-v0.1.0...uxm-plots-v0.2.0) (2026-12-07)


A server that already has `messages/` or `menus/` files keeps its own lines and windows. Copy the new lines in
from the shipped files, or move yours aside and let the plugin write fresh ones, to get the fixes below that live
in those files.

### Added

- German, Spanish, French, Portuguese and Russian message files.
- A command typed short, with a word no command takes or with extra words shows the usage of the commands below
  it, under the new line `command.usage-header`, instead of Brigadier's English error.
- `/plot flag <flag>` with no value shows the flag; a value other than on, off or default is refused.
- `/uxmplots reset` and `/uxmplots delete` ask first and act when typed again on the same block within 15 seconds.
- A contest file without `announced-at` is announced the first time the server reads it, and that moment is
  written into the file.
- `%board_on_<board>%`, `%shop_on_<kind>%`, `%plot_title%` (also `%uxmplots_plot_title%`) and `%hall_date%` for
  windows; the shipped boards and shop glow the tab on screen.

### Changed

- Builds on uxmLib 0.15.0 through uxm-gradle 0.13.0.
- Window titles are plain words with no colour or bold, as in every other UXM plugin.
- Money reads without decimals when it is whole (`25 diamonds`), and time left rounds up (`3d` for a contest that
  has just opened, `1d` rather than `1d 0h`).
- Lines that counted something put the number after a label (`Blocks changed: 12`, `votes: 3`), so no language
  reads "1 votes". `/plot slots` reads `Plots held: 1, limit: none`.
- Confirmations name their 15 second window; giving a plot up is a warning, not an error.
- Shop tiles are labelled Price and Status; gallery tiles are headed with the owner's name when the plot has none
  and leave out a rating nobody gave; hall tiles read `Place 1` and the day the contest closed.
- `uxmplots.admin.*` names all nineteen admin nodes, so it works without a permissions plugin that expands
  wildcards. `/plot buy` on a plot for sale asks `uxmplots.sell`.

### Fixed

- A planted board hangs above the ground and moves when `boards.conf` is reloaded.
- Theme roles such as `<muted>` paint in sign, hologram and board lines instead of showing as text.
- A banned row in the members window lifts the ban instead of opening the grades window.
- `/uxmplots unlock` on a plot no contest holds says so; a board kind that does not exist, a board taken down and a
  board name that stands nowhere each have their own reply.
- `/contest invite` on an own-plot contest, `/contest enter` with the wrong mode, `/contest leave` after entries
  close, `/contest tour` outside judging and `/contest scores` with no entries answer with the right line.
- `/uxmplots phase` names the contest instead of its id.
- A shop tile reads as yours as soon as it is bought.
- The plot panel's decoration button no longer shares the picture button's icon.

## [0.1.0](https://github.com/UXPLIMA/uxm-plots/compare/uxm-plots-v0.0.1...uxm-plots-v0.1.0)

### Changed

- The documentation has an operator guide.
- The shipped comments speak to the server owner; notes meant for developers are gone.
- The shipped `config.conf` lists `storage` right after `language`, and `menu` last.
- The SQLite database lives under data/ and moves there by itself on the first start. The config copy is in backups/.
- Protection, rating, contests and network live in their own files. An existing config.conf is split automatically on the first start.
- Leaderboards in config.conf is now leaderboard, contests.vote-reward.timezone is now time-zone, and editors/ is now editor/. The first start moves them; a setup that copies these files should use the new names.
- Use the shared names for boards, zones and editors.

### Fixed

- Point the plugin website at uxplima.com.

## 0.0.1 (2026-10-27)

### Changed

- Versions restart at 0.0.1 under the UXPLIMA repository standard. Commands, permissions, configuration files and stored data stay as they were.
- The jar and a `SHA256SUMS` file are attached to every release.
