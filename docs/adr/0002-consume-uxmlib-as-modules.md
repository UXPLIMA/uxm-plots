# 0002. Consume uxmLib as modules, and shade it

- **Status**: accepted
- **Date**: 2026-08-28

## Context

uxmLib publishes an aggregate artifact, `uxmlib-all`, and one artifact per module. The
README describes `uxmlib-all` as both the API aggregate and the standalone server plugin
jar.

Those two roles conflict. The standalone jar relocates its dependencies, so `uxmlib-all`
carries Configurate under `com.uxplima.uxmlib.libs.configurate`. Those relocated types then
appear in signatures that a consumer must name. `MessageCatalogLoader.fromNodes` wants a
relocated `ConfigurationNode`, which a consumer cannot produce, and the build fails with a
type error that names a package nobody wrote.

Separately, a plugin of ours must run as a standalone jar. An operator can be given one
file, and it works, with no other plugin on the server. The alternative, one shared
`uxmlib-all` jar on the server that every plugin depends on, would use less memory in a
setup that runs many of our plugins, but it makes a single plugin impossible to hand out.

## Decision

Take uxmLib as individual module artifacts, never `uxmlib-all`.

Shade those modules into the plugin jar, relocated into `com.uxplima.<slug>.libs.uxmlib`.

## Consequences

- A consumer never names a relocated uxmLib internal.
- A plugin jar runs on its own, which is what distribution needs.
- A setup that runs twelve of our plugins loads twelve relocated copies of uxmLib. This is
  the accepted cost of a standalone jar.
- The defect in `uxmlib-all` is reported to the uxmLib owner. If uxmLib later splits the
  aggregate from the server jar, this record is revisited.
