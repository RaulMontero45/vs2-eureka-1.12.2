package io.github.raulmontero45.vs2port.block;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipPhysics;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.internal.joints.VSJointPose;
import org.valkyrienskies.core.internal.joints.VSRevoluteJoint;

/**
 * From VS2's TestHingeBlockEntity. Only remembers the block that hangs on it, and works out the rest from its own place, so
 * that it also holds after it became part of a ship.
 */
public final class HingeTile extends TileEntity implements ITickable {

    /** Among its ship's own blocks. Null if nothing hangs here yet. */
    private BlockPos other;
    private boolean join;
    private volatile Integer joint;

    void attach(WorldServer world) {
        if (other != null) return;
        // From the center of this block to where they touch
        Quaterniond turned = turned();
        Vector3d touch = turned.transform(new Vector3d(0, 0.5, 0)).add(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Vector3d center = turned.transform(new Vector3d(0, 0.5, 0)).add(touch);
        other = ShipBuilder.buildAt(CoreManager.ships().getShips(), world, Blocks.IRON_BLOCK.getDefaultState(), center, Ships.owning(world, pos));
        join = true;
        markDirty();
    }

    /** The code is for hinges that point up. This turns them to where this one points. */
    private Quaterniond turned() {
        IBlockState state = world.getBlockState(pos);
        EnumFacing facing = state.getBlock() == DebugBlocks.HINGE ? state.getValue(DebugBlocks.Facing.FACING) : EnumFacing.UP;
        double quarter = Math.PI / 2;
        return switch (facing) {
            case DOWN -> new Quaterniond().rotateX(Math.PI);
            case NORTH -> new Quaterniond().rotateY(Math.PI).rotateX(quarter);
            case EAST -> new Quaterniond().rotateY(quarter).rotateX(quarter);
            case SOUTH -> new Quaterniond().rotateX(quarter);
            case WEST -> new Quaterniond().rotateY(3 * quarter).rotateX(quarter);
            case UP -> new Quaterniond();
        };
    }

    @Override
    public void update() {
        if (world.isRemote || !join) return;
        join = false;
        Ship hanging = other == null ? null : Ships.owning(world, other);
        if (hanging == null) {
            other = null;
            return;
        }
        Ship own = Ships.owning(world, pos);
        Quaterniond turned = turned();
        Vector3d here = turned.transform(new Vector3d(0, 0.5, 0)).add(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Vector3d there = turned.transform(new Vector3d(0, -0.5, 0)).add(other.getX() + 0.5, other.getY() + 0.5, other.getZ() + 0.5);
        // Hinges turn around the x axis, and this one shall turn around y
        Quaterniond axis = turned.rotateZ(Math.PI / 2, new Quaterniond()).normalize();
        VSRevoluteJoint hinge = new VSRevoluteJoint(own == null ? null : own.getId(), new VSJointPose(here, axis), hanging.getId(), new VSJointPose(there, axis),
            null, 1.0E-10, null, null, null, null, true);
        ShipPhysics.of(ShipServer.dimensionId(world)).addJoint(hinge, 4, id -> {
            joint = id;
            // The block may have gone while this waited
            if (isInvalid()) release();
        });
    }

    public Integer getJoint() { return joint; }
    public BlockPos getOther() { return other; }

    private void release() {
        Integer id = joint;
        joint = null;
        if (id != null) ShipPhysics.of(ShipServer.dimensionId(world)).removeJoint(id);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (!world.isRemote) release();
    }

    @Override
    public void onChunkUnload() { if (!world.isRemote) release(); }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        if (other != null) tag.setLong("other", other.toLong());
        return super.writeToNBT(tag);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        other = tag.hasKey("other") ? BlockPos.fromLong(tag.getLong("other")) : null;
        join = other != null;
    }
}
