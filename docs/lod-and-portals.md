# Distant Horizons and Immersive Portals

Facts behind two choices in [DESIGN.md](../DESIGN.md): how a planet looks from far away, and why portals are only the second
way. All of this was **read in code, not seen in a running game**.

## Why the crossing shows only LoD

- The exit is `sqrt(3) * (half size + 255.5) + 140` blocks from the center of the cube, in every direction.
- The point of the ground farthest from the center is a corner, at `sqrt(3) * half size`. So the ground is at least
  `sqrt(3) * 255.5 + 140` = **582 blocks** away, for every cube size. Over the middle of a face it is more.
- 32 chunks are 512 blocks. Mountains can be closer to the exit than the flat ground.
- Where the altitude cap of 2200 blocks applies, the ground is farther away still.

Cubism then draws its coarse planet (`client/render/PlanetView.java`), from the 64-column map, or Distant Horizons draws its
LoDs.

## Distant Horizons

Read in the jar of **3.5.0** for NeoForge 1.21.1, the version that Cubism supports. License: LGPL-3.0.

| Need | In its API |
|---|---|
| Read columns of a level at a chosen detail | `IDhApiTerrainDataRepo.getAllTerrainDataAtDetailLevelAndPos`, and others for a chunk or a column |
| What a data point holds | Bottom and top Y, block, biome, light |
| Find the level | `IDhApiWorldProxy.getAllLoadedLevelWrappers` |
| Draw the LoDs of a level | `IDhApiRenderProxy.renderLodPass`, with matrices and a level |

- `renderLodPass` looks as if it could draw a planet from space. But a client has only the level it is in, as vanilla drops the old
  one on a change. The planet's level is then not there to pass. It also draws the six faces as they lie in storage, and only
  Cubism's changes fold them, for a camera inside a cube.
- **To check first in milestone 4:** that the server can read the data of a dimension without players, and that reading does not
  make Distant Horizons generate or load anything.
- On a dedicated server, this needs Distant Horizons on the server.
- With its default radius it does not hold all six faces of a cube wider than 48 chunks (`docs/phase10-compat.md` in Cubism). The
  tiles from Cubism's map fill the rest.

## Which Immersive Portals

| Version | For NeoForge 1.21.1 | License |
|---|---|---|
| Immersive Portals for (Neo)Forge 6.0.7, 2025-06-18 | Yes. The base of the others | Apache-2.0 |
| **Immersive Portals Revamped** 2.10.6 | Yes. Actively changed, last commit read is from 2026-12-15 | PolyForm Shield 1.0.0, with Apache-2.0 parts |

The rest is about Revamped: `github.com/dns54/immersive-portals-revamped`, commit `f528bc4`. It is on CurseForge as
`immersive-portals-aeronautics`. Its license allows modpacks and add-ons, but not a competing copy. So it could be a mod that
players install, and none of its code may go into this repository.

What it can do for this idea:

- A portal shows from one side only, and there is also a box shape that faces outward (`BoxPortalShape`).
- A portal can move by a time formula, and the crossing takes its speed into account.
- It draws Distant Horizons through portals. It does not need Sable, but carries Sable ships through portals.
- `PortalAPI.addChunkLoaderForPlayer` lets another mod ask for more chunks.

**One box, not six portals.** Cubism's space region holds the whole cube, with one set of axes. So one box around the planet, with
a plain shift, can lead there. Six portals that each lead to a face need turns, and their views would have to meet at the edges.

## What stands in the way of portals

1. **Chunk sending.** Its `MixinChunkMap_C` cancels `ChunkMap.applyChunkTrackingView`, and its `ImmPtlChunkTracking` sends
   squares of chunks around players and portals. Cubism's `ChunkMapMixin` uses that same method to send the chunks across
   edges. This is true everywhere, with or without a portal near.
2. **Which chunks of the planet.** The box leads to Cubism's space region, whose own chunks are empty. The chunks of the faces come
   from Cubism's code, which looks only at players **in** that level (`SeamTrackingView.refreshTickets`). A player in space is not.
3. **Drawing.** Both change `LevelRenderer`, `Camera`, `FogRenderer`, the renderer of Sodium and that of Distant Horizons. Cubism
   turns the camera and folds the world by it, and has never done so for a second camera.
4. **Range.** The server looks for normal portals within 8 chunks of the player at best, and loads up to 8 chunks around the
   far side by default. A box of 1400 blocks and more needs its "global" kind, which works up to 256 blocks.
5. **Two worlds loaded.** Near a portal, both sides are loaded. That is right near a planet, but it is more than this add-on
   needs.
