# Design

What the add-on does. The facts behind it, with sources, are in [docs/cubism-integration.md](docs/cubism-integration.md),
[docs/ad-astra-integration.md](docs/ad-astra-integration.md) and [docs/lod-and-portals.md](docs/lod-and-portals.md).

## The idea

Cubism already has a "space": above the build height a player floats, sees the planet, and loses gravity with distance. But
that space is **part of the overworld dimension**. It is a reserved region of empty chunks, far out on the X axis.

This add-on leaves that region as it is and starts where it ends:

| Zone | Dimension | Owner |
|---|---|---|
| Ground and sky | `minecraft:overworld` | Cubism |
| Near space, where gravity fades out | `minecraft:overworld`, Cubism's space region | Cubism |
| **Open space** | **`cubismspace:space`** | **This add-on** |

Flow: fly up → Cubism's gravity fades to nothing → the player moves to the space dimension → fly back toward the planet →
the player is in Cubism's near space again, and its gravity takes over.

### Why a new dimension and not Cubism's own space region

- The request is to leave the overworld dimension.
- Cubism's region can hold blocks only from Y -64 to 319, as it shares the overworld's build height. Most of its space is
  outside of that, so nothing can be built or generated there.
- Cubism switches off structures and features in that region on purpose. Using it would mean changing Cubism.
- **The overworld can unload** once nobody is in it. In Cubism's own space the player is still in the overworld.

## The two stages

**Stage 1, space around the home planet.** One space dimension, empty but for the planet, which moves around the sun. Leaving
and coming back by flying, with no portal, item or rocket. Weightless movement. A crossing without a loading screen. Works
without Ad Astra.

**Stage 2, the planets of Ad Astra.** The Moon, Mars, Venus, Mercury and Glacio become cubes that a player can walk around,
with the terrain, blocks, mobs and structures of Ad Astra. All of them stand in the same space dimension, and a player flies
from one to the other. Ad Astra is then required.

Not in either: asteroids, ships of Create Aeronautics, new blocks or items. See "Later" in [PLAN.md](PLAN.md).

## Leaving the overworld

The server checks each player once per tick. A player leaves when all of these are true:

1. The overworld is a Cubism cube, and the player is in Cubism's space region.
2. The player is past the **exit distance** or the **exit altitude**, whichever comes first.
3. The player is alive, is not a passenger, and did not change dimension in the last few seconds.
4. The player has no Steadfast lock. Cubism gives such a player a fall without end on purpose.

**Exit distance** is where Cubism's gravity reaches zero: Cubism's exosphere radius plus its 120-block fade, measured from
the center of the cube. Gravity is already zero there, so it does not change between the two dimensions.

**Exit altitude** is a cap of 2200 blocks above the surface (a setting), measured straight up from the nearest face. Without
it, the largest cubes would need a flight of thousands of blocks or more. Where the cap applies, the player still has full
gravity on leaving and has none on arrival.

| Cube size | Half size of planet | Exit distance from center | Altitude over the middle of a face | Rule that applies |
|---|--:|--:|--:|---|
| Pocket Edition | 56 | 680 | 624 | distance |
| Dwarf Planet | 96 | 749 | 653 | distance |
| Tiny | 192 | 915 | 723 | distance |
| Small | 256 | 1026 | 770 | distance |
| Medium | 384 | 1248 | 864 | distance |
| Large | 640 | 1691 | 1051 | distance |
| Huge | 1024 | 2356 | 1332 | distance |
| Giant | 2048 | 4130 | 2082 | distance |
| Colossal | 4096 | 7677 | 2200 (3581 without the cap) | altitude |
| Absurd | 32768 | 57338 | 2200 (24570 without the cap) | altitude |
| Basically Infinite | 500000 | 866608 | 2200 (366608 without the cap) | altitude |

These numbers come from Cubism's formulas at the pinned commit. The code must ask Cubism for the radius and not copy them.

## The space dimension is made of regions

Planets move in space. **No dimension and no chunk ever moves.** The space dimension has one region for each planet, far apart in
storage, and one for the open space between them:

| Region | What stands still in it | What moves in it |
|---|---|---|
| Region of a planet | The planet, in the middle | The sun, the stars and all other planets |
| Open space | The sun, in the middle | All planets |

- The position of a planet is a **formula of the game time**. The server and each client calculate it by themselves, so
  nothing is sent or saved. The game time does not jump when players sleep.
- A picture of a planet can be drawn anywhere, so to move a planet is to draw it at another place.
- A player who comes within the exit distance plus 1000 blocks of a planet moves from open space into its region. At 1200 blocks
  they move back. Everything keeps its place on screen. This is a jump inside one dimension, so there is no loading screen.
- The speed changes with it: in open space, a player who leaves a planet keeps the speed of that planet.

Why regions, and not planets that move through one shared space:

- A floating player near a moving planet would be left behind, or hit by it.
- **A space station near a planet goes along with it.** Blocks cannot move, so in one shared space each planet would fly away from
  its stations.
- This holds for moving portals too, see below.

Limits: players on the two sides of a border do not see each other, and neither do blocks. The border is over 1000 blocks
from the place of arrival, so it takes intent to notice. In open space no blocks can be placed at first (open decision 11).

## Where the player arrives

In the region of the planet, at **the same place relative to the planet, at true size**. Nothing is scaled. The change is one
addition to the position, so distance, speed and the look of the planet stay the same, for every cube size.

- **Look:** the same yaw and pitch. Cubism's space region and the space dimension use the same axes.
- **Speed:** kept as it is.
- **The view has to roll.** In Cubism's near space, "up" points away from the planet. In the space dimension "up" is always
  +Y. Over the up face the two agree. Over a side face they differ by a quarter turn, and over the down face by half a turn.
  The camera starts with the roll it had and eases upright over about two seconds. The player looks at the same point all
  the time. This is only for the eyes: movement is upright at once.

## A planet from far away

This is the core of both wishes: a planet that is always in sight, and that is not loaded.

**While nobody is on a planet, it has no chunks.** What players see is a level-of-detail picture (LoD): the ground as columns, with
one height and one color each. It is a mesh of its own, so it needs no chunks, no entities and no ticking.

| Distance to the ground | Width of a column |
|---|--:|
| 600 blocks | 2 blocks |
| 1200 | 4 |
| 5000 | 16 |
| Far away | One cube with six small pictures, then a bright dot |

The rule is distance divided by 300, rounded to a power of two, so a column is never much wider than 2 or 3 pixels. Each face is
cut into tiles, and each tile picks its own detail. Faces that point away are not drawn. The planet has its own projection,
as the camera of the game does not see that far.

**Where the picture comes from**, best source first:

1. **Distant Horizons, if the server has it.** It already keeps LoDs of all ground that was seen, with buildings. The add-on
   reads them through its API.
2. **Chunks that the game saves anyway.** When a chunk unloads, the add-on notes the top of its columns. So buildings show without
   Distant Horizons too, but only where someone has been.
3. **The map that Cubism makes** from the generator. It covers the whole planet from the start, at 64 columns across a face.

Making a tile never loads a chunk. Tiles are kept with the world and sent to a client when it needs them, a few at a time.

**Why not let Distant Horizons draw the planet itself?** It draws the dimension that the player is in. When a player leaves, the
client throws the old dimension away, and Distant Horizons has nothing left to draw it from. It also knows no place in
space, so it could not draw a planet that moves. As a source of data it fits well. It stays optional.

Limit: clouds, water that moves, mobs and other players do not show on a planet from space.

## Making it seamless

The goal is the effect of Immersive Portals: the player flies on and does not notice the change.

**At the exit, the ground is at least 580 blocks away**, on every side of a cube of any size. That is more than 32 chunks, the
largest render distance of the game. So just before the change, a player sees no real ground any more, only LoD: that of Cubism,
or of Distant Horizons. After the change they see LoD too, in the same place. The change is from picture to picture, and
no chunk has to be ready on either side.

What is left is to hide the moment of the change:

1. When a player comes near the limit, the client gets the tiles of the planet, and the server loads the few empty chunks at the
   place of arrival.
2. At the change, the client shows the last frame it drew in place of a loading screen.
3. It drops that frame as soon as the new sky is drawn with the right look and position.
4. Speed, look and held keys go on.

The aim is a hold of a few frames, too short to notice. A fade to black is the fallback, as a setting.

Two things must match on both sides, or the change shows:

- **Detail.** Without Distant Horizons, Cubism draws a coarser planet than the add-on. The add-on then starts with the coarse one
  and gets finer over about a second.
- **Everything else in the sky.** The other planets must be drawn in Cubism's near space too, at the same place.

The roll over the side and down faces is what is most likely to spoil the effect. If easing it is not good enough, the space
dimension needs a free "up". See milestone 5 in [PLAN.md](PLAN.md).

## Portals as the second way

The user's first idea was to make each side of a planet an immersive portal that shows only from outside, and to move the
portals. The mod for that is **Immersive Portals Revamped**. The idea is sound: its portals show from one side only, they can
move, and it draws the LoDs of Distant Horizons through them.

The plan is still to try **without it first**:

- **It would show the same picture.** At the exit there is only LoD to see through the portal.
- **It does not replace the LoD.** The server loads the other side of a normal portal only within 128 blocks. From far away a
  planet needs its own picture in any case.
- **It does not solve moving.** Portals move, but players and blocks beside them do not. The regions above are needed with
  portals too, and with them the portals can stand still.
- **It breaks Cubism as both are now.** It takes over which chunks are sent to a player, everywhere, and sends plain squares. Cubism
  sends the chunks across the edges of the cube at that same place. With both, the ground across an edge would most likely be
  missing, also far from any portal. Both also change the drawing of the level in many places.

What only portals can do: see mobs and players on the other side, and **fly a ship of Create Aeronautics through** without a break.
If ships become a goal, portals are the better way.

So this is a fork with a test. Milestone 5 says when to take it. To keep it open, Travel asks one small part of the code to carry a
player over, and nothing else knows how that is done. Facts are in [docs/lod-and-portals.md](docs/lod-and-portals.md).

## Letting the overworld unload

Once the last player has left, the game stops ticking entities in the overworld after 15 seconds and unloads its chunks. Two
things stay:

- **Spawn chunks.** Vanilla keeps them loaded in the overworld always. The game rule `spawnChunkRadius` set to 0 lets them go
  too. The add-on does not change this rule by itself, as farms at spawn may depend on it. The README will tell how.
- **Force-loaded chunks**, from `/forceload` or a chunk loader. They stay, as their owner wants.

The dimension itself is never removed: its clock goes on, but without chunks it costs next to nothing. Planets have no spawn
chunks, so they unload by themselves.

## Coming back

A player who is 60 blocks nearer to the planet than the exit goes back to it, to the same place relative to its center:

- **Normal sizes:** 60 blocks past the exosphere, where about half of the gravity is back.
- **Where the altitude cap applies:** 60 blocks below the exit altitude.

The 60 blocks and the cooldown stop a player from bouncing between the dimensions.

Only then does the planet load. The ground is over 500 blocks below, so it has time to load while the player falls, and the LoD
of Cubism or of Distant Horizons shows until then.

From there Cubism pulls the player down. This is a real fall from hundreds of blocks and kills a player who has no elytra or
other way to land, as falling from Cubism's space does today.

Dying in space uses the normal respawn point. Beds and respawn anchors do not work in space.

## The space dimension

| Property | Value | Why |
|---|---|---|
| Id | `cubismspace:space` | Never in the `cubism` namespace: Cubism treats some names there as cubes |
| Build height | Y -512 to 511, with the middle of the planet at Y 0 | Room for stations beside a planet. Right above and below one, the exit is higher than this, so players can fly there but not build |
| Generator | Vanilla noise generator that makes only air | Asteroids can be added later as data. The flat generator reports a bottom of Y 0, which breaks height rules |
| Biome | One of its own, with no mob spawns, no rain, no music at first | Nothing should spawn in the void |
| Light | Sky light on, no ceiling | Blocks lit by the sun |
| Time | Shared with the overworld | The day of a planet, and the places of all planets, go by it |
| World border | Its own, and not a copy of the overworld's | The regions are far apart in storage |

It is defined as data in the mod, so existing Cubism worlds should get it too. In a world without a cube overworld the
dimension exists, but no player gets there by flying.

A column of 1024 blocks is 2.7 times as tall as the overworld's. If empty chunks cost too much (measured in milestone 1),
lower it to Y -256 to 255.

## Movement in space

- No gravity for players, mobs, items, arrows and falling blocks.
- Moving works as in normal air. Jump pushes toward +Y and sneak toward -Y. Cubism does the same past its exosphere, but
  there "up" is away from the planet.
- Movement slows down on its own, as in normal air. True drifting without drag is not in the first version, as it is hard
  to control without thrusters.
- "Up" is always +Y. The camera does not roll, except for the short turn on arrival.
- There is no void damage under the world.
- Elytra gliding stops on arrival and does not start in space.

For living things this uses the vanilla gravity attribute, with a modifier that is not saved. That also keeps vanilla
servers from kicking a floating player. Other entities have no such attribute and need one small mixin.

Do not use the "no gravity" flag of entities: it is saved with the entity and would stay after it leaves.

## The sky

- Black, with stars, in every direction. No horizon, clouds, fog or weather.
- The planets, as described above, with a day and a night side.
- The sun. **Near a planet** it stands where Cubism's clock puts it, so that day and night agree with the ground. **In open
  space** it stands in the middle. Between 1 and 1000 blocks past the exit it slides from one to the other. It has to, as a day is
  20 minutes and a trip around the sun is hours, and planets do not spin. A spinning planet would turn the whole view when a
  player arrives.

The add-on draws all of this with **its own renderer**. Cubism's renderer works only inside a cube level, and its parts are not
public.

Until the first map is ready (it can take a minute or more in a new world), a plain cube is shown.

## Stage 2: the planets

### Each planet is a Cubism cube

Ad Astra makes its planets with the vanilla noise generator, the same height range and the same sea level as the overworld.
That is just what Cubism folds into a cube. So the add-on does not remake the planets. It gives Ad Astra's own dimensions a
cube shape, and Ad Astra still supplies what is on them. A player can walk over their edges as on the home planet, and each
has its own near space and gravity.

Cubism now makes a cube only of the overworld and the Nether. **It needs a change to allow more.** The list is in
[PLAN.md](PLAN.md).

### Where they are

Each planet has a region of its own, and leaving, arriving and returning work as for the home planet. In open space they go
around the sun in circles. The Moon goes around the home planet.

| Planet | Size | Exit altitude over a face | Distance from the sun | One trip around | Speed, blocks per second |
|---|--:|--:|--:|--:|--:|
| Mercury | 24 chunks, 384 blocks | 723 | 6,000 | 1 hour | 10.5 |
| Venus | 48 chunks, 768 blocks | 864 | 12,000 | 2 hours | 10.5 |
| Home | as chosen for the world | see above | 22,000 | 4 hours | 9.6 |
| Moon | 16 chunks, 256 blocks | 676 | 5,000 from home | 1 hour | 8.7, around home |
| Mars | 32 chunks, 512 blocks | 770 | 32,000 | 7 hours | 8.0 |
| Glacio | 48 chunks, 768 blocks | 864 | 60,000 | 14 hours | 7.5 |

These are first guesses, to be tuned by playing. They fit a home planet of size Tiny. A larger one needs more room, so the
distances grow with it: **two regions must never touch**, and the add-on checks this when a world starts. The two largest home
sizes, Absurd and Basically Infinite, get no other planets.

Distances and times can change at any time later. A size is fixed once a world has the planet.

### Getting there

Floating is slow, so holding sprint goes faster: up to 40 blocks per second in the region of a planet, and up to 100 in open
space. The Moon is then about a minute and a half away. Mars is about two and a half minutes away when it is near, and ten when it
is on the far side of the sun. The top speed depends on how fast empty chunks load, which has to be measured.

### Rules of Ad Astra

- **Gravity** of each planet stays, but the add-on applies it. Ad Astra always pulls along Y, which is wrong near an edge and in
  near space of a cube.
- **Air, heat and cold** on the planets stay as in Ad Astra.
- **Space** gets the rules of Ad Astra's own orbits: no air, and very cold. Anyone can fly there, but staying needs a space
  suit. See open decision 6 in [PLAN.md](PLAN.md).
- **Sky:** airless planets get a black sky by day, the others the sky colors of Ad Astra. Pictures of planets in Ad Astra's sky
  are left out where the real cube can be seen.
- **Orbits** of Ad Astra are not used, as the space dimension takes their place. They are not removed, so space stations in
  them stay reachable by rocket.
- **Rockets** come last. Ad Astra's rockets leave at Y 600 and land at the same X and Z on the target, and neither fits a cube.
  The aim is that a rocket flies into the space dimension like a player does.

### Only new worlds

If a world already has an Ad Astra planet, its old flat chunks would stay in the middle of the new cube. The add-on must see
this and keep that planet flat, with a message in the log.

## Settings

Server: turn the add-on's transition on or off, exit altitude cap, cooldown, top speed in space, planets move or stand still.
Client: held frame or fade, roll on arrival on or off, detail of planets. Nothing else until someone needs it.

## How the code is split

| Part | Job | May use |
|---|---|---|
| Geometry | Regions, orbits, and exit, arrival and return positions | Plain math only, so unit tests need no game |
| Planet pictures | Make, keep and send the LoD tiles | Cubism link, Minecraft, the API of Distant Horizons |
| Cubism link | Every call into Cubism | Cubism, Minecraft |
| Ad Astra link | Every call into Ad Astra (stage 2) | Ad Astra, Minecraft |
| Travel | When a player changes region or dimension | Geometry, Cubism link |
| Carrier | Carries a player over. The one part that portals would replace | Minecraft |
| Weightlessness | Gravity and movement in space | Minecraft |
| Sky (client only) | Stars, sun, planets, held frame, roll on arrival | Geometry, Planet pictures, Cubism link |

Only the two links name classes of the other mods. Cubism has no public API and is still changing, so a new version of it
should break one place only. Geometry takes a list of planets from the start, also while it holds only the home planet.
