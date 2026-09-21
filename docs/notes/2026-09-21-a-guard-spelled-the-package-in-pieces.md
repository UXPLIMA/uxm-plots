# A guard spelled the package in pieces, and the rename could not see it

Date: 2026-09-21
Status: fixed here, open in the template

## What happened

uxmPlots was cloned from the template, `scripts/new-plugin.sh plots Plots uxmplots` ran, and
the first `./gradlew build` on untouched code failed with four failing tests in two guards:

```
EverySettingIsShownTest   NoSuchFileException: src/main/java/com/uxplima/template/adapter/outbound/PluginSettings.java
EveryTimerIsStoppedTest   NoSuchFileException: src/main/java/com/uxplima/template/bootstrap/PluginModule.java
```

Both guards read a source file off the disk to check it. Both spell its path as

```java
Path.of("src", "main", "java", "com", "uxplima", "template", "bootstrap", "PluginModule.java")
```

`new-plugin.sh` rewrites two spellings of the package, `com.uxplima.template` and
`com/uxplima/template`. Neither one appears in that line. The word `template` sits alone in a
string argument, so the rename walks straight past it and the guard keeps pointing at a package
that no longer exists.

## Why it hid

The template builds green, because in the template the path is correct. The defect exists only
in the output of the rename, and nothing builds that output except a new plugin on its first
day. Note `2026-08-28-the-template-must-be-built-once.md` is the same lesson: a template is a
guess until a plugin is built from it. That note's item 4 is this defect's older sibling, a path
spelling the rename could not see, and the repair then covered the slash form and not this one.

## What was done here

The two guards name `plots` now, which is what the rename would have written.

## What the template owes

The durable repair belongs in the template, not in each plugin, and it is not a third spelling
for `new-plugin.sh` to chase. A guard that needs its own package should derive it from the test
class it sits in, so the path is correct in the template, correct in every plugin and correct
in a plugin that is renamed again later.

Reported upward on the day. This note is the record.
