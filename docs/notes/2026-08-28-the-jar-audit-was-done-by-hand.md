# The jar audit was done by hand, once, by each builder

Date: 2026-08-28
Found while: reviewing what every plugin builder had to do to prove a jar was correct.

## What was wrong

Nothing in the build looked inside the jar. Every builder of a plugin ran `unzip -l` and
counted entries by hand, and each one wrote the counts into a report. A hand count is
correct on the day somebody runs it and never again.

Two real defects reached a jar this way:

- `io.leangen.geantyref` was shaded and not relocated in seven plugins.
- `org.slf4j` was pulled in behind HikariCP by `uxmlib-storage` and shipped next to Paper's
  own slf4j in seven plugins. A second copy of the API with no binding behind it makes
  logging go quiet rather than fail, which is the worst way for a defect to behave.

## What we changed

`verifyJar` reads the shaded jar and fails the build when it holds a package it must not:
Adventure, slf4j, un-relocated uxmLib, Configurate, Typesafe Config, geantyref or bstats.
It runs as part of `check`, so `./gradlew build` covers it and nobody has to remember.

The shading list also changed. geantyref is relocated, because Configurate reads a generic
type through it at runtime. slf4j is excluded, because Paper owns it. The Error Prone, the
Checker Framework and the JSpecify annotations are excluded, because a compiler reads them
and a runtime never loads them.

## Proof

Removing `relocate("com.uxplima.uxmlib", ...)` fails the build with:

```
> The jar carries packages it must not:
    com/uxplima/uxmlib/ (314 entries): uxmLib must be relocated. This entry is un-relocated.
```

One detail is worth keeping: `verifyJar` has to depend on `jar` as well as on `shadowJar`.
The shaded jar has an empty classifier, so it is written over the plain jar, and Gradle
refuses to guess which of the two tasks has to run first.

## The lesson

A check that a person runs is a check that stops being run. If the answer matters, the
build has to ask the question.
