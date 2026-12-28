package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.client.ShipViewTest;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTorch;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;
import org.joml.primitives.AABBic;
import org.joml.Vector3i;
import org.valkyrienskies.core.api.ships.ServerShip;

/**
 * Checks real ships in a flat world, where the ground's surface is at y=4. Runs on the server, one step per tick.
 * The first visit builds and drops ships, the second checks that they came back after closing the world.
 */
final class ShipTest {

    private static final int MAX_TICKS = 600;
    private static final double GROUND = 4;

    private final WorldServer world;
    private final ShipServer ships;
    private final BlockPos center;
    private final boolean secondVisit;
    private int step;
    private int ticks;
    private int resting;
    private Vector3d last = new Vector3d();
    private ServerShip block;
    private ServerShip raft;
    private BlockPos raftHome;

    ShipTest(MinecraftServer server, boolean secondVisit) {
        world = server.getWorld(0);
        ships = CoreManager.ships();
        this.secondVisit = secondVisit;
        BlockPos player = server.getPlayerList().getPlayers().get(0).getPosition();
        center = new BlockPos(player.getX(), 0, player.getZ());
    }

    /** Returns null while running, then whether everything passed. */
    Boolean tick() {
        try {
            ticks++;
            if (ticks > MAX_TICKS) {
                check(false, "step " + step + " finished in time" + (block == null ? "" : ", block at " + at(block)) + (raft == null ? "" : ", raft at " + at(raft)));
            }
            return secondVisit ? tickSecondVisit() : tickFirstVisit();
        } catch (Failure | RuntimeException e) {
            VS2Port.LOGGER.error("[ship test] FAILED", e);
            return false;
        }
    }

    private Boolean tickFirstVisit() throws Failure {
        switch (step) {
            case 0: {
                BlockPos pos = center.add(6, 14, 0);
                world.setBlockState(pos, Blocks.STONE.getDefaultState());
                MinecraftServer server = world.getMinecraftServer();
                String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
                check(server.getCommandManager().executeCommand(server, "vs2 make " + at) == 1, "/vs2 make works");
                check(server.getCommandManager().executeCommand(server, "vs2 list") == 1, "/vs2 list works");
                block = ships.getShips().getAllShips().iterator().next();
                check(world.isAirBlock(pos), "the block left the world");
                check(world.getBlockState(home(block)).getBlock() == Blocks.STONE, "the block is where ship blocks are kept");
                near(block.getInertiaData().getMass(), 2500, 1, "weight of a stone block");
                near(at(block).y, 14.5, 0.01, "height of the new ship");
                return next();
            }
            case 1:
                if (!rests(block)) return null;
                near(at(block).y, GROUND + 0.5, 0.1, "height after landing on the ground");
                for (BlockPos pos : BlockPos.getAllInBox(center.add(4, 1, -2), center.add(8, 3, 2))) world.setBlockToAir(pos);
                return next();
            case 2:
                if (at(block).y > GROUND || !rests(block)) return null;
                near(at(block).y, 1.5, 0.1, "height after digging the ground away below it");
                buildRaft();
                return next();
            case 3:
                if (!rests(raft)) return null;
                near(inWorld(raft, raftHome).y, GROUND + 0.5, 0.15, "height of the landed raft's floor");
                checkRaft();
                return finish("block " + block.getId() + " and raft " + raft.getId() + " fell, landed and kept their blocks");
            default:
                throw new IllegalStateException();
        }
    }

    /** A 3x3 floor of planks with a chest, a stair and a torch hanging on a post. */
    private void buildRaft() throws Failure {
        BlockPos middle = center.add(-8, 12, 0);
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-1, 0, -1), middle.add(1, 0, 1))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        world.setBlockState(middle.up(), Blocks.CHEST.getDefaultState());
        ((TileEntityChest) world.getTileEntity(middle.up())).setInventorySlotContents(5, new ItemStack(Items.DIAMOND, 7));
        world.setBlockState(middle.add(1, 1, 1), Blocks.OAK_STAIRS.getDefaultState().withProperty(BlockStairs.FACING, EnumFacing.WEST));
        world.setBlockState(middle.add(-1, 1, -1), Blocks.LOG.getDefaultState());
        world.setBlockState(middle.add(0, 1, -1), Blocks.TORCH.getDefaultState().withProperty(BlockTorch.FACING, EnumFacing.EAST));
        raft = ShipBuilder.build(ships.getShips(), world, middle.add(-1, 0, -1), middle.add(1, 1, 1));
        // The box is 2 high, and its middle is rounded down to the floor
        raftHome = home(raft);
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-1, 0, -1), middle.add(1, 1, 1))) check(world.isAirBlock(pos), "the raft left the world");
        check(inWorld(raft, raftHome).distance(middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5) < 0.01,
            "the raft appears where it was built, not at " + inWorld(raft, raftHome));
        near(raft.getInertiaData().getMass(), 9 * 500 + 1000 * 0.669921875 + 375 + 800 + 5, 1, "weight of the raft");
        List<EntityItem> spilled = world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(middle).grow(8));
        check(spilled.isEmpty(), "nothing dropped as an item: " + spilled);
        checkRaft();
    }

    private void checkRaft() throws Failure {
        is(raftHome, Blocks.PLANKS);
        is(raftHome.add(1, 1, 1), Blocks.OAK_STAIRS);
        is(raftHome.add(-1, 1, -1), Blocks.LOG);
        is(raftHome.add(0, 1, -1), Blocks.TORCH);
        is(raftHome.up(), Blocks.CHEST);
        ItemStack diamonds = ((TileEntityChest) world.getTileEntity(raftHome.up())).getStackInSlot(5);
        check(diamonds.getItem() == Items.DIAMOND && diamonds.getCount() == 7, "the chest still has its 7 diamonds: " + diamonds);
    }

    /** Server thread. Puts the player in front of the ships and changes a block for the view test to look for. */
    void prepareView() {
        world.setBlockState(changedBlock(), Blocks.GOLD_BLOCK.getDefaultState());
        // A normal chest, to compare the one on the raft with
        world.setBlockState(new BlockPos(center.getX() - 4, 4, center.getZ() + 1), Blocks.CHEST.getDefaultState());
        EntityPlayerMP player = world.getMinecraftServer().getPlayerList().getPlayers().get(0);
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(center.getX() - 7.5, 7, center.getZ() + 5.5, 180, 40);
    }

    /** Server thread. Where two opposite corners of each ship are right now, which also gives away a wrong rotation. */
    Map<Long, ShipViewTest.Corners> corners() {
        Map<Long, ShipViewTest.Corners> corners = new HashMap<>();
        for (ServerShip ship : ships.getShips().getAllShips()) {
            AABBic box = ship.getShipAABB();
            if (box != null) corners.put(ship.getId(), new ShipViewTest.Corners(ship.getShipToWorld(),
                new Vector3d(box.minX(), box.minY(), box.minZ()), new Vector3d(box.maxX(), box.maxY(), box.maxZ())));
        }
        return corners;
    }

    BlockPos raftFloor() { return raftHome; }

    /** A corner of the raft's floor. */
    BlockPos changedBlock() { return raftHome.add(1, 0, 1); }

    private Boolean tickSecondVisit() throws Failure {
        if (step == 0) {
            Iterator<ServerShip> all = ships.getShips().getAllShips().iterator();
            while (all.hasNext()) {
                ServerShip ship = all.next();
                if (world.getBlockState(home(ship)).getBlock() == Blocks.STONE) block = ship;
                else raft = ship;
            }
            check(block != null && raft != null, "both ships came back");
            raftHome = home(raft);
            near(at(block).y, 1.5, 0.1, "saved height of the block");
            near(inWorld(raft, raftHome).y, GROUND + 0.5, 0.15, "saved height of the raft");
            near(block.getInertiaData().getMass(), 2500, 1, "saved weight of the block");
            checkRaft();
            return next();
        }
        // Long enough for them to fall through the ground, if the core had lost the ground or the ships' own blocks
        if (ticks < 100 || !rests(raft)) return null;
        near(at(block).y, 1.5, 0.1, "height of the block a while later");
        near(inWorld(raft, raftHome).y, GROUND + 0.5, 0.15, "height of the raft a while later");
        return finish("both ships came back after closing the world, and stayed in place");
    }

    private Boolean next() {
        VS2Port.LOGGER.info("[ship test] step {} done after {} ticks", step, ticks);
        step++;
        ticks = 0;
        resting = 0;
        return null;
    }

    private static Boolean finish(String result) {
        VS2Port.LOGGER.info("[ship test] PASSED: {}", result);
        return true;
    }

    private boolean rests(ServerShip ship) {
        if (ticks % 20 == 0) VS2Port.LOGGER.info("[ship test] tick {}: ship {} at y={}", ticks, ship.getId(), String.format("%.3f", at(ship).y));
        // Not in the first ticks, because a new ship hangs still until its blocks are loaded
        resting = ticks > 20 && at(ship).distance(last) < 0.002 ? resting + 1 : 0;
        last = at(ship);
        return resting >= 20;
    }

    private static Vector3d at(ServerShip ship) { return new Vector3d(ship.getTransform().getPositionInWorld()); }

    private static BlockPos home(ServerShip ship) {
        Vector3i home = ship.getChunkClaim().getCenterBlockCoordinates(ShipServer.Y_RANGE, new Vector3i());
        return new BlockPos(home.x, home.y, home.z);
    }

    private static Vector3d inWorld(ServerShip ship, BlockPos pos) {
        return ship.getTransform().getShipToWorld().transformPosition(new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
    }

    private void is(BlockPos pos, Block expected) throws Failure {
        check(world.getBlockState(pos).getBlock() == expected, expected.getRegistryName() + " is on the ship, not " + world.getBlockState(pos));
    }

    private static void near(double actual, double expected, double tolerance, String what) throws Failure {
        check(Math.abs(actual - expected) <= tolerance, String.format("%s should be %.2f, is %.3f", what, expected, actual));
    }

    private static void check(boolean ok, String what) throws Failure {
        if (!ok) throw new Failure(what);
    }

    private static final class Failure extends Exception {
        Failure(String what) { super("Not true: " + what); }
    }
}
