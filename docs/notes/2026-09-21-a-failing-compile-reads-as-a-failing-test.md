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
