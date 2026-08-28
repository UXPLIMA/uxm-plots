# The template never gave anything back

Date: 2026-08-28
Found while: building uxmDailyRewards from this template.

## What was missing

`TemplatePlugin` had `onEnable` and nothing else, and `PluginModule` had `wire()` and no
counterpart. The template opens nothing, so nothing leaked here.

Every real plugin opens something: a database, the GUI listener, a repeating task. A
reload disables and enables the plugin again, so anything left open leaks once per reload,
and an operator who reloads ten times while tuning a config ends with ten open pools.

The template taught the shape of a plugin and left out half of the lifecycle. Each plugin
then invented the missing half, and one of them forgot.

## What we changed

`TemplatePlugin` holds the module and calls `shutdown()` in `onDisable`. `PluginModule`
has a `shutdown()` with an empty body and a comment naming what belongs in it, and saying
to close in the reverse order of `wire()`.

An empty method looks like waste. It is not: it is the place, and a place that has to be
invented is a place that gets forgotten.

## The lesson

A template teaches by its shape. What it leaves out is taught as "not needed".
