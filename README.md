# VS2 Port for 1.12.2

An unofficial, work-in-progress port of [Valkyrien Skies 2](https://github.com/ValkyrienSkies/Valkyrien-Skies-2)
to Minecraft 1.12.2, running on [Cleanroom](https://github.com/CleanroomMC/Cleanroom).

**There are no ships to play with yet.** See the milestones below. This project is not made or endorsed by the
Valkyrien Skies team, so please don't report its bugs to them.

## Milestones

1. ~~The VS2 physics core runs inside 1.12.2~~ (done)
2. A block becomes a ship that falls and lands
3. Ships render and sync in multiplayer
4. Players can walk on ships and use their blocks
5. Ships save and load, and addons get an API

## Installing

Not ready for players yet. When it is, you will need Cleanroom, Forgelin, this mod, and **vs-core**.

vs-core is the Valkyrien Skies team's physics core. We found no public license for it, so this project never includes
or re-uploads it. The original files are on the team's own Maven, version `1.1.0+2d6eb6ff55`:

- [impl](https://maven.valkyrienskies.org/org/valkyrienskies/core/impl/1.1.0%2B2d6eb6ff55/impl-1.1.0%2B2d6eb6ff55.jar)
- [internal](https://maven.valkyrienskies.org/org/valkyrienskies/core/internal/1.1.0%2B2d6eb6ff55/internal-1.1.0%2B2d6eb6ff55.jar)
- [api](https://maven.valkyrienskies.org/org/valkyrienskies/core/api/1.1.0%2B2d6eb6ff55/api-1.1.0%2B2d6eb6ff55.jar)
- [util](https://maven.valkyrienskies.org/org/valkyrienskies/core/util/1.1.0%2B2d6eb6ff55/util-1.1.0%2B2d6eb6ff55.jar)

Loading these from the `mods` folder is untested, and so is running with Forgelin.

## Developing

You need a Java 25 JDK, with `JAVA_HOME` pointing at it. On Windows, clone into a short path.

| Command | What it does |
|---|---|
| `gradlew runClient` | Starts the game with the mod. `/vs2test` runs the physics test |
| `gradlew runClient -Pextra_jvm_args=-Dvs2port.autotest=true` | Opens a flat world, runs the physics test, then quits |
| `gradlew -p core-check run` | Runs the same physics test without Minecraft |
| `gradlew build` | Builds the jar into `build/libs` |

If the game freezes at startup right after the `LWJGL Version` log line, Windows' hardware information service (WMI) is
not responding. Restart Windows, or add `-Doshi.util.wmi.timeout=2000` to the JVM arguments.

[docs/internals.md](docs/internals.md) explains how the code fits together.

## Credits and license

Valkyrien Skies 2 and vs-core are by the Valkyrien Skies team. The code in this repository is licensed under
[LGPL-3.0](LICENSE), like Valkyrien Skies 2. The project started from
[CleanroomModTemplate](https://github.com/CleanroomMC/CleanroomModTemplate).
