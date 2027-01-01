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
| `ship.BlockPhysics`, `ship.BlockWeights` | Shape, weight and friction of every block |
| `ship.ShipSplitter` | Makes ships of the parts that break off |
| `ship.AirPockets` | Lets closed rooms lift a ship, if the settings say so |
| `ship.PhysicsTiles` | Brings the physics tick to block entities and entities |
| `block.*` | VS2's blocks for trying things out, and its physics ball |
| `ship.ShipBuilder` | Moves blocks out of the world and into a ship, and back |
| `ship.ShipLight` | Lights the blocks after they moved |
| `ship.NewShips` | Holds back the disappearing blocks until players have the new ship, or the new blocks when a ship lands |
| `ship.ShipSave` | Saves where the ships are, in `data/vs2port_ships.dat`, and a complete copy next to it |
| `ship.MoveSaver` | Saves the chunks and the ships right after blocks became a ship or ground again |
| `ship.ShipCheck` | Compares each ship of an opened world with its blocks, once |
| `Network` | Carries the core's own packets between server and client |
| `ship.Ships` | Finds ships and converts places between ship and world |
| `ship.ShipCollision` | Stops entities at ship blocks |
| `ship.ShipDragger` | Carries entities along with their ship |
| `ship.ShipSpot` | Where on its ship an entity stands, as sent between server and players |
| `ship.ShipBlocksNearby` | Finds the ship blocks at a place in the world: ladders, water, what someone stands on, where rain stops |
| `ship.ShipExplosions` | Lets explosions push ships |
| `ship.ShipPaths` | Shows ships to mobs that look for a way |
| `ship.ShipEntities` | Brings what ship blocks make, such as dropped items, to where the ship appears |
| `ship.ShipyardEntities` | Decides which entities stay with their block, and puts who sits on them into the world |
| `ship.ShipRayTracer` | Finds ship blocks along a line, for aiming and arrows |
| `Guard` | Runs what belongs to addons, so that their errors only end up in the log |
| `api.ShipApi`, `api.ShipDriver`, `api.ShipPhysics`, `api.PhysicsTile`, `api.WingBlock`, `api.ShipDrawListener`, `api.PhysicsEntity`, `api.BlockStateRegistry`, `api.CopyableBlock`, `api.AssemblyListener` | What addons may use, see [addons.md](addons.md) |
| `ship.ShipSeat` | The invisible thing a player who steers sits on |
| `client.ShipControls` | Sends the pressed keys to the server |
| `client.ShipClient` | The ships as the player's game knows them |
| `client.SeamlessChunksManager` | The player's side of `NewShips` |
| `client.ShipRenderer` | Draws the ships |
| `client.ShipEffects` | Does the same as `ShipEntities` for sounds and particles |
| `client.ShipBlockListener` | Tells the renderer which blocks changed and which are being broken |
| `mixin.*` | The places where Minecraft itself has to change, see below |
| `core.CoreHooks`, `GameHooks` | Answer vs-core's questions about the game. Only `GameHooks` needs Minecraft |
| `ShipCommand`, `VsCommand` | `/vs2`, and VS2's own `/vs` |
| `ShipItems` | VS2's tools |
| `client.ShipDraw` | Tilts riders, turns names to the player, and knows how far away ships reach |
| `client.ShipOutlines` | Draws the boxes, center of mass and forces of ships with F3+B |
| `client.ShipInfo` | Weights in tooltips, the F3 screen and VS2's debug text |
| `ShipTest`, `client.ShipViewTest`, `client.ShipPlayTest`, `AutoTest` | The in-game test |

The Eureka port is its own mod in `eureka/`, with its own jar:

| Class | Job |
|---|---|
| `EurekaPort` | Mod entry point. Registers the blocks and their weights |
| `EurekaControl` | The forces that steer one ship |
| `Helms` | Counts helms, balloons, floaters and anchors on every ship, and saves that in `data/eurekaport_helms.dat` |
| `HelmBlock`, `BalloonBlock`, `FloaterBlock`, `EngineBlock`, `AnchorBlock`, `BallastBlock` | The blocks |
| `HelmTile`, `HelmMenu`, `client.HelmScreen` | The helm's menu: assemble, align, disassemble |
| `EngineTile`, `EngineMenu`, `client.EngineScreen` | Fuel, heat and power |
| `EurekaApi`, `EngineStats` | What addons may use |
| `ShipBlocks` | Finds the blocks that become a ship |
| `client.WheelRenderer` | Draws the turning wheel |
| `client.ShipDriveTest`, `EurekaPartsTest`, `AssembleTest`, `DeckTest` | The in-game test: steer ships, use every part, stand on blocks that become a ship, and use what is on deck |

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

The core places a ship by its center of mass, which changes while blocks are added. So `ShipBuilder.build` puts the ship
back in its place once it is complete, or a ship with a heavy side would jump.

For each block that changes, Minecraft checks the light at every height of that column, down to the void. For a large ship
that takes many seconds, so `WorldMixin` stops it while blocks move, and `ShipLight` spreads the light once afterwards.

`ShipBuilder.land` turns a ship back into blocks, like Eureka's `unfillShip`. Unlike Eureka, it refuses when other blocks
are in the way, so that it never destroys a building.

For the players, a landing ship stays as it was until its blocks are in the world: `NewShips.land` holds back the changes in
the ship's own chunks, and `ShipBuilder.land` sends the new blocks at once. The
core doesn't hear that the ship's blocks go, or it would tell the players of a ship that gets smaller and smaller under their feet.
Once everything is sent, the whole ship goes. Its own blocks are held back until then, and the players' games drop them with it.
Its message about that overtakes the block changes, and whoever stood on a large ship would fall. The blocks may be up to half
a block higher than the ship was, so `SeamlessChunksManager` lifts the player when the ship goes.

Minecraft saves shipyard chunks like any others. `ShipSave` stores the rest (position, claim and so on) as the core's
own data.

### What a crash can do

- The game writes over `vs2port_ships.dat`. If it is stopped in the middle, half a file is left. So each save first makes `vs2port_ships_backup.dat`
  complete, under another name until it is on the disk. A damaged file is replaced by it and kept as `.damaged`. If both can't be read, the world
  refuses to open, because continuing would overwrite them. Both count the saves, and the newer one is used. To go back to an older file by hand,
  delete the copy too.
- The game saves chunks and ships at different times. `MoveSaver` saves both at the end of each tick in which blocks moved: first where the
  blocks went, then the ships, then where they came from. A kill at any moment can leave the blocks twice, but never lose them.
  If the disk is full, the place where they came from is not written, and it tries again every 5 seconds.
- The game's file thread takes a chunk out of its line before it writes it. `AnvilChunkLoaderMixin` has a lock, so that nobody gets or writes an older one meanwhile.
- Blocks without a ship, left by such a kill, are removed before their place is used for a new ship (`ShipBuilder.clear`).
- A ship whose blocks could not be read, for example because another program uses the file, is kept but can't become blocks (`ShipServer.incomplete`).
- A ship without blocks is removed when it is loaded, and one whose weight doesn't fit its blocks is weighed again. Addons hear
  what blocks it has (`ShipApi.onShipLoaded`), and Eureka counts its parts again.
- `ShipBuilder.move` does everything that can fail before it moves anything, and puts everything back if it fails later.

### Files

Each ship has its own region file, because ships are 4096 blocks apart. This game version is slow at opening them and kept at most 256 open. So a
new ship goes in the middle of a region and of a chunk, and not where four of them meet (`ShipBuilder.home`), empty chunks around ships are neither
saved nor looked for (`AnvilChunkLoaderMixin`), and more files stay open (`RegionFileCacheMixin`).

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

### From blocks to a ship

When blocks become a ship, the old blocks disappear, the ship appears, and its blocks arrive, all in different packets. If
the old blocks went first, whoever stands on them would fall through. So this works like in VS2:

- Before the server moves anything, `NewShips` tells players to stop taking updates for the chunks involved.
  `SeamlessChunksManager` keeps those packets, which `NetHandlerPlayClientMixin` hands to it.
- Once all of the ship's chunks are sent, or after a second, the server tells them to go on. The player's game waits until
  it also knows the ship itself, and then applies everything between two frames.
- For the first five seconds, missing chunks of the ship don't stop anyone from moving.

## Standing on ships

Minecraft only knows upright boxes, but ships tilt. So `EntityMixin` first lets the core shorten each movement at the
ship's blocks (`ShipCollision`), and then Minecraft does the same at its own. The entity remembers which ship it landed
on (`ShipRider`), and `ShipDragger` moves and turns it with that ship after every tick. A player is carried by their own
game, not by the server, because the server takes a player's position from there.

Everyone's ships are at a slightly different place at the same moment, because of the network. So for others to look
steady on a moving ship, the server tells players where on the ship they stand (`ShipSpot`), and a player's own game tells
the server. While an entity has a spot, its normal position packets are ignored. VS2 does the same.

Mobs plan in the world's own block grid. `ShipPaths` lets each cell of it count as the ship block at its middle, if the
world has nothing there. The mixins for `WalkNodeProcessor`, `PathNavigate` and so on ask it. VS2 looks at a corner of the
cell and then at the blocks around it. In `MobTest`, 2 of 24 pigs found around a wall that way, and 7 of 24 with the middle.

While ship blocks near an entity are still being loaded, the entity doesn't move at all, or it would fall through.

## Using ship blocks

`WorldMixin` makes every search along a line find ships too. The result has the block's position in the shipyard, so
opening, breaking and placing work like on any other block. The rest is about distance, because the shipyard is far away:

- `EntityMixin` measures the distance to a ship block from where the block appears. This keeps chests open, for example.
- `NetHandlerPlayServerMixin` does the same for digging, and skips the server's movement checks near ships.
- `EntityRendererMixin` turns the point the player aims at into a point on the block itself.

Blocks turn towards the player who places them, so `ItemStackMixin` puts the player into the shipyard for that moment.

The rest of the game asks for the block at some place in the world. These places also look at the ships there, each
translated from the VS2 class for the same feature:

- `EntityLivingBaseMixin`: ladders and slippery ice.
- `EntityMixin`: the block under the feet (step sounds, slime blocks), pressure plates and cobwebs, eyes under water.
- `WorldMixin`: swimming, burning, where rain stops. Also the other way around: ship blocks such as hoppers and pressure
  plates search for entities in the shipyard, so the search moves to where the ship is.
- `EntityPlayerMixin`, `PlayerListMixin`: beds. `EntityCreatureMixin`, `RenderLivingMixin`: leashes.
- `ExplosionMixin`: runs the explosion again among each ship's blocks, without hurting anyone twice, and pushes the ship.
- `BlockFireMixin`: fire spreads between ships and what is around them, and water there puts it out.
- `BlockStaticLiquidMixin`: lava sets fire to ships, and the other way around.
- `BlockDynamicLiquidMixin`, `BlockVineMixin`: liquids and vines stay inside the box around the ship's blocks. Otherwise
  they would make the ship endlessly bigger.
- `ShipWeather`, called by `WorldServerMixin`, `WorldMixin`, `MeltingBlocksMixin` and `EntityLightningBoltMixin`: snow, ice
  and lightning. Ship chunks get weather like all others, but climate, lamps and roofs count where the ship is.
- `WorldEntitySpawnerMixin`: mobs appear on ships. The game only looks around players, so this adds the ships' chunks.
- `EntityMixin` (`setPortal`): nether portals on ships. The game works out which part of the portal someone stands in, and got millions.
- `ShipVillages`, `VillageCollectionMixin`, `VillageMixin`, `VillageSiegeMixin`: villages on ships. Their doors stay among the ship's
  blocks, and everyone who asks where the village is hears where the ship is. A ship never shares a village with the ground.
- `EntityPlayerMPMixin`, `EntityLivingMixin`: players and mobs that are saved on a ship come back on it, also if it moved.
- `PlayerChunkMapEntryMixin`: plants grow on ships.
- `NetHandlerLoginServerMixin`: waits until the last packet of the login is sent. Otherwise the connection could already be in the playing state,
  and the player was sent away with "Can't serialize unregistered packet".
- `CommandTPMixin`, `CommandTeleportMixin`: mobs that are sent to a block of a ship arrive where it appears.
- `ShipyardEntities` decides what lives in the shipyard: minecarts, armor stands, end crystals, item frames, paintings, leash
  knots and seats. `EntityTrackerEntryMixin`, `client.ShipAim` and `ShipRenderer` send them to players, let players aim at them,
  and draw them. `WorldMixin` lets searches in the world find them, and `EntityMixin` moves a minecart that runs off the
  ship into the world.
- `EntityArrowMixin`: an arrow that hits a ship moves to the shipyard, and back when its block is gone. With
  `EntityThrowableMixin`, `ProjectileHelperMixin` and `EntityLlamaSpitMixin`, shots hit what lives on ships.
- `EntityFishHookMixin`: fishing hooks catch what lives on ships. VS2 puts hooks in the shipyard too. Here they stay in the
  world and the ship carries them, because this version of the game draws the line from the hook straight to the player.
- `ShipMachines`, `TileEntityPistonMixin`, `TileEntityShulkerBoxMixin`: pistons and shulker boxes push who stands on the ship.
  VS2 has nothing for this, and its pistons don't push anyone. But in 1.12.2 a shulker box pushes by the distance between its
  place and the entity's, which is millions of blocks, and the game froze. When a player's game stutters, `WorldClientMixin`
  plays the rest of a piston's push before the moved block arrives, or the block would appear around the player.
- `EntityAIFollowOwnerMixin`, `EntityAIFollowOwnerPlaceMixin`: pets come to an owner on a ship, and land on the deck instead of in it.
  In newer versions of the game, VS2's path code already covers this.
- `EntityAIMoveToBlockMixin`, `EntityAIEatGrassMixin`, `EntityLookHelperMixin`: villagers harvest fields on ships, cats sit on chests
  and sheep eat grass there. VS2 lets mobs reach such blocks, but they only look for them in the world.
- `EntityLivingBaseMixin` (`attemptTeleport`): endermen and chorus fruit find decks, and never end up inside a hull.
- `ShadeOnShipsMixin`, `EntityAIFleeSunMixin`: zombies and skeletons don't burn under a ship's roof, and skeletons look for shade there. `EntityBoatMixin`: boats don't glide over the deck.
- `EntityAIDoorInteractMixin`: villagers open doors on ships and zombies break them. `BlockCauldronMixin`: cauldrons put out fire.
- `SealedAir`, used by `EntityMixin`, `client.ActiveRenderInfoMixin` and `client.BlockLiquidMixin`: closed rooms stay dry if the
  settings say so. The core searches for these rooms, but with its `enableWorldConnectivity` off it ignores single block
  changes, also on ships. `ChangedSections` therefore forces it to look at the changed sections again, once per tick.
- `WorldBorderMixin`: a world border doesn't keep anyone from using ship blocks.

When you add something here, look for it in VS2's `mixin/feature` folder first.

## What ship blocks do by themselves

A furnace crackles, a chest drops its content, and dynamite falls out of a dispenser, all at the block's position in the
shipyard. Rather than change every block, these are moved at the few places that all of them go through:

- `WorldMixin` moves entities when they are added to the world. What lives on the ship stays, see `ShipyardEntities`.
- `SoundManagerMixin` answers where a sound comes from, every tick, so it moves with the ship.
- `RenderGlobalMixin` and `ParticleManagerMixin` move particles, and `ParticleMixin` lets them land on ships.
- `WorldClientMixin` picks random ship blocks near the player to animate, like the game does around the player.
- `PlayerListMixin`, `WorldServerMixin` and `ServerWorldEventHandlerMixin` make the server send all this to players near
  the ship.

## Settings

`VS2Config` has the settings of VS2 that this port has a use for. `CoreManager` copies those of the core into its static
`VSCoreConfig.SERVER`, because the core reads them from there and not from the hooks it is given.

## Steering

This is split like in the originals. The VS2 port has the seat and passes on which keys are pressed. What those keys do is
up to an addon, which asks `ShipApi.driverOf`. In the Eureka port that is `EurekaControl`, a translation of Eureka's
`EurekaShipControl` and `Stabilize`. Its settings are in `EurekaConfig`, with the original names and defaults. Please keep it that way: when something feels
wrong, compare it with Eureka first.

Keys are handled on the network thread and read on the physics thread, like in VS2. 1.12.2 lets no messages through while the
server works on a long task, so several can arrive at once. `ShipDriver.cruises` therefore counts how often the cruise key
went down, or a short tap would get lost.

- The core calls `ShipApi.onPhysicsTick` listeners on the physics thread 60 times a second. That thread may only push
  `PhysShip`s, and must not touch the world, so everything it needs is in `volatile` fields.
- VS2 keeps the seat in the shipyard. Here it is where the ship appears, because Minecraft 1.12 only shows players the
  entities near them. The seat moves right after the ships did, on both sides.
- The Eureka port should only use `ShipApi` (its test is an exception). If it needs more, other addons will too, so add it there.

## Block weights

The numbers are those of VS2's `vs_mass` data. `tools/block_weights.py` looks up every block of 1.12.2 there, by the name it has
since 1.13, and writes `assets/vs2port/block_weights.json`. As in VS2, slabs, fences and so on have a weight of their own, a
block without one weighs 1000 kg, and leaves can't be bumped into. Fences and other blocks that change shape with their neighbors use
their unconnected shape for now.

To change weights, put files into `config/vs2port/vs_mass`. They look like VS2's, except that a block can have a state:

```json
[
  {"block": "minecraft:stone[variant=granite]", "mass": 2600, "friction": 0.6},
  {"tag": "minecraft:planks", "mass": 400}
]
```

They come before what addons set with `ShipApi.setBlockWeight`, and that comes before our own file. Tags only work for blocks that
have no entry by name. See `BlockWeights.tagsOf` for the ones it knows. Ships are weighed again when the world is opened the next time.

## Testing in game

Start the client with `-Dvs2port.autotest=true`. It opens a flat world, drops a stone block and a small raft with a full
chest, digs the ground away, closes and reopens the world, then checks
that the client sees both ships in the right place with a changed block. It saves a picture as
`screenshots/vs2-ships.png`. Then it plays on the raft: it stands, rides, sneaks, opens the chest, breaks a block and
places one, also on the turned raft, and then turns it back into blocks with the command. With the Eureka port installed, it also takes the helm of a
ship with balloons and of a raft on water, and steers both with the real keys. Then it builds a ship with every part and
uses each: menus, engine, anchor, redstone, recipes, a pig that walks on deck, and so on. It quits with exit code 0 if everything was right.
For two players, start one game with `-Dvs2port.autotest.host=25599` as well, and a second one, in another folder and with
another name, with `-Dvs2port.autotest.join=25599`. Both must pass. See `TwoPlayersTest`.
For a dedicated server, start that with `-Dvs2port.autotest.server=true` and `online-mode=false`. Both games then join its
port, one of them with `-Dvs2port.autotest.lead=true`. `-Dvs2port.autotest.lag=150` makes a game stutter.

Some of Minecraft's methods only exist in the client, for example `new AxisAlignedBB(Vec3d, Vec3d)`. They compile, work in
singleplayer and crash a dedicated server. Look for `@SideOnly(Side.CLIENT)` before you use or change a method outside the
`client` packages.

Add `-Dvs2port.autotest.only=2` to run only the third of the Eureka port's tests. For the assembling test, which is `3`,
`-Dvs2port.assembletest=0-3` picks some of its seven situations.

## Making a release

The version comes from the git tag. Tag the commit (such as `0.1.0-alpha`), run `gradlew build`, test both jars in a normal
player install, then push the tag and attach those same jars, one per mod, to a GitHub release. Attach only the jars without `-mcp`,
`-sources` or `-javadoc` in its name, and never the vs-core jars.
