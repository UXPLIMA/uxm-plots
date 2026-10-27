# Overview

uxmPlots follows the hexagonal layout of the UXPLIMA plugin template under `com.uxplima.plots`:

- `adapter`
- `application`
- `bootstrap`
- `domain`

- `domain` holds values and rules and imports nothing from Paper.
- `application` holds the use cases and the ports they need.
- `adapter` turns commands, events and menus into use case calls and implements the ports with Paper,
  uxmLib and storage.
- `bootstrap` is the composition root: every object is built there and receives its collaborators through
  its constructor.

Configuration is read into immutable snapshots and swapped whole on reload. Work that touches files or a
database runs on the uxmLib `Scheduler` async lane; work on a player or a block runs on its region thread.
