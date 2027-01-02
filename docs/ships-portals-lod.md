# Ships, portals and Distant Horizons

Facts behind the choices in [DESIGN.md](../DESIGN.md). All of this was **read in code, not seen in a running game**, except
the sections "Trial A", "Trial B" and "Our portals".

| Mod | Version read | License |
|---|---|---|
| Sable, the library that moves the ships of Create Aeronautics | 2.0.7, tag `mc1.21.1-2.0.7-neoforge` | PolyForm Shield 1.0.0 |
| Immersive Portals Revamped, from `github.com/Alex-Guha/immersive-portals-revamped` | 2.10.8, tag `v2.10.8`. The trials ran with 2.10.6 | PolyForm Shield 1.0.0, with Apache-2.0 parts |
| Distant Horizons | 3.5.0 | LGPL-3.0 |
| Ship support of Cubism | Branch `claude/affectionate-cannon-43fehg`, read at commit `c27683c`. Merged into the pinned commit | MIT |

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
| When | Sable 2.0.6 and, since Revamped 2.10.8, 2.0.7 | Any other version |
| How | A copy of the front half on the other side, then a hand-off at the same place and speed | The whole ship jumps when it touches the portal |
| Speed | Kept | **Set to zero** |
| Place | Exact | Pushed out by half its size and 2 blocks |

Only straddling is seamless. **Cubism's ship support uses Sable 2.0.7**, and trial A
showed that it does not work with 2.0.6. So 2.10.8 is the oldest version of Revamped for this add-on.

- Its ship code reads a portal as a flat rectangle. The box-shaped portal of Immersive Portals is not for ships.
- Portals as large as ours must be of the "global" kind. Ships find those too (`IPPortalLookup`), and ships fly through the
  floors of its dimension stacks, which are global. Several flat global portals that meet at an edge are not something it
  mentions.
- The server loads the other side of a global portal for every player within **256 chunks** of it (`ChunkVisibility`). See "Our
  portals".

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

- A dedicated server with a real client, a second player, and Sodium, shader packs or Distant Horizons.
- The view with more than one cube in sight. The change for point 5 draws one.
- The frame time. A software renderer says nothing about it.

## Our portals

Milestone 5 put the cube of portals up, with Revamped 2.10.8 and changes 1 and 2 of Cubism. What is good to know:

- **The client crosses first.** It tells the server with a packet when the eye of the player went through a portal, and the server
  checks it. The eye is the one of vanilla, 1.62 blocks over the feet along Y. Cubism's camera stands along "up". So over a side
  face the camera is past the portal some frames before or after the player is. Revamped then draws from the other side, and as
  both sides look the same, nothing shows.
- **Other entities** cross on the server, in the tick in which their eye passes.
- **"Fuse view"** (`Portal.setFuseView`) draws only blocks and entities through a portal, and no sky. The sky of the own side
  stays. It is right for two places that look the same.
- **A global portal loads too much.** It loads chunks for everyone within 4,096 blocks, and does not ask
  `Portal.broadcastToPlayer` for that, though it does for other portals. 961 chunks of near space stayed loaded for as long as
  someone was in the space around the planet. Our portal type says on the server that it is infinitely far from everyone who is
  more than 256 blocks away.
- **How far it loads:** the view distance less the distance to the portal, in chunks, around the place where the player would be on
  the other side. So with a view of 10 chunks, the first things behind a portal show from 80 blocks before it.
- **Portals are saved with the world.** The add-on takes its own away at each start and makes new ones.
- **A test player** has to send what the client of Revamped sends: each movement names its dimension, and a crossing needs the
  packet. See `MockPlayer`.

## Ships through our portals

Milestone 6 flew ships through the cube of portals, with the changes 1, 2 and 4 of Cubism. What is good to know:

- **A ship stays in its dimension until all of it is behind the plane of one portal.** Then it is handed over at once. Meanwhile
  its front part shows and collides in the other dimension. The client keeps the old copy for up to three seconds, until it has
  the blocks of the new one. The old copy stands still and still collides, so the add-on leaves it out.
- **Sable carries nobody on the part in the other dimension**, and nothing collides with feet that are through a portal when the
  eyes are not. The add-on carries them and holds them up (`Crew`).
- **At an edge, a ship is behind two portals**, and Revamped leaves out the deck around those who touch both. The add-on holds them
  up there too. Revamped lets go of a ship that has left the opening of the portal, so the portals to space reach past the edges.
- **Seats:** a seated player goes through first and sits on an invisible stand-in until the ship has come after. Both count the look
  in the frame of the ship. Revamped puts the look back as it was, but Sable's hook can come later and turns it once more. The
  add-on puts it back after both (`Seats.keepLook`). Mobs are taken off their seats and put back half a second later.
- **Ropes** go along when the ships at both ends are through within 100 ticks. Else the first one goes on alone and the rope breaks.
- **Revamped remembers the last two steps of a ship** to see which portals it flew through. Cubism sets a ship elsewhere in
  storage when it comes down from near space to a face. That looked like a flight through the east portal, and the ship was
  thousands of blocks out in space. The add-on makes it forget the step before such a jump (`ShipCrossingMixin`).
- **Revamped writes a ship to a journal** while it moves, and deletes that as soon as the ship has arrived. Sable removes the
  old copy from the disk at the next save of the whole world, so a crash between two saves brings back the old one.
- **Which way the crew stands:** Sable asks `EntitySubLevelUtil.getCustomEntityOrientation` how an entity is turned. It hangs the
  body from the eyes, as vanilla has them. For steps up and for the ground under the feet it turned the body about the eyes all
  the same, and the crew slid on a ship that turns. The add-on turns it about the feet there.
- **Whether a player has room to stand** is asked with an upright body. On a deck that lies over, the player went down to crawl.
- **Hooks into the steps of the engine** may have no `$` in their name, see trial A.
- **Ropes hang toward the bottom of the level**, on all sides of a cube. Sable gives the engine one pull for the whole level, and
  has no way to push a rope. Cubism corrects ships only.
- **The engine pulls in 18 small steps, and Cubism takes it back in one.** So a ship goes up by half a step more than it
  should, 0.13 blocks in a second. It was calculated from that and measured as 0.128.

## Trial B: a ship through a large portal

Run on 2026-12-31 with the same mods and changes. The ship is a tower of 5 by 9 by 5 blocks with a player standing on top. It is
pushed once and then left alone, in dimensions without pull and drag. The portals are global, 1800 by 1800 blocks, with a plain
shift. The speeds and places come from the server, in each tick.

| Case | Ship | Player |
|---|---|---|
| Up through one portal, between two empty dimensions | Speed 4.000 all the way, 0.200 blocks in each tick, no jump | Stays on deck. Largest step 0.35 blocks |
| Over the edge where two portals meet at a right angle | Speed 4.243 all the way, no jump | Stays on deck. Largest step 0.23 |
| Down through a portal at Y -900 | Speed 4.000 all the way, no jump | Stays on deck. Largest step 0.40 |
| From Cubism's near space, region at X -10,000,000 | Goes through, but **does not move sideways at all** | **Falls through the deck** |
| The same, region at X 40,000 | Goes through, but moves sideways 41% too fast | **Falls through the deck** |

- **Straddling works with Sable 2.0.7**, once Revamped accepts that version.
- The player lets go of the ship for a few ticks at the crossing and stands on it again.
- **A portal low down needs its own type.** `Portal.isPortalValid` refuses one with its middle more than 100 blocks below the
  world. A subclass of `GlobalTrackedPortal` that overrides it works.
- **In near space the crew was lost.** The player floated on the deck, went through the portal ahead of the ship, had weight on
  the other side, fell back through the portal and then through the ship. Between ordinary dimensions, the player lands on the part
  of the ship that sticks through. Milestone 6 solved this, see above.
- At the edge of two portals, one of the pictures shows a purple surface in place of the other side. Why is not known.

**Not tried:** three portals at a corner, and a second player with delay. Milestone 6 tried the rest.

### Rounding

The engine adds each movement in 36 small steps per tick and rounds each to a 32-bit number. This model gives the measured
values exactly:

| X | Told to move | Measured | Model |
|--:|--:|--:|--:|
| 30,000 | 0.100 per tick | 0.0703 | 0.0703 |
| 41,000 | 0.100 | 0.1406 | 0.1406 |
| -9,999,000 | 0.100 | 0 | 0 |

So a size of step that looks harmless is not. The error of the speed, from the model:

| Distance from the origin | 1 block/s | 2 | 5 | 10 |
|--:|--:|--:|--:|--:|
| 1,000 | 1% | 1% | 0% | 0% |
| 4,000 | 6% | -3% | -2% | 0% |
| 8,000 | 6% | 6% | -2% | -2% |
| 16,000 | -30% | 6% | -2% | -2% |
| 30,000 | 41% | -30% | 13% | -2% |

The faces of a cube are stored from X 0 on to the right. So the space region has room right beside them, at negative X. Change 4 of
Cubism puts it there.

## What stopped a ship in Cubism's near space

- **Precision.** The physics engine keeps positions as 32-bit numbers (`Real = f32`, and `teleportObject` puts the plain
  world position in). The smallest step of such a number:

  Where Cubism's space region was, 10,000,000 blocks out, it is a whole block. See "Rounding" above for what that does to the
  speed. Change 4 of Cubism solves this.
- **Air.** `DimensionPhysicsData.getAirPressure` is a curve over the height. By default it is 1 at sea level, 0.42 at Y 280
  and **0 from Y 320 on**. The push of a propeller is multiplied by it (`BlockEntityPropeller.getScaledThrust`). Cubism puts
  the distance from the cube in place of the height, so the same end holds on all sides. The add-on's own curve ends at 0.25.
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

- **Reading loads and makes nothing.** The server can read a dimension without players. It only looks into the database of
  Distant Horizons, and a place that is not there gives an empty answer. Read in its sources, and seen: the number of loaded
  chunks stayed the same.
- Its API always answers in single blocks, whatever detail is asked for. So one slow walk over the whole planet reads it, on a
  thread of its own, while somebody looks at the planet. It takes only chunks that the add-on did not note itself. For a Tiny
  cube this took 30 seconds on a busy machine with four cores, and grows with the area.
- Where both sources knew a place, all 9,984 columns had the same height and color.
- Plants in water cut the water of a column into more than one data point.
- It draws its own LoDs in the space dimension too, so what players build in space shows from afar. Not tested with more than
  an old platform of the tests.
- On a dedicated server, this needs Distant Horizons on the server.
- With its default radius it does not hold all six faces of a cube wider than 48 chunks (`docs/phase10-compat.md` in Cubism).
  The tiles from Cubism's map fill the rest.
- Revamped draws Distant Horizons through portals. Our view should not need it, as the picture stands in for it there.
