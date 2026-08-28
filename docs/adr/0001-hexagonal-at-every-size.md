# 0001. Hexagonal architecture at every plugin size

- **Status**: accepted
- **Date**: 2026-08-28

## Context

UXPLIMA is building a fleet of plugins. They range from three commands to a cosmetics
engine with ten categories.

Two layouts were considered:

1. Scale the structure to the plugin. A small plugin gets a flat layout; a large one gets
   the full hexagonal split. The principles hold in both, and the fences enforce them in
   both.
2. Use the full hexagonal split everywhere, whatever the size.

Layout 1 costs less per file in a small plugin. One command needs two files rather than
five or six.

Layout 2 costs more per file, and it buys one thing that layout 1 cannot: a single shape.
A person who has read one plugin can open any other and know where everything is. With a
fleet of plugins and more than one author, that matters more than the file count. Layout 1
also needs a judgement call at the start of every plugin, and a promotion path when a small
plugin grows, and both are places to get it wrong.

## Decision

Use the full hexagonal split in every plugin, whatever its size.

## Consequences

- Every plugin has the same package tree, so moving between them costs nothing.
- The fences in `architecture/` are identical in every repository, so a rule is written once.
- A small plugin carries more files than its size alone would justify. This is accepted.
- A plugin that grows never needs a restructure.
