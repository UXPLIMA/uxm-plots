# A skipped test reports as green

Date: 2026-08-28
Found while: building uxmCosmetics, whose admin command takes an `OfflinePlayer`.

## What happened

`CommandRenameTest` reported green for a whole build without ever running.

The chain: the admin command takes an `OfflinePlayer`, so uxmLib asks Brigadier for
`ArgumentTypes.playerProfiles()`, MockBukkit's `VanillaArgumentProviderMock.playerProfiles`
is unimplemented, and the exception it throws extends `TestAbortedException`. JUnit records
that as a **skip**, not a failure. Gradle prints "106 tests passed" and says nothing else.

So the guard that proves a command can be renamed from a file stopped protecting anything,
and the build kept saying it was fine. Every plugin whose admin command takes an
`OfflinePlayer` had the same hole.

## What we changed

There is no legitimate skip in this repository, so a skip now fails the build.
`verifyNoSkippedTests` reads the JUnit XML after the tests run and fails `check` when any
suite reports a skip, naming the suite and the count.

## The guard was wrong on its first try, in the same way

The first version read `file.readText().substringBefore(">")`. The first `>` in a JUnit XML
closes the `<?xml ... ?>` declaration, so it read a line that has no `skipped` attribute,
found nothing, and passed. It was a green guard over a real skip, which is exactly the
defect it was written to catch.

Proved twice, after fixing it to read the `<testsuite` tag:

```
> A test was skipped rather than run, so it guards nothing:
    com.uxplima.template.SkipProofTest: 1
```

## The lesson

Prove a guard by breaking what it watches, every time, without exception. A guard that has
never been seen to fail is not a guard, it is a comment. This one was written by somebody
who had just written a note saying so, and it still shipped broken for ten minutes.
