package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.ship.SealedAir;
import java.util.Random;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No bubbles and water sounds in dry rooms of ships. From VS2's submarines. */
@Mixin(BlockLiquid.class)
public abstract class BlockLiquidMixin {

    @Inject(method = "randomDisplayTick", at = @At("HEAD"), cancellable = true)
    private void vs2port$quietInSealedAir(IBlockState state, World world, BlockPos pos, Random random, CallbackInfo ci) {
        if (state.getMaterial() == Material.WATER && SealedAir.isInRoom(world, pos)) ci.cancel();
    }
}
