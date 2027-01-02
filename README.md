# CubismReforgedSpace

An add-on for the [Cubism backport](https://github.com/MatrixFox25/Cubism-1.21.1-Neoforge) on Minecraft 1.21.1,
NeoForge. In Cubism the overworld is a cube planet. With this add-on, players fly from the ground of one planet to the ground
of another without a break, on their own or with a ship of Create Aeronautics.

The planets move around the sun. A planet that nobody is on is unloaded and still in sight. The other planets are those of
[Ad Astra](https://modrinth.com/mod/ad-astra), as cubes.

**Status: work in progress. Space is there, without gravity, and your planet shows from it. To get there, fly up from your
planet, 723 blocks over the ground on a Tiny cube. To get home, fly back toward the planet. There is no loading screen.** What players build shows from space soon after the game saved it. Where nobody
was yet, the planet is coarse, and in a new world it stays grey for some minutes. With Distant Horizons on the server, ground
that only that mod knows shows too. Jump and sneak move you up and down in space.

**Ships of Create Aeronautics** fly there and back with their crew and cargo. A balloon or levitite with propellers can. In space the
deck pulls those who stand on it, and jumping off the rail ends that. You cannot place blocks on a ship over a planet yet.

## Building

You need Java 21 and git.

```
./gradlew build
```

The jar is in `build/libs`. Cubism is not published anywhere, so the first build fetches it into `.cubism` at the commit in
`gradle.properties`, and builds it too. Its jar is in `.cubism/<commit>/neoforge/build/libs`, and players need both. They also need
[Immersive Portals Revamped](https://www.curseforge.com/minecraft/mc-mods/immersive-portals-aeronautics) 2.10.8 or newer.
`-Pportals_jar=<file>` builds with a jar of it that you downloaded.

To work on Cubism at the same time, pass `-Pcubism_dir=<your checkout of it>`, or set `cubism_dir` in
`~/.gradle/gradle.properties`.

| Command | What it does |
|---|---|
| `./gradlew runClient` | Starts a client with both mods |
| `./gradlew runClient -Pships` | The game with Create Aeronautics, Create and Sable. It works for the other runs too, and adds the game tests with ships |
| `./gradlew runCrash -Pships -Pcrash=half` | Kills the server while a ship is in a portal. Then `-Pcrash=check` counts the ships. Needs the EULA and a cube in `run-measure`. Other moments are in `CrashMeasure` |
| `./gradlew runServer` | Starts a dedicated server in `run-server`. Accept the EULA there first |
| `./gradlew runVerifyWorld` | Generates a whole cube on a server and checks it, with Cubism's own check. Needs the EULA in `run-verify`, and `level-type=cubism\:cube` in `server.properties` |
| `./gradlew runGameTestServer` | The game tests of this add-on, on a server whose overworld is a cube |
| `./gradlew runClient -Pdistanthorizons` | The game with Distant Horizons. It works for the other runs too |
| `./gradlew runSpaceVisit -Pworld=<save>` | A scripted visit to space, with screenshots in `run-visit`. The save goes in `run-visit/saves`. With `-Pjoin=<address>` it visits a server, where the player `Dev` has to be an operator. `-Pvisit=float` checks weightlessness there as a survival player, for five minutes. `-Pvisit=faces` flies to space and back over each face of a cube of 24 chunks, and `-Pvisit=elytra` counts the rockets for the way up. `-Pvisit=picture` takes pictures of the planet of such a cube, `-Pvisit=sides` from both sides of a portal, `-Pvisit=line` with and without portals, `-Pvisit=built` of a tower and a lake that it builds, `-Pvisit=up` on the way up, and `-Pvisit=east` of the east face. `-Pvisit=reload` reloads the game and the world while in space, and `-Pvisit=cost` measures frames. `-Pvisit=portal` flies through a portal and back and measures each frame, `-Pvisit=portalcost` measures what portals in view cost, and `-Pvisit=ground` looks for the ground at all 12 edges. With `-Pships`, `-Pvisit=deck` rides, walks and sits on ships through the portals and measures each frame, with `-Pface=<scene>` for one of the scenes in `DeckSteps`. `-Pvisit=watch` looks at a ship from outside. `-Pslot=<name>` takes a folder of its own, `build/visit-<name>` |
| `./gradlew test` | The unit tests. They need no game |
| `./gradlew runUnload` | Watches the overworld unload after its last player went to space. Needs the EULA in `run-measure`, and a cube there |
| `./gradlew runMeasure` | Measures what five players in space cost a server. `-Plevel=minecraft:overworld` measures the overworld. Needs the EULA in `run-measure`, and a cube of 48 chunks or more there for the overworld |
| `./gradlew runClientTest` | Cubism's own walk over an edge, with screenshots in `run-clienttest` |

## Documents

| Document | What it is for |
|---|---|
| [DESIGN.md](DESIGN.md) | What the add-on does and why it works that way |
| [PLAN.md](PLAN.md) | The milestones, how each one is checked, and the open decisions |
| [docs/cubism-integration.md](docs/cubism-integration.md) | What Cubism and Minecraft do today that this add-on builds on, with sources |
| [docs/ad-astra-integration.md](docs/ad-astra-integration.md) | The same for Ad Astra |
| [docs/ships-portals-lod.md](docs/ships-portals-lod.md) | The same for Create Aeronautics, Immersive Portals and Distant Horizons |
| [AGENTS.md](AGENTS.md) | Rules for AI coding agents and other contributors |

## License

MIT, see [LICENSE](LICENSE).
