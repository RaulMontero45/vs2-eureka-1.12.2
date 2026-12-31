package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.eurekaport.BalloonBlock;
import io.github.raulmontero45.eurekaport.HelmBlock;
import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.client.ShipControls;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ClientShip;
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
    private int upSince;
    private int countedStep = -1;
    private int serverStart;
    /** How long this step has waited for the server. */
    private int skipped;
    private int ticks;
    private boolean seen;
    private Vector3d from;
    private Vector3d heading;
    private double farthest;
    private double farthestDrawn;
    private int frames;
    private String problem = "";
    /** What went wrong on the server at the end. Empty if nothing did. */
    private volatile String serverProblem;
    private volatile long loaded = -1;

    public ShipDriveTest(boolean water) {
        this.water = water;
        name = water ? "sail test" : "flight test";
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** What the player sees: how far the seat is from its place on the drawn ship. */
    @SubscribeEvent
    public void onDraw(RenderWorldLastEvent event) {
        if (step < 3 || step > 7 || mc.player == null || !(mc.player.getRidingEntity() instanceof ShipSeat seat)) return;
        if (!(ShipApi.shipRiddenBy(mc.player) instanceof ClientShip ship)) return;
        double part = event.getPartialTicks();
        Vector3d at = new Vector3d(seat.prevPosX, seat.prevPosY, seat.prevPosZ).lerp(new Vector3d(seat.posX, seat.posY, seat.posZ), part);
        ship.getRenderTransform().getWorldToShip().transformPosition(at).sub(helm.getX(), helm.getY(), helm.getZ());
        farthestDrawn = Math.max(farthestDrawn, at.distance(0.5, 0.1, 1.5));
        frames++;
    }

    /** Returns null while running, then whether it passed. */
    @Override
    public Boolean tick() {
        int server = mc.getIntegratedServer().getTickCounter();
        if (step != countedStep) {
            countedStep = step;
            serverStart = server;
            skipped = 0;
        }
        // Ships only fly while the server runs. On a busy computer it can be seconds behind
        if (step > 2 && server - serverStart < ticks - 2) {
            skipped++;
            return null;
        }
        ticks++;
        Boolean done = run();
        if (done != null || ticks < MAX_TICKS) return done;
        releaseKeys();
        VS2Port.LOGGER.error("[{}] FAILED in step {}: {}", name, step, problem);
        return false;
    }

    /** With -Dvs2port.drivetest.stall=800, the server hangs that many milliseconds while the cruise key is down. */
    private static final int STALL = Integer.getInteger("vs2port.drivetest.stall", 0);
    /** What the keys did on both sides, for when cruising goes wrong. */
    private final StringBuilder trace = new StringBuilder();

    private Boolean run() {
        EntityPlayerSP player = mc.player;
        if (step == 0) {
            mc.getIntegratedServer().addScheduledTask(() -> build(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0)));
            return next("");
        }
        if (serverProblem != null && !serverProblem.isEmpty()) return fail(serverProblem);
        Ship ship = helm == null ? null : ShipApi.shipAt(mc.world, helm);
        if (step == 10) {
            if (serverProblem == null || ship != null) return wait("the ship is not gone");
            VS2Port.LOGGER.info("[{}] PASSED: the addon API turned the ship back into blocks", name);
            return true;
        }
        if (ship == null) return wait("the client does not have the ship");
        Vector3d at = new Vector3d(ship.getTransform().getPositionInWorld());
        Vector3d ahead = ship.getShipToWorld().transformDirection(new Vector3d(0, 0, -1));
        if (step > 2 && (step < 8 || step == 8 && ticks < 10)) {
            if (!(player.getRidingEntity() instanceof ShipSeat)) return wait("the player lost the helm");
            Vec3d seat = ShipApi.toShip(ship, player.getRidingEntity().getPositionVector()).subtract(new Vec3d(helm));
            farthest = Math.max(farthest, seat.distanceTo(new Vec3d(0.5, 0.1, 1.5)));
        }
        if (step == 6 && ticks == 1) trace.setLength(0);
        if (step == 6 && ticks > 55 || step == 7) {
            Ship server = ShipApi.ship(mc.getIntegratedServer().getWorld(0), ship.getId());
            Object driver = server == null ? null : ShipApi.driverOf(server);
            trace.append(String.format("%n%d/%d ms %d server %d keys %s %s focus %s screen %s speed %.2f driver %s", step, ticks, System.currentTimeMillis() % 100000, mc.getIntegratedServer().getTickCounter(),
                mc.gameSettings.keyBindForward.isKeyDown(), ShipControls.CRUISE.isKeyDown(), mc.inGameHasFocus, mc.currentScreen, ship.getVelocity().length(),
                driver instanceof io.github.raulmontero45.vs2port.api.ShipDriver d ? d.forward() + " " + d.left() + " " + d.sprint() + " " + d.cruise() : "none"));
        }
        String where = "at " + at + ", speed " + ship.getVelocity() + ", moved from " + from;
        switch (step) {
            case 1:
                if (!seen) {
                    // It can take a while on a busy computer
                    seen = true;
                    ticks = 0;
                }
                if (ticks == 40) mc.getIntegratedServer().addScheduledTask(() -> {
                    EntityPlayerMP server = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    Vec3d deck = ShipApi.toWorld(server.world, new Vec3d(helm).add(0.5, 0.2, 2.5));
                    server.capabilities.isFlying = false;
                    server.sendPlayerAbilities();
                    server.connection.setPlayerLocation(deck.x, deck.y, deck.z, 180, 20);
                });
                if (ticks < 100 || ship.getVelocity().length() > 0.1 || !player.onGround) return wait("not at rest: " + where + ", player at " + player.getPositionVector());
                mc.playerController.processRightClickBlock(player, mc.world, helm, EnumFacing.SOUTH, new Vec3d(helm).add(0.5, 0.5, 0.8), EnumHand.MAIN_HAND);
                return next("the ship is at rest at height " + at.y);
            case 2:
                if (ticks < 10 || !(player.getRidingEntity() instanceof ShipSeat)) return wait("the player is not at the helm");
                if (ShipApi.shipRiddenBy(player) != ship || ShipApi.ship(mc.world, ship.getId()) != ship) return fail("the API does not find the ship");
                if (loaded != ship.getId()) return fail("the core did not tell that the ship loaded");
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
                return next(String.format("went forward %.1f blocks, now %.2f blocks per second, after waiting %d ticks for the server", moved, ship.getVelocity().length(), skipped));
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
                upSince = mc.getIntegratedServer().getTickCounter();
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
                // The physics can be behind on a busy computer
                if (at.y - from.y < 1.7 && ticks < 80) return null;
                if (at.y - from.y < 1.7) return fail("up moved " + (at.y - from.y) + " in " + (mc.getIntegratedServer().getTickCounter() - upSince) + " server ticks");
                hold(mc.gameSettings.keyBindJump, false);
                hold(ShipControls.DOWN, true);
                VS2Port.LOGGER.info("[{}] rose {} blocks in {} server ticks", name, at.y - from.y, mc.getIntegratedServer().getTickCounter() - upSince);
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
                if (ticks == 58 && STALL > 0) mc.getIntegratedServer().addScheduledTask(() -> {
                    try { Thread.sleep(STALL); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                });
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
                if (ship.getVelocity().length() < (water ? 1.7 : 2.5) || Math.abs(at.y - from.y) > 1) return fail("cruising went wrong: " + where + trace);
                hold(ShipControls.CRUISE, true);
                return next("cruised without holding a key");
            case 8:
                if (ticks == 5) hold(ShipControls.CRUISE, false);
                if (ticks < 10) return null;
                hold(mc.gameSettings.keyBindSneak, true);
                return ticks < 20 ? null : next(String.format("the seat was at most %.2f blocks off, and %.2f in %d drawn frames", farthest, farthestDrawn, frames));
            case 9:
                hold(mc.gameSettings.keyBindSneak, false);
                if (ticks < 80 || player.isRiding() || !player.onGround || ship.getVelocity().length() > 0.1) return wait("not at rest after leaving: " + where + ", player at " + player.getPositionVector());
                if (farthest > 0.2) return fail("the seat was " + farthest + " blocks away from its place");
                if (frames == 0 || farthestDrawn > 0.2) return fail("the seat was drawn " + farthestDrawn + " blocks away from its place");
                Vec3d feet = ShipApi.toShip(ship, player.getPositionVector()).subtract(new Vec3d(helm));
                if (Math.abs(feet.y) > 0.2) return fail("the player is not on deck but at " + feet);
                long id = ship.getId();
                mc.getIntegratedServer().addScheduledTask(() -> serverProblem = unmake(mc.getIntegratedServer().getWorld(0), id));
                return next("let go of the helm, the ship stopped, and the player stands on deck");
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
        world.setBlockState(wheel, HelmBlock.OAK.getDefaultState().withProperty(HelmBlock.FACING, EnumFacing.SOUTH));
        if (!water) {
            for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) world.setBlockState(middle.add(x, 1, z), BalloonBlock.PLAIN.getDefaultState());
        }
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-2, 0, -2), middle.add(2, 1, 2))) blocks.add(pos.toImmutable());
        ShipApi.core().getShipLoadEvent().on((event, handler) -> {
            loaded = event.getShip().getId();
            handler.unregister();
        });
        Ship ship = ShipApi.makeShip(world, blocks);
        Vector3d home = ship.getWorldToShip().transformPosition(new Vector3d(wheel.getX() + 0.5, wheel.getY() + 0.5, wheel.getZ() + 0.5));
        // A new ship doesn't hold who arrives in the same moment, also in VS2. So wait above it until it is there
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(middle.getX() + 0.5, middle.getY() + 6, middle.getZ() + 1.5, 180, 20);
        helm = new BlockPos(home.x, home.y, home.z);
    }

    /** Returns what went wrong, or nothing. Tries both what must and what must not work. */
    private String unmake(WorldServer world, long id) {
        Ship ship = ShipApi.ship(world, id);
        try {
            ShipApi.makeShip(world, List.of(helm, BlockPos.ORIGIN));
            return "made a ship out of a part of a ship and the ground";
        } catch (IllegalArgumentException expected) {
            if (world.isAirBlock(helm)) return "the helm is gone";
        }
        Vec3d wheel = new Vec3d(helm).add(0.5, 0.5, 0.5);
        Vec3d inWorld = ShipApi.toWorld(world, wheel);
        if (ShipApi.toShip(ship, inWorld).distanceTo(wheel) > 0.001 || !ShipApi.toWorld(world, inWorld).equals(inWorld)) return "converting places went wrong";
        boolean near = false;
        for (Ship other : ShipApi.shipsTouching(world, new AxisAlignedBB(new BlockPos(inWorld)))) near |= other.getId() == id;
        if (!near) return "the ship is not found where it is";
        // 25 planks, the helm and the balloons
        int blocks = ShipApi.unmakeShip(world, ship);
        if (blocks != (water ? 26 : 30)) return "the ship had " + blocks + " blocks";
        for (BlockPos pos : BlockPos.getAllInBox(new BlockPos(inWorld).add(-1, -1, -1), new BlockPos(inWorld).add(1, 1, 1))) {
            if (world.getBlockState(pos).getBlock() == HelmBlock.OAK) return "";
        }
        return "the helm is not where the ship was";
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
