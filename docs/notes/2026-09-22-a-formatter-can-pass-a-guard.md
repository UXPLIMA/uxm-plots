# A formatter can pass a guard that a person would fail

2026-09-22, while proving `NothingCanDeleteAnArchivedBuildTest`.

## What happened

The guard said the archive folder must not be nested under the snapshot folder, and it said so by
checking that the source does not contain the text:

    resolve(SNAPSHOTS).resolve(ARCHIVE)

I broke it on purpose by nesting exactly that. The guard passed.

`spotlessApply` had wrapped the chain, because the line was now too long:

    new ArchiveFiles(plugin.getDataFolder()
            .toPath()
            .resolve(SNAPSHOTS)
            .resolve(ARCHIVE)),

The text the guard looked for was never in the file. The defect was.

## Why it matters more than it looks

The break that triggered the wrap is the same break that makes the line longer, and a line gets longer
exactly when somebody adds a step to a path. So the guard was blind in precisely the case it existed
for, and it would have been blind silently: a guard that never fails looks the same as a rule that is
never broken.

## What to do

A guard that matches a call chain reads the source with the whitespace taken out:

    String packed = code.replaceAll("\\s+", "");

Match against `packed`, not against the file. Keep the unpacked text for anything that is a single
token, a field declaration or a whole line, where the formatter has nothing to move.

More generally: **prove a guard by breaking it, and read which of its tests failed.** This one had four
tests and I expected two to fail. One did. Counting them is what found this.


## It happened again, differently

2026-09-22, later the same day, proving `TheContestBarIsReadFromTheClockTest`.

The guard said nothing about the countdown may be held between passes, and it said so by looking for
`private long`, `private double` and `private float`. I broke it by holding the progress in a
`Map<String, Float>`, one entry per bar, which is how somebody would actually write it.

The guard passed. The defect was there.

Same shape as the formatter, different cause: **a guard that names the wrong ways has to name all of
them, and it never does.** Name the right ones instead. The guard now reads every field declaration and
compares against a list of the eight this class is allowed to hold, so anything else fails whatever it
is called and whatever it is wrapped in.

Both halves of the lesson are the same sentence: **a clean pass is not evidence. Predict which of a
guard's tests will fail before you break it, and check that the ones that failed are the ones you
predicted.** Both times the count was the only thing that showed the hole.


## And a third time: reading the wrong line

2026-09-22, proving `NothingBoughtIsEverTakenBackTest`.

The guard said "buying something already owned is asked before anything is charged", and said so by
comparing two `indexOf` results over the whole file:

    code.indexOf("unlocks.has(player, offer.kind(), offer.entry())") < code.indexOf("pay.test(price)")

I broke it by moving the already-owned check to after the payment. The guard passed.

`mayUse` also calls `unlocks.has(player, offer.kind(), offer.entry())`, and it sits earlier in the file.
`indexOf` found that one. The guard was comparing a line in one method against a line in another and
reporting on neither.

## The one sentence all three share

**Search the smallest thing that can hold the answer.** A method body, not a file. Whitespace-free, not
as formatted. A list of what is allowed, not a list of what is not.

And under that, the thing that actually caught all three: **predict how many of a guard's tests will
fail before you break it, and count the ones that did.** Every one of these guards passed its own suite
cleanly. The only signal that anything was wrong was a number being smaller than expected.


## Fourth: an index in one method against an index in another, again

2026-09-22, proving `EveryOverwriteTakesAPictureTest`.

The guard compares where a picture is taken against where blocks are written. It read both out of the
whole file. In `PlotTemplates`, the picture is taken in `apply` and the blocks go down in `putDown`,
which is declared below it, so the write's index was always the larger one whatever `apply` actually
did. I broke the ordering and the test passed.

Same cause as the shop's, found the same way: a number smaller than the prediction.

The guard now names the method each pair lives in and cuts it out first. It also names the call that
*starts* the write rather than the call that does it, because the two are in different methods by
design.

## A second lesson from the same guard

The first version also failed a correct file. `PlotSnapshots.resetKeepingAPicture` has two paths, and
one of them resets without a picture because the operator turned that setting off. A rule of "the write
never comes before a picture" is simply not the rule; the rule is "there is a write that happens after
a picture", and that the write is inside the callback rather than beside it, which is a separate test.

**Read the code the guard is about before writing the assertion.** Two of the four holes in this file
were found by breaking; this one was found by the guard failing on code that was right, which is the
cheaper of the two ways.


## Fifth: a list of files where the rule is about verbs

2026-09-22, adding the starter layout.

`EveryOverwriteTakesAPictureTest` holds a hand written list of the verbs that write over a plot, so
that adding a new one means reading the list. I added one: a world's starter layout, applied on claim,
in `PlotTemplates`, which was already on the list.

The guard passed. The list was keyed by file.

The rule is about verbs and the key was a file, so a second verb in a listed file was invisible. It is
now keyed by `file#method`, and the completeness check traces each write call back to its enclosing
method rather than only noticing which files contain one.

This one was found by expecting the guard to fail and finding that it did not, which is the same
instrument as the other four and the only one that has ever worked here.

## The five, in one line each

1. Match the formatted text and the formatter moves it. Read whitespace-free.
2. Name the wrong ways and you miss one. Name the right ones.
3. Search a file and you read the wrong method. Search the method.
4. Assert a rule you have not read the code for and you fail correct code.
5. Key a list by file when the rule is about verbs and a second verb hides.

All five passed their own suite cleanly. Every one was found the same way: **predict how many of a
guard's tests will fail before you break it, and count.**


## Sixth, and it is the first one again

2026-09-22, proving `NoWebhookAddressIsEverWrittenDownTest`.

The guard checks that nothing logs a webhook address. It looked for the offending text on the same
line as the `logger.warn`. The formatter wraps a long log call across four lines, so the break that
logged a failure's own message sat on a line of its own and the guard never saw it.

That is hole one, three weeks of lessons later, in a guard written by somebody who had just written
the note about hole one. It now reads statements rather than lines: find the opening of the call, take
everything to the closing `);`, and search that.

**Writing the lesson down is not the same as having learnt it.** The thing that caught it was not
memory, it was the count: two breaks, one failure.

## And the best outcome a guard can have

This one found a real defect on its first run, before any break. The load reported
`unreadable.getMessage()`, and a configuration parse error quotes the line it could not read, which on
that file is the line with the address on it. Nobody had to think of that; the guard asked whether any
failure's own words reach a log, and one did.


## Seventh: asking a question is not checking the answer

2026-09-22, proving `ANoteIsWrittenBeforeTheTransferTest`.

The guard says a stale handoff note must not be acted on. It checked that `stillMeantAt(` appears in
the method.

It does not check that anything happens when the answer is no. A version that asks, writes the answer
to the log, and then goes ahead anyway would have passed, and that is not a hypothetical shape: it is
exactly what somebody produces while "keeping the diagnostics" and removing a rule they think is in
the way.

The guard now checks that a `return;` sits between the question and the action.

This is a different mistake from the other six. Those were about reading the wrong text. This one read
the right text and asked too little of it. **A guard that checks a call is present is checking that
somebody typed a word.**

Deleting the check outright, incidentally, does not compile: the field holding the operator's setting
goes unread and Error Prone refuses it. That is worth knowing and is not a substitute, because the
version that compiles is the version somebody would actually write.


## Eighth: a guard that encodes a shape goes blind when the shape changes

2026-09-22, writing the in game contest editor.

`CentredMenuTitleTest` reads every `.title(` in the plugin and requires `MenuTitles.centre(` to be
the very next thing after the bracket. That was exact for as long as every window of ours was a spec
handed a finished component, which was every window until this one.

An editor's builder takes a function of the viewer and the thing being edited, so the centring sits
inside a lambda and the first thing after the bracket is the lambda's parameters. The guard read a
centred title as an offender, which is the harmless half. The other half is what matters: it would
have read an **uncentred** lambda title exactly the same way, so the day somebody quietened the false
alarm by adding the file to a skip list, the guard would have stopped seeing the defect entirely in
its new shape.

The fix is to search the whole argument rather than its first characters, and the fix that makes it
stay fixed is in the guard's own self-check: it now writes four fixtures rather than two, a centred
and an uncentred one in each of the two shapes.

The lesson is not about titles. **A guard written against one spelling is a guard with an expiry
date, and nothing announces it.** Every guard here reads source text, so every one of them has this
in it. What makes it survivable is the self-check beside each one: a guard whose reader is proved
against both the good and the bad spelling says out loud, on the day a new shape arrives, that it has
only ever seen the old one.


## Ninth: the third hole again, in a note that already names it

2026-09-22, proving `NoGameModeChangeTouchesAnInventoryTest`.

The guard says nobody's game mode is changed before they have been asked whether they are excused.
It read the whole file and compared the position of `hasPermission(KEEP)` against the position of
`setGameMode(`.

The break moved the question after the switch. **The guard passed.** The switch is in a private
helper declared below the method that asks, so the two positions were in two different methods, and
the order they are declared in is not an order anything runs in. The behaviour test caught the break;
the guard did not.

This is hole three, word for word, in a file that already carries hole three. The lesson was written
down, in this document, by the same hand, on the same day. Writing it down did not make it a habit.

What makes it a habit is not a better sentence. It is a rule with no judgement in it: **an ordering
assertion reads one method body, always, and never a file.** There is nothing to decide. A guard that
compares two positions cuts the method out first, or it is not asserting an order.

The prediction was wrong too, and that is the part worth keeping. Two tests were predicted to fail
across the two breaks, one each; one break failed the test predicted and the other failed nothing.
**A prediction that misses is the loudest signal a guard gives**, and it is louder than a break that
fails as expected: a guard that fails where you thought it would has told you nothing you did not
already believe.


## Tenth: the seventh hole again, while writing a guard against the ninth

2026-09-22, proving `NoEditWalksThroughTheProtectionTest`.

The guard says a world editor's edit is held inside the plot somebody may build on. Its third test
listed the things the rule has to ask about: which plot a block is in, whether that plot is claimed,
whether the player is trusted, whether they hold the bypass. Every one of them a `contains`.

The break made the unclaimed answer `return true` instead of `return false`, with the comment "empty
ground harms nobody", which is exactly how somebody would write it. **Every word was still there, so
the guard passed.** The behaviour test caught it.

This is hole seven: a guard that checks a call is present is checking that somebody typed a word. It
happened while writing a guard, in a file whose own comment already cites hole nine, on the same day
both were written up. The pattern is now unmistakable, and it is not about memory:

**A question and its answer are two different assertions, and only the second one is worth making.**
`contains("plots.find(")` says somebody looked the plot up. What the guard wanted to say is that a
plot that is not there refuses. The test now cuts out the method body, finds the position of each
question, and requires a `return false;` in the span between one question and the next.

Three of the ten holes in this document are the same shape: the guard read the right text and asked
too little of it. The other seven were about reading the wrong text. Both have a mechanical answer,
and neither answer requires anybody to remember anything:

- **Read one method body, never a file.** An ordering across two methods is not an ordering.
- **Assert the branch, never the call.** If the rule is "X refuses", the assertion is about what sits
  between X and whatever comes after it, not about X appearing.


## Eleventh: the whole catalogue is not the smallest thing that can hold the answer

2026-09-22, proving `EveryBoardReachesEveryPlaceTest`.

The guard demands every board reach all three of the places a board goes. Its third test asked whether
the catalogue contains a word for each board, and it asked by searching the catalogue.

The break added a seventh board called `GUESTBOOK` and plumbed it into none of the three. Two of the
three tests failed, as predicted. The word test passed: the catalogue contains the word "guestbook"
in the guestbook window's own block, so the test found it and was satisfied.

**The prediction is what found this.** Three tests were predicted to fail and two did. A break that
fails where you expected tells you nothing you did not already believe; a break that fails somewhere
else is the only free information a guard ever gives, and it is worth writing the number down before
the run for exactly that reason.

The fix is hole one's rule applied to a catalogue rather than to source: search the smallest thing
that can hold the answer. The test now cuts the window's own block out and looks for a line in it,
which also meant noticing that the file has two blocks called `board`, the chat lines and the
window's, and the one it wants is reached through the menu block.

A second thing went wrong while fixing it and is worth the sentence. The edit that was meant to
rewrite the block reader matched nothing, because the formatter had already wrapped the method's
`describedAs` across four lines, so the old body stayed and the new call site was passed to it. That
is hole one again, in the editing rather than in the guard: **after any edit that matched text, read
back the thing you meant to change.** A replace that silently did nothing is indistinguishable from
one that worked until something fails three steps later.


## Twelfth: a fence that cannot fail, twice in one afternoon

2026-09-22, writing `EverySettingReachesSomethingTest`.

The fence says every setting an operator writes reaches something that acts on it. It is the third of
three: a setting the code reads and no file shows, a setting a file shows and no code reads, and this
one, a setting read into a record and never taken out of it. That third gap is where
`cross-boundary.dispensers` lived for months while both of the other fences were green.

Writing it needed two corrections and both were found by breaking it, not by reading it.

**A doctor line is a report, not an act.** The first version searched the whole plugin for anything
naming the setting, and the composition root names several of them in health checks. A break that took
the dispenser switch back out passed, because the doctor still mentioned it. Reporting a setting is
not obeying it. The guard now cuts `healthChecks` out of the composition root before it looks at it.

**A copy call is not a reading.** The second version let a record's own body vouch for a component,
which is right for `Network.transport`, read by `isSql()`, and wrong for anything with a copy method:
`PlotWorldSpec.withShape` names all fifteen of its components inside one constructor call and looks at
none of them. Every component of every record with a copy would have passed for free. The guard now
strips the record's own `new X(...)` calls out of the body before searching.

Both are the same mistake in different clothes, and it is the one this document keeps returning to:
**a fence is only worth what its break is worth, and a fence nobody has broken is a fence nobody has
read.** Neither of these would have been found by re-reading the test. Both took ninety seconds of
breaking it on purpose, and the second only appeared because the first fix was applied and the break
was run again rather than assumed fixed.

## The thirteenth hole: a cut between two marks that read backwards

Not a guard this time. The tool that edits the code.

Moving the floor commands into a block of three faces meant cutting the old two out of `PlotCommand`
and putting the new six in their place. The cut was written as the text between the start of the floor
block and the start of the block after it, which was the reset. That is a fine way to describe a cut
and it was the wrong description of this file: the clear command had been inserted one slice earlier
directly above the floor one, so the mark that was supposed to come second came first. The slice
between them was empty. An empty slice matches at position zero, so the six new commands were written
to the top of the file, above the package line, and the two old ones stayed where they were.

The compiler caught it, loudly and immediately, which is the only reason this is a note rather than a
defect. It would not have been caught if the two blocks had been in the order the edit assumed and the
slice had merely been too short.

**A cut between two marks asserts that the first mark comes before the second.** One line, before the
cut, every time:

```python
assert start < end, "the slice reads backwards, which would have matched nothing"
```

This is the eleventh hole again, in the other direction. That one said to read back the thing you
meant to change after an edit that matched text. This one says the same about an edit that matched
*positions*: a position pair is as capable of quietly meaning nothing as a search string is, and an
empty range is the quietest thing a text edit can do.
