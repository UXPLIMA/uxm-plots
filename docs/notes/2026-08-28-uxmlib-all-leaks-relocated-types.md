# uxmlib-all leaks its relocated internals

**Date**: 2026-08-28
**Kind**: open defect, in uxmLib rather than here
**Owner**: the uxmLib repository, which a different session maintains

## What is wrong

`com.github.UXPLIMA.uxm-lib:uxmlib-all:0.5.0` is the shaded standalone plugin jar. It
relocates Configurate into `com.uxplima.uxmlib.libs.configurate`.

A consumer that depends on it cannot call every part of the API. `MessageCatalogLoader.fromNodes`
takes a `Map<Locale, ConfigurationNode>`, and against `uxmlib-all` that is the relocated
type. A consumer holds the real `org.spongepowered.configurate.ConfigurationNode`, and the
compiler rejects it:

```
incompatible types: Map<Locale,org.spongepowered.configurate.ConfigurationNode>
  cannot be converted to Map<Locale,com.uxplima.uxmlib.libs.configurate.ConfigurationNode>
```

## Why it happens

One artifact carries two roles. The uxmLib README describes `uxmlib-all` as "the aggregate
of every module on the API surface, and the standalone server-side plugin jar". An API
aggregate must not relocate anything. A server jar must.

## What we do about it

We take the individual module artifacts. See `docs/adr/0002`.

## What uxmLib should do

Split the roles: publish `uxmlib-all` as an unshaded aggregate that only depends on the
modules, and publish the server jar under a separate artifact id or classifier.

Report this to the user, so that the uxmLib session can decide.
