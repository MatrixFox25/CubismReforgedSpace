# Ships, portals and Distant Horizons

Facts behind the choices in [DESIGN.md](../DESIGN.md). All of this was **read in code, not seen in a running game**, except
the section "Trial A".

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

Only straddling is seamless. **Cubism's ship support uses Sable 2.0.7**, and trial A
showed that it does not work with 2.0.6. So Revamped has to allow 2.0.7.

- Its ship code reads a portal as a flat rectangle. The box-shaped portal of Immersive Portals is not for ships.
- Portals as large as ours must be of the "global" kind. Ships find those too (`IPPortalLookup`), and ships fly through the
  floors of its dimension stacks, which are global. Several flat global portals that meet at an edge are not something it
  mentions.
- Global portals count up to 256 blocks from a player on the server (`ChunkVisibility`). Other portals only up to 128,
  measured to their middle.

## What stands between Cubism and Revamped

1. **Chunk sending.** `MixinChunkMap_C` of Revamped cancels `ChunkMap.applyChunkTrackingView`, and `ImmPtlChunkTracking`
   sends plain squares around players and portals. Cubism's `ChunkMapMixin` uses that same method to send the chunks across
   edges. This is true everywhere, with or without a portal near. **Seen in trial A: the ground across edges is missing.**
   `PortalAPI.addChunkLoaderForPlayer` solves it: it takes squares, and a square of radius 0 is one chunk.
2. **Drawing.** Both change `LevelRenderer`, `Camera`, `FogRenderer`, and the renderers of Sodium and Distant Horizons.
   Cubism turns the camera and folds the world by the place of the **local player**. In a view through a portal, the camera
   is elsewhere and in another dimension.
3. **Ships on the client.** Cubism holds every ship in the region of the local player (`ShipView`). For a dimension that the
   player is not in, that is the wrong region.
4. **Physics.** Revamped brings its own build of Sable's physics library, and both mods have mixins in
   `RapierPhysicsPipeline`.
5. **Clipping the world at a portal.** Not looked at together with Cubism's shaders.

## Trial A: both mods in one game

Run on 2026-12-31, with Cubism at `c27683c` (the ship branch), Sable 2.0.7, Create 6.0.10, Aeronautics 1.3.3, and a private
build of Revamped 2.10.6 that also accepts Sable 2.0.7 for straddling. It ran in a container with a software renderer.

**Each of these broke. The change in the last column was made in a scratch copy of Cubism, and it worked.**

| # | What broke | Why | What helped |
|---|---|---|---|
| 1 | The game stops at startup | Revamped overwrites `PlayerList.broadcast`. Three injectors of `PlayerListMixin` find nothing | Make them optional. **Sounds across an edge then need another way, which was not made** |
| 2 | No ground across an edge | Chunk sending, see above | Ask for each chunk across the edge with `PortalAPI.addChunkLoaderForPlayer` |
| 3 | That ground arrives but is not drawn, and the planet is not drawn from space | Revamped has its own client chunk store, `ImmPtlClientChunkMap`. The list of chunks in Cubism's `ClientChunkCacheMixin` stays empty | Read the chunks from Revamped's store |
| 4 | Ships fall straight down in storage, not to the cube | Revamped steps all dimensions together and runs the hooks of other mods itself. It finds a hook by the last part of its name after a `$`, so it skips `cubism$pullToCube` without a message | Rename it without a `$` |
| 5 | Through a portal, the sky of the cube shows, but not its ground | `TurnedFaces` draws only the world of the local player | Give it the world behind the portal, with the camera moved through the portal, and ask for the chunks of the planet too |
| 6 | Around a portal with the cube in it, everything is black | `CubeSky` clears the color of the whole screen. A clear ignores the outline of the portal | Draw black in place of the clear |

**What was seen after these changes**

- A player walks over an edge. The ground, water, chests, name tags and block outlines across it look the same as without
  Revamped, and so does the planet from space. White blocks were a little darker, and nobody looked into why.
- A flat portal of 40 by 40 blocks, from Cubism's space region to the End with a plain shift and no turn. The other side shows
  through it from both sides. The player flew through it and back without a loading screen. The longest tick at a crossing
  took 0.1 to 0.2 seconds.
- A ship flies over an edge with a player on deck, who stays on it. The player slid 0.79 blocks, and 0.73 without Revamped. The
  largest step in one tick was 0.60 blocks, and 0.39 without. That is one flight each, so it may be chance.
- 65 of the 68 game tests pass. `everymixinapplies` also fails without Revamped. `chunksacrosstheedge` asks for Cubism's own
  view of chunks, which Revamped replaces. **`clientsgettheplaceofacrossing` fails and was not looked into.** In the client,
  arrows did cross.

**With Sable 2.0.6**, the ship branch fails: `SubLevelEntityCollisionMixin` needs a field that 2.0.7 added. The source of
Sable's physics library is the same in both versions.

**Not checked**

- A ship through a portal, or any straddling. That is trial B. Only the loading of Revamped's physics library was seen.
- A global portal, and two portals that meet. The one in the trial was a normal portal.
- A dedicated server with a real client, a second player, and Sodium, shader packs or Distant Horizons.
- The view with more than one cube in sight. The change for point 5 draws one.
- The frame time. A software renderer says nothing about it.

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
