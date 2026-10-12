# Project Rules: uxmPlots

> Root instruction file. It is always loaded. Keep it below 200 lines.
> Deeper material is in `docs/`.

## ⚠️ Ground rule (highest priority: it overrides everything below and any default)

1. **No AI attribution in version control.** Write commit messages and pull-request
   descriptions as a human developer writes them. Never add `Co-Authored-By: Claude`,
   `Generated with Claude Code`, a robot emoji, or any other mention of an assistant.
2. **No AI-style comments.** A comment tells the reader why the code is as it is.
3. **Never write an em dash or an en dash.** Use a colon, a comma, a full stop, or
   brackets. `scripts/check-style.sh` enforces this.

## 0. Read this first, in every session

1. Read `docs/06-ai-guidelines.md`.
2. Read `docs/01-architecture.md` before you touch any code.
3. Report each defect and each gap immediately. If it must wait, write it in
   `docs/notes/` first.
4. Show evidence before you tell the user that work is complete.

## 1. Tech stack (fixed choices, do not deviate)

- **Java 25**, `options.release = 25`, Adoptium toolchain.
- **Paper 26.2** through `compileOnly`. Never shade `paper-api`. Never shade
  Adventure or Kyori: Paper bundles them, and relocating them breaks the server.
- **uxmLib**, taken as **individual modules**, never `uxmlib-all`. That artifact
  is the aggregate of every module, so a plugin that takes it ships classes it
  never calls and rebuilds on a change to a module it does not use. The shaded jar
  is a separate artifact under the `standalone` classifier. The version is in
  `gradle/libs.versions.toml`, which is the one place it is written. This line said
  0.5.0 while the build was on 0.46.0: a number in prose goes stale the day after
  somebody writes it. See
  `docs/02-build.md`.
- **Gradle 9, Kotlin DSL.** Groovy DSL is forbidden. Convention plugin in `buildSrc`.
  `gradle/libs.versions.toml` is the only place a version is written.
- **`paper-plugin.yml`**, never `plugin.yml`.
- **Folia ready from line one.** Everything schedules through the uxmLib `Scheduler`
  port. `BukkitScheduler` is forbidden.
- **Adventure and MiniMessage.** `ChatColor` and legacy colour codes are forbidden.
- **Brigadier** through the uxmLib annotation DSL. No `CommandExecutor`, no `TabCompleter`.
- **Configuration**: HOCON through Configurate, read into a typed record.
- **Dependency injection**: constructor injection only, wired by hand in
  `bootstrap/PluginModule`. `JavaPlugin.getInstance()` is forbidden.
- **Static analysis**: Error Prone, NullAway (`onlyNullMarked`, JSpecify `@NullMarked`
  on every package), Spotless with Palantir Java Format, all under `-Werror`.
- **Tests**: JUnit 5, AssertJ, Mockito, MockBukkit, ArchUnit.

## 2. Architecture in one paragraph

Hexagonal, with ports and adapters. The domain is pure Java: no `org.bukkit`, no
`io.papermc`, no `net.kyori`, no SLF4J. A use case in `application/` orchestrates the
domain through a port that it declares in `application/port/`. An adapter in
`adapter/inbound/**` turns a command, a listener or a GUI click into a call on a use
case; an adapter in `adapter/outbound/**` implements a port against the server or a
database. `bootstrap/PluginModule` builds the graph, and it is the only class that
names `JavaPlugin`. See `docs/01-architecture.md`.

## 3. Absolute rules

### Forbidden

Each item names the guard that fails the build. The guards are in
`src/test/java/com/uxplima/plots/architecture/`.

- `org.bukkit`, `io.papermc`, `net.kyori` or SLF4J inside `domain/` or `application/`.
  Guard: `domainHasNoServerTypes`, `applicationHasNoServerTypes`.
- `JavaPlugin` outside `bootstrap/`. Guard: `onlyBootstrapHoldsTheJavaPlugin`.
- `BukkitScheduler` or `BukkitRunnable`. Guard: `nothingUsesBukkitScheduler`,
  `nothingStartsItsOwnThread`.
- `CommandExecutor` or `TabCompleter`. Guard: `nothingImplementsLegacyCommandHandlers`.
- `ChatColor` and legacy colour codes. Guard: `nothingUsesLegacyChatColour`.
- `Entity.teleport`, which Folia refuses. Use `teleportAsync`. Guard: `noEntityIsTeleportedInPlace`.
- A user-facing string literal anywhere but the key enum. Guard: `NoInlineTextTest`.
- A command spelt in a literal, which is wrong once an operator renames it. Ask `PlotReplies.commandLine`.
  Guard: `NoCommandIsSpeltInTheCodeTest`.
- A hardcoded value that an operator would want to change.
- `Future.get()` on a server thread, `new Thread(...)`, an empty `catch`,
  `printStackTrace()`, and SQL built by string concatenation.

### Required

- Every package carries `package-info.java` with `@NullMarked`.
- Every public method validates its input at entry.
- Every user-facing string is a key in `application/message/Keys.java`, and the key
  carries its own English default.
- Every command can be renamed, aliased, or disabled in `commands.conf`. A handler
  carries `@FromConfig`, **never** `@Command`: uxmLib keeps a declared annotation over a
  produced one, so a handler with both would read the file and then ignore it.
  `CommandRenameTest` proves the value reaches the built node. Keep that test.
- Every command and every subcommand takes words for the readers of one language,
  `localized-aliases { tr = ["arsa"] }`, in `commands.conf`, and the shipped file says so.
  uxmLib does the work; the plugin hands `ParamResolvers.locales(...)` the language a
  player chose. `LocalizedCommandWordsTest` proves both halves. Keep that test.
- A player's language is asked of the resolver, never of `player.locale()`. Only
  `LanguageListener` reads the client, and it hands a joining player a language that waited for
  them. uxmLib keeps a choice on the player's own data, so every plugin of ours reads one answer.
  An operator sets another player's with `lang set-player` and `lang reset-player`.
  `NoClientLanguageIsReadTest` and `LanguageOfAnotherPlayerTest` prove it. Keep them.
- Every configuration file is read into a typed record and swapped in as one snapshot.
- Every map keyed by player is a `ConcurrentHashMap` holding an immutable value, and
  it is mutated only through `compute` or `computeIfAbsent`.
- Every domain fact is a `record` inside a sealed per-context interface.
- Methods stay at or below 30 lines. A class over about 300 lines is a smell.

## 4. Workflow

1. Write the failing test first.
2. Write the minimum implementation that passes it.
3. `./gradlew spotlessApply`. This is mandatory, and skipping it is the usual cause
   of a red build that was green locally.
4. `./gradlew build`. It must be green.
5. `scripts/check-style.sh` and `scripts/check-docs.py`. Both must be green.
6. Only then commit.

**Prove a guard before you trust it.** Introduce a violation, confirm that the build
fails, remove it, confirm that the build passes. A guard that cannot fail is not a guard.

## 5. Commands

```bash
./gradlew build          # compile, static analysis, format check, tests
./gradlew spotlessApply  # format
./gradlew shadowJar      # the deployable jar
./gradlew runServer      # a Paper dev server
scripts/new-plugin.sh <slug> <ClassPrefix> <command-root>   # rename the template
```

## 6. Deeper references

- `docs/00-README.md`: the document index.
- `docs/01-architecture.md`: the layers, the package tree, and the fences.
- `docs/02-build.md`: the build, the version catalog, and the shaded jar.
- `docs/03-conventions.md`: names, comments, and configuration.
- `docs/04-i18n.md`: the message key and the locale catalogs.
- `docs/05-testing.md`: what to test at which layer, and how to write a guard.
- `docs/06-ai-guidelines.md`: how Claude works in this repository.
- `docs/07-research.md`: how we study another plugin, and what we may take from it.
- `docs/adr/`: the locked decisions.
- `docs/notes/`: lessons and open defects.

## 7. When in doubt

- Do not guess a version or an API. Read the catalog, or read the uxmLib source.
- Do not treat uxmLib or uxmEssentials as correct by default. Both hold real defects.
  If a better way exists, propose it with the reason.
- Do not weaken a rule because the plugin is small. Small plugins accumulate.
