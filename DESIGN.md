# Design

What the add-on does. The facts behind it, with sources, are in [docs/cubism-integration.md](docs/cubism-integration.md) and
[docs/ad-astra-integration.md](docs/ad-astra-integration.md).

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

**Stage 1, space around the home planet.** One space dimension, empty but for the planet. Leaving and coming back by flying,
with no portal, item or rocket. Weightless movement. A crossing without a loading screen. Works without Ad Astra.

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

## Where the player arrives

The planet stands at the center of the space dimension, at (0, 0, 0). Space is a **scaled-down copy**: the exit distance
becomes 256 blocks, for every cube size.

- **Position:** the same direction from the center, at 256 blocks.
- **Look:** the same yaw and pitch. Cubism's space region and the space dimension use the same axes.
- **Speed:** kept as it is, not scaled.

Why scaled: a planet that is smaller and closer by the same factor looks exactly the same. So the planet does not jump on
screen, and every arrival is inside the build height, over any face and at any cube size. On a Tiny cube the planet in space
is about 107 blocks wide, on a Huge one about 223.

Two limits of this:

- Where the altitude cap applies (Colossal and larger), the planet looks different after the change. These sizes use the fade.
- **The view has to roll.** In Cubism's near space, "up" points away from the planet. In the space dimension "up" is always
  +Y. Over the up face the two agree. Over a side face they differ by a quarter turn, and over the down face by half a turn.
  The camera starts with the roll it had and eases upright over about two seconds. The player looks at the same point all
  the time. This is only for the eyes: movement is upright at once.

## Making it seamless

The goal is the effect of Immersive Portals: the player flies on and does not notice the change. That mod is **not** used:

- It works by keeping both dimensions loaded and drawn at once. That is the opposite of letting the overworld unload.
- It changes the same parts of the game as Cubism: level renderer, camera, chunk sending, movement. The two were not tried
  together, and each would need changes for the other.

This add-on does not need it. Immersive Portals solves the hard case, where there is terrain on both sides of a portal. Here
**nothing is near the player on either side**, only the planet far away, and the scaled copy puts that in the same place on
screen. What is left is to hide the moment of the change:

1. When a player comes near the exit, the server loads the few empty chunks at the place of arrival.
2. At the change, the client shows the last frame it drew in place of a loading screen.
3. It drops that frame as soon as the new sky is drawn with the right look and position.
4. Speed, look and held keys go on.

The aim is a hold of a few frames, too short to notice. A longer wait, such as on a slow server, holds the frame longer. A
fade to black is the fallback, as a setting.

Coming back works in the same way. The ground is hundreds of blocks below on arrival and loads while the player falls.

The roll over the side and down faces is what is most likely to spoil the effect. If easing it is not good enough, the space
dimension needs a free "up". See milestone 5 in [PLAN.md](PLAN.md).

## Letting the overworld unload

Once the last player has left, the game stops ticking entities in the overworld after 15 seconds and unloads its chunks. Two
things stay:

- **Spawn chunks.** Vanilla keeps them loaded in the overworld always. The game rule `spawnChunkRadius` set to 0 lets them go
  too. The add-on does not change this rule by itself, as farms at spawn may depend on it. The README will tell how.
- **Force-loaded chunks**, from `/forceload` or a chunk loader. They stay, as their owner wants.

The dimension itself is never removed: its clock goes on, but without chunks it costs next to nothing. Planets have no spawn
chunks, so they unload by themselves.

## Coming back

A player closer than 240 blocks to the center goes back to the overworld, to the same direction from the cube center:

- **Normal sizes:** 60 blocks past the exosphere, where about half of the gravity is back.
- **Where the altitude cap applies:** 60 blocks below the exit altitude.

Both are 60 blocks away from the exit, and arrival in space is 16 blocks away from the return. Together with the cooldown
this stops a player from bouncing between the dimensions.

From there Cubism pulls the player down. This is a real fall from hundreds of blocks and kills a player who has no elytra or
other way to land, as falling from Cubism's space does today.

Dying in space uses the normal respawn point. Beds and respawn anchors do not work in space.

## The space dimension

| Property | Value | Why |
|---|---|---|
| Id | `cubismspace:space` | Never in the `cubism` namespace: Cubism treats some names there as cubes |
| Build height | Y -512 to 511 | Holds the whole 256-block arrival shell with room to build around it |
| Generator | Vanilla noise generator that makes only air | Asteroids can be added later as data. The flat generator reports a bottom of Y 0, which breaks height rules |
| Biome | One of its own, with no mob spawns, no rain, no music at first | Nothing should spawn in the void |
| Light | Sky light on, no ceiling | Blocks lit by the sun |
| Time | Shared with the overworld | The sun stands in the same place as seen from the planet |

It is defined as data in the mod, so existing Cubism worlds should get it too. In a world without a cube overworld the
dimension exists, but no player gets there by flying.

A column of 1024 blocks is 2.7 times as tall as the overworld's. If empty chunks cost too much (measured in milestone 1),
lower it to Y -320 to 319, which still holds the arrival shell.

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
- The sun, in the direction that Cubism gives for the time of day.
- The planet: a cube with the real terrain colors, day and night side. It gets larger as the player flies closer.

The picture of the planet uses the coarse map of the surface that Cubism already makes and keeps with each world. The server
sends it to the client once, and the add-on draws it with **its own renderer**. Cubism's renderer works only inside a cube
level, and its parts are not public.

Until the map is ready (it can take a minute or more in a new world), a plain cube is shown.

Limit: this planet is less detailed than Cubism's view from near space. Buildings do not show on it.

## Stage 2: the planets

### Each planet is a Cubism cube

Ad Astra makes its planets with the vanilla noise generator, the same height range and the same sea level as the overworld.
That is just what Cubism folds into a cube. So the add-on does not remake the planets. It gives Ad Astra's own dimensions a
cube shape, and Ad Astra still supplies what is on them. A player can walk over their edges as on the home planet, and each
has its own near space and gravity.

Cubism now makes a cube only of the overworld and the Nether. **It needs a change to allow more.** The list is in
[PLAN.md](PLAN.md).

### Where they are

All planets stand in the one space dimension. Each has its own 256-block arrival shell, and leaving, arriving and returning
work as for the home planet.

| Planet | Size | Exit altitude over a face | Width in space | Place in space (X, Z) |
|---|--:|--:|--:|---|
| Home | as chosen for the world | see above | see above | 0, 0 |
| Moon | 16 chunks, 256 blocks | 676 | 81 | 1200, 0 |
| Mercury | 24 chunks, 384 blocks | 723 | 107 | -6000, 0 |
| Mars | 32 chunks, 512 blocks | 770 | 128 | 0, 4000 |
| Venus | 48 chunks, 768 blocks | 864 | 158 | 0, -4000 |
| Glacio | 48 chunks, 768 blocks | 864 | 158 | 0, 12000 |

Sizes and places are first guesses, to be tuned by playing. A size is fixed once a world has the planet. Every planet is drawn
in the sky, and one that is far away is never smaller than a bright dot.

### Getting there

Floating is slow, so a player far from every planet can go faster: holding sprint speeds up to 40 blocks per second, and it
slows down again near a planet. The Moon is then about 20 seconds away, Mars about a minute and a half, and Glacio about five
minutes.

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

Server: turn the add-on's transition on or off, exit altitude cap, cooldown, top speed in space. Client: held frame or fade,
roll on arrival on or off. Nothing else until someone needs it.

## How the code is split

| Part | Job | May use |
|---|---|---|
| Geometry | Exit, arrival and return positions | Plain math only, so unit tests need no game |
| Cubism link | Every call into Cubism | Cubism, Minecraft |
| Ad Astra link | Every call into Ad Astra (stage 2) | Ad Astra, Minecraft |
| Travel | When a player changes dimension, and how | Geometry, Cubism link |
| Weightlessness | Gravity and movement in space | Minecraft |
| Sky (client only) | Stars, sun, planets, held frame, roll on arrival | Cubism link |

Only the two links name classes of the other mods. Cubism has no public API and is still changing, so a new version of it
should break one place only. Geometry takes a list of planets from the start, also while it holds only the home planet.
