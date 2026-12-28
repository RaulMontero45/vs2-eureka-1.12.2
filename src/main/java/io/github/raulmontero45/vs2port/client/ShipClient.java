package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.ship.ShipDragger;
import java.net.SocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.internal.VsiCoreClient;
import org.valkyrienskies.core.internal.hooks.VsiPlayState;
import org.valkyrienskies.core.internal.world.VsiClientShipWorld;

/** The ships as this player's game knows them, from joining a server until leaving it. */
public final class ShipClient {

    private static VsiCoreClient core;
    private static volatile VsiClientShipWorld ships;

    private ShipClient() { }

    public static void init(VsiCoreClient vsCore) { core = vsCore; }

    /** Without a connection this is a stand-in with no ships in it. */
    public static VsiClientShipWorld ships() {
        VsiClientShipWorld current = ships;
        return current != null ? current : core.getDummyShipWorldClient();
    }

    public static Iterable<ClientShip> loadedShips() { return ships().getLoadedShips(); }

    /** Called on the network thread, before the server's first packets. */
    public static void connected() {
        // VS2 also keeps its UDP connection turned off
        core.setClientUsesUDP(false);
        ships = core.newShipWorldClient();
    }

    public static void disconnected() {
        VsiClientShipWorld old = ships;
        ships = null;
        if (old == null) return;
        Minecraft.getMinecraft().addScheduledTask(() -> {
            old.destroyWorld();
            core.getHooks().afterDisconnect();
        });
    }

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient connection = mc.getConnection();
        VsiClientShipWorld current = ships;
        if (current == null || connection == null || mc.world == null || mc.isGamePaused()) return;
        ShipControls.tick(mc);
        SocketAddress server = connection.getNetworkManager().getRemoteAddress();
        current.tickNetworking(server);
        current.postTick();
        ShipDragger.carryAll(mc.world);
    }

    /** Moves the ships smoothly between two ticks. Called before each frame. */
    public static void beforeFrame(float partialTicks) {
        VsiClientShipWorld current = ships;
        if (current != null && Minecraft.getMinecraft().world != null) current.updateRenderTransforms(partialTicks);
    }

    public static VsiPlayState playState() {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient connection = mc.getConnection();
        if (connection == null || !connection.getNetworkManager().isChannelOpen()) return VsiPlayState.CLIENT_TITLESCREEN;
        return mc.getIntegratedServer() != null ? VsiPlayState.CLIENT_SINGLEPLAYER : VsiPlayState.CLIENT_MULTIPLAYER;
    }
}
