# VS2 Port for 1.12.2

An unofficial, work-in-progress port of [Valkyrien Skies 2](https://github.com/ValkyrienSkies/Valkyrien-Skies-2)
to Minecraft 1.12.2, running on [Cleanroom](https://github.com/CleanroomMC/Cleanroom).

**You can make ships, stand on them and use their blocks, but not steer them.** Ships fall, land and are saved with the
world. See the milestones below for what comes next. This project is not made or endorsed by the
Valkyrien Skies team, so please don't report its bugs to them.

## Milestones

1. ~~The VS2 physics core runs inside 1.12.2~~ (done)
2. ~~A block becomes a ship that falls and lands~~ (done)
3. ~~Ships are drawn, and their positions and blocks are sent to players~~ (done, but not tested with several players yet)
4. ~~Players can walk on ships and use their blocks~~ (done, with the gaps listed below)
5. Addons get an API (saving and loading ships already works)

## Installing

This is for testing only, so use a new world. Install
[Cleanroom](https://github.com/CleanroomMC/Cleanroom) (tested with 0.7.21-alpha) and put these in your `mods` folder:

1. This mod, from the [Releases page](https://github.com/RaulMontero45/vs2-1.12.2/releases). **Don't rename the jar.** Its name starts with `0-` so that it loads before Forgelin.
2. The four **vs-core** jars, version `1.1.0+2d6eb6ff55`, from the Valkyrien Skies team's own Maven:
   [impl](https://maven.valkyrienskies.org/org/valkyrienskies/core/impl/1.1.0%2B2d6eb6ff55/impl-1.1.0%2B2d6eb6ff55.jar),
   [internal](https://maven.valkyrienskies.org/org/valkyrienskies/core/internal/1.1.0%2B2d6eb6ff55/internal-1.1.0%2B2d6eb6ff55.jar),
   [api](https://maven.valkyrienskies.org/org/valkyrienskies/core/api/1.1.0%2B2d6eb6ff55/api-1.1.0%2B2d6eb6ff55.jar),
   [util](https://maven.valkyrienskies.org/org/valkyrienskies/core/util/1.1.0%2B2d6eb6ff55/util-1.1.0%2B2d6eb6ff55.jar)
3. [Fugue](https://github.com/CleanroomMC/Fugue/releases) and [Scalar](https://github.com/CleanroomMC/Scalar/releases),
   which Cleanroom asks every player to install.

We found no public license for vs-core, so this project never includes or re-uploads it.

### Trying it

With cheats on, look at a block and run `/vs2 make`. The block becomes a ship and falls if nothing
holds it up. `/vs2 list` tells where they are. `/vs2 make <x y z> <x y z>` turns everything between
two corners into one ship, up to 64 blocks on each side. **There is no command yet to turn a ship back into blocks.**

### Known gaps

- Blocks placed on a turned ship face the wrong way.
- Sounds and particles from ship blocks are missing, and so are the cracks while breaking one.
- Mobs don't find their way on ships, and other players and mobs on a moving ship may look jittery.

### Forgelin

This mod contains the Kotlin it needs, so it doesn't require Forgelin. If another mod does, the original
[Forgelin 1.8.4](https://www.curseforge.com/minecraft/mc-mods/shadowfacts-forgelin) works alongside it, but Cleanroom
blocks it by default. To allow it, start the game once, then remove the line
`net.shadowfacts.forgelin.preloader.ForgelinPlugin` from `config/forge_early.cfg`.

Forgelin-Continuous, which Cleanroom recommends instead, has not been tested with this mod.

## Developing

You need a Java 25 JDK, with `JAVA_HOME` pointing at it. On Windows, clone into a short path.

| Command | What it does |
|---|---|
| `gradlew runClient` | Starts the game with the mod |
| `gradlew runClient -Pextra_jvm_args=-Dvs2port.autotest=true` | Tests real ships in a new flat world, then quits |
| `gradlew -p core-check run` | Runs a small physics test without Minecraft |
| `gradlew build` | Builds the jar into `build/libs` |

If the game freezes at startup right after the `LWJGL Version` log line, Windows' hardware information service (WMI) is
not responding. Restart Windows, or add `-Doshi.util.wmi.timeout=2000` to the JVM arguments.

[docs/internals.md](docs/internals.md) explains how the code fits together.

## Credits and license

Valkyrien Skies 2 and vs-core are by the Valkyrien Skies team. The mod jar also contains a few open source libraries,
listed in [THIRD_PARTY.md](THIRD_PARTY.md). Block weights come from
Valkyrien Skies 2. The code in this repository is licensed under
[LGPL-3.0](LICENSE), like Valkyrien Skies 2. The project started from
[CleanroomModTemplate](https://github.com/CleanroomMC/CleanroomModTemplate).
