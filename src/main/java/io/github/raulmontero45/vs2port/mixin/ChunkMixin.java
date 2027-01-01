package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipyardChunk;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.client.ShipClient;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Casts instead of using @Shadow, because the build doesn't translate shadowed names for the released game. */
@Mixin(Chunk.class)
public abstract class ChunkMixin implements ShipyardChunk {

    private boolean vs2port$new;

    @Override public boolean vs2port$isNew() { return vs2port$new; }
    @Override public void vs2port$setNew(boolean isNew) { vs2port$new = isNew; }


    /** Every block change in the game ends up here. The result is the old block, or null if nothing changed. */
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void vs2port$tellCore(BlockPos pos, IBlockState state, CallbackInfoReturnable<IBlockState> cir) {
        World world = ((Chunk) (Object) this).getWorld();
        if (cir.getReturnValue() == null) return;
        if (world.isRemote) ShipClient.blockChanged(world, pos, cir.getReturnValue(), state);
        else CoreManager.blockChanged(world, pos, cir.getReturnValue(), state);
    }

    /** Trees and villages must not appear among the ships. */
    @Inject(method = "populate(Lnet/minecraft/world/gen/IChunkGenerator;)V", at = @At("HEAD"), cancellable = true)
    private void vs2port$keepShipyardEmpty(IChunkGenerator generator, CallbackInfo ci) {
        Chunk self = (Chunk) (Object) this;
        if (CoreManager.isShipyard(self.x, self.z)) ci.cancel();
    }
}
