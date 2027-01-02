# Design

What the add-on does. The facts behind it, with sources, are in:

- [docs/cubism-integration.md](docs/cubism-integration.md)
- [docs/ships-portals-lod.md](docs/ships-portals-lod.md): Create Aeronautics, Immersive Portals and Distant Horizons
- [docs/ad-astra-integration.md](docs/ad-astra-integration.md)

## The goal

**Fly a ship of Create Aeronautics from the ground of one planet to the ground of another, without a break.** The planets
move, they are in sight from far away, and a planet that nobody is on is not loaded.

## The answer in short

Four parts, each doing the one thing it is good at:

| Need | Part |
|---|---|
| See a planet from anywhere, cheaply | A **picture** of it (LoD), made of its ground. It needs no chunks |
| Planets move, and stations and ships stay with them | **Regions**: beside a planet, the planet stands still and the sky moves |
| A ship crosses into another dimension without a break | **Portals** of Immersive Portals Revamped, standing still around each planet |
| Trips that do not take an hour | **Cruise**: in open space, the map is ten times smaller |

A trip from home to Mars:

| Step | Where | What happens |
|---|---|---|
| 1 | Overworld, on the ground | A normal Cubism world |
| 2 | Overworld, Cubism's near space | Pull and air fade. The ground is now only a picture |
| 3 | **Portal** | The ship flies through, a part at a time. Both sides look the same |
| 4 | Space, region of home | Home stands still, and the sky moves. Stations are here. The overworld unloads |
| 5 | Space, open space | Planets move. Ten times faster |
| 6 | Space, region of Mars | Mars stands still |
| 7 | **Portal** | Mars loads only now |
| 8 | Mars | Landing |

Only steps 3 and 7 change the dimension. Steps 5 and 6 are jumps inside one dimension, which need no portal.

## Why portals after all

An earlier plan did without portals. That works for a player alone, but not for a ship:

- A client keeps **one** dimension. On a change it throws away everything, the ship too. Then the blocks of the ship have to
  be sent and built again while the pilot stands on nothing. A held picture can hide a few frames, but not this.
- Immersive Portals keeps both dimensions on the client, so nothing is thrown away. Revamped already carries ships: the front
  half is on the other side while the back half is still here, at the same speed, with riders in their seats.
- Players and ships on the other side of the border can be seen.

Writing this again would mean writing Immersive Portals again. So **Immersive Portals Revamped becomes a required mod**.

Portals are used for the crossing only. They do not show planets from far away, and they do not move:

- From far away, a portal would load the planet, and the server looks at portals only up to 256 blocks away.
- A moving portal leaves behind everything that is beside it.

## The portals

Each planet has a **cube of six flat portals** around it, in the middle of its region. They show from outside only. Inside
Cubism's near space the same cube stands around the planet, and shows from inside only.

- **All six do the same plain shift**, without a turn. They lead to Cubism's space region, which holds the whole planet with
  one set of axes. So the views of two portals fit together at their shared edge.
- They do not lead to the six faces. That would need a turn for each, and a ship at an edge would be pulled apart.
- **Distance:** each stands where Cubism's pull ends over the middle of a face, 624 blocks up for the smallest planet and
  1332 for a Huge one, but never more than 2200. The pull is zero on both sides.
- **What is seen through them:** only ships, blocks, players and mobs that are near. The sky and the planet are the same on both
  sides, so those of the own side stay, and the portal draws nothing but what stands behind it. That leaves no line to see.
- **Cost:** a view through a portal draws a second world. Portals are drawn only when a player is within 200 blocks (a setting),
  and the server loads what is behind them only for players within 256 blocks. The ground is at least 580 blocks away there, so a
  portal never loads it.
- The server loads the other side around the place where the player would be there, and by half of the view distance at most
  before the portal. So with a view of 10 chunks, things behind a portal show from about 80 blocks before it.
- **They are made anew at each start** and when the setting changes, so they are right after an update or a change of size.
- A ship can touch two portals at once, at an edge. Trial B showed that this works. Three at once, at a corner, was not tried.
- **They need a portal type of our own.** Revamped takes a portal for broken when its middle is more than 100 blocks below the
  world. That is so under the down face of every planet, and beside a large one.

The table has the exit for each size of Cubism:

| Cube size | Half size of planet | Portal, from the center | Altitude over a face |
|---|--:|--:|--:|
| Pocket Edition | 56 | 680 | 624 |
| Dwarf Planet | 96 | 749 | 653 |
| Tiny | 192 | 915 | 723 |
| Small | 256 | 1026 | 770 |
| Medium | 384 | 1248 | 864 |
| Large | 640 | 1691 | 1051 |
| Huge | 1024 | 2356 | 1332 |
| Giant | 2048 | 4130 | 2082 |
| Colossal | 4096 | 6296 | 2200, the limit |
| Absurd, Basically Infinite | 32768 and more | | No space travel with ships, see "Limits" |

The code must ask Cubism for the radius and not copy these numbers.

## Regions: how planets move

**No dimension, no chunk and no portal ever moves.** The space dimension has one region for each planet, and one for open
space:

| Region | What stands still in it | What moves in it |
|---|---|---|
| Region of a planet | The planet, its portals and its stations | The sun, the stars and all other planets |
| Open space | The sun, in the middle | All planets |

- The place of a planet is a **formula of the game time**. The server and each client calculate it by themselves, so nothing
  is sent or saved. The game time does not jump when players sleep.
- To move a planet is to draw its picture at another place.
- A ship or a player that comes within 1000 blocks of the portals moves from open space into the region of the planet. At
  1200 blocks they move out. Everything keeps its place on screen.
- For a ship, this changes its pose only. Its blocks stay where they are stored, so the client has nothing to load. Cubism
  moves ships over the edges of a cube in the same way. All that hangs on it goes along: other ships, ropes and riders.

**Where the regions are:** as near to the origin as they fit. The physics of ships rounds each small step, and more so far
from the origin: at 30,000 blocks, a ship that is told to move at 2 blocks per second moves at 1.4. Trial B measured this.
- The regions of planets are within 8,000 blocks. For cubes up to Small they can stand 5,000 blocks apart, in a grid of three
  by three. Slow flight, landing and stations are there.
- Open space can be farther out, as ships are fast there.

Limits: players on the two sides of a border do not see each other. Blocks can be placed in the region of a planet, but not
in open space.

## Cruise: how trips stay short

In open space the map is **ten times smaller**: a ship that flies 1 block passes 10 blocks of space.

- A ship keeps its normal speed, so its physics and the loading of chunks see nothing special.
- Ships that fly side by side see each other at true size.
- Planets come closer ten times faster. At the border of a region this feels like a change of speed, and nothing jumps.

A ship at 20 blocks per second needs about 2 minutes to the Moon, 3 to Mars when it is near, 6 when it is on the far side of
the sun, and 5 or more to Glacio. All of that is to be tuned by flying.

## A planet from far away

**While nobody is on a planet, it has no chunks.** What players see is a picture: the ground as columns, with one height and
one color each. It is a mesh of its own, without chunks, entities or ticking.

| Distance to the ground | Width of a column |
|---|--:|
| 600 blocks | 2 blocks |
| 1200 | 4 |
| 5000 | 16 |
| Far away | One cube with six small images, then a bright dot |

The rule is distance divided by 300, rounded to a power of two, so a column is never much wider than 2 or 3 pixels. Each face
is cut into tiles, and each tile picks its own detail. Faces that point away are not drawn. The picture has its own
projection, as the camera of the game does not see that far.

**Where it comes from**, best source first:

1. **Chunks that the game saves anyway.** When a chunk unloads or is saved, the add-on notes the top of its columns. That is as
   new as the saved world.
2. **Distant Horizons, if the server has it.** It keeps LoDs of ground that it made itself, and of all that was seen before the
   add-on was there. The add-on reads them through its API, only for chunks that it did not note itself.
3. **The map that Cubism makes** from the generator. It covers the whole planet from the start, at 64 columns across a face.

Making a tile never loads a chunk. Tiles are kept with the world and sent to a client when it needs them, a few at a time.

**One picture on both sides.** Cubism's near space shows this same picture past the end of the air, and not its own
coarse one. On the way up it fades in between 45 and 85 percent of the way from the ground to a portal. Else the planet would change its look in the middle of a portal. The other planets must show there too.

Distant Horizons does not draw the planet itself: it draws a dimension that the client has, and knows no place in space.

Limits: clouds, mobs and other players do not show on a planet from space. All blocks in space cover the planet, even those
behind it, as the planet is a part of the sky.

## Loading and unloading

| Player is | Overworld | Space | Mars |
|---|---|---|---|
| On the ground at home | Loaded | No | No |
| Within about 250 blocks of the portals of home | Empty chunks only | Empty chunks only | No |
| In the region of home, past that | **No** | Around the player | No |
| Inside the portals of Mars | No | No | Loads from about 500 blocks up |

Once the last player has left, the game stops ticking entities in a dimension after 15 seconds and unloads its chunks. Two
things stay in the overworld:

- **Spawn chunks.** Vanilla always keeps them. The game rule `spawnChunkRadius` set to 0 lets them go too. The add-on does
  not change this rule, as farms at spawn may depend on it. The README will tell how.
- **Force-loaded chunks**, from `/forceload` or a chunk loader.

A dimension itself is never removed, but without chunks it costs next to nothing.

## Flying a ship in space

Three things stop a ship today. They matter as much as the crossing.

**Air.** Propellers push by the pressure of the air. In the overworld that ends at Y 320, so **no propeller ship can get to
the portals**, or move in space. Sable reads the pressure of each dimension from data, so the add-on can change it without
code:

- Near a planet with air, it gets thin slowly and ends at a small rest at the portals.
- In space, and on planets without air, that rest stays: about a quarter of the push at the ground. Else ships
  would need a new kind of engine.
- This is only for ships. It is not air to breathe.

**Pull.** Zero in space. The drag of Sable stays, so a ship without power comes to rest and does not drift away for good.

**Precision.** Cubism kept its near space at X -10,000,000. The physics of ships counts in steps of a **whole block** there, and a
ship stood still. Now it is close beside the faces, 2,272 blocks from the origin for a Tiny cube.

**What gets there.** A balloon with a small propeller, or levitite with one. The pull ends at the portals and with it the lift of a
balloon, so a balloon alone stops just below them. Propellers alone cannot carry a ship where the air is thin.

**Crew.** A ship pulls its crew toward its own deck, so that they can walk on it in space.

- It works for players, mobs and items on board and just above the deck, along the "down" of the ship, also when it turns.
- It takes over as the pull of the planet fades, and is the same on both sides of a portal. So nobody is lifted off the deck
  at a crossing.
- Whoever jumps off or walks over the rail leaves the pull after a few blocks and floats.
- It acts on the crew only, never on the ship. Else a ship would push itself.
- The view of the crew turns with the ship, standing and seated, and stays still when the ship goes through a portal.
- The portals to space reach 256 blocks past the edges of their cube. Over an edge, half of a ship is behind each of two portals, so
  it has to fly on for a bit until all of it is behind one.

## What is "up"

In Cubism's near space, "up" points away from the planet. If space had a fixed "up", the view would roll by a quarter turn or
more behind a portal, and a ship that left over a side face would seem to lie on its side for the rest of the trip. So:

- **Where the planet pulls**, "up" points away from it. Cubism does this.
- **Past the pull**, in near space and in space alike, "up" stays what it was. Only the mouse turns the view. Who comes from the
  ground has the planet below, and nothing turns at a portal.
- **On board of a ship in space**, "up" is that of the ship, as the deck pulls.
- On coming near the next planet, "up" stays too, until the pull takes over.

Cubism has a camera, mouse look and movement for this. The add-on tells it that the space dimension is open space.

## The space dimension

| Property | Value | Why |
|---|---|---|
| Id | `cubismspace:space` | Never in the `cubism` namespace: Cubism treats some names there as cubes |
| Build height | Y -512 to 511, with the middle of each planet at Y 0 | Room for stations beside a planet. Blocks cannot be placed far above or below it. Ships can fly there, and be built on the ground first |
| Generator | Vanilla noise generator that makes only air | The flat generator reports a bottom of Y 0, which breaks height rules |
| Biome | One of its own, with no mob spawns, no rain, no music at first | Nothing should spawn in the void |
| Light | Sky light on, no ceiling, the sun always at noon | Blocks lit by the sun, also when it is night at home. Near space has the same light above the air, so it does not change at a portal |
| Time | The clock is shared with the overworld | The day of a planet, and the places of all planets, go by it. Only the light does not |
| World border | Its own, and not a copy of the overworld's | The regions are spread out |

A column of 1024 blocks is 2.7 times as tall as the overworld's. Empty chunks are cheap enough for it: they take more memory
than chunks of the overworld and a fifth of the tick time. The numbers are in [PLAN.md](PLAN.md), at milestone 1.

Rules in it:

- No gravity for players, mobs, items, arrows and falling blocks. No void damage. No elytra gliding.
- Jump and sneak push a player up and down, as strongly as in Cubism's near space. Movement slows down on its own, as in
  normal air. That slows up and down much less than the other directions.
- Sinking is not a fall, and does no damage.
- Nothing about gravity is stored on an entity. A mixin answers 0 when an entity in space asks for its gravity. So nothing
  can be left over after it leaves, dies or logs out. The "no gravity" flag is saved with the entity, and the gravity
  attribute covers only living things.
- Sand without a block under it stays a block. A falling block that comes in from elsewhere floats, and turns into an item
  after 30 seconds, as in vanilla.
- Servers do not kick a floating player.
- Beds and respawn anchors do not work. Dying uses the normal respawn point.

Coming back without a ship or an elytra is a real fall from hundreds of blocks and kills.

## The sky

- Black, with stars, in every direction. No horizon, clouds, fog or weather.
- The planets, with a day and a night side.
- The sun. **Near a planet** it stands where Cubism's clock puts it, so that day and night agree with the ground. **In open
  space** it stands in the middle. Between the portals and the border of the region it slides from one to the other. It has
  to, as a day is 20 minutes and a trip around the sun is hours, and planets do not spin. A spinning planet would turn the
  whole view at a portal.
- Until the first map is ready (it can take a minute or more in a new world), a planet is a plain cube.

## The planets of Ad Astra

### Each planet is a Cubism cube

Ad Astra makes its planets with the vanilla noise generator, the same height range and the same sea level as the overworld.
That is just what Cubism folds into a cube. So the add-on does not remake the planets. It gives Ad Astra's own dimensions a
cube shape, and Ad Astra still supplies what is on them.

Cubism now makes a cube only of the overworld and the Nether. It needs a change to allow more, which the user has agreed to.
The list is in [PLAN.md](PLAN.md).

### Where they are

Distances are in true blocks. In open space they are ten times smaller.

| Planet | Size | Portals over a face | Distance from the sun | One trip around |
|---|--:|--:|--:|--:|
| Mercury | 24 chunks, 384 blocks | 723 | 6,000 | 1 hour |
| Venus | 48 chunks, 768 blocks | 864 | 12,000 | 2 hours |
| Home | as chosen for the world | see above | 22,000 | 4 hours |
| Moon | 24 chunks, 384 blocks | 723 | 5,000 from home | 1 hour, around home |
| Mars | 32 chunks, 512 blocks | 770 | 32,000 | 7 hours |
| Glacio | 48 chunks, 768 blocks | 864 | 60,000 | 14 hours |

They move at 7 to 11 blocks per second. These are first guesses for a home planet of size Tiny. A larger one needs more room,
so the distances grow with it: **two regions must never touch**, and the add-on checks this when a world starts. Distances
and times can change at any time later. A size is fixed once a world has the planet.

### Rules of Ad Astra

- **Gravity** of each planet stays, but the add-on applies it, to entities and to ships. Ad Astra always pulls along Y, which
  is wrong near an edge and in near space.
- **Air to breathe, heat and cold** on the planets stay as in Ad Astra.
- **Space** gets the rules of Ad Astra's own orbits: no air, and very cold. Staying outside needs a space suit. See open
  decision 6.
- **Sky:** airless planets get a black sky by day, the others the colors of Ad Astra. Pictures of planets in Ad Astra's sky
  are left out where the real cube can be seen.
- **Orbits** of Ad Astra are not used, as space takes their place. They are not removed, so stations in them stay.
- **Rockets** come last. They leave at Y 600 and land at the same X and Z on the target, and neither fits a cube.

### Only new worlds

If a world already has an Ad Astra planet, its old flat chunks would stay in the middle of the new cube. The add-on must see
this and keep that planet flat, with a message in the log.

## Limits

- Worlds of size Absurd or Basically Infinite get no other planets and no portals: their numbers are too large for the
  physics of ships.
- A ship that is tied to the ground by a rope or a bearing does not cross.
- Trains stay on their planet.

## Settings

Server: space travel on or off, cruise factor, planets move or stand still, push of propellers in
space. Client: distance at which portals are drawn, detail of planets. Nothing else until someone needs it.

## How the code is split

| Part | Job | May use |
|---|---|---|
| Geometry | Regions, orbits, cruise, places of portals | Plain math only, so unit tests need no game |
| Planet pictures | Make, keep and send the tiles | Cubism link, the API of Distant Horizons |
| Portals | Put the portals up and keep them right | Geometry, the API of Immersive Portals |
| Region travel | Move players and ships between regions | Geometry, Ship link |
| Weightlessness | Gravity and movement in space | Minecraft |
| Sky (client only) | Stars, sun, planets | Geometry, Planet pictures |
| Cubism link, Ship link, Ad Astra link | Every call into Cubism, Sable and Ad Astra | That mod |

Only the links name classes of the other mods. Fixes that make Cubism and Immersive Portals work together belong in Cubism,
as they matter without this add-on too.
