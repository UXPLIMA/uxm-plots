# No picture covers the roads of a merge

Date: 2026-09-23
Found while: resetting a merged build whole.

## What happens

A picture is taken of one plot's square. A merge opens the road between its plots, and the owner
builds across it. So what stands on an opened road, or on the crossing in the middle of a square of
four, is in no picture: not one the owner takes, not the one a reset takes first.

The first whole-build reset opened the roads again after the squares. Opening a road writes air
over it, so a reset took down everything built across the roads and nothing could put it back.

## What holds meanwhile

A whole-build reset or clear writes only the squares, each photographed first, and then the two
walls where the squares face each other, which lie inside those squares. The roads and the crossing
are left exactly as they are. A reset of a merge therefore leaves what was built across its roads
standing. That is a reset that did less than it says, and never one that lost something.

A picture taken on demand and a restore still work one square at a time.

## The repair

A picture of a merged build covers its squares, its opened roads and its crossings, written as one
set under the build's root, and a restore puts the set back. One rectangle round the build is not
the answer: a merge may be an L, and the rectangle round an L holds a square that is somebody
else's.
