# No window was written out

On a real server every window of this plugin answered "the window has no file": `/plot`, the gallery, the
shop, the board, the flags and the rest.

`Windows.read` reads a window only from `menus/` in the data folder. `extractDefaults` wrote out the
configuration, the worlds, the catalogues, the contests, the editor layouts and the languages. It never
wrote out `menus/`. So on a first install no window file existed, and every window was forgotten at boot.

The tests all passed. Each window test registers its spec by hand, and `ThePluginEnablesTest` only asked
whether wiring threw. It was found by a bot typing `/plot` on a scratch server, after 344 slices.

The fix follows the family: every shipped window is written out on each start where it is missing, the
way uxm-backup and the other plugins do. `ThePluginEnablesTest` now also checks that every window in the
jar is on disk once the plugin is up. A bot then pressed every button of `/plot` and every window one
press away: 71 windows opened with nothing unexpanded in them, and the console had no error.

The `Windows` javadoc said that deleting a window's file takes the window away. That holds only until the
next start writes it back. It now says so, and says that a window is switched off for good by switching
off its command. uxm-backup's `Windows` makes the same claim.
