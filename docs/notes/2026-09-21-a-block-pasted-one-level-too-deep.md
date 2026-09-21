# A block pasted one level too deep, in both languages at once

Found on 2026-09-21, while adding the listing lines.

## What was there

`messages_en.conf` and `messages_tr.conf` both carried a second copy of the rating lines,
inside the panel's own menu block:

```
  menu {
    panel {
      flags { ... }

      rate {
      rated        = "..."
      changed      = "..."
      ...
      }
```

So the plugin shipped `menu.panel.rate.rated` in two languages. Nothing draws it. Nothing can:
the panel's window file names no such tile, and the rating lines the code sends are
`plot.rate.rated`, which is a different path and was also there, correct, forty lines above.

It was a slice of mine. The rating lines went in twice, and the second paste landed inside the
menu block instead of beside it.

## Why nothing caught it

Every guard we have looks the same way and it is the wrong way.

- `EveryKeyIsReadTest` walks `Keys` and asks whether anything says each key. It never sees a
  line that has no key.
- `EveryLanguageAnswersEveryKeyTest` walks `Keys` and asks whether each file answers it. Same
  direction, same blind spot.
- `CatalogStyleTest` compares the languages to each other. Both files carried the paste, so they
  agreed, and agreement was all it asked for. This is the part worth remembering: pasting into
  one language would have been caught, and pasting into both was not.
- `MenuFilesTest` proves a window never names a key nobody wrote. It does not ask the reverse.

HOCON parsed the block, so the build was green and stayed green.

## The guard

`EveryLineShippedIsReadTest` walks the English file and asks of every leaf whether it is a key
this plugin holds, a name some window writes as `@path`, or one of the two blocks the library
looks up by name. A path that is none of those is a line no player can ever be shown.

English alone, because `CatalogStyleTest` already proves the other languages answer the same
paths.

Proved by putting the block back: it fails naming `menu.panel.rate.rated` and
`menu.panel.rate.out-of-range`, and nothing else in the suite moves.

## What to take from this

Two guards that walk the same list in the same direction are one guard. When a check passes by
comparing two things to each other, ask what happens when both are wrong in the same way: that
is not a hypothetical, it is what a copy and paste does.

Every plugin in this estate has the enum-first pair and none of them has the file-first one. It
is worth carrying across.
