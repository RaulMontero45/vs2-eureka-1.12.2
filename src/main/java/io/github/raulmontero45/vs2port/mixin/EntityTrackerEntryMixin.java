package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.entity.EntityTracker;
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

    /** Where it is now, because where the players last saw it may still be among a ship's blocks. */
    @ModifyExpressionValue(method = "isVisibleTo", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityTrackerEntry;encodedPosX:J"))
    private long vs2port$nowX(long old) { return EntityTracker.getPositionLong(((EntityTrackerEntry) (Object) this).getTrackedEntity().posX); }

    @ModifyExpressionValue(method = "isVisibleTo", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityTrackerEntry;encodedPosZ:J"))
    private long vs2port$nowZ(long old) { return EntityTracker.getPositionLong(((EntityTrackerEntry) (Object) this).getTrackedEntity().posZ); }
}
