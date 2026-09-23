# FastAsyncWorldEdit sets the boundary aside

Date: 2026-09-23
Found by: the uxmLib side of the estate, while adding what an edit writes to the boundary.

## What happens

Requirement 30 holds a world editor's edit inside the plot the player may build on. Under WorldEdit it
does, block by block: the boundary, the contest freeze, and the forbidden list.

Under FastAsyncWorldEdit it does nothing. FAWE drops any extent a plugin hands it unless that plugin's
class is named under `extent.allowed-plugins` in FAWE's own configuration; with `extent.debug` on it
logs "Potentially unsafe extent blocked". And where an extent is allowed, FAWE routes its fast paths,
a region fill, a replace, an entity with its own id, straight past it. So on a FAWE server a player with
the editor is held by nothing this plugin has: not the plot's edge, not a freeze, not the list.

## Why it is not fixed here

The cure is FAWE's own API, a region mask or a batch processor, in the library bridge rather than in
this plugin. That is the next library slice, and this plugin wires it the day it is published.

## Meanwhile

The doctor's world edits line says so under FAWE, rather than counting the worlds that would hold an
edit if the editor let them. An operator running FAWE who gives players the editor should give it only
where a plot's own rules are not needed, or keep FAWE's own masks in step with them.

## Resolved

The same day. uxmLib 0.114.0 finds FastAsyncWorldEdit before WorldEdit, which it also answers to, and
holds its edits from inside the edit's own queue: every cell is asked `mayWrite` with its block, a created
entity `mayCreate`, and a tile, a biome cell or a removed entity `mayChange`. A refused cell is left as it
was. An edit whose queue takes no processor, which is what FAWE's `fast-placement: false` makes, is
cancelled whole and the player is told once. The boundary itself did not change: the same
`EditBoundaries` answers under both editors.

The plugin pins 0.114.0. The doctor's world edits line counts FAWE's worlds as it counts WorldEdit's,
and `WorldEditSayingTest` fails the build if the library under it no longer carries the FAWE guard.
