package io.github.raulmontero45.vs2port;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Client only, with -Dvs2port.autotest=true: opens a flat world, runs the drop test on its server, then quits. */
public final class AutoTest {

    private boolean opened;
    private boolean started;
    private volatile Boolean result;

    static void register() {
        MinecraftForge.EVENT_BUS.register(new AutoTest());
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END) return;
        if (!opened && mc.currentScreen instanceof GuiMainMenu) {
            opened = true;
            // The test window is usually in the background, and that must not pause the server
            mc.gameSettings.pauseOnLostFocus = false;
            WorldSettings settings = new WorldSettings(0, GameType.CREATIVE, false, false, WorldType.FLAT);
            mc.launchIntegratedServer("vs2port-autotest", "vs2port-autotest", settings.enableCommands());
        } else if (!started && mc.player != null && mc.getIntegratedServer() != null) {
            started = true;
            mc.getIntegratedServer().addScheduledTask(() -> {
                CoreManager.startDropTest(line -> { }, passed -> result = passed);
            });
        } else if (result != null) {
            VS2Port.LOGGER.info("[autotest] {}", result ? "PASSED" : "FAILED");
            FMLCommonHandler.instance().exitJava(result ? 0 : 1, false);
        }
    }
}
