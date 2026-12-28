package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityTrackerEntry;
import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item frames, paintings and leash knots stay among the ship's blocks, so whoever sees those also sees them. */
@Mixin(EntityTrackerEntry.class)
public abstract class EntityTrackerEntryMixin {

    @Inject(method = "isVisibleTo", at = @At("HEAD"), cancellable = true)
    private void vs2port$onShip(EntityPlayerMP player, CallbackInfoReturnable<Boolean> cir) {
        Entity entity = ((EntityTrackerEntry) (Object) this).getTrackedEntity();
        if (!CoreManager.isShipyard((int) Math.floor(entity.posX) >> 4, (int) Math.floor(entity.posZ) >> 4)) return;
        cir.setReturnValue(player.getServerWorld().getPlayerChunkMap().isPlayerWatchingChunk(player, entity.chunkCoordX, entity.chunkCoordZ));
    }
}
