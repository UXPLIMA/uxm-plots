# FastAsyncWorldEdit refused every edit in a plot world

Date: 2026-09-24
Found by: the live sweep, with FastAsyncWorldEdit on its shipped configuration.

## What went wrong

FastAsyncWorldEdit ships with `region-restrictions: true`. It then lets a player edit only inside a region a
protection plugin has named for them, and it refuses the rest before any boundary of ours is asked. This plugin
named none, so no player could edit in a plot world. The player was told nothing, and the console logged
"No allowed region" each time. The startup warning and the doctor said so, and told the operator to turn the
switch off.

## The repair

`EditRegions` names the build a player stands in, every piece of it, when they may build there. `PlotMasks`, in
the `fawe` source set, hands that to FastAsyncWorldEdit as a mask, and it is built by name only when
FastAsyncWorldEdit is running. FastAsyncWorldEdit asks a player for `fawe.uxmplots` before it asks the mask, so
the plugin declares that node at startup, granted to everybody.

Live on the scratch server, with the switch on: `//set` inside the plot wrote, a selection from 60 to 70 wrote
60 to 63 and stopped at the road, and a selection on unclaimed ground wrote nothing.

## The rule

A switch another plugin ships switched on is the configuration most servers run. Test against it, not against the
setting that makes our side work.
