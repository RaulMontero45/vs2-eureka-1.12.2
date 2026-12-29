package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;

/**
 * Pigs that walk around a wall, on ships that are turned and tilted by different angles. Only has to work on ships that are
 * not turned: mobs plan in the world's block grid, and on others they get stuck at walls, in VS2 as well.
 */
public final class MobTest implements AutoTest.Step {

    private static final BlockPos AT = new BlockPos(-340, 190, 300);
    /** How far each ship is turned, and tilted, in degrees. */
    private static final int[][] ANGLES = {{0, 0}, {15, 0}, {30, 0}, {45, 0}, {60, 0}, {75, 0}, {30, 10}, {0, 10}};
    private static final int PIGS = 3;
    private static final int MAX_TICKS = 800;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<Walk> walks = new ArrayList<>();
    private final BlockPos[] decks = new BlockPos[ANGLES.length];
    private volatile Boolean result;
    private volatile boolean busy;
    private int ticks;

    private static final class Walk {
        int ship;
        int tries;
        int noWay;
        int arrived = -1;
        boolean fell;
        Vec3d to;
        EntityPig pig;
    }

    @Override
    public Boolean tick() {
        if (result != null || busy) return result;
        busy = true;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                run(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0));
            } catch (Exception e) {
                VS2Port.LOGGER.error("[mob test] FAILED", e);
                result = false;
            } finally {
                busy = false;
            }
        });
        return null;
    }

    private void run(WorldServer world, EntityPlayerMP player) {
        ticks++;
        if (ticks == 1) {
            player.capabilities.isFlying = true;
            player.sendPlayerAbilities();
            player.connection.setPlayerLocation(AT.getX() + 27.5, AT.getY() + 15, AT.getZ() + 8.5, 0, 60);
        }
        if (ticks == 40) for (int i = 0; i < ANGLES.length; i++) decks[i] = build(world, AT.add(i % 4 * 18, 0, i / 4 * 18), ANGLES[i]);
        if (ticks == 60) for (int i = 0; i < ANGLES.length; i++) for (int n = 0; n < PIGS; n++) walks.add(start(world, i, n));
        if (ticks < 80) return;
        boolean done = true;
        for (Walk walk : walks) done &= step(world, walk) || ANGLES[walk.ship][0] != 0 && ticks > 400;
        if (done || ticks > MAX_TICKS) finish();
    }

    private BlockPos build(WorldServer world, BlockPos at, int[] angles) {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(at.add(-5, 0, -5), at.add(5, 0, 5))) all.add(pos.toImmutable());
        // Only open on one side
        for (BlockPos pos : BlockPos.getAllInBox(at.add(-5, 1, 0), at.add(2, 2, 0))) all.add(pos.toImmutable());
        for (BlockPos pos : all) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        ServerShip ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        BlockPos deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(at).add(0.5, 0.5, 0.5)));
        CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(new Vector3d(ship.getTransform().getPositionInWorld()),
            new Quaterniond().rotateX(Math.toRadians(angles[1])).rotateY(Math.toRadians(angles[0])), new Vector3d(), new Vector3d(), null, null, null));
        return deck;
    }

    private Walk start(WorldServer world, int ship, int number) {
        Walk walk = new Walk();
        walk.ship = ship;
        walk.to = new Vec3d(-3 + number * 1.5, 1, 3);
        walk.pig = new EntityPig(world);
        walk.pig.tasks.taskEntries.clear();
        Vec3d at = ShipApi.toWorld(world, new Vec3d(decks[ship]).add(-2.5 + number * 1.5, 1.3, -2.5));
        walk.pig.setPosition(at.x, at.y, at.z);
        world.spawnEntity(walk.pig);
        return walk;
    }

    /** Returns true if this pig is done. */
    private boolean step(WorldServer world, Walk walk) {
        if (walk.arrived >= 0 || walk.fell) return true;
        Vec3d goal = new Vec3d(decks[walk.ship]).add(walk.to.x + 0.5, 1, walk.to.z + 0.5);
        Vec3d on = ShipApi.toShip(ShipApi.shipAt(world, decks[walk.ship]), walk.pig.getPositionVector());
        if (on.y < decks[walk.ship].getY() - 1) walk.fell = true;
        else if (on.distanceTo(goal) < 1.5) walk.arrived = ticks - 80;
        // Like the game's own mobs, which look again when they stand still
        else if (walk.pig.getNavigator().noPath() && ticks % 10 == 0) {
            walk.tries++;
            Vec3d to = ShipApi.toWorld(world, goal);
            if (!walk.pig.getNavigator().tryMoveToXYZ(to.x, to.y, to.z, 1)) walk.noWay++;
        }
        return walk.arrived >= 0 || walk.fell;
    }

    private void finish() {
        boolean good = true;
        for (int i = 0; i < ANGLES.length; i++) {
            StringBuilder pigs = new StringBuilder();
            for (Walk walk : walks) if (walk.ship == i) {
                Vec3d on = ShipApi.toShip(ShipApi.shipAt(walk.pig.world, decks[i]), walk.pig.getPositionVector()).subtract(new Vec3d(decks[i]));
                pigs.append(walk.fell ? " FELL" : walk.arrived < 0 ? String.format(" STUCK at %.1f %.1f %.1f", on.x, on.y, on.z) : " " + walk.arrived + " ticks")
                    .append(" (").append(walk.tries).append(" tries, ").append(walk.noWay).append(" without a way)");
                good &= walk.arrived >= 0 || ANGLES[i][0] != 0;
                walk.pig.setDead();
            }
            VS2Port.LOGGER.info("[mob test] turned {}, tilted {}:{}", ANGLES[i][0], ANGLES[i][1], pigs);
        }
        VS2Port.LOGGER.info("[mob test] {}", good ? "PASSED" : "FAILED");
        result = good;
    }
}
