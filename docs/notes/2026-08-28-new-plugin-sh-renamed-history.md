# new-plugin.sh renamed history, and PluginSettings changes in every plugin

Date: 2026-08-28
Found while: building uxmTags from this template.

## The script rewrote past notes

`scripts/new-plugin.sh` rewrote every `.md` file, `docs/notes/` included.

A note is a record. One of them says that the script itself had a defect on a
given day. After the rename, that note said the defect was in the new plugin,
which is not true. The plugin did not exist on that day.

The script now skips `docs/notes/`. Everything else is still renamed.

Proof: a copy of the template was renamed to `proof`, and the note kept the
words `com.uxplima.template`, while `src/main/java/com/uxplima/proof/` was
correct.

## PluginSettings grows a second argument

The template's `PluginSettings` takes one `Path`, the config file. Every plugin
that stores anything takes two: the config file and the data folder, because a
blank JDBC URL must fall back to a SQLite file inside the data folder.

The template does not store anything, so a second argument here would be a field
that nothing reads, and Error Prone would reject it. The change belongs to the
plugin.

When you make it, `CommandRenameTest` and `ConfiguredCommandsTest` construct
`PluginSettings` too. Update them in the same edit. Two plugins hit this in the
same week and both read it as a template defect, so it is written here instead.
