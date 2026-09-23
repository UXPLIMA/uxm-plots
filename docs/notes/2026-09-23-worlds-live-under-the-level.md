# Worlds live under the level on 26

A server on 26 keeps every world inside the main level, at `<level>/dimensions/<namespace>/<key>`. A world
made as `creative` is at `world/dimensions/minecraft/creative`. Before 26 it was at `<container>/creative`.

The shape record and the pre-generation mark both looked in the old place. That folder never exists on 26,
and both read "no folder" as "not generated yet". So nothing failed and nothing was written:

- A world's plot size, road, walls, ground and biome could be changed under it. Brief item 3, the refusal,
  never ran.
- A pre-generation run never wrote how far it got, so every restart walked the square from the start.

Found by booting on a scratch server: the world folder had no `uxmplots-world.conf` in it.

`WorldFolders.forServer` now answers from the world's key, which is how the server names the folder. A loaded
world answers with its own key, because another plugin may have made it with a key that is not its name.

On the same boot, a world made on an earlier start and absent from bukkit.yml is loaded again by the same call
that creates one. The log says `loaded` for that and `created` only for a new world, and only a new world makes
the world files read a second time, so a refusal is said once.
