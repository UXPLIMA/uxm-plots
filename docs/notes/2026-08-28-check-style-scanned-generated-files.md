# check-style.sh scanned generated files

Date: 2026-08-28
Found while: building uxmChatColor from this template.

## What was wrong

`scripts/check-style.sh` ran `grep -rn` over the whole working tree. It excluded
`.git` and `node_modules` only. It read `build/` and `.gradle/` as well.

Those two directories hold compiled output, a decompiled resource, and a
downloaded dependency. None of it is ours. A long dash in a third party file
would have failed our guard, and the author of that file cannot be asked to
remove it.

The guard was green because nothing generated held a long dash on that day. It
was correct by luck, not by design.

## What we changed

The script now excludes `build/` and `.gradle/` as well.

## The lesson

A guard must state what it covers. A guard that covers more than it means to
will fail one day for a reason that nobody can fix, and the usual answer to
that failure is to delete the guard.
