# An edit cannot be refused a forbidden block

Date: 2026-09-23
Found while: holding a world editor's edit to the contest freeze.

## What happens

The forbidden list refuses a command block, a spawner, a barrier and the rest when a player puts one
down, and since this morning when a minecart is put down or laid by a dispenser. A world editor's edit
is none of those. A player allowed to edit inside their own plot can `//set command_block`, or paste a
schematic full of spawners, and nothing in this plugin sees which block is being written.

## Why it is not fixed here

The boundary an edit is held to is uxmLib's `EditBoundary`, and it asks one question per block:
`mayChange(edit, x, y, z)`. It is told where and by whom, never what. The freeze could be added to it
today because the freeze is a question about the place. The forbidden list is a question about the
block, and the interface does not carry the block.

Answering it needs the library to pass the block being written, which is a change to uxmLib's
`EditBoundary` and to both editor bridges behind it. The library is released on its own and is not
published from this plugin's loop, so the gap is written down here rather than worked around.

## What would close it

`EditBoundary` gains the block state, or a second method asked with it, and `EditBoundaries` reads the
same forbidden list `ForbiddenBlockListener` reads. Until then, an operator who gives players an editor
and forbids command blocks should keep the editor's own block mask in step with the list.

## Resolved

The same day. uxmLib 0.113.0 tells a boundary what an edit writes: `mayWrite` with the block, `mayCreate`
with the entity, both namespaced and both falling back to `mayChange`. `EditBoundaries` answers both
from the same forbidden list `ForbiddenBlockListener` reads, and lets staff and a world that runs its
own arrangement past it the same way. `EditBoundariesTest` holds a block and an entity.

This holds under WorldEdit. Under FastAsyncWorldEdit nothing here holds an edit at all yet: see
`2026-09-23-fastasyncworldedit-sets-the-boundary-aside.md`.
