package io.github.raulmontero45.vs2port;

import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import io.github.raulmontero45.vs2port.ship.BlockPhysics;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.valkyrienskies.core.impl.api_impl.config.ConfigPhysicsBackendType;
import io.github.raulmontero45.vs2port.block.DebugBlocks;
import org.valkyrienskies.core.impl.config.PhysicsConfig;
import org.valkyrienskies.core.impl.config.VSCoreConfig;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.VsiCoreFactory;

/** Owns the one vs-core instance and passes the game's events on to the {@link ShipServer}. */
public final class CoreManager {

    private static VsiCore core;
    private static BlockPhysics blocks;
    private static Path customWeights;
    private static volatile ShipServer ships;

    private CoreManager() { }

    static void start(boolean client, Path configDir) {
        customWeights = configDir.resolve("vs_mass");
        VSCoreConfig.Server settings = VSCoreConfig.SERVER;
        settings.getSp().setEnableConnectivity(VS2Config.enableConnectivity);
        settings.getSp().setEnableBlockEdgeConnectivity(VS2Config.enableBlockEdgeConnectivity);
        settings.getSp().setEnableBlockCornerConnectivity(VS2Config.enableBlockCornerConnectivity);
        settings.getSp().setEnableSplitting(VS2Config.enableSplitting);
        settings.getPhysics().setLodDetail(VS2Config.lodDetail);
        try {
            settings.getPhysics().setPhysicsBackend(ConfigPhysicsBackendType.valueOf(VS2Config.physicsBackend));
        } catch (IllegalArgumentException e) {
            VS2Port.LOGGER.error("There is no physicsBackend called {}, so {} is used", VS2Config.physicsBackend, settings.getPhysics().getPhysicsBackend());
        }
        VS2Config.Physics more = VS2Config.physics;
        PhysicsConfig physics = settings.getPhysics();
        physics.setPhysicsSubSteps(more.physicsSubSteps);
        physics.setKrunchIterations(more.krunchIterations);
        physics.setPositionIterations(more.positionIterations);
        physics.setVelocityIterations(more.velocityIterations);
        physics.setMaxDePenetrationSpeed(more.maxDePenetrationSpeed);
        physics.setPhysicsSpeed(more.physicsSpeed);
        physics.setShipLoadFreezeSeconds(more.shipLoadFreezeSeconds);
        // The core has already counted the processors itself
        if (more.physicsThreads >= 0) physics.setPhysicsThreads(more.physicsThreads);
        VSCoreConfig.Server.PhysicsThreadSettings threads = settings.getPt();
        threads.setSynchronizePhysics(more.synchronizePhysics);
        threads.setPhysicsTicksPerGameTick(more.physicsTicksPerGameTick);
        if (more.terrainBakingThreads >= 0) threads.setTerrainBakingThreads(more.terrainBakingThreads);
        threads.setTerrainBakingThreadPriority(more.terrainBakingThreadPriority);
        threads.setTerrainDeletionThreads(more.terrainDeletionThreads);
        threads.setTerrainDeletionThreadPriority(more.terrainDeletionThreadPriority);
        settings.getDs().setEnableDrag(VS2Config.enableDrag);
        settings.getDs().setEnableLift(VS2Config.enableLift);
        settings.getDs().setDragCoefficient(VS2Config.dragCoefficient);
        settings.getDs().setDragMultiplier(VS2Config.dragMultiplier);
        settings.getDs().setLiftMultiplier(VS2Config.liftMultiplier);
        settings.getDs().setBiasFactor(VS2Config.biasFactor);
        settings.setShipLoadDistance(VS2Config.shipLoadDistance);
        settings.setShipUnloadDistance(VS2Config.shipUnloadDistance);
        GameHooks hooks = new GameHooks(client ? new ClientEvents() : null, configDir);
        VsiCoreFactory factory = VsiCoreFactory.getInstance();
        core = client ? factory.newVsCoreClient(hooks) : factory.newVsCoreServer(hooks);
        MinecraftForge.EVENT_BUS.register(new CoreManager());
        VS2Port.LOGGER.info("vs-core started ({})", core.getClass().getName());
        Network.register();
        ShipItems.register();
        DebugBlocks.register();
        if (client) ClientEvents.register(core);
    }

    public static VsiCore core() { return core; }

    /** The first call must not come before all blocks exist. */
    public static synchronized BlockPhysics blocks() {
        if (blocks == null) {
            blocks = new BlockPhysics(core, customWeights);
            VS2Port.LOGGER.info("Told vs-core about {} block states", blocks.size());
        }
        return blocks;
    }

    /** Null when no world is open. */
    public static ShipServer ships() { return ships; }

    /** True for the far-away chunks where the blocks of ships are kept. */
    public static boolean isShipyard(int chunkX, int chunkZ) {
        return core != null && core.isChunkInShipyard(chunkX, chunkZ);
    }

    public static void blockChanged(World world, BlockPos pos, IBlockState before, IBlockState after) {
        ShipServer current = ships;
        if (current != null) current.blockChanged(world, pos, before, after);
    }

    static void receiveFromClient(ByteBuf data, EntityPlayerMP player) {
        ShipServer current = ships;
        if (current != null) core.getHooks().onReceiveServer(data, current.wrap(player));
    }

    static void shipsStopping() {
        if (ships != null) ships.stopping();
    }

    static void stopShips() {
        if (ships != null) ships.stop();
        ships = null;
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        // Some mods make pretend worlds, which are no WorldServer
        if (!(event.getWorld() instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.getWorld();
        if (ships == null) {
            if (world.provider.getDimension() != 0) return;
            ships = new ShipServer(core, blocks(), world);
        }
        ships.worldLoaded(world);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (ships != null && event.getWorld() instanceof WorldServer) ships.worldUnloaded((WorldServer) event.getWorld());
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (ships != null && !event.getWorld().isRemote) ships.chunkLoaded(event.getWorld(), event.getChunk().x, event.getChunk().z);
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (ships != null && !event.getWorld().isRemote) ships.chunkUnloaded(event.getWorld(), event.getChunk().x, event.getChunk().z);
    }

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (ships == null) return;
        core.getHooks().afterClientJoinServer(ships.wrap((EntityPlayerMP) event.player));
        if (ships.getPipeline().isUsingDummyPhysics()) event.player.sendMessage(new TextComponentString("[VS2] Ships don't move, because the physics engine did not load on this "
            + "computer. It needs 64-bit Windows, Linux or macOS. See the log for the reason.").setStyle(new Style().setColor(TextFormatting.RED).setBold(true)));
    }

    @SubscribeEvent
    public void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (ships != null) ships.playerLeft((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (ships == null) return;
        if (event.phase == TickEvent.Phase.START) ships.tickStart();
        else ships.tickEnd();
    }
}
