package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.eurekaport.BalloonBlock;
import io.github.raulmontero45.eurekaport.HelmBlock;
import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.client.ShipControls;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Takes the helm of a new ship and steers it with the real keys: either one with balloons in the air, or a raft on water. */
public final class ShipDriveTest implements AutoTest.Step {

    private static final int MAX_TICKS = 200;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final boolean water;
    private final String name;
    /** Where the ship keeps its helm. */
    private volatile BlockPos helm;
    private int step;
    private int ticks;
    private Vector3d from;
    private Vector3d heading;
    private double farthest;
    private String problem = "";

    public ShipDriveTest(boolean water) {
        this.water = water;
        name = water ? "sail test" : "flight test";
    }

    /** Returns null while running, then whether it passed. */
    @Override
    public Boolean tick() {
        ticks++;
        Boolean done = run();
        if (done != null || ticks < MAX_TICKS) return done;
        releaseKeys();
        VS2Port.LOGGER.error("[{}] FAILED in step {}: {}", name, step, problem);
        return false;
    }

    private Boolean run() {
        EntityPlayerSP player = mc.player;
        if (step == 0) {
            mc.getIntegratedServer().addScheduledTask(() -> build(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0)));
            return next("");
        }
        Ship ship = helm == null ? null : Ships.owning(mc.world, helm);
        if (ship == null) return wait("the client does not have the ship");
        Vector3d at = new Vector3d(ship.getTransform().getPositionInWorld());
        Vector3d ahead = ship.getShipToWorld().transformDirection(new Vector3d(0, 0, -1));
        if (step > 2 && (step < 8 || step == 8 && ticks < 10)) {
            if (!(player.getRidingEntity() instanceof ShipSeat)) return wait("the player lost the helm");
            Vec3d seat = Ships.transform(ship.getWorldToShip(), player.getRidingEntity().getPositionVector()).subtract(new Vec3d(helm));
            farthest = Math.max(farthest, seat.distanceTo(new Vec3d(0.5, 0.1, 1.5)));
        }
        String where = "at " + at + ", speed " + ship.getVelocity() + ", moved from " + from;
        switch (step) {
            case 1:
                if (ticks < 60 || ship.getVelocity().length() > 0.1 || !player.onGround) return wait("not at rest: " + where + ", player at " + player.getPositionVector());
                mc.playerController.processRightClickBlock(player, mc.world, helm, EnumFacing.SOUTH, new Vec3d(helm).add(0.5, 0.5, 0.8), EnumHand.MAIN_HAND);
                return next("the ship is at rest at height " + at.y);
            case 2:
                if (ticks < 10 || !(player.getRidingEntity() instanceof ShipSeat)) return wait("the player is not at the helm");
                from = at;
                heading = ahead;
                hold(mc.gameSettings.keyBindForward, true);
                return next("took the helm");
            case 3: {
                double moved = new Vector3d(at).sub(from).dot(heading);
                if (ticks < 100) return wait("moved " + moved);
                if (moved < 5 || Math.abs(at.y - from.y) > 1) return fail("forward moved " + moved + ": " + where);
                player.rotationPitch = 25;
                heading = ahead;
                hold(mc.gameSettings.keyBindLeft, true);
                return next(String.format("went forward %.1f blocks, now %.2f blocks per second", moved, ship.getVelocity().length()));
            }
            case 4: {
                double turned = Math.toDegrees(Math.atan2(heading.z * ahead.x - heading.x * ahead.z, heading.x * ahead.x + heading.z * ahead.z));
                if (ticks < 40) return wait("turned " + turned);
                if (turned < 20) return fail("left turned " + turned + " degrees");
                mc.ingameGUI.getChatGUI().clearChatMessages(false);
                ScreenShotHelper.saveScreenshot(mc.gameDir, water ? "vs2-sail.png" : "vs2-fly.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
                hold(mc.gameSettings.keyBindLeft, false);
                from = at;
                if (!water) hold(mc.gameSettings.keyBindJump, true);
                return next(String.format("turned left %.0f degrees", turned));
            }
            case 5:
                if (ticks < 40) return null;
                if (water) {
                    if (Math.abs(at.y - from.y) > 1) return fail("the raft did not stay on the water: " + where);
                    from = at;
                    return next("stayed on the water");
                }
                // Four balloons can lift 20000 kg and the ship weighs 16850, so by the formula it rises 2.1 blocks in 2 seconds, less the delay
                if (at.y - from.y < 1.7) return fail("up moved " + (at.y - from.y));
                hold(mc.gameSettings.keyBindJump, false);
                hold(ShipControls.DOWN, true);
                VS2Port.LOGGER.info("[{}] rose {} blocks", name, at.y - from.y);
                from = at;
                return next("");
            case 6:
                if (!water && ticks < 40) return null;
                if (!water && ticks == 40) {
                    if (from.y - at.y < 1) return fail("down moved " + (from.y - at.y));
                    VS2Port.LOGGER.info("[{}] sank {} blocks", name, from.y - at.y);
                    hold(ShipControls.DOWN, false);
                }
                // Cruising keeps what the ship was doing just before, so let it level off first
                if (ticks < 60) return null;
                from = at;
                hold(ShipControls.CRUISE, true);
                return next("");
            case 7:
                if (ticks < 10) return null;
                if (ticks == 10) {
                    hold(ShipControls.CRUISE, false);
                    hold(mc.gameSettings.keyBindForward, false);
                }
                if (ticks < 60) return null;
                // The core slows this raft to 1.9 on water, also without Minecraft
                if (ship.getVelocity().length() < (water ? 1.7 : 2.5) || Math.abs(at.y - from.y) > 1) return fail("cruising went wrong: " + where);
                hold(ShipControls.CRUISE, true);
                return next("cruised without holding a key");
            case 8:
                if (ticks == 5) hold(ShipControls.CRUISE, false);
                if (ticks < 10) return null;
                hold(mc.gameSettings.keyBindSneak, true);
                return ticks < 20 ? null : next(String.format("the seat was at most %.2f blocks off", farthest));
            case 9:
                hold(mc.gameSettings.keyBindSneak, false);
                if (ticks < 80 || player.isRiding() || !player.onGround || ship.getVelocity().length() > 0.1) return wait("not at rest after leaving: " + where + ", player at " + player.getPositionVector());
                if (farthest > 0.2) return fail("the seat was " + farthest + " blocks away from its place");
                Vec3d feet = Ships.transform(ship.getWorldToShip(), player.getPositionVector()).subtract(new Vec3d(helm));
                if (Math.abs(feet.y) > 0.2) return fail("the player is not on deck but at " + feet);
                VS2Port.LOGGER.info("[{}] PASSED: let go of the helm, the ship stopped, and the player stands on deck", name);
                return true;
            default:
                throw new IllegalStateException();
        }
    }

    private void build(WorldServer world, EntityPlayerMP player) {
        // Far from the other test's ships, on flat ground
        // This also loads the place, which has no height before
        BlockPos middle = world.getTopSolidOrLiquidBlock(new BlockPos(water ? 200 : 100, 0, 100)).up(water ? 2 : 6);
        if (water) {
            // Two blocks deep, and long to the north and west, where the raft goes
            BlockPos corner = middle.add(-60, -3, -45);
            BlockPos opposite = middle.add(10, -1, 10);
            for (BlockPos pos : BlockPos.getAllInBox(corner, opposite)) {
                boolean edge = pos.getY() == corner.getY() || pos.getX() == corner.getX() || pos.getX() == opposite.getX()
                    || pos.getZ() == corner.getZ() || pos.getZ() == opposite.getZ();
                world.setBlockState(pos, edge ? Blocks.STONE.getDefaultState() : Blocks.WATER.getDefaultState(), 2);
            }
        }
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-2, 0, -2), middle.add(2, 0, 2))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        BlockPos wheel = middle.add(0, 1, -1);
        world.setBlockState(wheel, HelmBlock.INSTANCE.getDefaultState().withProperty(HelmBlock.FACING, EnumFacing.SOUTH));
        if (!water) {
            for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) world.setBlockState(middle.add(x, 1, z), BalloonBlock.INSTANCE.getDefaultState());
        }
        ServerShip ship = ShipBuilder.build(CoreManager.ships().getShips(), world, middle.add(-2, 0, -2), middle.add(2, 1, 2));
        Vector3d home = ship.getWorldToShip().transformPosition(new Vector3d(wheel.getX() + 0.5, wheel.getY() + 0.5, wheel.getZ() + 0.5));
        player.capabilities.isFlying = false;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(middle.getX() + 0.5, middle.getY() + 1.2, middle.getZ() + 1.5, 180, 20);
        helm = new BlockPos(home.x, home.y, home.z);
    }

    private static void hold(KeyBinding key, boolean down) { KeyBinding.setKeyBindState(key.getKeyCode(), down); }

    private void releaseKeys() {
        for (KeyBinding key : new KeyBinding[] {mc.gameSettings.keyBindForward, mc.gameSettings.keyBindLeft, mc.gameSettings.keyBindJump,
            mc.gameSettings.keyBindSneak, ShipControls.DOWN, ShipControls.CRUISE}) hold(key, false);
    }

    private Boolean wait(String why) {
        problem = why;
        return null;
    }

    private Boolean fail(String why) {
        problem = why;
        ticks = MAX_TICKS;
        return null;
    }

    private Boolean next(String done) {
        if (!done.isEmpty()) VS2Port.LOGGER.info("[{}] {}", name, done);
        step++;
        ticks = 0;
        return null;
    }
}
