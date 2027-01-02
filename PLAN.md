# Plan

Read [DESIGN.md](DESIGN.md) first. This file says in which order to build it and how to tell that each step works.

## Base

| Item | Value |
|---|---|
| Minecraft / loader / Java | 1.21.1 / NeoForge 21.1.268 / 21, the same as the Cubism backport |
| Build | ModDevGradle 2.0.150 with Parchment 2024.11.17, the same as the backport. One module |
| Cubism | Repository `MatrixFox25/Cubism-1.21.1-Neoforge`, branch **`neoforge-1.21.1`**, commit `7d7f1fd` |
| Mod id | `cubismspace` |
| Ships | Create 6.0.10, Create Aeronautics 1.3.3, and Sable **2.0.7**. Cubism's ship support does not work with 2.0.6 |
| Portals | Immersive Portals Revamped 2.10.8, required. It is only on CurseForge |
| Ad Astra, from milestone 9 on | 1.16.26 for NeoForge 1.21.1, with Resourceful Lib, Resourceful Config and Common Storage Lib |

Do not build on that repository's `main` branch. It is the original mod for Minecraft 26.3.

## Rules for every milestone

- It is done only when every check under "Done when" was run and passed. Write down what was not checked.
- `build` stays green, and a client and a dedicated server both start.
- Cubism is changed only as listed in "Changes to Cubism", in its own repository.

## Order

| Milestones | Result |
|---|---|
| **Trials** | We know whether the mods work together, before much is built on it |
| 0 to 4 | Space, with the home planet in sight. For players |
| 5 and 6 | The seamless crossing, for players and then for ships |
| 7 and 8 | Moving planets, and a first release |
| 9 to 12 | The planets of Ad Astra, and a second release |

## Trials

They come first, right after milestone 0. Their code is thrown away. Each one can change the plan.

**Trial A: Cubism and Immersive Portals Revamped. Done, 2026-12-31. They can work together, with small changes to Cubism.**
What was seen, what had to change and what was not checked is in "Trial A" in
[docs/ships-portals-lod.md](docs/ships-portals-lod.md).
- [x] The game starts, alone and with Sable, Create and Aeronautics. Not without a change.
- [x] Walk over an edge of a cube. The ground across it was missing, and is there after two small changes.
- [x] Put one portal from Cubism's near space to another dimension. Look and fly through it, from both sides.
- [x] Fly a ship over an edge, as Cubism's own test does.

**Trial B: one ship through one large portal. Done, 2026-12-31. Ships cross without a stop or a jump.** Two problems are left,
both in Cubism's near space. See "Trial B" in [docs/ships-portals-lod.md](docs/ships-portals-lod.md).
- [x] A ship of 225 blocks with a player on deck crosses a global portal of 1800 by 1800 blocks between two empty dimensions,
      without a stop or a jump.
- [x] The same where two portals meet at a right angle. **Not tried: where three meet.**
- [x] A ship flies in Cubism's near space. It failed as expected. With the space region at X 40,000 it flies, but too fast.

**Trial C: a cube Moon. Done, 2027-01-01. It works, and needs one changed line in Cubism.** Gravity, the sky and local time
are left for milestone 9, as planned. See "Trial C" in [docs/ad-astra-integration.md](docs/ad-astra-integration.md).
- [x] The game starts with Cubism and Ad Astra together, and also with Revamped, Sable, Create and Aeronautics. One start in
      nine with all of them failed, see the risks.
- [x] The Moon generates as a cube with Ad Astra's blocks, and the ground meets at its edges. Compare the heights on both
      sides of all 12 edges, as Cubism's own check does.
- [x] A player walks over an edge of it.

**If A or B fails** in a way that cannot be fixed in Cubism, stop and choose with the user:
1. Ask the makers of Revamped for a change, or help them with one.
2. A ship crosses in one jump, behind a short effect of about a second.
3. Everything in one dimension: space and all cubes side by side in storage. No change of dimension at all, and chunks still
   unload by themselves. But Cubism and Ad Astra would need to be changed very deeply, as both go by the dimension.

**If C fails:** cubes made by the add-on from Ad Astra's blocks, or flat planets with a cube only in the sky.

## Milestone 0: Skeleton. Done, 2027-01-01

Build an empty mod that loads next to Cubism.

1. Set up the build with the versions above.
2. Get Cubism as a dependency. It is not published anywhere, so the build fetches the pinned commit and builds it as a part
   of its own build (`settings.gradle`). A local checkout can take its place. Never commit a Cubism jar.
3. Declare Cubism as required on both sides, loaded before the add-on. Check that the version range accepts its version text,
   `0.5.2+1.21.1-dev`.
4. Add CI that builds the mod.

Done when
- [x] A clean checkout builds with one documented command.
- [x] A client and a dedicated server start with both mods. A client joined that server and walked over an edge.
- [x] Without Cubism, the game shows a clear message about the missing mod. So it does with a Cubism that is too old.
- [x] A new Cubism world opens as it does without the add-on. On a cube of 16 chunks, 399 to 444 of 1,944 chunks differ with
      and without it. That is the game's own randomness: two runs of Cubism alone differ in 450.

Not checked: Windows and macOS, and a server from NeoForge's installer. The server was the one of the development setup, with the
built jar of the add-on in its `mods` folder.

## Milestone 1: The dimension. Done, 2027-01-01

Add the dimension type, biome, generator and dimension as data, with a plain black sky.

Done when
- [x] A command teleports a player there and back, on a client and on a dedicated server.
- [x] A Cubism world made **before** the add-on was installed has the dimension too, on both.
- [x] No mobs spawn and it does not rain. Blocks can be placed at Y -512 and Y 511.
- [x] Memory and tick time with 5 players spread out in space are written down, next to the same in the overworld. This
      decides whether the build height stays.

**The build height stays.** Space costs more memory than the overworld and much less time. Half the height would save 250 MB
with five players far apart, and no time.

| Five players, view distance 10, no two near each other | Chunks | Memory for them | Tick time | Mobs after 1,200 ticks at night |
|---|---|---|---|---|
| Space, Y -512 to 511 | 11,045 | 601 MB | 4.2 ms | 0 |
| Space, Y -256 to 255 | 11,045 | 351 MB | 4.3 ms | 0 |
| Overworld, a cube of 48 chunks, loaded from disk | 11,132 | 270 MB | 21 to 22 ms | 491 to 495 |

This is the server alone, without clients, on a machine with 4 cores (`./gradlew runMeasure`). The first and second row are
one run each, the third is two. An earlier run of space at full height used 668 MB. Overworld chunks use more when they are
new: 583 MB in one run.

Not checked: the memory and frame time of a client, and beds and respawn anchors in space.

Known: a storm at home dims the light in space, see trap 12 in
[docs/cubism-integration.md](docs/cubism-integration.md). That is for milestone 4, with the sky.

## Milestone 2: Weightlessness. Done, 2027-01-01

With change 5 of Cubism.

Done when
- [x] A player, a mob, an item, an arrow and falling sand stay up in space. Each falls normally after going back.
- [x] After a restart in space, and after leaving it by command, by death and by logging out, no gravity change is left over.
      None is stored in the first place.
- [x] A survival player floats for two minutes on a dedicated server with `allow-flight=false` and is not kicked, in space
      **and in Cubism's near space**.
- [x] Below Y -576 nothing takes damage or disappears.

Found: on such a server, vanilla also kicks for a long fall. See milestone 3, and trap 2 in
[docs/cubism-integration.md](docs/cubism-integration.md).

Not checked: how it feels to play, boats and other vehicles that a player steers in space, and how long arrows that missed stay
in a loaded chunk. Nothing removes them.

## Milestone 3: The round trip. Done, 2027-01-01

Add the geometry and the Cubism link. A player who passes the place of a portal is simply moved, with the vanilla loading
screen. Milestone 5 replaces this.

Done when
- [x] Unit tests cover all cube sizes and all six faces, edges and corners: a player arrives at the same place relative to
      the planet, both ways.
- [x] From each of the six faces of a Tiny cube, a creative player flies up, arrives, and returns over the same face.
- [x] On a server with `allow-flight=false`, a survival player who falls home is not kicked. Vanilla kicks for any fall of more
      than 80 ticks, about 160 blocks. Cubism's pull request 18 solves this.
- [x] A survival player gets to space with an elytra and rockets, and the number of rockets is written down.
- [x] **The overworld unloads.** With `spawnChunkRadius` 0 and nobody left there, the number of loaded overworld chunks goes
      to zero, and stays there for ten minutes. With the default rule, only the spawn chunks stay. If Cubism holds chunks,
      write down which.

**Rockets** from a hill on a Tiny cube to space, 685 blocks straight up in 24 seconds: 17 or 18 with a flight duration of
1, 12 or 13 with 2, 10 with 3. The fall home takes 13 seconds and kills.

**Unloading**, on a Tiny cube with one player and a view of 10 chunks (`./gradlew runUnload`):

| `spawnChunkRadius` | Chunks when the player leaves | 11 ticks later | After 73 ticks | For the rest of ten minutes |
|---|---|---|---|---|
| 0 | 7,758 | 6,773 | 0 | 0 |
| 2, the default | 6,546 | 4,649 | 841, the spawn chunks | 841 |

Cubism holds chunks for about three seconds after the player has left, by its tickets for chunks across edges. Nothing stays.
The ten minutes were 12,000 ticks at full speed, with a player without a client.

Not checked: other sizes than Tiny in a game, two players at once, and riders. A rider does not cross.

## Milestone 4: The planet from far away

The stars, the sun and the picture of the planet, and change 3 of Cubism. First from Cubism's map, then from saved chunks,
then from Distant Horizons.

**So far:** all of it works, in singleplayer and with a real client on a dedicated server. What is left is the frame time on a
real graphics card.

Done when
- [x] Screenshots from 730, 1200, 5000 and 50,000 blocks look right, and no line shows between tiles of different detail. At
      600 blocks a player is inside the portals of a Tiny cube, in Cubism's near space. There the same picture shows.
- [x] A tower and a lake made by a player show from space after a while, with and without Distant Horizons. They showed within
      seconds after the player left. Ground that only Distant Horizons knew showed too.
- [ ] **It is cheap.** With the planet in view and nobody on it, the overworld keeps only its spawn chunks. The costs are in
      the table below. Still open: less than 1 ms for each frame on the user's computer.
- [x] Making tiles never loads a chunk, and does not raise the tick time of the server. Noting a chunk takes about 0.05 ms,
      once when the game saves or unloads it. All else runs on threads of its own.
- [x] Cubism's near space shows the same picture. Screenshots just before and just after the exit, over the up, east and down
      faces, show the planet at the same size, place and side, with the same detail.
- [x] The day side of the planet agrees with the time on the ground at four times of day. Both ask Cubism for the sun.
- [x] A storm at home does not dim the light in space.
- [x] Blocks in front of the planet cover it. Blocks behind it cover it too, as the planet is a part of the sky.
- [x] Changing worlds, reloading resources and leaving the game while in space leave no errors in the log.

The cost for a client in the worst case, a planet that somebody saw all of, with hills and trees everywhere. The frames are
from a computer **without a graphics card**, where an empty space takes 4.5 to 5 ms. So they only compare.

| Half of the cube | Distance | Frame | Memory for meshes | Tiles | Sent, packed |
|---|---|---|---|---|---|
| 192 (Tiny) | 600 | 86 ms | 54 MB | 225 | 0.7 MB |
| 192 (Tiny) | 5000 | 12 ms | 5 MB | 24 | 0.1 MB |
| 1024 (Huge) | 600 | 212 ms | 181 MB, and more to come | 647 of about 980 | 2.3 MB |
| 1024 (Huge) | 5000 | 29 ms | 19 MB | 72 | 0.3 MB |

Not checked: a real graphics card, shader packs, two players, and a larger planet with real ground.

## Milestone 5: Portals

Changes 1 and 2 of Cubism, then the six portals around the home planet, and "up" in space.

Done when
- [ ] With Revamped installed, all game tests of Cubism pass, and the ground across all 12 edges is there after walking,
      flying, dying and joining again.
- [x] A screen recording of ten crossings by a player in each direction, over the up, east and down faces and over an edge,
      shows no loading screen, no black frame, no jump and **no roll**.
- [x] Standing 20 blocks before a portal, no line shows where it is, by day and by night. The same at an edge between two
      portals.
- [x] Another player and a mob on the other side of a portal are seen.
- [x] The frame time with one, two and three portals in view is written down, next to that without portals.
- [x] No portal keeps ground loaded. The checks of unloading from milestone 3 pass again.
- [x] The portals are right after a restart, are never there twice, and go away when the setting is off.
- [ ] **The user has flown it** and says whether it is seamless.

**So far**

- **Edges:** Cubism's 49 game tests pass with Revamped. The ground is there on both sides of all 12 edges before and after flying
  over them, and at one edge after death and after joining again. **Walking is open**: it was seen at one edge only, in Cubism's
  own client test.
- **Crossings:** ten times out and ten times back at each of the four places. The camera jumped by less than 0.0001 blocks and
  turned by less than 0.1 degrees. In place of a recording, the script measures each frame and takes a picture of those near a
  portal. In 735 pictures, none is unlike the one before. Six crossings with Sodium 0.8.15 were the same.
- **A fault that the pictures showed:** for a frame at a crossing over a side face, the screen showed the inside of the own head.
  Cubism's change 1 has the fix.
- **No line:** 50 pairs of pictures, with and without portals, at one, two and three portals and from both sides. At most 39 of
  921,600 pixels differ, all at single stars and the rim of the sun.
- **Two players** on a dedicated server see each other through the portal, and one sees the other come through.
- **Unloading:** the overworld goes to 0 chunks, and to the 841 spawn chunks with the default rule, once the player is 256 blocks
  from every portal. Nearer than that, the empty chunks of near space behind the portal stay loaded, and never the ground.

**Frame time** 20 blocks before the portals, in a container with a software renderer, at 1280 by 720 and a view of 6 chunks. Each is
the second of two measurements:

| Place | Without portals | With portals |
|---|--:|--:|
| Near space, one portal in view | 7.1 ms | 9.2 ms |
| Near space, two | 6.3 ms | 10.5 ms |
| Near space, three | 6.1 ms | 10.6 ms |
| Space, one, with the planet in view | 28.3 ms | 29.9 ms |
| Space, two | 5.5 ms | 6.0 ms |

**The light at a portal.** In near space the light went by the local time below, and in space it is always that of noon. So on the
evening and night sides, players and things became brighter at once behind the portal. Decided: the sun always shines out of the
air, so near space gives way. Change 12 of Cubism does this. With it, the pictures of two players show the same light on both
sides of the portal. **Open until the pinned commit has change 12.** The shadow of the planet is left out on both sides.

Not checked: a real graphics card, shader packs, Distant Horizons together with the portals, a slow connection, planets of other
sizes than Tiny, and someone who rides something. Things behind a portal show only from about half of the view distance, see
DESIGN.md.

## Milestone 6: Ships

The ship support and change 4 of Cubism, the physics data for the overworld and for space, and ships through the portals.

Done when
- [ ] A propeller airship, a balloon and a levitite ship, built by hand, each try to get from the ground to space and back.
      Which of them can is written down. At least the propeller airship can, without a trick.
- [ ] A ship with a pilot in a seat, a player on deck, a chest with items and a running engine crosses in both directions,
      over the up, east and down faces. Nothing is lost, doubled or stopped, and the speed is the same.
- [ ] The same with two ships tied by a rope, and with a ship across an edge between two portals.
- [ ] A screen recording from the seat shows no jump. A second player outside sees no jump either.
- [ ] A ship floats in near space and in space for ten minutes without shaking.
- [ ] **The deck pulls its crew.** A player walks, jumps and places blocks on deck in space, on a level ship, on one that lies on
      its side and on one that turns. A mob and an item stay on deck. All of them stay on it through a portal. Jumping off a rail ends
      the pull. The pull moves no ship.
- [ ] The server is stopped by force while a ship is halfway through a portal. After the start there is exactly one ship.
- [ ] A ship of 200, 2000 and 10,000 blocks: the time of the longest tick and frame at the crossing is written down.

## Milestone 7: Planets that move

Regions, orbits, open space and cruise. Until Ad Astra's planets are there, the home planet and a test planet without ground
are enough.

Done when
- [ ] Unit tests: no two regions touch at any time in 1000 hours, for each home size that has other planets. A trip from a
      region to open space and back ends at the same place.
- [ ] A screen recording of ten changes between a region and open space, in each direction, **from a ship** and by a player
      alone, shows no jump of the ship, a planet, the sun or the view.
- [ ] Two tied ships with riders and ropes change region together.
- [ ] A ship and a station of blocks beside a planet stay beside it for an hour.
- [ ] Two clients, one with 150 ms of delay, see a planet at the same place, and it moves smoothly.
- [ ] The planets go on from the same place after a restart. Sleeping and `/time set` do not move them.
- [ ] A player who logs out on a ship in open space comes back on it.
- [ ] The user has flown a trip and says whether the cruise factor feels right.

## Milestone 8: Hardening and a first release

Done when
- [ ] Two players on a dedicated server: one flies a ship out while the other stands on deck, a third watches. All three meet
      in space and return.
- [ ] With 150 ms of delay, no "moved wrongly" or "moved too quickly" lines at a crossing.
- [ ] With an overworld border of 500 blocks, players in space are not hurt. Vanilla copies the border of the overworld to
      every dimension.
- [ ] Each of these alone, then all together: Sodium, Iris without a pack, Iris with Complementary Unbound r5.10.1, Lithium,
      Distant Horizons. Known problems are listed in the README.
- [ ] A one-hour session with 20 round trips of a ship and no crash, stuck chunk or steady growth of memory.
- [ ] The released jar works in a fresh NeoForge profile with the matching mods.

## Milestone 9: A cube Moon

Changes 6 to 9 of Cubism, with what trial C showed.

Done when
- [ ] All tests of Cubism still pass, and the overworld and the Nether of a world are the same, block for block, as before.
- [ ] The Moon has its own local time, near space and planet map.
- [ ] A player who falls in the Moon's near space falls to the Moon, at the Moon's speed. So do items.
- [ ] Ores, villages and dungeons are looked at on a face and at an edge, and `/locate` finds each structure on the
      default size. If not, make the Moon larger.
- [ ] In a world that already has a flat Moon, it stays flat and the log says why.

## Milestone 10: From planet to planet

Portals around the Moon, and the rules of Ad Astra.

Done when
- [ ] **A ship built on the ground at home lands on the Moon and comes back**, without a command. Each crossing passes the
      checks of milestones 5 and 6.
- [ ] Both planets show from everywhere in space and in both near spaces, in the right place and size. The Moon has the right
      colors.
- [ ] Gravity on the Moon is the same on all six faces, over an edge and in its near space, for a player, a mob, an item, an
      arrow **and a ship**.
- [ ] Without a suit, a survival player is hurt in space and on the Moon and not on the home planet or in its near space.
      With a suit they are not.
- [ ] The overworld unloads while everyone is on the Moon.

## Milestone 11: The other planets

Mars, Venus, Mercury, Glacio, each with its size, place, sky, air for ships and pull.

Done when
- [ ] Each passes the checks of milestones 9 and 10.
- [ ] The sky of each is compared with Ad Astra's own, by screenshot at noon, dusk and night. Airless planets are black by
      day.
- [ ] Acid rain on Venus falls toward the ground on all six faces.
- [ ] Memory and frame time in space with all planets in view are written down. The aim is less than 2 ms for each frame.
- [ ] With one player in space and none elsewhere, no planet has loaded chunks.

## Milestone 12: Rockets and a second release

Done when
- [ ] A rocket launched from any face leaves for space with its player, and lands on another planet.
- [ ] Ad Astra's planet menu cannot put a player inside or beside a cube.
- [ ] Space stations in Ad Astra's orbits still work, or the README says what does not.
- [ ] The checks of milestone 8 pass again, with Ad Astra.

## Decisions

Decided by the user, 2026-12-31:

| Question | Answer |
|---|---|
| What is it for? | **Seamless travel with ships of Create Aeronautics** |
| How does a player leave? | Flying high enough is enough |
| Own dimension for space? | Yes, so that the overworld can unload |
| Mod id, license | `cubismspace`, MIT |
| Coming back | A real fall, deadly without a way to land |
| What else is in space? | The planets of Ad Astra, as Cubism cubes |
| How does a planet look from far away? | As a cheap LoD, while the planet itself is unloaded |
| Do planets move? | Yes, with distances that are not realistic |
| May the Cubism repository be changed? | Yes |
| Can blocks be placed in open space? | Not at first |
| Do propellers work in space? | Yes, with about a quarter of their push at the ground |
| Does a deck pull its crew down in space? | Yes |
| Start with the trials? | Yes, after the design is in a pull request |
| How large is the Moon? | 24 chunks. With 16, the seed of trial C had no village there |

Immersive Portals Revamped follows from the first answer. DESIGN.md says why.

Still open. Work can start without answers.

| # | Question | Default | Needed by |
|---|---|---|---|
| 6 | With Ad Astra, should space hurt a player without a space suit? | Yes, as in Ad Astra's orbits | Milestone 10 |
| 8 | Are the places and the cruise factor in DESIGN.md right? | Yes, tune later | Milestone 7 |
| 9 | Should rockets still matter, when ships can fly to space? | They are the quick early way for one player | Milestone 12 |

## Main risks

| Risk | Response |
|---|---|
| **Cubism and Immersive Portals Revamped do not work together**: chunk sending, drawing, physics | Trial A found six clashes and a small change for each. More can show up with Sodium, shader packs and Distant Horizons |
| **They need different versions of Sable** (2.0.7 and exactly 2.0.6) | Solved: Revamped 2.10.8 allows 2.0.7 |
| **Ships cannot be simulated in Cubism's near space**, for lack of precision | Change 4 of Cubism, with the region close to the faces. Trial B showed that X 40,000 is still too far |
| **The crew falls through the deck at a portal in near space** | Seen in trial B, cause not known. To be solved in milestone 6, with change 2 of Cubism |
| A ship at a corner of three portals tears or sticks | Not tried. Two portals work. Else push ships away from the corners |
| Revamped is changed often, and mostly by few people | Pin a version. Use its API package where it is enough |
| Views through portals cost too much | Draw them only when near, and only with the picture and what is close |
| Cubism is a work in progress without a public API | Pin the commit, keep all calls in the Cubism link |
| **A server with `allow-flight=false` may kick players on the way up**, in Cubism's near space | Change 5 of Cubism |
| Another planet of Ad Astra does not work as a cube | The Moon does, see trial C. The others have the same kind of generator, but more biomes. Look at each in milestone 11 |
| **The game with all mods sometimes fails to start** | 1 of 9 starts in trial C, inside Create while it registers its content ("Found unused register callbacks"). Cause not known. Count again in milestone 9 |
| The game-test server does not load dimensions from data | Add the space dimension with a mixin that only tests use, or test on a dedicated server |
| The LoD costs too much on large cubes | Measure in milestone 4. Fewer tiles at full detail, and a setting |
| Old worlds with flat planets are damaged | The add-on keeps such a planet flat. Tell players to back up |
| Shader packs replace the sky, and are slow with portals | Without support for a pack, show its plain sky and list it as a known limit |

## Changes to Cubism

The user agreed to changes in their Cubism repository. Each is its own pull request there, and the user says when to start.
The ship support that milestone 6 builds on is in the pinned commit.

| # | Change | For |
|---|---|---|
| 1 | Work together with Immersive Portals Revamped: the six points of "Trial A" in [docs/ships-portals-lod.md](docs/ships-portals-lod.md) | Milestone 5. The one about ships: milestone 6 |
| 2 | Let the "up", mouse look and movement of near space work in a dimension that is not a cube, and follow a ship | Milestones 5 and 6 |
| 3 | Let an add-on supply the picture of the planet in near space | Milestone 4 |
| 4 | Put the space region close beside the faces, at negative X: about 1,700 blocks from the origin for a Tiny cube, 3,900 for a Huge one. Move players who logged out in it | Milestone 6 |
| 5 | Do not kick a floating player in near space | Milestone 2 |
| 6 | Any noise generator with cube settings is a cube. Now only two fixed settings ids are. The generator already reads and saves the settings for any id. Trial C did this with one line, in `SeamLayout.isSeam` | Milestone 9 |
| 7 | Local time for every cube with a sky. Now it goes by the name of the overworld's dimension type. Cubism's sky needs it, and with it the view of the planet from near space | Milestone 9 |
| 8 | A planet map for each cube, with colors for biomes of mods. Now there is one for each server | Milestone 9 |
| 9 | A sky without air, for the Moon and Mercury | Milestone 9 |
| 10 | Do not kick a player who falls for a long time over a cube | Milestone 3 |
| 11 | Give the map of the planet its land colors on a dedicated server | Milestone 4 |
| 12 | Full sunlight in near space, without night and weather | Milestone 5 |

Useful later: a small public API, and published builds.

## Later

Ideas only, not planned: engines made for space, asteroids with ores, planets from other add-ons of Ad
Astra.
