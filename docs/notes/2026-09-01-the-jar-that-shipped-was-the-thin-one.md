# The jar that shipped was the thin one

Date: 2026-09-01. Closed here. Open in the fifteen plugins built before it.

Found on the first install of uxmBackup, whose build was green: every test, every fence, and
`verifyJar`.

`shadowJar` sets an empty classifier, so it writes `build/libs/<name>.jar`. The plain `jar`
task writes the same file. Nothing ordered the two, so whichever ran last won. A build that
ended with `jar` shipped a small jar with no library inside it, and the server loaded the
plugin and threw `NoClassDefFoundError` at the first uxmLib class.

Two changes, both here:

1. `tasks.jar { archiveClassifier.set("thin") }`. Two tasks, two files, no race.
2. `verifyJar` gained a **required** list beside its forbidden list. A jar with no
   `com/uxplima/<slug>/libs/uxmlib/` entry now fails the build.

The second is the more useful half. The forbidden list asks only what the jar must not carry,
and a jar that carries nothing passes it. A guard that reads an artifact has to ask both
questions.

Every plugin built from this template before today carries the same race, and the deployed
jar of each one is worth an `unzip -l` before it is trusted.
