package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.client.ShipPlayTest;
import io.github.raulmontero45.vs2port.client.ShipViewTest;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Client only, with -Dvs2port.autotest=true: runs the {@link ShipTest} in a new flat world, reopens it, then quits. */
public final class AutoTest {

    /** Returns null while running, then whether it passed. Runs on the client. */
    public interface Step { Boolean tick(); }

    /** Addons put their own tests here. They run last, in the same world. */
    public static final List<Supplier<Step>> MORE = new ArrayList<>();

    private static final int MAX_SECONDS = 700 + 70 * Integer.getInteger("vs2port.autotest.long", 0);
    /** With -Dvs2port.autotest.only=2, only the third of the addons' tests runs. For finding out what is wrong with it. */
    private static final int ONLY = Integer.getInteger("vs2port.autotest.only", -1);
    /** And with -Dvs2port.autotest.until=5 as well, all from there to the sixth. */
    private static final int UNTIL = Integer.getInteger("vs2port.autotest.until", ONLY);
    /** For testing with two games: this one opens its world on that port, or joins the one that did. */
    public static final boolean ON = Boolean.getBoolean("vs2port.autotest");
    public static final int HOST = Integer.getInteger("vs2port.autotest.host", 0);
    public static final int JOIN = Integer.getInteger("vs2port.autotest.join", 0);
    private static final String WORLD = "vs2port-autotest";

    /** The game gets this long to close. */
    private static final int MAX_EXIT_SECONDS = 15;
    private static volatile boolean exiting;
    private static boolean leaving;

    private int visit;
    private boolean inWorld;
    private volatile ShipTest test;
    private volatile ShipViewTest view;
    private volatile ShipTest viewed;
    private ShipPlayTest play;
    private Iterator<Supplier<Step>> more;
    private Step extra;
    private volatile Boolean result;

    static void register() {
        MinecraftForge.EVENT_BUS.register(new AutoTest());
        Thread watchdog = new Thread(() -> {
            try {
                int closing = 0;
                for (int i = 0; i < MAX_SECONDS && closing < MAX_EXIT_SECONDS; i++) {
                    Thread.sleep(1000);
                    if (exiting) closing++;
                }
            } catch (InterruptedException e) {
                return;
            }
            // Not to the log, which is already closed when the game is closing
            try (PrintStream out = new PrintStream(new FileOutputStream("vs2-stuck.txt"))) {
                out.println("Stuck " + (exiting ? "while closing" : "for " + MAX_SECONDS + " seconds") + ". What every thread does:");
                Thread.getAllStackTraces().forEach((thread, stack) -> {
                    out.println(thread.getName() + " " + thread.getState());
                    for (StackTraceElement line : stack) out.println("    " + line);
                });
            } catch (IOException e) {
                e.printStackTrace();
            }
            Runtime.getRuntime().halt(2);
        }, "VS2 autotest watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END) return;
        if (JOIN > 0) {
            join(mc);
            return;
        }
        // The ships are gone once the first visit's server has finished saving
        if (!inWorld && CoreManager.ships() == null && mc.world == null && mc.currentScreen instanceof GuiMainMenu) {
            inWorld = true;
            visit++;
            // The test window is usually in the background, and that must not pause the server
            mc.gameSettings.pauseOnLostFocus = false;
            if (visit == 1) mc.getSaveLoader().deleteWorldDirectory(WORLD);
            WorldSettings settings = new WorldSettings(0, GameType.CREATIVE, false, false, WorldType.FLAT);
            mc.launchIntegratedServer(WORLD, WORLD, visit == 1 ? settings.enableCommands() : null);
        } else if (inWorld && test == null && view == null && play == null && extra == null && result == null && mc.player != null && mc.getIntegratedServer() != null) {
            if (ONLY >= 0 || HOST > 0) {
                more = MORE.subList(Math.max(0, ONLY), Math.max(0, UNTIL) + 1).iterator();
                nextExtra();
                return;
            }
            boolean second = visit == 2;
            test = new ShipTest(mc.getIntegratedServer(), second);
        } else if (view != null) {
            result = view.tick();
            if (result != null) {
                view = null;
                if (result) {
                    result = null;
                    play = new ShipPlayTest(viewed.raftFloor());
                }
            }
        } else if (play != null) {
            result = play.tick();
            if (result != null) {
                play = null;
                if (result) {
                    more = MORE.iterator();
                    nextExtra();
                }
            }
        } else if (extra != null) {
            result = extra.tick();
            if (result != null) {
                extra = null;
                if (result) nextExtra();
            }
        }
        if (result != null) {
            if (result && visit == 1 && ONLY < 0 && HOST == 0) {
                result = null;
                inWorld = false;
                // Without telling the server first, or it may stop on its own while the client still waits for an answer
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
                return;
            }
            VS2Port.LOGGER.info("[autotest] {}", result ? "PASSED" : "FAILED");
            exiting = true;
            // Like a player who quits: this waits until the world is saved. Without it, the game would save it on two threads at once
            mc.loadWorld(null);
            FMLCommonHandler.instance().exitJava(result ? 0 : 1, false);
        }
    }

    /** Leaves the other game's world and joins it again a bit later. */
    public static void leaveAndReturn(Minecraft mc) {
        leaving = true;
        mc.world.sendQuittingDisconnectingPacket();
        mc.loadWorld(null);
        mc.displayGuiScreen(new GuiMainMenu());
    }

    private void join(Minecraft mc) {
        if (exiting) return;
        if (extra != null) {
            if (mc.world == null && leaving) {
                // A pause, so that the ship can fly away
                if (mc.currentScreen instanceof GuiMainMenu && ++visit % 400 == 0) mc.displayGuiScreen(new GuiConnecting(new GuiMainMenu(), mc, "127.0.0.1", JOIN));
                return;
            }
            if (mc.player == null) return;
            leaving = false;
            result = extra.tick();
            if (result == null) return;
            VS2Port.LOGGER.info("[autotest] {}", result ? "PASSED" : "FAILED");
            exiting = true;
            FMLCommonHandler.instance().exitJava(result ? 0 : 1, false);
        } else if (mc.player != null) {
            extra = MORE.get(0).get();
        } else if ((mc.currentScreen instanceof GuiMainMenu || mc.currentScreen instanceof GuiDisconnected) && ++visit % 60 == 0) {
            // The other game may not be ready yet
            mc.gameSettings.pauseOnLostFocus = false;
            mc.displayGuiScreen(new GuiConnecting(new GuiMainMenu(), mc, "127.0.0.1", JOIN));
        }
    }

    private void nextExtra() {
        if (!more.hasNext()) return;
        extra = more.next().get();
        result = null;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ShipViewTest looking = view;
        if (looking != null) looking.setExpected(viewed.corners());
        if (test == null) return;
        Boolean done = test.tick();
        if (done == null) return;
        // The second visit ends with looking at the ships, which also shows that they are drawn after loading
        if (done && visit == 2) {
            test.prepareView();
            viewed = test;
            view = new ShipViewTest(test.changedBlock());
        } else {
            result = done;
        }
        test = null;
    }
}
