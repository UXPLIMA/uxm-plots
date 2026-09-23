# The plugin did not enable

Date: 2026-09-23
Found while: booting the plugin on a scratch Paper 26.2 server for the first time in a long while.

## What happened

Nearly two thousand tests passed, and the plugin failed to enable on a real server. Every one of the
tests built a piece of the plugin by hand. None of them ran `PluginModule.wire()` whole, so none of
them saw the order the pieces are built in.

The first boot threw, and each fix uncovered the next:

- A timer read the snapshot runner through a method reference, which checks its receiver when it is
  made. The runner is built with the commands, further down `wire()`.
- The plot signs, the planted boards and the automatic release read the words, the boards, the picture
  taker and the wall marker the same way, all before the commands built them.
- The boards read the plot cards before the cards were built.
- The edit guard loaded WorldEdit's classes on a server without WorldEdit. The library's presence check
  sits inside the class that extends WorldEdit's types, so reaching it at all loads them. Requirement
  twenty nine says the plugin never requires WorldEdit.
- Two windows registered the placeholder `member_name`, and the engine refuses a name registered twice.

## The rule

- A test wires the whole graph. `ThePluginEnablesTest` runs `wire()` on a mock server and fails on any
  throw. It is the cheapest place that sees an ordering fault, and it caught the first one above when it
  was put back.
- Something built later in `wire()` is read inside a lambda, never through a method reference or an
  argument evaluated now.
- A soft dependency's classes are touched only after its plugin is known to be there.
- A plugin is booted on a real server before a slice calls a feature finished.

## Resolved

The same day. The eager reads are deferred or moved after the commands, the edit guard is asked for
only when an editor is installed, and the member name is registered once for both windows. The library
fault is reported to the session that owns uxmLib: its own presence check should run before the class
that needs WorldEdit is loaded.
