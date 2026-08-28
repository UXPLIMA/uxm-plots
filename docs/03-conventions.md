# 3. Conventions

## 3.1 Names

| Thing | Rule | Example |
|-------|------|---------|
| Repository | `uxm-` prefix, kebab case | `uxm-glow` |
| Jar | `uxm` prefix, camel case | `uxmGlow-1.0.0.jar` |
| Package root | `com.uxplima.<slug>` | `com.uxplima.glow` |
| Plugin class | `<Prefix>Plugin` | `GlowPlugin` |
| Use case | a verb phrase, not a noun | `CreateExample`, not `ExampleService` |
| Port | what it is, not how | `ExampleRepository`, not `SqlExampleDao` |
| Outbound adapter | the technology first | `InMemoryExampleRepository` |
| Permission | `<root>.<feature>.<action>` | `uxmglow.colour.set` |
| Message key | dotted, lower case | `example.limit` |
| Configuration file | kebab case, `.conf` | `mystery-boxes.conf` |

A use case is named for what it does. `ExampleService` tells the reader nothing, and a
class with that name grows until it holds every verb in the context.

## 3.2 Comments

A comment says **why**, never what. The code already says what.

```java
// A volatile reference, not an AtomicReference. A reference assignment is already
// atomic, and volatile gives the visibility a reader on another region thread needs.
private volatile Snapshot current;
```

Never write a comment that restates the line under it. Never write a note to yourself.
Never mention an assistant.

When you disable a check, or accept a cost, or reject the obvious option, write the reason
next to it. A reader six months later cannot recover it otherwise.

## 3.3 Nullability

Every package carries `package-info.java` with `@NullMarked`. Inside a marked package
every type is non-null unless it is `@Nullable`. NullAway runs as an error, so a nullable
value that reaches a non-null position fails the build.

Validate at the boundary. Every public method starts with `Objects.requireNonNull` and a
range or enum check where one applies. An invalid value must not get past the constructor
of a value object.

## 3.4 Exceptions

A business rule returns an outcome. It does not throw. `CreateExample.Outcome` is the
pattern: a sealed interface with one record per case, so the caller must handle each one
and the compiler says so.

An exception is for a fault, not for a rule. Every catch either logs with context and
continues, or rethrows wrapped. An empty catch and `printStackTrace()` are forbidden.

Name a caught exception for what it is, not `e`:

```java
} catch (IOException unreadableCatalog) {
```

## 3.5 Configuration

- HOCON, read through Configurate into a typed record.
- Read the file once on enable and once per reload, then swap the snapshot in.
- Nothing outside `PluginSettings` reads a value by string path.
- Comment a value when the reason for it is not obvious.
- Nothing is hardcoded. If an operator would want to change it, it is a configuration value.

## 3.6 Encoding

UTF-8 without a byte-order mark. LF line endings. A final newline. `.editorconfig` holds
the rules. A byte-order mark on a `build.gradle.kts` breaks the build in a way that is hard
to see, so check for one when a build fails for no visible reason.

## 3.7 The long dash

Never write an em dash or an en dash, in code, in a comment, in a document, or in a commit
message. Use a colon, a comma, a full stop, or brackets. `scripts/check-style.sh` fails
the build over one.
