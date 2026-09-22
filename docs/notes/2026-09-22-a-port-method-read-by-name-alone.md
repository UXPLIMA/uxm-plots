# A port method read by name alone reads as a port method somebody uses

Date: 2026-09-22
Found while: adding `close()` to the `Estate` port and asking why nothing had missed it before.

## What happened

`EveryPortMethodIsCalledTest` asks, for each method a port declares, whether any source that does
not implement that port contains `.<method>(`. That is the whole of the match.

`Estate.close()` was added, `ChannelEstate` implemented it, and the composition root did **not**
call it. The guard passed.

**The first version of this note named the wrong cause.** It said the port's own adapter counted
as a caller. That is not true: `callersOf` already skips the port's file and everything that
implements it, and that exclusion has its own comment explaining a bug it once caused.

The real cause is narrower and worse. The match is by method name on any object of any type.
`PlotCommand` contains `verbs.sessions().close(player.getUniqueId(), id)`, which closes a build
session and has nothing to do with the estate. `.close(` is `.close(`, so the guard read it as the
port being used.

## Why it matters more than it looks

The point of that guard, in its own words, is that a port is a promise in two directions. A method
nothing calls is a promise the application never made.

The hole is not random. **The likely name for a port method is the name everything else uses for
the same idea**: close, save, load, find, all, of, size, name, forget. Those are most of a port,
and every one of them is a word some other type in the tree also answers to. The bigger the tree,
the more of the port stops being checked.

## What we changed

Fixed the same day, in the slice after the one that found it. A call counts when it is made on a
name declared as the port, or as one of the classes that answer it.

The second half matters and was found by measuring: the composition root holds several stores by
their concrete type so the doctor can count rows, and a rule that accepted only the interface
reported `AcrossServers.hereIAm`, `AcrossServers.worldsKnown` and `SlotRepository.buyers` as dead.

**The tightened rule found two defects and two dead promises.**

- `AbandonPlot` forgot ratings, visits, notes and tips, and not reports. A build handed back with
  an open report kept the report. A new owner claimed the same square, and the queue still held a
  complaint about a build nobody could see: the member of staff working through it teleported to
  somebody else's plot and decided on it.
- `EnterContest.withdraw` took the entry away and left its votes. Votes are keyed to the contest
  and the build, so the same builder entering the same plot an hour later inherited the scores,
  and the voters could not put it right: the store still said they had judged that build, so the
  vote tour never offered it again.
- `MergeRepository.all` and `ArchiveRepository.of` had no caller and no requirement asking for
  one. Taken off their ports, which is the other half of what the guard's own message offers.

All four had been sitting behind name collisions: `forget`, `all` and `of` are called constantly
in this tree on other types.
