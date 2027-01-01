package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.DragController;
import org.joml.Vector3dc;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.api.ShipPhysics;
import io.github.raulmontero45.vs2port.api.WingBlock;
import io.github.raulmontero45.vs2port.api.ShipDriver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.LevelYRange;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.world.VsiPipeline;
import org.valkyrienskies.core.internal.world.VsiPlayer;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;
import org.valkyrienskies.core.internal.world.VsiShipWorld;
import org.valkyrienskies.core.internal.world.chunks.VsiChunkUnwatchTask;
import org.valkyrienskies.core.internal.world.chunks.VsiChunkWatchTask;
import org.valkyrienskies.core.internal.world.chunks.VsiChunkWatchTasks;
import org.valkyrienskies.core.internal.world.chunks.VsiTerrainUpdate;

/** The ships of the running game, single-player or server. Exists from when the overworld loads until the game stops. */
public final class ShipServer {

    public static final LevelYRange Y_RANGE = new LevelYRange(0, 255);

    public static void addDimension(VsiShipWorld ships, World world) {
        double[] parameters = dimensionParameters(world.provider.getDimension());
        ships.addDimension(dimensionId(world), Y_RANGE, new Vector3d(parameters[2], parameters[3], parameters[4]), parameters[1], parameters[0]);
    }

    /** The end of the air, the sea level and the gravity. VS2 reads these from vs_dimension_parameters in data packs. */
    public static double[] dimensionParameters(int dimension) {
        for (String line : VS2Config.dimensionParameters) {
            String[] parts = line.split(",");
            try {
                if (Integer.parseInt(parts[0].trim()) != dimension) continue;
                double[] found = new double[5];
                for (int i = 0; i < 5; i++) found[i] = Double.parseDouble(parts[i + 1].trim());
                return found;
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                VS2Port.LOGGER.error("Can't read \"{}\" in dimensionParameters. It needs six numbers", line);
            }
        }
        return new double[] {962, 63, 0, -10, 0};
    }

    private final VsiCore core;
    private final BlockPhysics blocks;
    private final MinecraftServer server;
    private final VsiPipeline pipeline;
    private final VsiServerShipWorld ships;
    private final Map<Long, ShipDriver> drivers = new ConcurrentHashMap<>();
    private final Map<String, WorldTerrain> worlds = new HashMap<>();
    private final Set<String> dimensions = new HashSet<>();
    private final NewShips newShips = new NewShips();
    private final ShipSplitter splitter;
    private final MoveSaver saver = new MoveSaver();
    private ShipCheck check;
    /** Ships whose closed rooms may have changed, and how many ticks to wait until the core knows them. */
    private final Map<Long, Integer> airChanged = new HashMap<>();
    private final Map<UUID, ShipPlayer> players = new ConcurrentHashMap<>();

    public ShipServer(VsiCore core, BlockPhysics blocks, WorldServer overworld) {
        this.core = core;
        this.blocks = blocks;
        server = overworld.getMinecraftServer();
        pipeline = ShipSave.load(core, overworld);
        // On a client the core starts paused, so that ships can freeze when the player pauses the game
        pipeline.setArePhysicsRunning(true);
        ships = pipeline.getShipWorld();
        splitter = new ShipSplitter(ships);
        check = new ShipCheck(ships);
        if (pipeline.isUsingDummyPhysics()) VS2Port.LOGGER.error("The physics engine did not load, so ships won't move");
    }

    /** Weighs all blocks of a ship again, in case their weights have changed. False if it isn't loaded. */
    public static boolean remass(WorldServer world, ServerShip ship) { return ShipCheck.weighAgain(CoreManager.ships().ships, world, ship); }

    /** For tests. Otherwise this only happens when a world is opened. */
    public void checkShipsAgain() {
        incomplete.clear();
        check = new ShipCheck(ships);
    }

    /** Ships that miss blocks, because a file could not be read. */
    final Set<Long> incomplete = new HashSet<>();

    public MoveSaver saver() { return saver; }

    public static String dimensionId(World world) { return "minecraft:dimension:" + world.provider.getDimension(); }

    /** Who steers, by ship. */
    public Map<Long, ShipDriver> getDrivers() { return drivers; }

    void delete(ServerShip ship) {
        core.deleteShips(ships, List.of(ship));
        drivers.remove(ship.getId());
        splitter.forget(ship.getId());
    }

    public VsiServerShipWorld getShips() { return ships; }
    public MinecraftServer getServer() { return server; }
    public VsiPipeline getPipeline() { return pipeline; }
    public ShipSplitter getSplitter() { return splitter; }

    /** What slows a ship down and lifts it. VS2's DragInfoReporter. */
    public record Forces(Vector3dc drag, Vector3dc lift) { }

    private final Map<Long, Forces> forces = new ConcurrentHashMap<>();

    public Map<Long, Forces> forces() { return forces; }

    /** May be called from any thread. */
    public void setPaused(boolean paused) {
        if (pipeline.getArePhysicsRunning() == paused) pipeline.setArePhysicsRunning(!paused);
    }

    public void worldLoaded(WorldServer world) {
        String id = dimensionId(world);
        if (dimensions.add(id)) addDimension(ships, world);
        worlds.put(id, new WorldTerrain(core, blocks, world));
    }

    /** The core keeps the dimension, because removing it there could lose its ships. */
    public void worldUnloaded(WorldServer world) {
        WorldTerrain terrain = worlds.get(dimensionId(world));
        if (terrain != null && terrain.world == world) worlds.remove(dimensionId(world));
    }

    public void chunkLoaded(World world, int x, int z) {
        WorldTerrain terrain = worlds.get(dimensionId(world));
        if (terrain != null && terrain.world == world) terrain.chunkLoaded(x, z);
    }

    public void chunkUnloaded(World world, int x, int z) {
        WorldTerrain terrain = worlds.get(dimensionId(world));
        if (terrain != null && terrain.world == world) terrain.chunkUnloaded(x, z);
    }

    public void blockChanged(World world, BlockPos pos, IBlockState before, IBlockState after) {
        if (!server.isCallingFromMinecraftThread()) {
            BlockPos fixed = pos.toImmutable();
            server.addScheduledTask(() -> blockChanged(world, fixed, before, after));
            return;
        }
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        WorldTerrain terrain = worlds.get(dimensionId(world));
        // Some mods make pretend worlds with the number of a real one
        if (!(world instanceof WorldServer) || terrain != null && terrain.world != world) return;
        // The core must hear about every ship block, because it adds up the ship's weight from these changes.
        // Ground chunks it doesn't know yet will be sent whole later.
        if (!core.isChunkInShipyard(chunkX, chunkZ) && (terrain == null || !terrain.knows(chunkX, chunkZ))) return;
        ShipApi.blockChanged(world, pos, before, after);
        if (terrain != null && (before.getBlock() instanceof WingBlock || after.getBlock() instanceof WingBlock)) terrain.wings.add(pos.toImmutable());
        BlockPhysics.Info old = blocks.get(before);
        BlockPhysics.Info now = blocks.get(after);
        if (old.type == now.type && old.mass == now.mass) return;
        if (newShips.isLanding((WorldServer) world, pos)) return;
        ships.onSetBlock(pos.getX(), pos.getY(), pos.getZ(), dimensionId(world), old.type, now.type, old.mass, now.mass);
        if (VS2Config.enableConnectivity && old.type != now.type && terrain != null && core.isChunkInShipyard(chunkX, chunkZ)) {
            terrain.changed.add(pos);
            Ship ship = Ships.owning(world, pos);
            if (ship == null) return;
            splitter.queue(ship.getId());
            if (VS2Config.enablePocketBuoyancy) airChanged.put(ship.getId(), 2);
        }
    }

    /** May be called from any thread. Respawning gives a player a new entity, and then also a new wrapper. */
    public ShipPlayer wrap(EntityPlayerMP player) {
        return players.compute(player.getUniqueID(), (id, known) -> known != null && known.player == player ? known : new ShipPlayer(player));
    }

    /** The core knows players by their id, so it doesn't notice that the old entity still gets the ships' chunks and the new one doesn't. */
    private void respawned(EntityPlayerMP before, EntityPlayerMP now) {
        for (WorldTerrain terrain : worlds.values()) terrain.replace(before, now);
    }

    public void playerLeft(EntityPlayerMP player) {
        ships.onDisconnect(wrap(player));
        players.remove(player.getUniqueID());
        for (WorldTerrain terrain : worlds.values()) terrain.hideFrom(player);
    }

    public void tickStart() {
        Set<VsiPlayer> online = new HashSet<>();
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            ShipPlayer known = players.get(player.getUniqueID());
            online.add(wrap(player));
            if (known != null && known.player != player) respawned(known.player, player);
        }
        ships.setPlayers(online);
        pipeline.preTickGame();
    }

    public void tickEnd() {
        VsiChunkWatchTasks tasks = ships.getChunkWatchTasks();
        List<VsiChunkWatchTask> watched = new ArrayList<>();
        List<VsiChunkUnwatchTask> unwatched = new ArrayList<>();
        for (VsiChunkWatchTask task : tasks.getWatchTasks()) {
            WorldTerrain terrain = worlds.get(task.getDimensionId());
            // An unloaded dimension keeps its tasks until it is back
            if (terrain == null) continue;
            terrain.want(task.getChunkX(), task.getChunkZ());
            watched.add(task);
        }
        for (VsiChunkUnwatchTask task : tasks.getUnwatchTasks()) {
            WorldTerrain terrain = worlds.get(task.getDimensionId());
            if (terrain != null) {
                for (VsiPlayer player : task.getPlayersNeedUnwatching()) {
                    terrain.hide(task.getChunkX(), task.getChunkZ(), ((ShipPlayer) player).player);
                }
                if (task.getShouldUnload()) terrain.unwant(task.getChunkX(), task.getChunkZ());
            }
            unwatched.add(task);
        }
        for (Map.Entry<String, WorldTerrain> entry : worlds.entrySet()) {
            List<VsiTerrainUpdate> updates = entry.getValue().collectUpdates();
            if (!updates.isEmpty()) ships.addTerrainUpdates(entry.getKey(), updates);
        }
        for (WorldTerrain terrain : worlds.values()) terrain.changed.send(core, blocks, terrain.world, ships);
        // Only now, because collecting the updates has loaded the chunks
        for (VsiChunkWatchTask task : watched) {
            for (VsiPlayer player : task.getPlayersNeedWatching()) {
                worlds.get(task.getDimensionId()).show(task.getChunkX(), task.getChunkZ(), ((ShipPlayer) player).player);
            }
        }
        ships.setExecutedChunkWatchTasks(watched, unwatched);
        for (WorldTerrain terrain : worlds.values()) {
            if (VS2Config.enableConnectivity && VS2Config.enablePocketBuoyancy) for (ChunkPos chunk : terrain.shipChunks) {
                Ship ship = Ships.owning(terrain.world, new BlockPos(chunk.x << 4, 0, chunk.z << 4));
                if (ship != null) airChanged.put(ship.getId(), 2);
            }
            terrain.shipChunks.clear();
        }
        airChanged.replaceAll((id, ticks) -> ticks - 1);
        airChanged.entrySet().removeIf(entry -> {
            if (entry.getValue() > 0) return false;
            ServerShip ship = ships.getLoadedShips().getById(entry.getKey());
            if (ship != null) AirPockets.update(ships, ship);
            return true;
        });
        if (ShipSplitter.isOn()) splitter.tick(worlds);
        PhysicsTiles.update();
        forces.keySet().removeIf(id -> ships.getLoadedShips().getById(id) == null);
        for (LoadedServerShip ship : ships.getLoadedShips()) {
            DragController drag = ship.getDragController();
            if (drag != null) forces.put(ship.getId(), new Forces(new Vector3d(drag.getDragForce()), new Vector3d(drag.getLiftForce())));
        }
        for (WorldTerrain terrain : worlds.values()) terrain.updateWings(ships);
        pipeline.postTickGame();
        newShips.tick(server.getTickCounter());
        check.tick(this, worlds);
        saver.tick();
        for (WorldTerrain terrain : worlds.values()) ShipDragger.carryAll(terrain.world);
    }

    NewShips newShips() { return newShips; }

    /** Before the last save. */
    public void stopping() {
        newShips.finish();
        saver.tick();
    }

    public void stop() {
        NewShips.forget();
        ShipExplosions.forget();
        AirPockets.forget();
        PhysicsTiles.forget();
        ShipPhysics.forget();
        pipeline.setDeleteResources(true);
        pipeline.setArePhysicsRunning(true);
    }
}
