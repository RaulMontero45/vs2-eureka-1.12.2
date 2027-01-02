# VS2 and Eureka for 1.12.2

Unofficial, work-in-progress ports of two mods by the Valkyrien Skies team to Minecraft 1.12.2, running on
[Cleanroom](https://github.com/CleanroomMC/Cleanroom). Like the originals, they are two separate mods:

| Mod | Jar | What it adds |
|---|---|---|
| [Valkyrien Skies 2](https://github.com/ValkyrienSkies/Valkyrien-Skies-2) | `0-vs2port-….jar` | Ships and their physics |
| [Eureka](https://github.com/ValkyrienSkies/Eureka) | `eurekaport-….jar` | Helms, engines, balloons, floaters, anchors and ballast. Needs the VS2 port |

**You can make ships, stand on them, use their blocks, and steer them with Eureka.** They sail, or fly with balloons, and
are saved with the world. See the milestones below for what comes next. This project is not made or endorsed by the
Valkyrien Skies team, so please don't report its bugs to them.

## Milestones

1. ~~The VS2 physics core runs inside 1.12.2~~ (done)
2. ~~A block becomes a ship that falls and lands~~ (done)
3. ~~Ships are drawn, and their positions and blocks are sent to players~~ (done)
4. ~~Players can walk on ships and use their blocks~~ (done, with the gaps listed below)
5. ~~Players can steer ships~~ (done, with everything Eureka has for it)
6. ~~A command turns ships back into blocks~~ (done)
7. ~~Addons get an API~~ (done, see [Making an addon](docs/addons.md). It may still change)

## Installing

These are betas on the way to 1.0, see [what is left](docs/roadmap-1.0.md). Keep a backup of worlds you care about. Install
[Cleanroom](https://github.com/CleanroomMC/Cleanroom) (tested with 0.7.21-alpha) and put these in your `mods` folder:

1. This mod, from the [Releases page](https://github.com/RaulMontero45/vs2-eureka-1.12.2/releases). **Don't rename the jar.** Its name starts with `0-` so that it loads before Forgelin.
   For steering, also take the Eureka port (`eurekaport-….jar`) from there.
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
two corners into one ship, up to 64 blocks on each side.

`/vs2 unmake` turns the ship you look at back into blocks, and `/vs2 unmake <number>` does it for a ship from the list.
The ship snaps to the nearest quarter turn. If other blocks are in the way, nothing happens and you are told where they are.

VS2's own tools are in the creative tab "Valkyrien Skies":

| Tool | What a click on a block does |
|---|---|
| Ship Creator, Mini Ship Creator | Makes a ship of that block, the second one at half the size |
| Ship Assembler | Makes a ship of the 7 by 7 blocks around it, one block high |
| Area Assembler, Classic Area Assembler | Makes a ship of everything between two clicks, also out of a part of another ship |
| Connection Checker | Tells whether two blocks of a ship hold together. Needs `enableConnectivity` |
| Ship Remover | Deletes the ship. While you sneak, its blocks drop as items |
| Physics Entity Creator | Makes a ball that rolls and floats |

And its blocks for trying things out. They have no recipes, as in VS2:

| Block | What it does on a ship |
|---|---|
| Debug Thruster | Pushes with 100000 N to where you looked when you placed it, while it has a redstone signal. Sneak to point it up or down |
| Debug Levitator | Carries the whole weight of the ship |
| Debug Wing, Debug Flap | Lift the ship when it moves fast. The wing is tilted by 10 degrees, the flap is flat |
| Debug Hinge | A click puts an iron block on it that turns freely. Also works on the ground |
| Debug Chair | A click seats you, and you steer from there if the ship has a Eureka helm |

So is its command `/vs`. Choose ships by name, or with `@v` for all of them, `@v[id=5]` or `@v[slug=name,limit=1]`:

| Command | What it does |
|---|---|
| `/vs get-ship` | Tells the name of the ship you look at |
| `/vs teleport <ships> <x y z> [angles] [speed] [turning speed]` | Three numbers each |
| `/vs scale <ship> <size>`, `/vs rename <ship> <name>` | |
| `/vs set-static <ships> <true or false>` | Holds ships in place |
| `/vs delete <ships> [true]` | With `true`, also deletes the blocks |
| `/vs dry <ship>` | Removes water and lava inside |
| `/vs remass <ships>` | Weighs all blocks again |
| `/vs splitting <ships> <true or false>` | Whether they may break apart |
| `/vs backend engine [krunch, physx or jolt]`, `/vs backend lodDetail [blocks]` | Settings of the physics |
| `/vs get-air`, `/vs get-gravity` | |
| `/vs perf-test spawn-ship-cube <size>`, `/vs perf-test jenga <size>` | Makes many ships at once to see how fast your computer is |

Items tell their weight while F3+H is on, and F3 shows data about the ship you look at. F3+B draws the boxes, center of mass, axes, drag and lift of ships.

Minecarts, armor stands, end crystals, item frames, paintings and arrows live on the ship and turn with it. Minecarts ride rails there, and continue in the world when they run off.

### Steering with Eureka

The blocks behave like in the original Eureka. They have their own creative tab, "VS Eureka", and the same recipes as
there, except for the engine: it takes a furnace and stone slabs, because 1.12.2 has no blast furnace or smooth stone.

1. Build something that stands on the ground, and put a **ship helm** on it. Every block that touches it, also at a corner,
   becomes part of the ship, except for natural ground such as dirt, sand, stone and leaves.
2. Right-click the helm and press **Assemble**.
3. Right-click the helm again to steer.
4. Sneak and right-click it with an empty hand for the menu, or right-click it while you steer. **Align** turns the ship to the nearest quarter turn, and **Disassemble** also
   turns it back into blocks. If other blocks are in the way, it stays a ship and you are told where they are.

| Key | What it does |
|---|---|
| Forward, back, left, right | Drive and turn |
| Jump | Go up, if the ship has enough balloons |
| V | Go down |
| C | Cruise: keep doing what you are doing now, until you press something else |
| Sneak | Get up. The ship stops, unless it is cruising |

- Each **balloon** lifts 5000 kg, and `/vs2 list` tells how heavy your ship is. Arrows pop balloons.
- **Floaters** make a ship float higher in water. A redstone signal weakens them.
- **Ballast** weighs 9400 kg, and less with a redstone signal.
- An **anchor** with a redstone signal holds the ship exactly where it is. Stop first: when the anchor
  lets go, the ship continues with the speed it had before.
- A **ship engine** burns anything a furnace does. It takes about half a minute to heat up, and a redstone signal stops it from
  taking more fuel. Without engines, a ship goes up to 3 blocks per second. Water slows it down, a small raft to about 2.
- Let go of V and wait a moment before you press C, or the ship keeps sinking.

### Settings

Both mods write their settings to the `config` folder when the game starts: `vs2port.cfg` and `eurekaport.cfg`. They have the
same names and defaults as in VS2 and Eureka. Change them while the game is closed.

With `assembleBlacklist`, in both files, you choose blocks that never become part of a ship. In the originals that is a tag with the same name.

A ship below the water surface is full of water, also if it has no holes. That is VS2's default too. To keep closed rooms
dry, set both `enableConnectivity` and `enableClientConnectivity` in `vs2port.cfg` to `true`. A single hole lets the water
in again. VS2 calls this experimental.

VS2 can also let ships break apart: when you cut one in two, both parts become ships. As in VS2, that is experimental and off.
Set both `enableConnectivity` and `enableSplitting` to `true` for it.

With `enableConnectivity` and `enablePocketBuoyancy`, closed rooms also lift a ship in water, until they get a hole.

### Retro helms

Eureka comes with a resource pack that brings back its older helm models. Here it is a separate file, `eureka-retro-helms.zip`, on the Releases
page. Put it in `resourcepacks` and choose it in the game's options.

### What is different from the originals

The ports are translated from the source code of VS2 and Eureka, with their numbers. These parts are not the same.

Missing from VS2:

- Its support for specific mods, because those don't exist for 1.12.2
- Its own network connection (UDP). Everything goes through Minecraft's
- The data packs that tell which entities stay with a ship's blocks. Addons can choose that in code instead
- Drawing the paths of mobs (`renderPathfinding`), because this version of the game can't draw them
- Settings that VS2 has but never uses, such as `defaultBlockHardness` and `recommendSlugsInMcCommands`
- Everything about things 1.12.2 doesn't have, such as bees, sculk and raids

Different on purpose:

- Turning a ship back into blocks is refused when blocks are in the way. Eureka replaces them.
- Ships turn the short way when they align. Eureka sometimes turns them almost a full circle.
- The Area Assembler takes at most 256 blocks on each side, because more can stop the game. VS2 has no limit.
- A chair only works on ships. In VS2 you can also sit on one that stands on the ground.
- `/vs2` is an addition. VS2 has no command that makes ships or turns them back.
- Pistons on ships push who stands there. In VS2 they don't.
- Villagers open doors on ships, and zombies can break them. In VS2 they can't.
- Villagers harvest fields on ships, cats sit on chests and sheep eat grass there. In VS2 they don't look for those on ships.
- Fishing hooks that hit a ship stay in the world and the ship carries them. VS2 puts them among the ship's blocks.
- Pigs and other mobs find the way around walls on turned ships a bit more often than in VS2.
- VS2's tags don't exist in 1.12.2. For blocks of other mods, the kind of block and the ore dictionary decide which of VS2's weights
  they get, or else VS2's default of 1000 kg. You can set your own, see [Block weights](docs/internals.md#block-weights).

### Known gaps

- Playing together is tested with two people, on a dedicated server and in a world that is opened for others. A server
  needs the same jars in its `mods` folder as the players.
- From Eureka, the crimson and warped helms and the balloon recipe with phantom membranes are missing, because 1.12.2
  doesn't have those materials.
- Item frames and paintings fall off when blocks become a ship, or a ship becomes blocks. VS2 doesn't move them either.
- With dry hulls turned on, water around the ship is still drawn inside, but it doesn't wet, drown or carry you there.
  VS2 doesn't hide it either.
- With `enableConnectivity` turned on, the game slowly uses more memory the more ships are made and broken, until the world is closed. That is
  inside vs-core, which never forgets the blocks of ships that are gone. It is off by default.
- Turning a very big ship back into blocks high above the ground can freeze the game for a few seconds.
- Mobs see a ship as if its blocks were in line with the world's. On a ship that is turned by 15 degrees or more, most of
  them get stuck at walls instead of walking around. VS2 looks for the way in the same manner.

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
| `gradlew build` | Builds both jars, into `build/libs` and `eureka/build/libs` |

If the game freezes at startup right after the `LWJGL Version` log line, Windows' hardware information service (WMI) is
not responding. Restart Windows, or add `-Doshi.util.wmi.timeout=2000` to the JVM arguments.

[docs/internals.md](docs/internals.md) explains how the code fits together, and [docs/addons.md](docs/addons.md) how to
make your own addon.

## Credits and license

Valkyrien Skies 2 and vs-core are by the Valkyrien Skies team. The mod jar also contains a few open source libraries,
listed in [THIRD_PARTY.md](THIRD_PARTY.md). The block weights, the
tools' textures and the texts of `/vs` come from Valkyrien Skies 2, and much of the code is translated from it. The Eureka port is
translated from [Eureka](https://github.com/ValkyrienSkies/Eureka) (Apache-2.0), see
[eureka/THIRD_PARTY.md](eureka/THIRD_PARTY.md). The code in this repository is licensed under
[LGPL-3.0](LICENSE), like Valkyrien Skies 2. The project started from
[CleanroomModTemplate](https://github.com/CleanroomMC/CleanroomModTemplate).
