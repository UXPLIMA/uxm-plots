# Development

The build comes from `uxm-gradle`: `uxm.paper-plugin` adds the Paper API, Error Prone, NullAway, Spotless,
the shaded jar with every bundled library relocated under `com.uxplima.plots.libs`, and `verifyJar`,
which fails when the jar carries what the server owns or lacks the plugin's own classes. Versions come
from the `uxm` catalog.

## Build and run

```sh
./gradlew build       # everything CI runs
./gradlew runServer   # a local server with the plugin, in run/
```

## Shipped designs

The five designs in `src/main/resources/designs/` (`classic`, `castle`, `floating`, `sea`, `city`) are drawn
by the Python scripts in `tools/designs/`, so a design can be changed and drawn again, and every run gives
the same bytes. Each `.schem` is one cell with the note that names its grid; each `.conf` is the world file
`/uxmplots design world` writes for it. With Python 3 and nothing else, from `tools/designs/`:

```
python -I build.py ../../src/main/resources/designs
python -I worlds.py ../../src/main/resources/worlds/creative.conf ../../src/main/resources/designs
```

`build.py` draws the schematics (name some designs after the folder to draw only those); `schem.py` writes
them, `natural.py` draws `floating` and `sea`, and `nature.py` their trees and ground cover. `worlds.py`
writes each world file from the shipped creative world's.

A design keeps these rules:

- Nothing stands inside a plot above the ground, trees included. A reset puts the design's blocks back, and
  a merge closes a build with the plot's corner column, so a branch over the plot would become a row of
  leaves across the road.
- In a floating design a road column that is open sky is air up to the wall top, so the wall a merge
  closed a build with goes again when the plots part.
- A design changes only with a plugin version. A world keeps the design it was generated with, and a file
  already in `designs/` is never written over.

## Release

release-please keeps a release pull request open on `main`. Before merging it, rewrite its `CHANGELOG.md`
entry for operators and keep the pull request body's first and last lines, which release-please reads.
Merging it tags the release; the release workflow builds the jar on the organization runner and attaches
it with a `SHA256SUMS` file to the GitHub release.
