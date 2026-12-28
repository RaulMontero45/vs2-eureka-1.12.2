package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.ship.ShipServer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Client only. */
public final class ClientEvents {

    static void register() {
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        if (Boolean.getBoolean("vs2port.autotest")) AutoTest.register();
    }

    /** Ships freeze while a single-player game is paused. */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        ShipServer ships = CoreManager.ships();
        if (ships != null) ships.setPaused(Minecraft.getMinecraft().isGamePaused());
    }
}
