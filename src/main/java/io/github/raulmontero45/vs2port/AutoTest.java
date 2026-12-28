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

/** Client only, with -Dvs2port.autotest=true: runs the {@link ShipTest} in a new flat world, reopens it, then quits. */
public final class AutoTest {

    private static final int MAX_SECONDS = 180;
    private static final String WORLD = "vs2port-autotest";

    private int visit;
    private boolean inWorld;
    private volatile ShipTest test;
    private volatile Boolean result;

    static void register() {
        MinecraftForge.EVENT_BUS.register(new AutoTest());
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(MAX_SECONDS * 1000L);
            } catch (InterruptedException e) {
                return;
            }
            VS2Port.LOGGER.error("[autotest] FAILED: stuck, gave up after {} seconds", MAX_SECONDS);
            Runtime.getRuntime().halt(2);
        }, "VS2 autotest watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END) return;
        // The ships are gone once the first visit's server has finished saving
        if (!inWorld && CoreManager.ships() == null && mc.world == null && mc.currentScreen instanceof GuiMainMenu) {
            inWorld = true;
            visit++;
            // The test window is usually in the background, and that must not pause the server
            mc.gameSettings.pauseOnLostFocus = false;
            if (visit == 1) mc.getSaveLoader().deleteWorldDirectory(WORLD);
            WorldSettings settings = new WorldSettings(0, GameType.CREATIVE, false, false, WorldType.FLAT);
            mc.launchIntegratedServer(WORLD, WORLD, visit == 1 ? settings.enableCommands() : null);
        } else if (inWorld && test == null && result == null && mc.player != null && mc.getIntegratedServer() != null) {
            boolean second = visit == 2;
            test = new ShipTest(mc.getIntegratedServer(), second);
        } else if (result != null) {
            if (result && visit == 1) {
                result = null;
                inWorld = false;
                // Without telling the server first, or it may stop on its own while the client still waits for an answer
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
                return;
            }
            VS2Port.LOGGER.info("[autotest] {}", result ? "PASSED" : "FAILED");
            FMLCommonHandler.instance().exitJava(result ? 0 : 1, false);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || test == null) return;
        Boolean done = test.tick();
        if (done == null) return;
        result = done;
        test = null;
    }
}
