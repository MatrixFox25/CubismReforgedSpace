# Instructions for AI coding agents

CubismReforgedSpace is an add-on mod for the Cubism backport on **Minecraft 1.21.1, NeoForge, Java 21**. It lets a player
leave the overworld cube planet, enter a space dimension without a loading screen, and later fly to the planets of the mod Ad
Astra, which become cubes too.

**Status: milestones 0 to 6 are built: a player flies from the planet to space and back through portals, alone or on a ship of
Create Aeronautics, without a loading screen, and the planet shows from space with what players built. The ships need changes 1, 2
and 4 of Cubism, which may not be in the pinned commit yet. PLAN.md lists the checks that are open. The three trials in PLAN.md are done
too, as throwaway code that is not in this repository. Do not start a milestone until the user asks for it.**

## Read first

1. [DESIGN.md](DESIGN.md): what to build. It is the source of truth for behavior.
2. [PLAN.md](PLAN.md): the milestones, their checks and the open decisions.
3. [docs/cubism-integration.md](docs/cubism-integration.md): how Cubism works, what to call, and the known traps. Read all of
   "Traps" before you write code for travel, gravity or tests.
4. [docs/ad-astra-integration.md](docs/ad-astra-integration.md): the same for Ad Astra. Needed for trial C and from milestone
   9 on.
5. [docs/ships-portals-lod.md](docs/ships-portals-lod.md): Create Aeronautics, Immersive Portals and Distant Horizons. Needed
   for the trials and for milestones 4 to 7.

## The Cubism repository

- The build fetches it into `.cubism`, see README.md. Read it there, and do not edit that copy.
- It is `MatrixFox25/Cubism-1.21.1-Neoforge`. Use the branch **`neoforge-1.21.1`** at the commit that PLAN.md names. Its
  `main` branch is for Minecraft 26.3 and has other APIs.
- The user agreed to the changes listed in PLAN.md. Make them only when the user asks for the milestone or trial that needs
  them, in that repository, never as a mixin in this one. Anything else there: read it, but do not change it.
- Its `DESIGN.md` describes the original mod. `PORTING.md` and its `docs` folder say what the backport really does.

## Rules

- Work on one milestone at a time, and only what it lists. The section "Later" in PLAN.md is not approved work.
- Ask the user about an open decision when its milestone comes up. If they do not decide, use the default and say so.
- Check a Minecraft, NeoForge or Cubism method in the 1.21.1 sources before you use it. Do not rely on memory: names and
  behavior differ a lot between versions.
- Only the Cubism link may name `dev.cubism` classes, and only the Ad Astra link may name `earth.terrarium.adastra` classes,
  and only the Ship link may name classes of Sable and Create. Use Ad Astra's `api` package where it is enough. Geometry may
  name no game classes at all.
- Use a NeoForge event where there is one. Use a mixin only where there is none, and say why in a comment. Never mix into
  Cubism's classes.
- Keep client classes out of anything a dedicated server loads.
- Put every id in the add-on's own namespace, never in `cubism` or `minecraft`.
- Never store anything on an entity that would change it in a world without the add-on, such as its "no gravity" flag.
- Do not add a dependency without asking. Do not commit jars, or Minecraft or Cubism source.
- Do not copy code from Cubism without asking. It is under the MIT license, so a copy needs its copyright notice.
- **Never copy textures, models, sounds or other assets of Ad Astra.** They are All Rights Reserved. Refer to them by id, and
  let Ad Astra supply them. Its code and its data files are MIT, and a copy needs the notice.
- Immersive Portals Revamped, Create Aeronautics and Ad Astra are approved. **Copy no code of Revamped or of Sable**: their
  license is not MIT.
- Keep every place where ships fly slowly within 8,000 blocks of the origin. Farther out, slow ships drift or stand still. See
  "Rounding" in docs/ships-portals-lod.md.
- Distant Horizons is optional. Name its classes only where its data is read, and only those of its `api` package.
- Never load a chunk to make a picture of a planet.

## Testing

- Do not say that something works unless you ran it. In each summary, list what was tested and what was not.
- Code that compiles is not a test. A mixin can apply and still do the wrong thing.
- Never test a new planet in a world that someone wants to keep. Flat chunks and a cube can mix there for good.
- Test each crossing with a ship and riders, not only with a player alone.
- Test over the side and down faces too, not only over the up face. Most mistakes with directions do not show on the up face.
- For anything visible, take screenshots and look at them.
- Before you call a milestone done, start a client **and** a dedicated server.

## Style

- Comments tell why, not what.
- Commit messages are plain sentences that tell what changed and why.
- Write documents in short, simple sentences.
- If a change makes a statement in a document wrong, correct it in the same commit.
- When you move the pinned Cubism commit, do only that in the commit, and check `docs/cubism-integration.md` again. The commit
  is named in `gradle.properties` and in PLAN.md.
