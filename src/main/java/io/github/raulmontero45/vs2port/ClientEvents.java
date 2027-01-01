package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.client.ShipControls;
import io.github.raulmontero45.vs2port.client.ShipBlockListener;
import io.github.raulmontero45.vs2port.client.ShipClient;
import io.github.raulmontero45.vs2port.client.ShipInfo;
import io.github.raulmontero45.vs2port.client.ShipOutlines;
import io.github.raulmontero45.vs2port.client.ShipRenderer;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import org.valkyrienskies.core.api.world.ShipWorld;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.VsiCoreClient;
import org.valkyrienskies.core.internal.hooks.VsiPlayState;

/** Client only. */
public final class ClientEvents implements GameHooks.Client {

    static void register(VsiCore core) {
        ShipClient.init((VsiCoreClient) core);
        ShipControls.register();
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        MinecraftForge.EVENT_BUS.register(new ShipInfo());
        MinecraftForge.EVENT_BUS.register(new ShipOutlines());
        if (Boolean.getBoolean("vs2port.autotest")) AutoTest.register();
    }

    @Override public VsiPlayState playState() { return ShipClient.playState(); }
    @Override public ShipWorld ships() { return ShipClient.ships(); }

    @SubscribeEvent
    public void onConnect(FMLNetworkEvent.ClientConnectedToServerEvent event) { ShipClient.connected(); }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) { ShipClient.disconnected(); }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        // Ships freeze while a single-player game is paused
        ShipServer ships = CoreManager.ships();
        if (ships != null) ships.setPaused(Minecraft.getMinecraft().isGamePaused());
        ShipClient.tick();
    }

    @SubscribeEvent
    public void onFrame(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) ShipClient.beforeFrame(event.renderTickTime);
    }

    @SubscribeEvent
    public void onOutline(DrawBlockHighlightEvent event) {
        RayTraceResult aim = event.getTarget();
        if (event.getSubID() == 0 && aim != null && aim.typeOfHit == RayTraceResult.Type.BLOCK
            && ShipRenderer.INSTANCE.drawOutline(event.getPlayer(), aim.getBlockPos(), event.getPartialTicks())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.getWorld().isRemote) event.getWorld().addEventListener(new ShipBlockListener());
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) return;
        ShipRenderer.INSTANCE.clear();
        ShipClient.worldLeft();
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        if (event.getWorld().isRemote && CoreManager.isShipyard(event.getChunk().x, event.getChunk().z)) {
            ShipRenderer.INSTANCE.chunkLoaded(event.getChunk().x, event.getChunk().z);
        }
    }

    @SubscribeEvent
    public void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getWorld().isRemote) ShipRenderer.INSTANCE.chunkUnloaded(event.getChunk().x, event.getChunk().z);
    }
}
