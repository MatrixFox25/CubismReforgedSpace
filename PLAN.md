# Plan

Read [DESIGN.md](DESIGN.md) first. This file says in which order to build it and how to tell that each step works.

## Base

| Item | Value |
|---|---|
| Minecraft / loader / Java | 1.21.1 / NeoForge 21.1.268 / 21, the same as the Cubism backport |
| Build | ModDevGradle 2.0.150 with Parchment 2024.11.17, the same as the backport. One module |
| Cubism | Repository `MatrixFox25/Cubism-1.21.1-Neoforge`, branch **`neoforge-1.21.1`**, commit `3da887e` |
| Mod id | `cubismspace` (proposed) |

Do not build on that repository's `main` branch. It is the original mod for Minecraft 26.3.

## Rules for every milestone

- It is done only when every check under "Done when" was run and passed. Write down what was not checked.
- `build` stays green, and a client and a dedicated server both start.
- Cubism is not changed. If something needs a change there, stop and ask. See "Changes to ask of Cubism".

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

Add the geometry, the Cubism link and the travel rules. Use a plain cut before the fade is there.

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

## Milestone 4: The sky

Done when
- [ ] Screenshots just before and just after leaving, over the up, east and down faces of a Tiny cube, show the planet at the
      same size, place and side, with no jump in roll. Two seconds later the view is upright.
- [ ] The day side of the planet faces the sun at four times of day, and it agrees with the time on the ground there.
- [ ] The planet stays right when flying around it, with a render distance of 2 and of 32.
- [ ] Blocks in front of the planet cover it. What happens to blocks behind it is written down.
- [ ] The fade shows in place of the loading screen in both directions.
- [ ] Changing worlds, reloading resources and leaving the game while in space leave no errors in the log.

## Milestone 5: Hardening and a first release

Done when
- [ ] Two players on a dedicated server: one leaves while the other watches, both meet in space, both return.
- [ ] With 150 ms of delay, no "moved wrongly" lines at a transition.
- [ ] A world border smaller than 512 blocks: decide what space should do, then test it. Vanilla copies the overworld's
      border to every dimension, so it would hurt players on arrival.
- [ ] Each of these alone, then all together: Sodium, Iris without a pack, Iris with Complementary Unbound r5.10.1, Lithium,
      Distant Horizons. Known problems are listed in the README.
- [ ] A one-hour session with 20 round trips and no crash, stuck chunk or steady growth of memory.
- [ ] The released jar works in a fresh NeoForge profile with the matching Cubism jar.

## Open decisions

Work can start without answers. Each has a default.

| # | Question | Default | Needed by |
|---|---|---|---|
| 1 | Is flying high enough to leave, or should it need an item or a rocket? | Flying is enough | Milestone 3 |
| 2 | What is there to do in space? The first version has only the view and room to build | Nothing more yet | After milestone 5 |
| 3 | Should coming back be a deadly fall for a player who has no way to land? | Yes, as in Cubism today | Milestone 3 |
| 4 | Name, mod id and package | CubismReforgedSpace, `cubismspace` | Milestone 0 |
| 5 | License | MIT, as Cubism | Milestone 0 |

## Main risks

| Risk | Response |
|---|---|
| Cubism is a work in progress without a public API | Pin the commit, keep all calls in the Cubism link, update the pin as its own change |
| **A server with `allow-flight=false` may kick players on the way up**, in Cubism's near space, before the add-on takes over | Test it first in milestone 3. Until it is fixed in Cubism, tell server owners to set `allow-flight=true` |
| The game-test server does not load dimensions from data | The space dimension is missing in game tests. Add it with a mixin that only tests use, or test on a dedicated server |
| The view jumps or rolls in an unpleasant way over the side and down faces | Ease the roll, compare screenshots in milestone 4, and try it by hand. If it is still bad, allow a free "up" in space, which is much more work |
| Shader packs replace the sky | Without support for a pack, show its plain sky and list it as a known limit |

## Changes to ask of Cubism

None are needed to start. Each would be its own pull request there, and only if you want it.

1. Do not kick a floating player in its space region (see the risk above).
2. A small public API: the layout of the overworld cube, the distance where gravity ends, the planet map.
3. Published builds, so that the add-on need not build Cubism itself.

## Later

Ideas only, not planned: thrusters and drifting without drag, oxygen and suits, asteroids with ores, a moon, more planets,
space stations. Also ships of Create Aeronautics: support for them in Cubism is on a branch that is not merged yet, and its
notes say that ships in space were not checked.
