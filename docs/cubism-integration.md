# What the add-on builds on

Facts about Cubism and Minecraft that the design depends on. Read this before you touch the Cubism link or the travel code.

- **Cubism:** repository `MatrixFox25/Cubism-1.21.1-Neoforge`, branch `neoforge-1.21.1`, commit `41ff5fd` (2027-01-02). Paths
  below are inside that repository. `cube/` stands for `common/src/main/java/dev/cubism/cube/`, and so on.
- **Minecraft:** the sources of 1.21.1 with NeoForge 21.1.268, as the Gradle task `createMinecraftArtifacts` makes them.

Everything here was **read in the code, not seen in a running game**, unless it says so. When the pinned commit changes,
check this file again.

What was run: `./gradlew build` of Cubism passes on Java 21, and so do its 50 game tests.

## Which branch

| Branch | What it is |
|---|---|
| `main` | The original mod for Minecraft **26.3**. Not usable here |
| `neoforge-1.21.1` | The backport, a test build in progress. **This is the base** |

Create, Sable, Aeronautics, Xaero's maps, Sound Physics, Simple Voice Chat and The Lost Cities are supported there. For the ships, see
[ships-portals-lod.md](ships-portals-lod.md).

## Cubism's space region

| Fact | Where |
|---|---|
| Space is a region of the overworld, left of the strip of the first face. Its middle is at storage X -2,272 for a Tiny cube. It reaches 1,500,000 blocks west, north and south, and 1,000 blocks past the pull to the east. Before change 4 it was around X -10,000,000, and what was left there is out of reach | `cube/SeamLayout.java` |
| Its chunks are always empty. Features and structures are off there | `SeamLayout.emptyChunk`, `mixin/worldgen/SpaceChunksMixin.java` |
| The overworld column is Y -64 to 319 on the default core depth, and this region has the same | `data/cubism/dimension_type/cube_overworld.json` |
| Positions in it are plain cube positions, with the axes of the up face | `SeamLayout.java:36-40` |
| A player enters it 24 blocks above the build height, or near the side of a face region, and leaves it 8 blocks above the build height | `SeamLayout.spaceHandoff` |
| There is no void damage in it | `mixin/entity/EntityMixin.java`, `checkBelowWorld` |
| The client moves its own player into and out of it, and the server follows | `mixin/tracking/ServerGamePacketListenerImplMixin.java` |
| The Nether has no space region, and the End is vanilla | `SeamLayout.hasSpace` |

**Gravity there.** Exosphere radius = `sqrt(3) * (planet half size + 255.5) + 20`, measured from the cube center. The pull is
full up to that radius and fades to zero over the next 120 blocks. Source: `cube/CubeGravity.java`. The table in
[DESIGN.md](../DESIGN.md) was calculated from this.

**Movement there.** As the pull fades, jump and sneak push the player away from and toward the planet. Drag stays as in
normal air. Source: `mixin/entity/LivingEntityMixin.java`.

**View there.** Yaw and pitch are stored in the axes of the region, so they mean the same in the space dimension. The camera
also has a frame of its own, whose "up" is away from the planet. Source: `client/CubeFlight.java`, `viewFrame`.

## What the add-on can call

None of this is a promised API. All of it is `public` today.

| Need | Use |
|---|---|
| Is this level a cube? What is its layout? | `SeamLayout.of(Level)`, null when it is not a cube. Works on the server and the client |
| Is the player in Cubism's space? | `SeamLayout.inSpace`, or `regionAt` compared with `SeamLayout.SPACE` |
| Position from the cube center | `SeamLayout.cubeOffset(region, x, y, z)`, for the middle of the body |
| Back from there to a stored position | `SeamLayout.cubeToStorage`. It picks a face or space by itself. Its input is shifted by half a block from `cubeOffset`. `CubismLinkTest` checks the round trip |
| Where gravity ends | `layout.gravity.exosphereRadius()`. The 120-block fade is a **private** constant. `spacePull` returns null once the pull is gone, so a test can check a copy of it |
| Hold an entity in a frame that turns, such as a ship | `HeldFrame`, with change 2. The camera, the look and the movement follow it. `CubismLink.hold` |
| Is the player locked by Steadfast? | `GravityLock.locked(Entity)` |
| Direction of the sun | `CubeTime.sunDirection(ticks)` with `CubeTime.clockTicks(level)` |
| Map of the planet surface | `PlanetMap.of(ServerLevel)`, with `PlanetMap.bounds(layout)`. The format is described in that class |
| Layout of the overworld cube on a client that is in another dimension | `SeamLayout.ofClientLevel(key)`. Cubism sends the layouts again at each change of dimension |

What the add-on **cannot** use:

- `CubeSky` and `PlanetView` draw only while the current level is a cube, and the planet mesh is not public. But an add-on can
  draw the planet there in their place, with `CubeSky.setSpaceView` (pull request 22).
- Cubism keeps the planet map on the client in a private field. The add-on has to send its own copy. It is at most 331,776
  bytes, and the limit for one packet to the client is 1,048,576.

`PlanetMap.of` works in the background and can take minutes in a new world (49 s for the smallest cube in Cubism's own
notes). Never wait for it on the server thread. Do not call it when the overworld is not a cube.

## Traps

1. **Vanilla drops the speed of a player.** `ServerPlayer.changeDimension` never reads the `speed` of the transition, and the
   teleport sets the client's speed to zero. Set it again after the transition and send it to the client. Other entities do
   keep it.
2. **Kicked for floating.** With `allow-flight=false`, vanilla kicks a survival player with no block around for 80 ticks,
   unless the player has no gravity. **A plain fall counts too**: the check for sinking never works, so a fall of more than
   about 160 blocks is a kick. The count also goes on while there is no gravity, and then kicks the player in the first tick
   at home. So the add-on makes a player count as not floating in space, and Cubism does the same in its near space and for
   a player who falls.
3. **Game tests have no data dimensions.** `GameTestServer` builds its world from the preset with an empty dimension
   registry. A mixin in the test mod of this add-on (`src/gametest`) puts the space dimension in. Cubism turns the test world into a cube
   when the system property `cubism.gametest.cube` is `true`, and that code is in its normal jar.
   The test server ends **without an error when it finds no tests**. It picks them by `templateNamespace`, so a test that
   borrows a structure of another mod is left out without a word.
   It runs at a random place. With a cube as the overworld, that place is at times in Cubism's space region, where nothing
   falls. Use a fixed place over the up face for anything that needs gravity.
4. **World border.** The border of the overworld is copied to every other dimension, with the same size.
5. **The flat generator reports a bottom of Y 0**, whatever the dimension says. Use the noise generator.
6. **Names.** Cubism treats a dimension type as a cube when its namespace is `cubism` and its path starts with
   `cube_overworld`. It treats noise settings as a cube by their id. Keep everything in the add-on's namespace.
7. **The travel event can be cancelled.** `changeDimension` then returns null. Do not try again every tick. The add-on
   starts the portal cooldown of the player first, so the next try comes 10 ticks later.
8. **Attribute changes stay on a player.** The same server player object goes on into the next dimension. The add-on changes
   no attribute: it answers 0 when an entity in space asks for its gravity.
9. **The far plane of the camera is four times the render distance.** At 2 chunks that is 128 blocks, closer than the planet.
   The planet has to be drawn with its own projection.

10. **The client's look is wrong for a moment.** When it gets a new level, the client makes a new player that looks north
    (yaw -180) until the server's teleport arrives. It also draws the transition screen twice: once at the change of level,
    and once while it waits. Portals avoid all of this, as the client then keeps both levels.
11. **Commands in the overworld take the coordinates of the cube**, with 0 at its center. In the space dimension they are the
    normal ones.
12. **The weather of the overworld counts in every dimension.** The biome of space keeps the rain away, but a storm at home
    would dim the light there by a third. The client gets the strength of the rain from the server while it fades, so setting
    it back on the client would flicker. The add-on puts the light back where the client mixes it (`SpaceEffects`).
13. **The place of a player during its tick is a guess.** The server moves the player by its own reckoning in the player tick,
    and takes that back at the end. `PlayerTickEvent.Post` comes before that, and a place read there is off by up to a step.
    `EntityTickEvent.Post` comes after it. The movement that the client sent is `getKnownMovement`.
14. **Creative flight in near space keeps its own up.** It is the last one from before, not "away from the planet". After a
    command it is that of the place before. A scripted client has to fall for a moment where the planet pulls. That turns it
    upright. `OpenSpace` lets this go on in the space dimension.
15. **The loading screen releases all keys.** The game reads the keyboard again after it, so a player notices nothing, but a
    scripted client has to press its keys again. There is none at a portal, only after a command.
16. **A player at rest just inside a portal hovers.** The pull starts from zero there, and vanilla sets a speed under 0.003
    to zero each tick. So a player without speed does not start to fall within about the first 11 blocks. Sneak ends it. This
    happens when the server lags as the player arrives: it takes the movement back ("moved too quickly"), which stops the player.
17. **Only a client knows the color of grass.** It comes from a texture, so a dedicated server got 0, and the land of the map
    was black. Cubism's pull request 21 fills the color table at each start of a server, with a formula. The add-on needs that
    too, for the grass of saved chunks.
18. **A chunk that is not there yet counts as plains.** So the rain of the overworld fell in space for a moment after each
    arrival, though the biome of space has none. The add-on turns off the weather there by itself.
    The same made the background blue for a moment, as vanilla mixes the sky color of the biome into the fog.
19. **Coordinates of a command in near space count from the center of the planet**, as in `tp @s 0 2000 0`. But `facing 0 0 0`
    does not look at the center. A scripted client has to turn its head itself.
20. **A ship jumps in storage between a face and near space.** What keeps the last place of a ship takes that for a flight. See
    "Ships through our portals" in [ships-portals-lod.md](ships-portals-lod.md).
21. **No block can be placed on a ship over a cube.** `BlockPlaceContextMixin` allows the faces only, and a ship stores its
    blocks elsewhere.

## What keeps the overworld loaded

| What | Until when |
|---|---|
| Players in it, also in Cubism's space region | They leave |
| Entities ticking with no players and no forced chunks | 300 ticks after the last player |
| Cubism's tickets for chunks across edges | They run out when no player renews them (`seam/SeamTrackingView.java`) |
| Vanilla spawn chunks | Always, unless the game rule `spawnChunkRadius` is 0. The default is 2 |
| Forced chunks | Their owner removes them |

## What makes a level a cube

Read this for trial C and milestone 9.

- `SeamLayout.isSeam` says yes only for the noise settings `cubism:seam` and `cubism:seam_nether`. Nearly everything asks it,
  through `SeamLayout.of`.
- The codec of the vanilla noise generator gets an optional field `cubism` with the cube settings, for **any** noise settings
  (`mixin/worldgen/NoiseBasedChunkGeneratorMixin.java`). Without a `cubism:` settings id, the field has no effect.
- Layouts are kept for each dimension, on the server and on the client, and the message to the client holds a map of all
  cubes. So more than one cube is not a problem there.
- A cube that is not the Nether has a space region, a surface at Y 64 and a build top at Y 320. These are constants.
- Local time goes by the dimension type: namespace `cubism`, path starting with `cube_overworld`
  (`CubismMod.isCubeOverworld`).
- `PlanetMap` keeps one map for each server, in one file. The client keeps one map. Only a few vanilla biomes have a ground
  color of their own there.
- Generating the cube ahead of time is only for the overworld. Other cubes generate as players visit them.
- The bedrock core is added to every biome, also to those of mods, and does nothing outside a cube.

## Hooks in NeoForge

| Need | Hook |
|---|---|
| Check each player on the server | `PlayerTickEvent.Post` |
| Change dimension | The portals of Immersive Portals. Without them, `changeDimension` with a `DimensionTransition` |
| Own sky, no clouds, no weather | `RegisterDimensionSpecialEffectsEvent`, with `renderSky`, `renderClouds` and `renderSnowAndRain` of `IDimensionSpecialEffectsExtension` |
| Another screen in place of the loading screen, if portals fail | `RegisterDimensionTransitionScreenEvent`, which takes a pair of dimensions |
| Gravity | No event. A mixin in `Entity.getGravity`, which all entities ask |
| Jump and sneak in space | None. Cubism does it, see `OpenSpace` |

Outside a cube, Cubism's own sky code hands over to vanilla, which then calls the sky hook above. So a custom sky should work
next to Cubism without a mixin.
