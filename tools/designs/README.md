# Shipped designs

The scripts that draw the five designs the plugin ships in `src/main/resources/designs/`: `classic`, `castle`, `floating`, `sea` and `city`. Each design is a Sponge schematic of one cell, a plot and its share of the roads, with the note that tells the plugin which grid it is for. Each comes with the world file `/uxmplots design world` writes for it.

They are drawn by code rather than by hand so a design can be changed and drawn again, and every build gives the same bytes.

## Drawing them again

With Python 3 and nothing else installed, from this folder:

```
python -I build.py ../../src/main/resources/designs
python -I worlds.py ../../src/main/resources/worlds/creative.conf ../../src/main/resources/designs
```

`build.py` writes the schematics; name some after the folder to draw only those. `worlds.py` writes each design's world file from the shipped creative world's, with the design's grid, ground, walls, road and biome.

## What is where

| File | What it draws |
|---|---|
| `schem.py` | the schematic writer and the cell every design is drawn in |
| `build.py` | `classic`, `castle` and `city`, and the list of designs |
| `natural.py` | `floating` and `sea`: islands, terraces, the sea, the lighthouse |
| `nature.py` | the trees, bushes and ground cover of the two natural designs |
| `worlds.py` | the world file shipped beside each design |

## Rules a design keeps

- Nothing stands inside a plot above the ground. A plot is the owner's to build on, a reset puts a design's blocks back, and a merge closes a build with the plot's corner column. A tree on the road keeps its branches on the road.
- A road column that is open sky in a floating design is air up to the top of the wall, so the wall a merge closes a build with is taken down again when the plots part.
- A design changes only with the version of the plugin. A world keeps the design it was generated with, and its file in `designs/` is not written over.
