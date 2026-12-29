package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.util.math.AxisAlignedBB;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityPlayer.class)
public abstract class EntityPlayerMixin {

    /** What someone drops on a moving ship moves with it. From VS2's thrown_velocity. */
    @Inject(method = "dropItem(Lnet/minecraft/item/ItemStack;ZZ)Lnet/minecraft/entity/item/EntityItem;", at = @At("RETURN"))
    private void vs2port$dropOnShip(ItemStack stack, boolean anywhere, boolean trace, CallbackInfoReturnable<EntityItem> cir) {
        if (cir.getReturnValue() == null) return;
        ((ShipRider) cir.getReturnValue()).vs2port$setShip(ShipRider.shipOf((EntityPlayer) (Object) this));
        ((ShipRider) cir.getReturnValue()).vs2port$setTicksSinceTouch(0);
    }

    /** Who rides something picks up what is near either of them. From VS2's huge_bounding_box_fix. */
    @ModifyExpressionValue(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$seatInWorld(AxisAlignedBB box) { return ShipBlocksNearby.toWorld(((EntityPlayer) (Object) this).world, box); }

    // Beds on ships. From VS2's bed_fix

    @Inject(method = "bedInRange", at = @At("RETURN"), cancellable = true)
    private void vs2port$reachShipBed(BlockPos bed, EnumFacing facing, CallbackInfoReturnable<Boolean> cir) {
        EntityPlayer self = (EntityPlayer) (Object) this;
        if (cir.getReturnValue() || Ships.owning(self.world, bed) == null) return;
        Vec3d at = ShipEntities.toWorld(self.world, bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5);
        cir.setReturnValue(Math.abs(self.posX - at.x) <= 3 && Math.abs(self.posY - at.y) <= 2 && Math.abs(self.posZ - at.z) <= 3);
    }

    /** Who sleeps or wakes up is where the bed appears. */
    @WrapOperation(method = {"trySleep", "wakeUpPlayer"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;setPosition(DDD)V"))
    private void vs2port$lieOnShip(EntityPlayer self, double x, double y, double z, Operation<Void> original) {
        Vec3d at = ShipEntities.toWorld(self.world, x, y, z);
        original.call(self, at.x, at.y, at.z);
    }
}
