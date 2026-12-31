# Ships, portals and Distant Horizons

Facts behind the choices in [DESIGN.md](../DESIGN.md). All of this was **read in code, not seen in a running game**, unless
it says so.

| Mod | Version read | License |
|---|---|---|
| Sable, the library that moves the ships of Create Aeronautics | 2.0.7, tag `mc1.21.1-2.0.7-neoforge` | PolyForm Shield 1.0.0 |
| Immersive Portals Revamped, from `github.com/dns54/immersive-portals-revamped` | 2.10.6, commit `f528bc4` (2026-12-15) | PolyForm Shield 1.0.0, with Apache-2.0 parts |
| Distant Horizons | 3.5.0 | LGPL-3.0 |
| Ship support of Cubism | Branch `claude/affectionate-cannon-43fehg`, commit `c27683c`. Not merged | MIT |

Revamped is on CurseForge as `immersive-portals-aeronautics`. PolyForm Shield allows modpacks and add-ons, but not a
competing copy. So both are mods that players install, and **none of their code may go into this repository**, which is MIT.

## How a ship is stored

- A ship ("sub-level") keeps its blocks in a **plot**, in chunks far out in storage of its dimension. It has a **pose** in
  the world: a position and a turn.
- To move it inside a dimension, change the pose. The blocks stay. Cubism does this at the edges
  (`compat/sable/ShipCrossing.java`), with speed, riders, ropes and tied ships.
- To move it to another dimension, all of its blocks must be saved, removed and loaded there. Revamped does this in
  `IPSableBridge.moveThroughPortal`.

## What Revamped does with a ship at a portal

| | Straddling | One step |
|---|---|---|
| When | Sable **2.0.6 exactly** (`IPSableBackendVersion`) | Any other version |
| How | A copy of the front half on the other side, then a hand-off at the same place and speed | The whole ship jumps when it touches the portal |
| Speed | Kept | **Set to zero** |
| Place | Exact | Pushed out by half its size and 2 blocks |

Only straddling is seamless. **Cubism's ship support uses Sable 2.0.7**, so today the two do not meet. One of them has to
move.

- Its ship code reads a portal as a flat rectangle. The box-shaped portal of Immersive Portals is not for ships.
- Portals as large as ours must be of the "global" kind. Ships find those too (`IPPortalLookup`), and ships fly through the
  floors of its dimension stacks, which are global. Several flat global portals that meet at an edge are not something it
  mentions.
- Global portals count up to 256 blocks from a player on the server (`ChunkVisibility`). Other portals only up to 128,
  measured to their middle.

## What stands between Cubism and Revamped

1. **Chunk sending.** `MixinChunkMap_C` of Revamped cancels `ChunkMap.applyChunkTrackingView`, and `ImmPtlChunkTracking`
   sends plain squares around players and portals. Cubism's `ChunkMapMixin` uses that same method to send the chunks across
   edges. This is true everywhere, with or without a portal near. **Expect missing ground across edges** until Cubism hands
   its chunks to Revamped. `PortalAPI.addChunkLoaderForPlayer` is a start, but it takes squares.
2. **Drawing.** Both change `LevelRenderer`, `Camera`, `FogRenderer`, and the renderers of Sodium and Distant Horizons.
   Cubism turns the camera and folds the world by the place of the **local player**. In a view through a portal, the camera
   is elsewhere and in another dimension.
3. **Ships on the client.** Cubism holds every ship in the region of the local player (`ShipView`). For a dimension that the
   player is not in, that is the wrong region.
4. **Physics.** Revamped brings its own build of Sable's physics library, and both mods have mixins in
   `RapierPhysicsPipeline`.
5. **Clipping the world at a portal.** Not looked at together with Cubism's shaders.

Points 1 to 4 come from the code. Whether the game even starts with both is not known.

## What stops a ship in Cubism's near space

- **Precision.** The physics engine keeps positions as 32-bit numbers (`Real = f32`, and `teleportObject` puts the plain
  world position in). The smallest step of such a number:

  | Distance from the origin | Step |
  |--:|--:|
  | 6,000 | 0.0005 |
  | 30,000 | 0.002 |
  | 100,000 | 0.008 |
  | 1,000,000 | 0.06 |
  | **10,000,000, Cubism's space region** | **1** |

Cubism's notes list ships in space as not checked. For normal sizes the region could stand much nearer, as six faces of a
Huge cube need far less room. Players who logged out in it would then be in the wrong place, so the change needs a move of
old positions.
- **Air.** `DimensionPhysicsData.getAirPressure` is a curve over the height. By default it is 1 at sea level, 0.42 at Y 280
  and **0 from Y 320 on**. The push of a propeller is multiplied by it (`BlockEntityPropeller.getScaledThrust`). Cubism puts
  the distance from the cube in place of the height, so the same end holds on all sides.
- Both the curve and the pull can be set for each dimension in `data/<any mod>/dimension_physics/<name>.json`, with a
  priority above 0. The value of the last point goes on for ever above it.

## Why the crossing shows only a picture

- The pull ends at `sqrt(3) * (half size + 255.5) + 140` blocks from the center. The portals stand at that distance over the
  middle of a face, and are farther away at their edges.
- The point of the ground farthest from the center is a corner, at `sqrt(3) * half size`. So the ground is at least **582
  blocks** away, for every size up to Giant. The largest render distance is 512. Mountains can be closer than the flat
  ground.

## Distant Horizons

| Need | In its API |
|---|---|
| Read columns of a level at a chosen detail | `IDhApiTerrainDataRepo.getAllTerrainDataAtDetailLevelAndPos`, and others for a chunk or a column |
| What a data point holds | Bottom and top Y, block, biome, light |
| Find the level | `IDhApiWorldProxy.getAllLoadedLevelWrappers` |

- **To check first in milestone 4:** that the server can read the data of a dimension without players, and that reading does
  not make Distant Horizons generate or load anything.
- On a dedicated server, this needs Distant Horizons on the server.
- With its default radius it does not hold all six faces of a cube wider than 48 chunks (`docs/phase10-compat.md` in Cubism).
  The tiles from Cubism's map fill the rest.
- Revamped draws Distant Horizons through portals. Our view should not need it, as the picture stands in for it there.
