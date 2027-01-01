package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.client.ShipEffects;
import io.github.raulmontero45.vs2port.ship.ShipMachines;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldClient.class)
public abstract class WorldClientMixin {

    /** When the game stutters, a block that a piston moved may arrive before the push, and would end up around the player. */
    @Inject(method = "invalidateRegionAndSetBlock", at = @At("HEAD"))
    private void vs2port$pushFirst(BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (state.getBlock() != Blocks.PISTON_EXTENSION) ShipMachines.finishPush((WorldClient) (Object) this, pos);
    }

    /** Torches burn and furnaces crackle on ships too. */
    @Inject(method = "doVoidFogParticles", at = @At("TAIL"))
    private void vs2port$animateShips(int x, int y, int z, CallbackInfo ci) { ShipEffects.animate((WorldClient) (Object) this); }
}
