# How the port works

VS2 is split in two. **vs-core** holds the physics, ship data and networking logic, and never mentions Minecraft.
The **VS2 mod** connects it to modern Minecraft. This port keeps vs-core as it is and rewrites the second half for 1.12.2.

vs-core is Java 17 bytecode, so regular 1.12.2 Forge (Java 8) can't load it. That is why the port needs Cleanroom.

## The code

| Class | Job |
|---|---|
| `VS2Port` | Mod entry point. Checks that vs-core is there; must not reference its classes |
| `CoreManager` | Creates the single `VsiCore` and runs work on the server tick |
| `core.CoreHooks` | Answers vs-core's questions about the game (config folder, side, settings) |
| `core.DropTest` | The physics test |
| `DropTestCommand`, `AutoTest` | Ways to start that test in game |

Classes in the `core` package contain no Minecraft code, so `core-check` can compile and run them alone.
If something breaks, run `core-check` first: if it passes, the problem is on the Minecraft side.

## Driving vs-core

One `VsiPipeline` holds a ship world. The physics runs on its own thread at 60 steps a second. Every game tick:

1. `shipWorld.setPlayers(...)`, because only ships near a player are simulated
2. `pipeline.preTickGame()`
3. Handle `shipWorld.getChunkWatchTasks()`: load the ship's chunks and send their blocks with `addTerrainUpdates`
4. `pipeline.postTickGame()`, after which ship positions are up to date

On a client, the core starts paused. Call `pipeline.setArePhysicsRunning(true)`, or ships hang in the air. VS2 sets this
every frame, so that ships freeze when a single-player game is paused.

Before that, block types go in through `registerBlockStates`, and each dimension through `addDimension`.
Block changes are reported with `onSetBlock`, which also updates the ship's mass.

A ship's blocks are stored far away from where the ship appears, in a "chunk claim". `ship.getTransform()` converts
between the two places.
