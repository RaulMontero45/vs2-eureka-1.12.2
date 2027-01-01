# Making an addon

Addons mostly use one class, [`ShipApi`](../src/main/java/io/github/raulmontero45/vs2port/api/ShipApi.java). Each method there
says what it does and on which side it works. It is still early, so it may change between versions. The
[Eureka port](../eureka) is a complete addon to learn from.

## Setting up

Start from [CleanroomModTemplate](https://github.com/CleanroomMC/CleanroomModTemplate) and put the VS2 port's jar from the
[Releases page](https://github.com/RaulMontero45/vs2-eureka-1.12.2/releases) into `libs`. You need
version `0.7.0-alpha` or later. Then add this to `build.gradle`:

```groovy
repositories {
    maven { url = 'https://maven.valkyrienskies.org' }
    maven { url = 'https://jitpack.io'; content { includeGroup 'com.github.Rubydesic' } }
}

dependencies {
    compileOnly fileTree('libs')
    compileOnly 'org.jetbrains.kotlin:kotlin-stdlib:2.1.0'
    compileOnly 'org.valkyrienskies.core:api:1.1.0+2d6eb6ff55'
}
```

`compileOnly` matters: don't put the VS2 port or vs-core into your own jar. Players install them.

## An example

A stick that makes a ship out of the block you use it on, and turns a ship back into blocks. Every ship also gets a
constant push upwards that carries half its weight.

```java
@Mod(modid = "shipstick", name = "Ship Stick", version = "1.0", dependencies = "required-after:vs2port")
public class ShipStick {

    private final Set<Long> ships = ConcurrentHashMap.newKeySet();

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        ShipApi.core().getShipLoadEvent().on((loaded, listener) -> ships.add(loaded.getShip().getId()));
        // On the physics thread, so only push ships here and leave the world alone
        ShipApi.onPhysicsTick(level -> {
            for (long id : ships) {
                PhysShip ship = level.getShipById(id);
                // Null if it is gone, or in another dimension
                if (ship != null) ship.applyInvariantForce(new Vector3d(0, ship.getMass() * 5, 0));
            }
        });
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        World world = event.getWorld();
        if (world.isRemote || event.getHand() != EnumHand.MAIN_HAND || event.getItemStack().getItem() != Items.STICK) return;
        Ship ship = ShipApi.shipAt(world, event.getPos());
        try {
            if (ship == null) ShipApi.makeShip(world, Collections.singleton(event.getPos()));
            else ShipApi.unmakeShip(world, ship);
        } catch (IllegalArgumentException e) {
            event.getEntityPlayer().sendMessage(new TextComponentString(e.getMessage()));
        }
    }
}
```

## Good to know

- **A ship's blocks are kept far away**, in the "shipyard", and only appear where the ship is. A click on a ship gives you
  the block's position in the shipyard. `ShipApi.toWorld` tells where that appears, and `ShipApi.toShip` does the reverse.
- **`onPhysicsTick` runs on another thread**, 60 times a second. Prepare what it needs on the game thread, for example in
  a `ConcurrentHashMap`.
- **Forces are in newtons and weights in kilograms.** Gravity is 10, so a ship of 1000 kg floats with 10000 N.
- **`ShipApi.driverOf` tells which keys the player at the helm holds.** Use `ShipApi.sit` to put them there. If the Eureka
  port is installed too, it also reacts to those keys, but only on ships with one of its helms.
- **`ShipApi.core()` is vs-core's own interface**, with events such as ships loading and colliding, and saving your own data
  with a ship. Those are the same as in the original VS2, but only the ship load event has been tested here.

- **What blocks make appears at the ship by itself**: sounds, particles, and entities such as dropped items. Make them at
  the block's own position in the shipyard, like in any other mod.
- **Some entities live on the ship**, among its blocks: minecarts, armor stands, end crystals, item frames, paintings, seats, and arrows
  that stick in it. Their position is in the shipyard, but whoever rides them is in the world. This happens to all entities
  with "seat" or "chair" in their name. For others, use `ShipApi.stayWithBlocks`.
- **Don't push a ship in the tick that made it.** The physics doesn't know it yet, so the push is lost. Wait a few ticks.

## More than ShipApi

All of these are in the same [`api` folder](../src/main/java/io/github/raulmontero45/vs2port/api). The debug blocks in the
[`block` folder](../src/main/java/io/github/raulmontero45/vs2port/block) use them and are short, so start there.

| Class | What it is for |
|---|---|
| `PhysicsTile` | A block entity that gets the physics tick by itself, like the thruster |
| `WingBlock` | A block that lifts the ship when it moves fast |
| `ShipPhysics` | Pushes ships from the game thread, and joins them with hinges and other joints. Joints are classes of vs-core's `internal` jar, so add `compileOnly 'org.valkyrienskies.core:internal:1.1.0+2d6eb6ff55'` |
| `PhysicsEntity` | An entity that gets the physics tick by itself |
| `BlockStateRegistry` | Gives your blocks a shape, friction or bounciness of their own in the physics, or makes them a liquid. Register it with `ShipApi.onRegisterBlockStates` before a world opens |
| `CopyableBlock` | A block that remembers places or ships, and learns the new ones when it becomes part of a ship or of the ground |
| `ShipLoadListener` | Hears once what blocks each ship of an opened world has, to check what you saved about it. Register it with `ShipApi.onShipLoaded` |
| `AssemblyListener` | Hears when blocks become a ship or ground again. Register it with `ShipApi.onAssembly` |
| `ShipDrawListener` | Hears when a ship is drawn, to draw more. Register it with `ShipApi.onDraw` |

A joint is not saved. Do it like the [hinge](../src/main/java/io/github/raulmontero45/vs2port/block/HingeTile.java), which
makes it again after loading.

## Addons of Eureka

[`EurekaApi`](../eureka/src/main/java/io/github/raulmontero45/eurekaport/EurekaApi.java) is translated from Eureka's own API. Your
blocks can give a ship engine power, steer it, ask for a height change, or change the redstone signal that floaters and
ballast see. For an engine of your own, extend `EngineTile`, return your `EngineStats` from `getStats`, and don't forget to
register your block entity. It can have tanks that pipes fill, such as water for a steam engine: return them from `getTanks`, and
its menu shows the first two. `canBurn` and `onBurnTick` let it need and use what is in them. All of this is tested with pretend addons, not with real ones.

Your own balloons, floaters, ballast, anchors and engines can extend `BalloonBlock`, `FloaterBlock`, `BallastBlock`, `AnchorBlock` and `EngineBlock`. Eureka counts
them like its own. An engine can change what it does for the ship in `EngineTile.applyPower`, and `EurekaApi.getShipControl` gives you what moves a ship.

An error in your listener is logged, at most once a minute, and doesn't stop the physics or the server.
