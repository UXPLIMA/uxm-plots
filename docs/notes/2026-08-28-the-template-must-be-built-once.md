# A template that has never been built is a guess

Date: 2026-08-28
Status: closed, the lesson stays

## What happened

This template was written, it compiled, its tests passed, and it was committed. The first
real plugin built from it, `uxm-glow`, found five defects within an hour:

1. `commands.conf` was shipped and documented, and **nothing read it**. Every command kept
   its compiled-in label. It looked correct in review because a configuration file that is
   never read looks exactly like one that is.
2. `shadowJar` did not call `mergeServiceFiles()`. The `META-INF/services` entries of the
   merged dependencies overwrite each other, and the loser goes quiet at runtime rather
   than failing at build time.
3. `paper-api` was `compileOnly` only, so no test could name a Bukkit type. Any fake that
   implements a uxmLib port has to, because `Location` and `Entity` are in the signatures.
4. `new-plugin.sh` rewrote `com.uxplima.template` but not `com/uxplima/template`, so every
   documentation reference written as a path survived the rename and pointed at a package
   that no longer existed.
5. Nothing above could surface, because the template had no test that touched the platform
   and no plugin had ever been built from it.

## Why each one hid

Every one of them is the same shape: **the thing that was supposed to check it did not
exist, and its absence looked identical to its success.** That is the same failure as the
uxmEssentials canon rot, where three documents cited a guard that had never been written.

## The rule that follows

1. A template is not finished when it builds. It is finished when a real plugin has been
   built from it and the defects that found have been fixed here.
2. A configuration file that nothing reads is worse than no file at all, because it makes
   a promise to an operator. Every file the plugin ships must have a test that proves it
   is read. `CommandRenameTest` is that test for `commands.conf`.
3. Before trusting any guard, break the thing it guards and watch it fail.
