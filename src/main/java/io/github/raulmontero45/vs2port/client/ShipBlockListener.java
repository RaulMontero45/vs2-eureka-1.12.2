package io.github.raulmontero45.vs2port.client;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;

/** Tells the {@link ShipRenderer} which blocks look different now. */
public final class ShipBlockListener implements IWorldEventListener {

    @Override
    public void notifyBlockUpdate(World world, BlockPos pos, IBlockState before, IBlockState after, int flags) { changed(pos); }

    @Override public void notifyLightSet(BlockPos pos) { changed(pos); }

    @Override
    public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
        ShipRenderer.INSTANCE.blocksChanged(x1, y1, z1, x2, y2, z2);
    }

    private static void changed(BlockPos pos) {
        ShipRenderer.INSTANCE.blocksChanged(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
    }

    @Override public void playSoundToAllNearExcept(EntityPlayer player, SoundEvent sound, SoundCategory category, double x, double y, double z, float volume, float pitch) { }
    @Override public void playRecord(SoundEvent sound, BlockPos pos) { }
    @Override public void spawnParticle(int id, boolean ignoreRange, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, int... parameters) { }
    @Override public void spawnParticle(int id, boolean ignoreRange, boolean minimize, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, int... parameters) { }
    @Override public void onEntityAdded(Entity entity) { }
    @Override public void onEntityRemoved(Entity entity) { }
    @Override public void broadcastSound(int id, BlockPos pos, int data) { }
    @Override public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) { }
    @Override public void sendBlockBreakProgress(int breakerId, BlockPos pos, int progress) { ShipRenderer.INSTANCE.crack(breakerId, pos, progress); }
}
