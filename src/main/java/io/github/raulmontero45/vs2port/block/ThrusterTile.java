package io.github.raulmontero45.vs2port.block;

import io.github.raulmontero45.vs2port.api.PhysicsTile;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.world.PhysLevel;

/** From VS2's TestThrusterBlockEntity. */
public final class ThrusterTile extends PhysicsTile {

    /** Null while it is off. */
    private volatile EnumFacing pushing;

    @Override public void onLoad() { read(); }

    void read() {
        IBlockState state = world.getBlockState(pos);
        pushing = state.getBlock() == DebugBlocks.THRUSTER && state.getValue(ThrusterBlock.POWERED) ? state.getValue(BlockDirectional.FACING) : null;
    }

    @Override
    public void physTick(PhysShip ship, PhysLevel level) {
        EnumFacing to = pushing;
        if (to == null || ship == null) return;
        ship.applyModelForce(new Vector3d(to.getXOffset(), to.getYOffset(), to.getZOffset()).mul(100000), new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
    }

    @Override public boolean shouldRefresh(World world, BlockPos pos, IBlockState before, IBlockState after) { return before.getBlock() != after.getBlock(); }
}
