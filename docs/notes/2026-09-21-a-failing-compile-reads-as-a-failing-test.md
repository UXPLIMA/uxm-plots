# A failing test compile reads as a failing test, and I believed it three times

Found on 2026-09-21, while writing `EveryPortMethodIsCalledTest`.

## What happened

The new guard reported five port methods as dead. Every one of them was called, and I checked by
hand. I fixed the guard, ran it again, and got the same five. I fixed it again, forced a rerun,
deleted the compiled class, and got the same five. I wrote the guard out as a standalone program,
ran it against the same tree, and it reported none.

`compileTestJava` had been failing the whole time. Error Prone refused `Pattern.split` under
`StringSplitter`, the task failed, and Gradle ran the **previously compiled** test class: the
version with the bug I had already fixed. The XML it wrote looked exactly like a test failure, and
it was the truth about a class that no longer exists in the source.

## Why I did not see it

The script I read the results with looks for failures in `build/test-results/test/*.xml`. It does
not read whether the build got as far as compiling. A compile failure leaves the old XML in place,
so a run that never compiled and a run that failed a test are the same two lines on the screen.

`grep -E "error:" build.log | head -5` was in the same script and would have said so. It printed
nothing because I put it after the XML scan and read the first thing I saw.

## What to do

**Read the exit code of the build before reading the test results.** A non-zero exit with no test
failure in the XML is a build that did not run the tests, and the log says which task stopped it.

This also makes a rule of the guard-proving discipline: a break has to compile, and so does a fix.
That was already written down after the same thing happened twice with `UnusedVariable`. This is
the third shape of it: the first two were breaks that did not compile, and this was a fix that did
not compile. The shapes differ and the lesson does not.

## The guard this was in aid of

`EveryPortMethodIsCalledTest`, which is worth having and found a real defect on its first honest
run: `RatingRepository.forget` and `VisitRepository.forget` had shipped with no caller, so
abandoning a plot left its ratings and its visits behind for whoever claimed the square next.

## The third and fourth times, 2026-09-21

Twice more the same day, and each with a different task stopping the build before the tests ran.

- `compileTestJava` failed on `StringSplitter`, which is what this note was written for.
- `spotlessJavaCheck` failed because a line grew past the width after an edit, and the build stopped
  at formatting. Same symptom exactly: the old XML sat there and read as one failing guard.

The rule that would have caught all four, written as a command rather than as a resolution:

```
./gradlew build -q > /tmp/build.log 2>&1; code=$?; echo "build exit=$code"
[ $code -ne 0 ] && grep -E "Task :.*FAILED|error:" /tmp/build.log | head -5
```

**Print the exit code, then the failing task, and only then the test results.** A results scan on its
own cannot tell a run that failed a test from a run that never reached one, and the second is more
common than the first.
