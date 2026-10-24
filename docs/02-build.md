# 2. Build

## 2.1 The single source of truth

Every version in this project is written in **`gradle/libs.versions.toml`**, and nowhere
else. This document does not repeat the catalog, and it never will.

That is deliberate. The uxmEssentials canon keeps a copy of its catalog inside a document,
and the copy fell six months behind the build without anything failing. Two sources of
truth produce drift. One source of truth cannot.

Read the versions here:

```bash
cat gradle/libs.versions.toml
```

Every coordinate carries the date on which it was verified. When you change one, verify it
against Maven Central or the upstream release page, and update the date.

## 2.2 The module layout

The build is a single Gradle project. `buildSrc` holds the convention plugin
(`uxm.java-conventions`), which applies the toolchain, Error Prone, NullAway, Spotless and
the test configuration. The root build file adds the dependencies and the shaded jar.

`buildSrc/settings.gradle.kts` re-imports the version catalog. Without that file, `libs.*`
does not resolve inside the convention plugin, and the build fails during configuration.

## 2.3 uxmLib: modules, never the aggregate

Take the individual artifacts:

```kotlin
implementation(libs.bundles.uxmlib)   // common, command, item, gui
```

**Never take `uxmlib-all`.** That artifact is the shaded standalone plugin jar. It
relocates Configurate into `com.uxplima.uxmlib.libs.configurate`, and those relocated types
then appear in the signatures a consumer has to name. `MessageCatalogLoader.fromNodes` is
the case that surfaced it: against `uxmlib-all` it wants a relocated `ConfigurationNode`
that no consumer can produce.

This is a defect in uxmLib, not in this build. It conflates two roles, the API aggregate and
the server jar, in one artifact. It is recorded in `docs/notes/`.

Add `uxmlib-storage`, `-hud`, `-integration`, `-condition` or `-update` when the plugin
actually needs them. Do not take a module you do not use.

## 2.4 The shaded jar

The plugin must run as a standalone jar, with no other plugin on the server. So uxmLib is
shaded in and relocated into our own namespace, and two plugins that shade the same library
cannot clash.

```kotlin
relocate("com.uxplima.uxmlib", "com.uxplima.plots.libs.uxmlib")
```

Never relocate Adventure or Kyori. Paper bundles them, and relocating breaks the server's
own serializers. The jar is checked for this: it must carry no `net/kyori` entry.

The MariaDB and PostgreSQL drivers are not in the jar. A server carries SQLite and MySQL's
driver and nothing else, so `PlotsLoader`, named as `loader` in `paper-plugin.yml`, hands the
coordinates uxmLib keeps in `StorageDrivers` to Paper's `MavenLibraryResolver`. The server
fetches them once into its `libraries` folder, and every plugin that asks shares that copy.

`minimize()` is off on purpose. uxmLib reaches Brigadier, the registries and MiniMessage
reflectively, and Configurate finds its codecs through the `ServiceLoader`. The minimizer
sees neither, and it strips what it cannot see.

## 2.5 The commands

```bash
./gradlew build          # compile, static analysis, format check, tests
./gradlew spotlessApply  # format, mandatory before build
./gradlew shadowJar      # the deployable jar
./gradlew runServer      # a Paper dev server
```

`spotlessApply` before `build`, every time. Palantir formatting is enforced, and a file
that a tool wrote is almost never already in that shape.

## 2.6 Why the configuration cache is off

It does not restore the Spotless formatter worker classloaders, which then fail with a
`NoClassDefFoundError` on a cache hit. Parallel execution and the build cache give most of
the speed without that fragility.
