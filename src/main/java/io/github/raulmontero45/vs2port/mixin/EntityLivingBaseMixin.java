package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseMixin {

    /** Translated from VS2's ladders. */
    @Inject(method = "isOnLadder", at = @At("RETURN"), cancellable = true)
    private void vs2port$climbOnShips(CallbackInfoReturnable<Boolean> cir) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (cir.getReturnValue() || self instanceof EntityPlayer && ((EntityPlayer) self).isSpectator()) return;
        // Slightly higher, because someone on deck can be a hair below the top of its blocks
        for (Vec3d at : ShipBlocksNearby.toNearbyShips(self.world, self.posX, self.getEntityBoundingBox().minY + 0.01, self.posZ, 1)) {
            BlockPos pos = new BlockPos(at);
            if (ForgeHooks.isLivingOnLadder(self.world.getBlockState(pos), self.world, pos, self)) cir.setReturnValue(true);
        }
    }

    /** Ice on ships is slippery. */
    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$slideOnShips(World world, BlockPos pos, Operation<IBlockState> original) {
        Entity self = (Entity) (Object) this;
        BlockPos onShip = ShipBlocksNearby.standingOn(world, self.posX, self.getEntityBoundingBox().minY - 0.5, self.posZ);
        return original.call(world, onShip == null ? pos : onShip);
    }

    /** Who leaves the seat stays there. The game would look for solid ground nearby, and doesn't know the ship. */
    @Inject(method = "dismountEntity", at = @At("HEAD"), cancellable = true)
    private void vs2port$leaveSeat(Entity vehicle, CallbackInfo ci) {
        if (!(vehicle instanceof ShipSeat)) return;
        ((Entity) (Object) this).setPositionAndUpdate(vehicle.posX, vehicle.posY + 0.05, vehicle.posZ);
        ci.cancel();
    }

    /** Who stands on a ship moves with it, see ShipDragger. */
    @Inject(method = "setPositionAndRotationDirect", at = @At("HEAD"), cancellable = true)
    private void vs2port$stayOnShip(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport, CallbackInfo ci) {
        if (((ShipRider) this).vs2port$getSpot() == null) return;
        ((Entity) (Object) this).rotationPitch = pitch;
        ci.cancel();
    }
}
