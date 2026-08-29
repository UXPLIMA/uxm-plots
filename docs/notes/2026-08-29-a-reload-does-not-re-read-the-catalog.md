# A reload does not re-read the message catalog

Date: 2026-08-29
Found while: bringing the plugins onto the UI canon and checking the look on the lobby
server.

## What is wrong

`/{command} reload` re-reads `config.conf` and the content files. It does not re-read
`messages/messages_*.conf`, and it does not re-read `theme.conf`.

The catalogs are read once, in `PluginModule.buildMessages()`, and the styled catalog is
handed to `Messages` at enable. Nothing holds a seam to swap it afterwards, so an operator
who edits a line, or who changes `locale`, sees no change until the server restarts. The
reload answers "the configuration is loaded again", which is true of the configuration and
untrue of the words that sentence is written in.

Every plugin of ours has this, so it is one defect with sixteen copies.

## Why it is not repaired yet

`Messages` is built from an immutable `MessageCatalog` and is injected into every command,
listener and menu. Re-reading means either a mutable holder inside `Messages` or a rebuild
of the whole graph. The first belongs in uxmLib, where `Messages` lives; the second is a
restart with extra steps.

The request is written down in `/home/uxm-briefs/UXMLIB-FOLLOWUP.md`.

## What to do in the meantime

Say so where an operator reads it: `docs/04-i18n.md` states that a catalog change needs a
restart. Do not let a reload claim otherwise.
