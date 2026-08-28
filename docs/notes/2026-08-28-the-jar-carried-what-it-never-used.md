# The jar carried what it never used, and Mockito attached itself

Date: 2026-08-28
Found while: building uxmJoinItems and uxmPlayerHider from this template.

## Three packages were shaded but not relocated

The relocation list named uxmLib, bstats, Typesafe Config and Configurate. It
missed three packages that arrive with them:

- `io.leangen.geantyref`, which Configurate uses to read a generic type at
  runtime. This is the one that matters. Two plugins that both shade Configurate
  would have shared one loaded copy of it.
- `org.checkerframework`
- `com.google.errorprone.annotations`

The relocation list exists to stop exactly that clash, so a package left out of
it is the defect the list was written to prevent. All three are relocated now.

Proof: `unzip -l` over the template jar counts 0 entries for each of the three,
0 for `net/kyori` and 0 for un-relocated `com/uxplima/uxmlib/`.

## bstats was shaded and never used

Nothing in the template builds a `Metrics`. The library was in every jar for
nothing. The dependency is dropped and the catalogue entry stays, with a comment,
for the plugin that wants metrics.

## Mockito attached its own agent

Every test run printed:

```
Mockito is currently self-attaching to enable the inline-mock-maker.
This will no longer work in future releases of the JDK
WARNING: Dynamic loading of agents will be disallowed by default in a future release
```

The convention plugin now resolves `mockito-core` into its own configuration and
passes it as `-javaagent`. The warning is gone, and the tests will keep running
when the JDK refuses self-attachment.

## The script left a comment about itself

`settings.gradle.kts` explained that `new-plugin.sh` rewrites `rootProject.name`.
Step 5 of the same script tells you to delete the script. The comment then
pointed at a file that does not exist. The script rewrites that comment now,
while it is still there to do it.

## The lesson

A jar is a claim about what the plugin needs. Audit it with `unzip -l` and count,
rather than trusting the relocation list to be complete. A list is only correct
on the day somebody checked it.
