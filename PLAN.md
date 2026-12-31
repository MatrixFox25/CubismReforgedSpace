# Plan

Read [DESIGN.md](DESIGN.md) first. This file says in which order to build it and how to tell that each step works.

## Base

| Item | Value |
|---|---|
| Minecraft / loader / Java | 1.21.1 / NeoForge 21.1.268 / 21, the same as the Cubism backport |
| Build | ModDevGradle 2.0.150 with Parchment 2024.11.17, the same as the backport. One module |
| Cubism | Repository `MatrixFox25/Cubism-1.21.1-Neoforge`, branch **`neoforge-1.21.1`**, commit `3da887e` |
| Mod id | `cubismspace` |
| Ad Astra, from milestone 7 on | 1.16.26 for NeoForge 1.21.1, with Resourceful Lib, Resourceful Config and Common Storage Lib |

Do not build on that repository's `main` branch. It is the original mod for Minecraft 26.3.

## Rules for every milestone

- It is done only when every check under "Done when" was run and passed. Write down what was not checked.
- `build` stays green, and a client and a dedicated server both start.
- Cubism is changed only in milestone 7, and only after the user says yes. See "Changes to Cubism".

## Order

Milestones 0 to 6 are stage 1 and end with a first release. Milestones 7 to 10 are stage 2.

**Do the trial in milestone 7 early**, any time after milestone 0. It needs nothing from stage 1, and it answers the largest
open question of the project: whether Cubism can make a cube of an Ad Astra planet.

## Milestone 0: Skeleton

Build an empty mod that loads next to Cubism.

1. Set up the build with the versions above.
2. Get Cubism as a dependency. It is not published anywhere, so the build makes it from the pinned commit. Suggested: a local
   checkout for development, and a second checkout at the pinned commit in CI. Never commit a Cubism jar.
3. Declare Cubism as required on both sides, loaded before the add-on. Check that the version range accepts its version
   text, `0.5.2+1.21.1-dev`.
4. Add CI that builds the mod.

Done when
- [ ] A clean checkout builds with one documented command.
- [ ] A client and a dedicated server start with both mods in the mod list.
- [ ] Without Cubism, the game shows a clear message about the missing mod.
- [ ] A new Cubism world opens as it does without the add-on.

## Milestone 1: The dimension

Add the dimension type, biome, generator and dimension as data, with a plain black sky.

Done when
- [ ] A command teleports a player there and back, on a client and on a dedicated server.
- [ ] A Cubism world made **before** the add-on was installed has the dimension too.
- [ ] No mobs spawn and it does not rain. Blocks can be placed at Y -512 and Y 511.
- [ ] Memory and tick time with 5 players spread out in space are written down, next to the same in the overworld. This
      decides whether the build height stays.

## Milestone 2: Weightlessness

Done when
- [ ] A player, a mob, an item, an arrow and falling sand stay up in space. Each falls normally after going back.
- [ ] After a restart in space, and after leaving it by command, by death and by logging out, no gravity change is left over.
- [ ] A survival player floats for two minutes on a dedicated server with `allow-flight=false` and is not kicked.
- [ ] Below Y -576 nothing takes damage or disappears.

## Milestone 3: The round trip

Add the geometry, the Cubism link and the travel rules. Leave the vanilla loading screen in place until
milestone 5.

Done when
- [ ] Unit tests cover all eleven cube sizes and all six faces, edges and corners: arrival is 256 blocks out and in the same
      direction, and a return lands in Cubism's space region and not past an exit.
- [ ] From each of the six faces of a Tiny cube, a creative player flies up, arrives, and returns over the same face.
- [ ] The same on a Colossal cube, where the altitude cap applies.
- [ ] Speed and look are the same before and after, in both directions. Vanilla drops the speed here, see the integration
      notes.
- [ ] A player who hovers at each limit for a minute changes dimension at most once.
- [ ] A Steadfast player, a passenger and a dead player do not change dimension.
- [ ] A survival player gets to space with an elytra and rockets, and the number of rockets is written down.
- [ ] Another mod that cancels the travel event does not cause an error or a retry every tick.
- [ ] **The overworld unloads.** With `spawnChunkRadius` 0 and nobody left there, the number of loaded overworld chunks goes to
      zero, and stays there for ten minutes. With the default rule, only the spawn chunks stay. If Cubism holds chunks, write
      down which.

## Milestone 4: The sky

Done when
- [ ] Screenshots just before and just after leaving, over the up, east and down faces of a Tiny cube, show the planet at the
      same size, place and side, with no jump in roll. Two seconds later the view is upright.
- [ ] The day side of the planet faces the sun at four times of day, and it agrees with the time on the ground there.
- [ ] The planet stays right when flying around it, with a render distance of 2 and of 32.
- [ ] Blocks in front of the planet cover it. What happens to blocks behind it is written down.
- [ ] Changing worlds, reloading resources and leaving the game while in space leave no errors in the log.

## Milestone 5: Seamless

Load the place of arrival early, hold the last frame, and drop it when the new sky is ready.

Done when
- [ ] A screen recording of ten crossings in each direction, over the up, east and down faces, shows no loading screen, no
      black frame and no frame with a wrong look or position.
- [ ] The length of the held frame is written down for singleplayer and for a dedicated server with 0 and 150 ms of delay. The
      aim is under 100 ms in singleplayer.
- [ ] Holding forward and turning the mouse during a crossing goes on as if nothing had happened.
- [ ] The user has flown out over a side face and says whether the roll is acceptable. If not, add a milestone for a free "up"
      in space: camera, mouse look and movement in a turned frame. Cubism has this for its own space, but it is bound to a cube
      level.
- [ ] The fade works as a fallback, when the setting is on.

## Milestone 6: Hardening and a first release

Done when
- [ ] Two players on a dedicated server: one leaves while the other watches, both meet in space, both return.
- [ ] With 150 ms of delay, no "moved wrongly" lines at a transition.
- [ ] A world border smaller than 512 blocks: decide what space should do, then test it. Vanilla copies the overworld's
      border to every dimension, so it would hurt players on arrival.
- [ ] Each of these alone, then all together: Sodium, Iris without a pack, Iris with Complementary Unbound r5.10.1, Lithium,
      Distant Horizons. Known problems are listed in the README.
- [ ] A one-hour session with 20 round trips and no crash, stuck chunk or steady growth of memory.
- [ ] The released jar works in a fresh NeoForge profile with the matching Cubism jar.

## Milestone 7: A cube Moon

**First a trial, to be thrown away:** on a copy of Cubism, let the Moon be a cube, with as few changes as possible.

The trial is a yes when
- [ ] The game starts with Cubism and Ad Astra together, without this add-on. This was never tried.
- [ ] The Moon generates as a cube with Ad Astra's blocks, and the ground meets at its edges. Compare the heights on both sides
      of all 12 edges, as Cubism's own check does.
- [ ] A player walks over an edge of it.

If it is a no, stop and choose with the user: other cubes made by the add-on from Ad Astra's blocks, or flat planets with a cube
only in the sky.

**Then the real change to Cubism**, as a pull request there. See "Changes to Cubism".

Done when
- [ ] All tests of Cubism still pass, and the overworld and the Nether of a world are the same, block for block, as before.
- [ ] The Moon has its own local time, near space and planet map.
- [ ] Craters, ores, villages and dungeons are looked at on a face and at an edge, and `/locate` finds each structure on the
      default size. If not, make the Moon larger.
- [ ] In a world that already has a flat Moon, it stays flat and the log says why.

## Milestone 8: From planet to planet

Add the Moon to the space dimension, fast travel, and the rules of Ad Astra.

Done when
- [ ] A player flies home → space → Moon → space → home, without a command, and each crossing passes the checks of milestone 5.
- [ ] Both planets show in the sky from everywhere, in the right place and size, and the Moon's map has the right colors.
- [ ] Gravity on the Moon is the same on all six faces, over an edge and in its near space, for a player, a mob, an item and an
      arrow. Compare the height of a jump.
- [ ] Without a suit, a survival player is hurt in space and on the Moon and not on the home planet or in its near space. With a
      suit they are not.
- [ ] At top speed the server logs no "moved too quickly".
- [ ] The overworld unloads while everyone is on the Moon.

## Milestone 9: The other planets

Mars, Venus, Mercury, Glacio, each with its size, place, sky and air.

Done when
- [ ] Each passes the checks of milestones 7 and 8.
- [ ] The sky of each is compared with Ad Astra's own, by screenshot at noon, dusk and night. Airless planets are black by day.
- [ ] Acid rain on Venus falls toward the ground on all six faces.
- [ ] Memory and frame time in space with all planets in view are written down.

## Milestone 10: Rockets and a second release

Done when
- [ ] A rocket launched from any face leaves for the space dimension with its player, and lands on another planet.
- [ ] Ad Astra's planet menu cannot put a player inside or beside a cube.
- [ ] Space stations in Ad Astra's orbits still work, or the README says what does not.
- [ ] The checks of milestone 6 pass again, with Ad Astra.

## Decisions

Decided by the user on 2026-12-31:

| Question | Answer |
|---|---|
| How does a player leave? | Flying high enough is enough |
| Own dimension for space? | Yes, so that the overworld can unload |
| How should the crossing feel? | Seamless, as with Immersive Portals |
| Mod id | `cubismspace` |
| License | MIT |
| Coming back | A real fall, deadly without a way to land |
| What else is in space? | The planets of Ad Astra, as Cubism cubes |

Still open. Work can start without answers, but number 7 blocks milestone 7.

| # | Question | Default | Needed by |
|---|---|---|---|
| 6 | With Ad Astra, should space hurt a player without a space suit? | Yes, as in Ad Astra's orbits | Milestone 8 |
| 7 | May the Cubism repository be changed so that other planets can be cubes? | None: this needs a yes | Milestone 7 |
| 8 | Are the sizes and places of the planets in DESIGN.md right? | Yes, tune later | Milestone 8 |
| 9 | Should rockets still matter, when flying is enough to leave? | They are the way to carry cargo and to travel without an elytra | Milestone 10 |

## Main risks

| Risk | Response |
|---|---|
| Cubism is a work in progress without a public API | Pin the commit, keep all calls in the Cubism link, update the pin as its own change |
| **A server with `allow-flight=false` may kick players on the way up**, in Cubism's near space, before the add-on takes over | Test it first in milestone 3. Until it is fixed in Cubism, tell server owners to set `allow-flight=true` |
| The game-test server does not load dimensions from data | The space dimension is missing in game tests. Add it with a mixin that only tests use, or test on a dedicated server |
| The view jumps or rolls in an unpleasant way over the side and down faces | Ease the roll, compare screenshots in milestone 4, and try it by hand. If it is still bad, allow a free "up" in space, which is much more work |
| **Cubism cannot make a cube of an Ad Astra planet**, or needs far more changes than it seems | The trial in milestone 7, done early |
| Cubism and Ad Astra crash together: both change movement, gravity, chunk sending and the renderer | First check of the same trial |
| Old worlds with flat planets are damaged | The add-on keeps such a planet flat. Tell players to back up |
| Shader packs replace the sky | Without support for a pack, show its plain sky and list it as a known limit |

## Changes to Cubism

Stage 1 needs none. Stage 2 needs the first four, in the user's own repository. Each is its own pull request there.

1. **Any noise generator with cube settings is a cube.** Now only two fixed settings ids are. The generator already reads and
   saves the cube settings for any id, so a data file can ask for a cube, but Cubism then ignores it.
2. **Local time for every cube with a sky.** Now it goes by the name of the overworld's dimension type.
3. **A planet map for each cube**, with colors for biomes of mods. Now there is one map for each server, of the overworld.
4. **A sky without air**, for the Moon and Mercury.
5. Useful for stage 1 too: do not kick a floating player in its space region (see the risk above).
6. Useful later: a small public API, and published builds.

## Later

Ideas only, not planned: thrusters and drifting without drag, asteroids with ores, planets from other add-ons of Ad
Astra. Also ships of Create Aeronautics: support for them in Cubism is on a branch that is not merged yet, and its notes say
that ships in space were not checked.
