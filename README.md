# CubismReforgedSpace

An add-on for the [Cubism backport](https://github.com/MatrixFox25/Cubism-1.21.1-Neoforge) on Minecraft 1.21.1,
NeoForge. In Cubism the overworld is a cube planet. With this add-on, players fly from the ground of one planet to the ground
of another without a break, on their own or with a ship of Create Aeronautics.

The planets move around the sun. A planet that nobody is on is unloaded and still in sight. The other planets are those of
[Ad Astra](https://modrinth.com/mod/ad-astra), as cubes.

**Status: work in progress. The space dimension is there, black, empty and without gravity. Only a command leads to it:**
`/execute in cubismspace:space run tp @s 0 100 0`. Jump and sneak move you up and down there.

## Building

You need Java 21 and git.

```
./gradlew build
```

The jar is in `build/libs`. Cubism is not published anywhere, so the first build fetches it into `.cubism` at the commit in
`gradle.properties`, and builds it too. Its jar is in `.cubism/<commit>/neoforge/build/libs`, and players need both.

To work on Cubism at the same time, pass `-Pcubism_dir=<your checkout of it>`, or set `cubism_dir` in
`~/.gradle/gradle.properties`.

| Command | What it does |
|---|---|
| `./gradlew runClient` | Starts a client with both mods |
| `./gradlew runServer` | Starts a dedicated server in `run-server`. Accept the EULA there first |
| `./gradlew runVerifyWorld` | Generates a whole cube on a server and checks it, with Cubism's own check. Needs the EULA in `run-verify`, and `level-type=cubism\:cube` in `server.properties` |
| `./gradlew runGameTestServer` | The game tests of this add-on, on a server whose overworld is a cube |
| `./gradlew runSpaceVisit -Pworld=<save>` | A scripted visit to space, with screenshots in `run-visit`. The save goes in `run-visit/saves`. With `-Pjoin=<address>` it visits a server, where the player `Dev` has to be an operator. `-Pvisit=float` checks weightlessness there as a survival player, for five minutes |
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
