# Map.copyOf loses the order, and a menu built from it changes between restarts

Date: 2026-09-21
Status: fixed here, open in the family

## What happened

`PlotWorldFiles` read the `worlds/` folder into a `LinkedHashMap`, sorted by file name, and then
published it with `Map.copyOf`. A test asked for two worlds, `apple` and `zebra`, and got them
back as `zebra, apple`.

`Map.copyOf` returns `ImmutableCollections.MapN`. That class picks a probe order from a salt the
JVM draws once per run, on purpose, so that nobody writes code that depends on its iteration
order. It works: the order is stable inside one run and different in the next one.

## Why it matters here

Every content catalogue in this estate has the same shape: read a folder in file name order into
a `LinkedHashMap`, publish it with `Map.copyOf`, and hand `values()` to whatever draws a window.
So a window listing that content is in a random order, and it is a different random order after
every restart. An operator who arranges their crates, jobs or worlds by naming the files sees the
arrangement hold until the next restart and then move, with nothing in any file to explain it.

It is invisible in a test, because a test runs in one JVM and the order is stable inside one.

## What was done here

`PlotWorldFiles` holds one record with both halves: the map for the lookup and a `List.copyOf` of
the insertion order for the listing. One volatile field, so a reader cannot see half a reload, and
`all()` hands back the list rather than the map's values.

## What the family owes

Measured on 2026-09-21: `Map.copyOf` appears 226 times across 22 plugins. Most of those are
lookups where order never mattered. The ones that matter are the content catalogues whose `all()`
feeds a window. In uxmCrates, `CrateWindows`, `CrateEditor` and `RewardWindows` each iterate
`crates.all()` to draw a list, and `CrateFiles.all()` reads `Map.copyOf`.

This is not a defect a plugin session should fix in another plugin's repository. Reported upward
on the day, and this note is the record.
