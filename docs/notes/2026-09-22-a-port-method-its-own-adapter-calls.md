# A port method its own adapter calls reads as a port method somebody uses

Date: 2026-09-22
Found while: adding `close()` to the `Estate` port and asking why nothing had missed it before.

## What happened

`EveryPortMethodIsCalledTest` asks, for each method a port declares, whether anything in
`src/main/java` contains `.<method>(`. That is the whole test.

`Estate.close()` was added, `ChannelEstate` implemented it, and the composition root did **not**
call it. The guard passed. It passed because `ChannelEstate.close()` itself contains
`bus.close()`, and `.close(` is `.close(`.

So the guard read a call from an adapter to a different object of a different type as proof that
the port's own method is used. It was checked directly: removing `estate.close()` from the root's
shutdown path leaves `EveryPortMethodIsCalledTest` green.

## Why it matters more than it looks

The point of that guard, in its own words, is that a port is a promise in two directions. A method
nothing calls is a promise the application never made. The hole is not random: **the most likely
name for a port method is the name the adapter uses on the thing it wraps.** `close`, `save`,
`load`, `find`, `size`, `name`. Those are exactly the methods whose callers this guard cannot
distinguish, and they are most of a port.

## What to do

Exclude, for each port, the classes that implement it, then ask the rest of the tree. The
implementing classes are already found by the same test's `IMPLEMENTS` pattern, so the material is
there.

It is not fixed here. Widening it will list every port method that only its own adapter calls, and
that list has to be read one line at a time: some will be real and some will be a port whose
caller passes it as a method reference, which this test cannot see either. A slice of its own.

## What covers it meanwhile

`NothingTheRootOpensIsLeftOpenTest` holds the specific rule for the case above: a port that
declares `close()` is closed by the root's shutdown path, and the transport that holds a
connection gives it back.
