package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ShipItems;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.api.ShipPhysics;
import io.github.raulmontero45.vs2port.block.DebugBlocks;
import io.github.raulmontero45.vs2port.block.HingeTile;
import io.github.raulmontero45.vs2port.block.SphereEntity;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.ServerShip;

/** VS2's blocks for trying things out, joints, balls and the perf-test command. */
public final class BlocksTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-700, 180, 300);
    private final List<ServerShip> mine = new ArrayList<>();
    private ServerShip ship;
    private ServerShip plain;
    private BlockPos block;
    private double speed;
    private SphereEntity ball;

    public BlocksTest() {
        super("blocks test");
        steps.add(() -> {
            hover(AT.getX() + 5.5, AT.getY() + 8, AT.getZ() - 8.5, 0, 40);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { thruster(); return true; });
        steps.add(() -> waited > 60);
        steps.add(() -> { near(ship.getVelocity().length(), 0, "the speed of a ship with a levitator"); world.setBlockState(block, Blocks.REDSTONE_BLOCK.getDefaultState()); return true; });
        // The physics can be behind on a busy computer
        steps.add(() -> waited > 10 && ship.getVelocity().z() > 1 || waited > 60);
        steps.add(() -> { say(ship.getVelocity().z() > 1, "the thruster pushes: " + ship.getVelocity()); world.setBlockToAir(block); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { speed = ship.getVelocity().z(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { say(ship.getVelocity().z() <= speed + 0.01, "and stops without a signal: " + speed + ", then " + ship.getVelocity().z()); clear(); wings(); return true; });
        // A ship that was only just made isn't in the physics yet, and what pushes it is lost, like in VS2
        steps.add(() -> waited > 10);
        steps.add(() -> { fly(plain); fly(ship); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { wingsEnd(); return true; });
        for (EnumFacing facing : EnumFacing.VALUES) hinge(facing, false);
        hinge(EnumFacing.UP, true);
        hinge(EnumFacing.EAST, true);
        steps.add(() -> { chair(); return true; });
        steps.add(() -> waited > 5);
        steps.add(() -> { say(player.getRidingEntity() instanceof ShipSeat, "sits on the chair"); player.dismountRidingEntity(); clear(); return true; });
        steps.add(() -> { ball(); return true; });
        steps.add(() -> waited > 80);
        steps.add(() -> { ballEnd(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { picture(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { ball.setDead(); clear(); perf("spawn-ship-cube 3", 27); perf("jenga 4", 12); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { clear(); return true; });
    }

    private ServerShip make(BlockPos from, IBlockState... row) {
        List<BlockPos> all = new ArrayList<>();
        for (IBlockState state : row) {
            BlockPos pos = from.add(0, 0, all.size());
            world.setBlockState(pos, state);
            all.add(pos);
        }
        ServerShip made = (ServerShip) ShipApi.makeShip(world, all);
        mine.add(made);
        block = new BlockPos(ShipApi.toShip(made, new Vec3d(from).add(0.5, 0.5, 0.5)));
        return made;
    }

    private void clear() {
        for (ServerShip one : mine) ShipBuilder.delete(CoreManager.ships(), world, one, true, false);
        mine.clear();
    }

    private static IBlockState facing(Block block, EnumFacing facing) { return block.getDefaultState().withProperty(BlockDirectional.FACING, facing); }

    private void thruster() {
        ship = make(AT, facing(DebugBlocks.THRUSTER, EnumFacing.SOUTH), Blocks.GOLD_BLOCK.getDefaultState(), DebugBlocks.ANTIGRAV.getDefaultState());
        block = block.north();
    }

    /** Up to 20 blocks a second within one physics tick. */
    private void fly(ServerShip one) {
        ShipPhysics.of(one.getChunkClaimDimension()).push(one.getId(), s -> s.applyWorldForceToBodyPos(new Vector3d(0, 0, s.getMass() * 20 * 60), new Vector3d()));
    }

    /** A wing's front is up and it flies ahead. Its angle must carry it. */
    private void wings() {
        ship = make(AT, facing(DebugBlocks.WING, EnumFacing.UP), facing(DebugBlocks.WING, EnumFacing.UP), facing(DebugBlocks.WING, EnumFacing.UP));
        BlockPos wing = block;
        plain = make(AT.add(5, 0, 0), Blocks.IRON_BLOCK.getDefaultState());
        block = wing;
    }

    private Object wingAt(BlockPos pos) {
        LoadedServerShip loaded = CoreManager.ships().getShips().getLoadedShips().getById(ship.getId());
        return loaded.getWingManager().getWing(loaded.getWingManager().getFirstWingGroupId(), pos.getX(), pos.getY(), pos.getZ());
    }

    private void wingsEnd() {
        say(wingAt(block) != null, "the core knows the wing: " + wingAt(block));
        say(ship.getVelocity().y() > plain.getVelocity().y() + 0.5, "wings carry: " + ship.getVelocity() + ", without " + plain.getVelocity());
        world.setBlockState(block, Blocks.IRON_BLOCK.getDefaultState());
        speed = -1;
        steps.set(step + 1, wrap(steps.get(step + 1), () -> say(wingAt(block) == null, "and forgets it when it is gone")));
    }

    private java.util.function.BooleanSupplier wrap(java.util.function.BooleanSupplier next, Runnable first) {
        boolean[] done = {false};
        return () -> {
            if (!done[0]) { first.run(); done[0] = true; clear(); }
            return next.getAsBoolean();
        };
    }

    private HingeTile tile() { return (HingeTile) world.getTileEntity(block); }

    /** How far the hanging block is from its place. */
    private double off() {
        IBlockState state = world.getBlockState(block);
        EnumFacing to = state.getValue(BlockDirectional.FACING);
        Vec3d wanted = ShipApi.toWorld(world, new Vec3d(block).add(0.5 + to.getXOffset(), 0.5 + to.getYOffset(), 0.5 + to.getZOffset()));
        return wanted.distanceTo(ShipApi.toWorld(ship, new Vec3d(tile().getOther()).add(0.5, 0.5, 0.5)));
    }

    private void hinge(EnumFacing facing, boolean onShip) {
        String name = "hinge " + facing + (onShip ? " on a ship" : "");
        Vector3d axis = new Vector3d(facing.getXOffset(), facing.getYOffset(), facing.getZOffset());
        steps.add(() -> {
            block = AT;
            world.setBlockState(AT, facing(DebugBlocks.HINGE, facing));
            if (onShip) make(AT, facing(DebugBlocks.HINGE, facing)).setStatic(true);
            Block hinge = world.getBlockState(block).getBlock();
            for (int i = 0; i < 2; i++) hinge.onBlockActivated(world, block, world.getBlockState(block), player, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
            ship = at(world, tile().getOther());
            mine.add(ship);
            say(off() < 0.01, name + ": the new block is in its place, off by " + off());
            return true;
        });
        steps.add(() -> {
            ShipPhysics.of(ship.getChunkClaimDimension()).push(ship.getId(), s -> s.applyWorldTorque(new Vector3d(axis).mul(2000)));
            // The core holds new ships with joints still for 5 seconds
            return waited > 30 && ship.getAngularVelocity().dot(axis) > 0.25 || waited > 250;
        });
        steps.add(() -> {
            say(tile().getJoint() != null && off() < 0.1, name + ": holds, off by " + off());
            double turning = ship.getAngularVelocity().dot(axis);
            say(turning > 0.25 && new Vector3d(axis).mul(turning).sub(ship.getAngularVelocity()).length() < 0.3, name + ": turns around its axis: " + ship.getAngularVelocity());
            // As if the world was saved and opened again
            NBTTagCompound saved = tile().writeToNBT(new NBTTagCompound());
            world.removeTileEntity(block);
            world.setTileEntity(block, TileEntity.create(world, saved));
            return true;
        });
        steps.add(() -> waited > 30);
        steps.add(() -> {
            say(tile().getJoint() != null && off() < 0.1, name + ": holds after loading, off by " + off());
            say(ShipPhysics.of(ship.getChunkClaimDimension()).getJointsOf(ship.getId()).size() == 1, name + ": one joint: " + ShipPhysics.of(ship.getChunkClaimDimension()).getJointsOf(ship.getId()));
            world.setBlockToAir(block);
            return true;
        });
        steps.add(() -> waited > 20 && ship.getVelocity().y() < -1 || waited > 250);
        steps.add(() -> {
            say(ship.getVelocity().y() < -1, name + ": falls without it: " + ship.getVelocity().y());
            clear();
            return true;
        });
    }

    private void chair() {
        ship = make(AT, Blocks.PLANKS.getDefaultState(), facing(DebugBlocks.CHAIR, EnumFacing.NORTH));
        ship.setStatic(true);
        BlockPos chair = block.south();
        world.getBlockState(chair).getBlock().onBlockActivated(world, chair, world.getBlockState(chair), player, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
    }

    private void ball() {
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(0, -1, 0), AT.add(8, -1, 4))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        world.setBlockState(AT.add(4, 2, 2), Blocks.GLASS.getDefaultState());
        ItemStack stack = new ItemStack(ShipItems.PHYSICS_ENTITY_CREATOR);
        stack.getItem().onItemUse(player, world, AT.add(4, 2, 2), EnumHand.MAIN_HAND, EnumFacing.DOWN, 0.5F, 0, 0.5F);
        ball = world.getEntities(SphereEntity.class, e -> true).get(0);
        near(ball.posY, AT.getY() + 1.5, "the ball's height at first");
        Block[] show = {DebugBlocks.THRUSTER, DebugBlocks.WING, DebugBlocks.FLAP, DebugBlocks.CHAIR, DebugBlocks.HINGE, DebugBlocks.ANTIGRAV};
        for (int i = 0; i < show.length; i++) world.setBlockState(AT.add(i + 1, 0, 0), show[i].getStateFromMeta(show[i] == DebugBlocks.HINGE ? 1 : show[i] == DebugBlocks.ANTIGRAV ? 0 : 2));
    }

    private void ballEnd() {
        near(ball.posY, AT.getY() + 0.5, "the ball's height on the floor");
        world.setBlockToAir(AT.add(4, 2, 2));
        NBTTagCompound saved = new NBTTagCompound();
        ball.writeToNBT(saved);
        ball.setDead();
        ball = null;
        saved.setUniqueId("UUID", java.util.UUID.randomUUID());
        SphereEntity again = new SphereEntity(world);
        again.readFromNBT(saved);
        again.setPosition(again.posX - 3, again.posY, again.posZ);
        say(world.spawnEntity(again), "a saved ball comes back");
        ball = again;
        hover(AT.getX() + 4, AT.getY() + 2.5, AT.getZ() - 3, 0, 40);
    }

    private void picture() {
        near(ball.posX, AT.getX() + 4.5, "its place after loading, which the physics know");
        near(ball.posY, AT.getY() + 0.5, "its height after loading");
        SphereEntity shown = (SphereEntity) Minecraft.getMinecraft().world.getEntityByID(ball.getEntityId());
        say(shown != null && shown.getRenderTransform() != null, "the player's game sees it: " + (shown == null ? null : shown.getRenderTransform()));
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> ScreenShotHelper.saveScreenshot(mc.gameDir, "blocks-test.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()));
    }

    private void perf(String what, int wanted) {
        long before = shipCount();
        ServerShip last = newest();
        hover(AT.getX() + 5.5, AT.getY() + 20, AT.getZ() + 0.5, 0, -30);
        String text = answer("vs perf-test " + what);
        say(shipCount() - before == wanted, "perf-test " + what + ": " + text);
        for (ServerShip one : CoreManager.ships().getShips().getAllShips()) if (last == null || one.getId() > last.getId()) mine.add(one);
    }
}
