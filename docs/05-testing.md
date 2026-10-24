# 5. Testing

## 5.1 What to test at which layer

| Layer | How | Why |
|-------|-----|-----|
| `domain/` | plain JUnit, no server, no mock | The rules are pure Java, so a test runs in milliseconds |
| `application/` | plain JUnit with a hand-written fake | A use case names only ports, so a fake is enough |
| `adapter/` | MockBukkit | Only the translation needs a server |
| the whole build | ArchUnit and source guards | A convention that nothing enforces erodes |

Most of the value is in the first two rows. If a rule is hard to test without a server, it
is in the wrong layer. Move it into the domain.

## 5.2 Fakes, not mocks

Write a fake. `FakeExampleRepository` is one: it behaves, it stores, it reads back.

A test built on a fake reads as a story about the use case. A test built on stubbed calls
reads as a list of stubs, and it breaks when the port grows a method that the test never
cared about.

Use Mockito for a collaborator you only need to observe, not for one you need to behave.

## 5.3 Naming a test

`@DisplayName` carries the behaviour, in a full sentence:

```java
@DisplayName("the limit is refused at the limit, not one past it")
```

The method name says what, the display name says what the reader should conclude. A test
report then reads as a specification.

Test the boundary, not the middle. "At the limit, not one past it" is where an off-by-one
lives.

## 5.4 Proving a guard

**A guard that cannot fail is not a guard.** Before you trust one, prove it in both
directions:

1. Introduce a real violation.
2. Run the build. Confirm that it fails, and that the message names the violation.
3. Remove the violation.
4. Run the build. Confirm that it passes.

This is not ceremony. In the plugin canon, `verify-canon.sh` reported 44 successes for
months while it validated a document that no longer matched the build. The fences in this
repository were proved this way before they were committed: a class in `domain/` that
imported `org.bukkit.Material` and held a MiniMessage literal made
`domainHasNoServerTypes` and `NoInlineTextTest` both fail, and removing it made the build
green again.

## 5.5 Writing a source guard

ArchUnit reads bytecode, so it sees a dependency but not a literal. When the rule is about
text, read the source instead. `NoInlineTextTest` is the pattern: walk `src/main/java`,
skip comment lines, match the signal, and report the file and the line.

Keep the allowed list explicit and small. `NoInlineTextTest` exempts exactly one file, the
key enum, and it names it in a constant.

## 5.6 Storage on every backend

A test that touches the database is written once and marked `@EveryBackend`, from
`uxmlib-storage-testing`. It runs on a SQLite file and on MySQL 8.4, MariaDB 11.4 and
PostgreSQL 18 servers that the test starts in containers, each time on an empty database of
its own. SQLite ignores type names, lengths and most syntax rules, so a store tested on it
alone can be broken on every other backend while the build stays green. `StorageRoundTripTest` is the
one here.

These tests carry the tag `real-database` and run in the `databaseTest` task, which `check`
depends on. They need Docker. `./gradlew databaseTest` runs them alone.

`StoreRunsOnEveryBackendTest` covers what they cannot see: `paper-plugin.yml` names a loader
that fetches the drivers, the shipped `storage` block is the named form with no URL, and every
table and index a migration names starts with `{prefix}`.

## 5.7 The gate before a commit

```bash
./gradlew spotlessApply
./gradlew build
scripts/check-style.sh
scripts/check-docs.py
```

All four green. No commit otherwise.
