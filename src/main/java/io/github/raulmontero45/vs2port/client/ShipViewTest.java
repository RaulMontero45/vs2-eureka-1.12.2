package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.VS2Port;
import java.util.Collections;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ClientShip;

/** Checks that the client sees the ships where the server has them, draws them and gets their block changes. */
public final class ShipViewTest {

    private static final int MAX_TICKS = 300;

    /** Two points of a ship: in the shipyard, and where the server has them in the world. */
    public static final class Corners {
        final Vector3d a, b, worldA, worldB;

        public Corners(Matrix4dc shipToWorld, Vector3d a, Vector3d b) {
            this.a = a;
            this.b = b;
            worldA = shipToWorld.transformPosition(a, new Vector3d());
            worldB = shipToWorld.transformPosition(b, new Vector3d());
        }
    }

    private volatile Map<Long, Corners> expected = Collections.emptyMap();
    private final BlockPos changedBlock;
    private int ticks;
    private int good;

    /** The server has just put gold at {@code changedBlock}. */
    public ShipViewTest(BlockPos changedBlock) { this.changedBlock = changedBlock; }

    /** Called every server tick, because the heavy gold may move the ship a little. */
    public void setExpected(Map<Long, Corners> corners) { expected = corners; }

    /** Returns null while running, then whether it passed. */
    public Boolean tick() {
        Minecraft mc = Minecraft.getMinecraft();
        String problem = findProblem(mc);
        good = problem == null ? good + 1 : 0;
        ticks++;
        if (good == 40) {
            VS2Port.LOGGER.info("[view test] PASSED: {} ships in the right place, {} parts drawn", expected.size(), ShipRenderer.INSTANCE.getDrawn());
            mc.ingameGUI.getChatGUI().clearChatMessages(false);
            ScreenShotHelper.saveScreenshot(mc.gameDir, "vs2-ships.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            return true;
        }
        if (ticks < MAX_TICKS) return null;
        VS2Port.LOGGER.error("[view test] FAILED: {}", problem);
        return false;
    }

    private String findProblem(Minecraft mc) {
        Map<Long, Corners> expected = this.expected;
        if (expected.isEmpty()) return "the server has not reported its ships yet";
        int found = 0;
        for (ClientShip ship : ShipClient.loadedShips()) {
            Corners wanted = expected.get(ship.getId());
            if (wanted == null) return "unknown ship " + ship.getId();
            Matrix4dc drawn = ship.getRenderTransform().getShipToWorld();
            Vector3d a = drawn.transformPosition(wanted.a, new Vector3d());
            Vector3d b = drawn.transformPosition(wanted.b, new Vector3d());
            if (a.distance(wanted.worldA) > 0.05 || b.distance(wanted.worldB) > 0.05) {
                return "ship " + ship.getId() + " is drawn from " + a + " to " + b + ", but the server has it from " + wanted.worldA + " to " + wanted.worldB;
            }
            found++;
        }
        if (found != expected.size()) return "the client knows " + found + " of " + expected.size() + " ships";
        if (mc.world.getBlockState(changedBlock).getBlock() != Blocks.GOLD_BLOCK) {
            return "the block changed on the ship is still " + mc.world.getBlockState(changedBlock);
        }
        if (ShipRenderer.INSTANCE.getDrawn() == 0) return "no part of a ship is drawn";
        return null;
    }
}
