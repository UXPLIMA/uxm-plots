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
