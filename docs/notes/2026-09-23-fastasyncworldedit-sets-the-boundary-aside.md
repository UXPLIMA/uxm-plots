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
