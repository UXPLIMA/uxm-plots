# Changelog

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
