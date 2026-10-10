# A count of one reads as many

Date: 2026-10-10
Found while: opening the contest scorecard live, with one entry in a contest being judged.

## What happened

The judging announcement said "1 builds are in it". The line wrote the noun after the count in the
plural, and a contest with one entry is an ordinary contest, not an edge case.

That line now reads "Builds entered: 1", which is right at any count.

The same shape is in about twenty other English lines: `<days> days`, `<count> plots`, `<left>
minutes`, `<limit> tags`, `<points> points`, `<votes> votes`, `<hours> hours` and more. Each of them
is wrong when the number is one. Neither the catalogue nor the library has a plural form, so a line
cannot choose its noun by the number.

The Turkish catalogue does not have this problem, because Turkish keeps the noun singular after a
number.

## The rule

- A line that puts a number next to a noun writes it so the noun does not depend on the number:
  "Builds entered: 1", "Minutes left: 1", rather than "1 builds" or "1 minutes".

## Open

The other English lines are not reworded yet. Two fixes are possible, and the owner decides which:

1. Reword each line to the form above. This is a text change in each plugin, nothing else.
2. Give the uxmLib text catalogue a plural form, which is a mechanism and may live there, and
   write each line with it.
