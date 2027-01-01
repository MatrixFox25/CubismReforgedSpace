# What the add-on builds on in Ad Astra

Facts for stage 2, the planets. Ad Astra **1.16.26** for NeoForge 1.21.1, released 2026-09-13. Source:
`terrarium-earth/Ad-Astra`, branch `1.21.1`, commit `45abf0e`.

Most of this was read in its jar and source. What was seen in a running game is in "Trial C". Cubism's notes do not mention
Ad Astra.

## License

"Terrarium License v1":

- Code, and everything under `resources/data`, is **MIT**.
- Everything else is **All Rights Reserved**: textures, models, sounds.

So Ad Astra must be installed as its own mod. The add-on may ship changed data files, with the notice, but no assets.

## The planets fit Cubism well

| | Ad Astra's Moon, Mars, Venus, Mercury, Glacio | Cubism's overworld cube |
|---|---|---|
| Generator | `minecraft:noise` | `minecraft:noise` |
| Height | Y -64 to 319 | Y -64 to 319 |
| Sea level | 63, with air as the fluid | 63 |
| Terrain functions | Only types of vanilla | Knows the types of vanilla |

- Aquifers and ore veins are off on all five.
- Ad Astra has one terrain function of its own, `ad_astra:craters`, which Cubism would not know. No planet uses it. It
  also has a carver for craters, but no biome of this version uses that either. So the Moon has no craters.
- Two structures, the Moon dungeon and the pygro village, use Ad Astra's own type `large_jigsaw_structure`. It holds a
  template pool in a field, which is how Cubism finds such structures (`worldgen/structure/StructureKinds.java`).
- Biomes: fixed on the Moon, `multi_noise` on the others.

## Trial C: a cube Moon

Run from 2026-12-31 to 2027-01-01 on a throwaway copy of Cubism's ship branch (`c27683c`). What it took:

1. One line in `SeamLayout.isSeam`: a generator with cube settings is a cube, whatever its noise settings are.
2. A copy of Ad Astra's `dimension/moon.json` with the field `cubism` in the generator.
3. Cubism loads after Ad Astra, so that this file wins.

The Moon's own dimension type and noise settings stay. They already have the height of a cube.

| Check | Result |
|---|---|
| Blocks outside the faces | 0, at 16 and at 24 chunks |
| All 15 terrain functions, read from both faces at an edge | Equal, without any difference |
| Ground on both sides of all 12 edges, 24 chunks | Mean step 0.23 to 0.55 blocks. Along one face: 0.08 to 0.21 |
| The same, 16 chunks | 0.07 to 0.69. Along one face: 0.02 to 0.35 |
| To compare: Cubism's own overworld, from its notes | 0.29 to 1.58. Along one face: 0.21 to 0.64 |
| Time to generate the whole Moon | 51 s at 16 chunks, 106 s at 24, on 4 cores |
| Cubism's 42 game tests, with Ad Astra and the change | All pass, as without them |
| A player walks over the edge from up to east, on a floor and on natural ground | Yes. With Revamped, Sable, Create and Aeronautics too: on natural ground |

**Structures:** dungeons, towers and villages generate, and `/locate` finds them. With the seed 8675309, a Moon of 16 chunks had
no village and one of 24 had three. The core of Cubism, with its lava and bedrock, is in the Moon too.

**What is wrong, as expected, until milestone 9:**
- **Gravity in near space.** Beside the Moon, the player is pulled to it as strongly as to the Earth, and at the same time
  pushed along Y, faster than the pull. After 24 ticks that is 1.29 blocks per tick sideways and 0.72 to the Moon. In the
  overworld it is 0 and 0.72. On the faces, gravity is right, also on the east face.
- **The Moon cannot be seen from near space.** The sky there is blue, with stars, and empty. Cubism draws its sky and its
  planet only in a level with local time.
- A player who stops hovering first goes up by 0.2 blocks, and then falls. Ad Astra adds its part before the move, and the game
  takes its own after it. It should be the same on a flat Moon, but that was not checked.

**Not tried:** the other planets, the other 11 edges on foot, a ship or a portal on the Moon, mobs and items near an edge, air and
cold (the player was in creative mode), a second player, and a world that already has a flat Moon.

## Turning a planet into a cube

The dimension is a data file, such as `data/ad_astra/dimension/moon.json`. The add-on can replace it with one that adds
Cubism's settings and keeps the rest. Trial C did it this way. It needs change 6 of Cubism in [PLAN.md](../PLAN.md), and the
add-on must load after Ad Astra.

**Trap: worlds that exist already.** For a dimension that is both in a data pack and in the saved world, the game takes the
data pack. A world with a flat Moon would then get a cube Moon around its old flat chunks. The add-on has to notice it before
that.

## A planet, as Ad Astra sees it

One data file for each dimension in `data/<any mod>/planets/`, with gravity, oxygen, temperature, solar power, tier and
orbit.

| | Gravity (Earth is 9.807) | Oxygen | Temperature | Rocket tier |
|---|--:|---|--:|--:|
| Moon | 1.622 | no | -173 | 1 |
| Mars | 3.721 | no | -65 | 2 |
| Venus | 8.87 | no | 464 | 3 |
| Mercury | 3.7 | no | 167 | 3 |
| Glacio | 3.721 | yes | -20 | 4 |
| Any orbit | 0 | no | -270 | as its planet |

- A dimension without a file has air and normal gravity. So `cubismspace:space` is harmless until the add-on ships a file for
  it.
- A planet without an `orbit` counts as space. That is right for `cubismspace:space`. No planet may name it as its orbit: Ad
  Astra would then drop players who fall under the world onto that planet.

## Gravity: do not let both mods apply it

- **Living things:** at the start of `travel`, Ad Astra adds an upward speed along Y to make a weaker pull. At zero gravity
  it replaces `travel` with its own.
- **Items, minecarts and TNT:** the same along Y, each tick. Arrows, potions, boats and others have mixins of their own.
- **Cubism** turns the pull over an edge and in near space, at the end of `travel`, and reads its strength from the vanilla
  gravity attribute. Ad Astra does not change that attribute.

On the flat part of a face the two agree, as every face is stored upright. Where Cubism turns the pull
they do not: it is weaker along the wrong axis. Trial C measured this in near space.

The way out, on every cube planet:

1. Ad Astra's events let the add-on turn its part off: `GravityTickEvent` and `ZeroGravityTickEvent` for living things, and
   `EntityGravityEvent` for all entities, on the server and for all but the local player on the client.
2. Set the gravity attribute to the planet's value, and Cubism turns it the right way.
3. Fall damage also uses `EntityGravityEvent`, so check that it is still weaker on the Moon.

A gravity normalizer (a machine of Ad Astra) sets the gravity at single blocks. Its value must still win.

## Sky

- Ad Astra makes a sky for each dimension from asset files, `planet_renderers/<name>.json`, with stars, sun and pictures of
  other planets. It uses the same hook for a custom sky as this add-on.
- **Cubism draws its own sky only in a level with local time**, which now is only the overworld. So in trial C, Ad Astra's black
  sky with its stars was on the Moon. It does not turn with the face.
- Once the Moon has local time (change 7), Cubism's sky takes its place, and Ad Astra's is not drawn at all. So changes 7 and 9
  belong together. Cubism takes its air colors from the biome, so Mars may come out red by itself. This has to be looked at.
- Cubism always draws air. The Moon and Mercury need none.
- Venus has clouds and acid rain of its own, drawn along Y. They will be wrong on five of six faces at first.

## Rockets

- A rocket opens the planet menu at **Y 600** (`atmosphereLeave`), and landing puts the player on the target at Y 600 with
  **the same X and Z**.
- On a cube, X says which face a place is on, and each planet has its faces at other X values. The same X can be another face
  or no face.
- Above a face, Cubism moves a rocket into its space region before Y 600. There Y is the axis of the up face, so from the
  other faces a rocket may never get to Y 600.

So rockets and the planet menu do not work on cubes until milestone 12. Until then the add-on should tell the player and not
open the menu.

## Where both mods change the same code

Check these first if the game does not start or something moves wrongly: `LivingEntity.travel`, `Entity` below the world,
`ServerGamePacketListenerImpl`, `ChunkMap`, `ServerLevel`, `LevelRenderer` (clouds, rain), and the entity renderers. Ad
Astra's mixins are all required, so a clash there stops the game with an error.
