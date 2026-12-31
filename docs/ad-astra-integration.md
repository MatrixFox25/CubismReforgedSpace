# What the add-on builds on in Ad Astra

Facts for stage 2, the planets. Ad Astra **1.16.26** for NeoForge 1.21.1, released 2026-09-13. Source:
`terrarium-earth/Ad-Astra`, branch `1.21.1`, commit `45abf0e`.

All of this was **read in its jar and source, not seen in a running game**. Cubism's notes do not mention Ad Astra, and
nobody is known to have tried the two together.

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
- Ad Astra has one terrain function of its own, `ad_astra:craters`, which Cubism would not know. No planet uses it. The
  craters come from a carver, `CraterWorldCarver`, 64 blocks wide to each side. How it looks at an edge has to be checked.
- Two structures, the Moon dungeon and the pygro village, use Ad Astra's own type `large_jigsaw_structure`. It holds a
  template pool in a field, which is how Cubism finds such structures (`worldgen/structure/StructureKinds.java`).
- Biomes: fixed on the Moon, `multi_noise` on the others.

## Turning a planet into a cube

The dimension is a data file, such as `data/ad_astra/dimension/moon.json`. The add-on can replace it with one that adds
Cubism's settings and keeps the rest. It needs the change to Cubism that [PLAN.md](../PLAN.md) lists as number 6, and the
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

On the flat part of a face the two agree, as every face is stored upright. Near an edge and in near space they do not: the
pull is weaker along the wrong axis.

The way out, on every cube planet:

1. Ad Astra's events let the add-on turn its part off: `GravityTickEvent` and `ZeroGravityTickEvent` for living things, and
   `EntityGravityEvent` for all entities, on the server and for all but the local player on the client.
2. Set the gravity attribute to the planet's value, and Cubism turns it the right way.
3. Fall damage also uses `EntityGravityEvent`, so check that it is still weaker on the Moon.

A gravity normalizer (a machine of Ad Astra) sets the gravity at single blocks. Its value must still win.

## Sky

- Ad Astra makes a sky for each dimension from asset files, `planet_renderers/<name>.json`, with stars, sun and pictures of
  other planets. It uses the same hook for a custom sky as this add-on.
- Cubism wraps the whole drawing of the sky on a cube, and then Ad Astra's sky is not drawn at all. Cubism takes its air
  colors from the biome, so Mars may come out red by itself. This has to be looked at.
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
