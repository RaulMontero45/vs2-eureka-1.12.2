# How the port works

VS2 is split in two. **vs-core** holds the physics, ship data and networking logic, and never mentions Minecraft.
The **VS2 mod** connects it to modern Minecraft. This port keeps vs-core as it is and rewrites the second half for 1.12.2.

vs-core is Java 17 bytecode, so regular 1.12.2 Forge (Java 8) can't load it. That is why the port needs Cleanroom.

## The code

| Class | Job |
|---|---|
| `VS2Port` | Mod entry point. Checks that vs-core is there; must not reference its classes |
| `EarlyLoader` | Gets our jar, and the Kotlin in it, loaded before Forgelin's |
| `StartupErrorScreen` | Explains installation mistakes to players |
| `CoreManager` | Creates the single `VsiCore` and passes game events to the ships |
| `ship.ShipServer` | The ships of the open world: ticks the core and keeps it informed |
| `ship.WorldTerrain` | Sends one dimension's chunks to the core and keeps ship chunks loaded |
| `ship.BlockPhysics` | Shape, weight and friction of every block |
| `ship.ShipBuilder` | Moves blocks out of the world and into a ship |
| `ship.ShipSave` | Saves where the ships are, in `data/vs2port_ships.dat` |
| `Network` | Carries the core's own packets between server and client |
| `client.ShipClient` | The ships as the player's game knows them |
| `client.ShipRenderer` | Draws the ships |
| `client.ShipBlockListener` | Tells the renderer which blocks changed |
| `mixin.*` | The places where Minecraft itself has to change, see below |
| `core.CoreHooks`, `GameHooks` | Answer vs-core's questions about the game. Only `GameHooks` needs Minecraft |
| `ShipCommand` | `/vs2` |
| `ShipTest`, `client.ShipViewTest`, `AutoTest` | The in-game test |

`core-check` is a separate project that drops a one-block ship without Minecraft. If something breaks, run it first:
if it passes, the problem is on the Minecraft side.

## Kotlin and Forgelin

vs-core needs Kotlin 2.1 and crashes on the 1.3.50 in the original Forgelin. Newer Kotlin still runs older Kotlin code, so
our jar brings 2.1 and has to load first. Cleanroom adds jars that have a loading plugin before all others, and sorts
each group by file name. Forgelin has such a plugin, so ours has one too (`EarlyLoader`) and a name starting with `0-`.
At startup `VS2Port` checks which Kotlin won.

## Driving vs-core

One `VsiPipeline` holds a ship world. The physics runs on its own thread at 60 steps a second. Every game tick:

1. `shipWorld.setPlayers(...)`, because only ships near a player are simulated
2. `pipeline.preTickGame()`
3. Handle `shipWorld.getChunkWatchTasks()`: load the ship's chunks and send their blocks with `addTerrainUpdates`
4. `pipeline.postTickGame()`, after which ship positions are up to date

On a client, the core starts paused. Call `pipeline.setArePhysicsRunning(true)`, or ships hang in the air. VS2 sets this
every frame, so that ships freeze when a single-player game is paused.

Before that, block types go in through `registerBlockStates`, and each dimension through `addDimension`.
Block changes are reported with `onSetBlock`, which also updates the ship's mass. That is why the core has to hear about
every change to a ship's blocks, even in chunks it has not received yet.

## Where a ship's blocks are

A ship's blocks are ordinary blocks in ordinary chunks, stored far away from where the ship appears, in its "chunk
claim". `ship.getTransform()` converts between the two places. That area is called the shipyard, and
`core.isChunkInShipyard` recognizes it.

These Mixins make it work:

- `ChunkProviderServerMixin` makes new shipyard chunks empty instead of generating terrain there.
- `ChunkMixin` reports every block change to the core, and keeps trees and structures out of the shipyard.

- `PlayerChunkMapInvoker` lets us add players to a shipyard chunk, see the next section.

Minecraft saves shipyard chunks like any others. `ShipSave` stores the rest (position, claim and so on) as the core's
own data. If that file can't be read, the world refuses to open, because continuing would overwrite it.

## What players see

Two things reach the client separately:

- **Positions** travel in the core's own packets. `Network` carries them without looking inside. The client has its own
  ship world (`ShipClient`), which needs `tickNetworking` and `postTick` every tick, and `updateRenderTransforms` every
  frame to move ships smoothly between ticks.
- **Blocks** travel as normal Minecraft chunks. The core says which player should see which ship chunk (the watch tasks),
  and we add that player to the chunk's `PlayerChunkMapEntry`. From then on Minecraft sends the chunk and every change.

Minecraft only draws chunks around the player, so `ShipRenderer` draws ships itself. It turns each 16x16x16 part into
vertex buffers once, and rebuilds a part only when a block or light in it changes. `RenderGlobalMixin` calls it once per
block layer, right after the world's own blocks. Shipyard coordinates are in the millions, too large for the graphics
card's floats, so the matrix for each part is calculated in doubles first.

Ships use the light at the place where their blocks are stored, so they are always lit as if under open sky.

## Block weights

The numbers come from VS2's `vs_mass` data. Block names changed after 1.12, so here they are chosen by material, with
exceptions for some blocks. Blocks from other mods get the weight of their material. Partial blocks weigh less, by volume.
Fences and other blocks that change shape with their neighbors use their unconnected shape for now.

## Testing in game

Start the client with `-Dvs2port.autotest=true`. It opens a flat world, drops a stone block and a small raft with a full
chest, digs the ground away, closes and reopens the world, then checks
that the client sees both ships in the right place with a changed block. It saves a picture as
`screenshots/vs2-ships.png` and quits with exit code 0 if everything was right.
