package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The place where ship blocks are kept may be outside. From VS2's world_border. */
@Mixin(WorldBorder.class)
public abstract class WorldBorderMixin {

    @Inject(method = "contains(Lnet/minecraft/util/math/BlockPos;)Z", at = @At("RETURN"), cancellable = true)
    private void vs2port$shipBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4)) cir.setReturnValue(true);
    }

    @Inject(method = "contains(Lnet/minecraft/util/math/ChunkPos;)Z", at = @At("RETURN"), cancellable = true)
    private void vs2port$shipChunk(ChunkPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (CoreManager.isShipyard(pos.x, pos.z)) cir.setReturnValue(true);
    }

    @Inject(method = "contains(Lnet/minecraft/util/math/AxisAlignedBB;)Z", at = @At("RETURN"), cancellable = true)
    private void vs2port$shipBox(AxisAlignedBB box, CallbackInfoReturnable<Boolean> cir) {
        if (CoreManager.isShipyard(MathHelper.floor(box.minX) >> 4, MathHelper.floor(box.minZ) >> 4)
            && CoreManager.isShipyard(MathHelper.floor(box.maxX) >> 4, MathHelper.floor(box.maxZ) >> 4)) cir.setReturnValue(true);
    }
}
