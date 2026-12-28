package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Plays on the raft like a person would: stands, rides, sneaks, opens the chest, breaks a block and places one. */
public final class ShipPlayTest {

    private static final int MAX_TICKS = 200;
    private final Minecraft mc = Minecraft.getMinecraft();
    /** The middle of the raft's floor, where the ship keeps it. */
    private final BlockPos floor;
    private int step;
    private int ticks;
    private int good;
    private Vec3d before;
    private Vector3d shipBefore;
    private double farthest;
    private String problem = "";
    private volatile Block onServer;

    public ShipPlayTest(BlockPos floor) { this.floor = floor; }

    /** Returns null while running, then whether it passed. */
    public Boolean tick() {
        ticks++;
        problem = "";
        Boolean done = run();
        if (done != null || ticks < MAX_TICKS) return done;
        VS2Port.LOGGER.error("[play test] FAILED in step {}: {}", step, problem);
        return false;
    }

    private Boolean run() {
        EntityPlayerSP player = mc.player;
        Ship ship = Ships.owning(mc.world, floor);
        if (ship == null) return wait("the client lost the raft");
        switch (step) {
            case 0:
                onServer((world, serverPlayer) -> {
                    serverPlayer.capabilities.isFlying = false;
                    serverPlayer.sendPlayerAbilities();
                    serverPlayer.inventory.setInventorySlotContents(0, new ItemStack(Blocks.GLASS, 8));
                    Vec3d above = Ships.transform(Ships.owning(world, floor).getShipToWorld(), new Vec3d(floor).add(-0.5, 2, 1.5));
                    serverPlayer.connection.setPlayerLocation(above.x, above.y, above.z, 180, 20);
                });
                return next("");
            case 1:
                if (ticks < 10 || !stands(player, ship)) return wait("the player does not stand on the raft but at " + onShip(player, ship));
                if (++good < 20) return null;
                before = onShip(player, ship);
                shipBefore = new Vector3d(ship.getTransform().getPositionInWorld());
                // The raft jumps forward
                onServer((world, serverPlayer) -> {
                    ServerShip raft = (ServerShip) Ships.owning(world, floor);
                    CoreManager.ships().getShips().teleportShip(raft, CoreManager.core().newShipTeleportData(
                        new Vector3d(raft.getTransform().getPositionInWorld()), raft.getTransform().getShipToWorldRotation(),
                        new Vector3d(2.5, 4, 0), new Vector3d(), null, null, null));
                });
                return next("stood on the raft");
            case 2: {
                double moved = shipBefore.distance(ship.getTransform().getPositionInWorld());
                farthest = Math.max(farthest, onShip(player, ship).distanceTo(before));
                boolean still = ship.getVelocity().length() < 0.05;
                if (ticks < 40 || moved < 1 || !still || !stands(player, ship)) {
                    return wait("the raft moved " + moved + ", the player is at " + onShip(player, ship) + " on it, and was at " + before);
                }
                if (onShip(player, ship).distanceTo(before) > 0.3) return wait("the player slid from " + before + " to " + onShip(player, ship));
                String result = String.format("rode the raft for %.2f blocks, at most %.2f away from the same spot", moved, farthest);
                before = onShip(player, ship);
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), true);
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);
                return next(result);
            }
            case 3: {
                // Towards the open edge
                lookAt(player, ship, new Vec3d(floor).add(-10, 1, 1.5));
                if (ticks < 60) return null;
                double moved = onShip(player, ship).distanceTo(before);
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindSneak.getKeyCode(), false);
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
                if (moved < 0.2 || !stands(player, ship)) return fail("sneaking moved the player " + moved + ", to " + onShip(player, ship));
                return next(String.format("sneaked %.2f blocks and stopped at the edge", moved));
            }
            case 4:
                if (!aims(player, ship, floor.up(), new Vec3d(floor).add(0.5, 1.4, 0.5))) return null;
                mc.playerController.processRightClickBlock(player, mc.world, floor.up(), mc.objectMouseOver.sideHit, mc.objectMouseOver.hitVec, EnumHand.MAIN_HAND);
                return next("aimed at the chest");
            case 5:
                // The server would close it again if it thought that the player was far away
                if (!(mc.currentScreen instanceof GuiChest)) return wait("the chest is not open but " + mc.currentScreen);
                if (++good < 30) return null;
                if (((GuiChest) mc.currentScreen).inventorySlots.getSlot(5).getStack().getCount() != 7) return wait("the diamonds don't show");
                player.closeScreen();
                return next("opened the chest and saw the diamonds");
            case 6: {
                BlockPos log = floor.add(-1, 1, -1);
                if (!aims(player, ship, log, new Vec3d(log).add(0.5, 0.5, 0.5))) return null;
                if (++good < 5) return null;
                mc.ingameGUI.getChatGUI().clearChatMessages(false);
                ScreenShotHelper.saveScreenshot(mc.gameDir, "vs2-on-ship.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                mc.playerController.clickBlock(log, mc.objectMouseOver.sideHit);
                return next("aimed at the log");
            }
            case 7:
                if (!changed(floor.add(-1, 1, -1), Blocks.AIR)) return null;
                return next("broke the log");
            case 8: {
                BlockPos below = floor.add(-1, 0, -1);
                if (!aims(player, ship, below, new Vec3d(below).add(0.5, 1, 0.5))) return null;
                mc.playerController.processRightClickBlock(player, mc.world, below, mc.objectMouseOver.sideHit, mc.objectMouseOver.hitVec, EnumHand.MAIN_HAND);
                return next("aimed at the floor");
            }
            case 9:
                if (!changed(floor.add(-1, 1, -1), Blocks.GLASS)) return null;
                VS2Port.LOGGER.info("[play test] PASSED: placed glass on the raft, too");
                return true;
            default:
                throw new IllegalStateException();
        }
    }

    private boolean stands(EntityPlayerSP player, Ship ship) {
        return player.onGround && ((ShipRider) player).vs2port$getShip() != null && Math.abs(onShip(player, ship).y - 1) < 0.1;
    }

    /** The player's feet, seen from the block in the middle of the floor. */
    private Vec3d onShip(EntityPlayerSP player, Ship ship) {
        return Ships.transform(ship.getWorldToShip(), new Vec3d(player.posX, player.posY, player.posZ)).subtract(new Vec3d(floor));
    }

    private void lookAt(EntityPlayerSP player, Ship ship, Vec3d target) {
        Vec3d way = Ships.transform(ship.getShipToWorld(), target).subtract(player.getPositionEyes(1));
        player.rotationYaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        player.rotationPitch = (float) -Math.toDegrees(Math.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z)));
    }

    private boolean aims(EntityPlayerSP player, Ship ship, BlockPos block, Vec3d target) {
        lookAt(player, ship, target);
        RayTraceResult aim = mc.objectMouseOver;
        if (ticks > 3 && aim != null && aim.typeOfHit == RayTraceResult.Type.BLOCK && aim.getBlockPos().equals(block)
            && aim.hitVec.distanceTo(new Vec3d(block).add(0.5, 0.5, 0.5)) < 1) return true;
        problem = "aims at " + aim + " instead of " + block + ", from " + onShip(player, ship);
        return false;
    }

    private boolean changed(BlockPos pos, Block wanted) {
        onServer((world, player) -> onServer = world.getBlockState(pos).getBlock());
        problem = "the block is " + mc.world.getBlockState(pos) + " for the player and " + onServer + " for the server";
        return ticks > 20 && mc.world.getBlockState(pos).getBlock() == wanted && onServer == wanted;
    }

    private interface ServerWork { void run(WorldServer world, EntityPlayerMP player); }

    private void onServer(ServerWork work) {
        mc.getIntegratedServer().addScheduledTask(() ->
            work.run(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0)));
    }

    private Boolean wait(String why) {
        problem = why;
        good = 0;
        return null;
    }

    private Boolean fail(String why) {
        problem = why;
        ticks = MAX_TICKS;
        return null;
    }

    private Boolean next(String done) {
        if (!done.isEmpty()) VS2Port.LOGGER.info("[play test] {}", done);
        step++;
        ticks = 0;
        good = 0;
        return null;
    }
}
