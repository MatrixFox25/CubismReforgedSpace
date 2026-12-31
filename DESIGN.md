# Design

What the add-on does. The facts about Cubism and Minecraft behind it, with sources, are in
[docs/cubism-integration.md](docs/cubism-integration.md).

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

## First version

In:

- One space dimension, empty but for the planet in the sky.
- Leaving and coming back by flying. No portal, item or rocket needed.
- Weightless movement.
- Singleplayer and dedicated servers.

Not in: oxygen, suits, rockets, asteroids, other planets, ships, new blocks or items. See "Later" in [PLAN.md](PLAN.md).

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

- Where the altitude cap applies (Colossal and larger), the planet looks different after the change. The fade hides it.
- **The view has to roll.** In Cubism's near space, "up" points away from the planet. In the space dimension "up" is always
  +Y. Over the up face the two agree. Over a side face they differ by a quarter turn, and over the down face by half a turn.
  The camera starts with the roll it had and eases upright over about two seconds. The player looks at the same point all
  the time. This is only for the eyes: movement is upright at once.

The change shows a short fade to black and not the "Loading terrain" screen.

## Coming back

A player closer than 240 blocks to the center goes back to the overworld, to the same direction from the cube center:

- **Normal sizes:** 60 blocks past the exosphere, where about half of the gravity is back.
- **Where the altitude cap applies:** 60 blocks below the exit altitude.

Both are 60 blocks away from the exit, and arrival in space is 16 blocks away from the return. Together with the cooldown
this stops a player from bouncing between the dimensions.

From there Cubism pulls the player down. This is a real fall from hundreds of blocks and kills a player who has no elytra or
other way to land, as falling from Cubism's space does today. See open decision 3 in [PLAN.md](PLAN.md).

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

## Settings

Server: turn the add-on's transition on or off, exit altitude cap, cooldown. Client: fade and roll on arrival, on or off.
Nothing else until someone needs it.

## How the code is split

| Part | Job | May use |
|---|---|---|
| Geometry | Exit, arrival and return positions | Plain math only, so unit tests need no game |
| Cubism link | Every call into Cubism | Cubism, Minecraft |
| Travel | When a player changes dimension, and how | Geometry, Cubism link |
| Weightlessness | Gravity and movement in space | Minecraft |
| Sky (client only) | Stars, sun, planet, fade, roll on arrival | Cubism link |

The Cubism link is the only part that names Cubism's classes. Cubism has no public API and is still changing, so a new
version of it should break one place only.
