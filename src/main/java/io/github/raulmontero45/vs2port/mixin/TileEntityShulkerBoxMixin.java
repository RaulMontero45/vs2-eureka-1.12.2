package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.raulmontero45.vs2port.ship.ShipMachines;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.valkyrienskies.core.api.ships.Ship;

/** Shulker boxes on ships push who stands there. Without this, one that opens sideways stops the game. */
@Mixin(TileEntityShulkerBox.class)
public abstract class TileEntityShulkerBoxMixin {

    @WrapOperation(method = "moveCollidedEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$whereOnShip(Entity entity, Operation<AxisAlignedBB> original) { return ShipMachines.box(((TileEntityShulkerBox) (Object) this).getWorld(), ((TileEntityShulkerBox) (Object) this).getPos(), entity, original.call(entity)); }

    @WrapOperation(method = "moveCollidedEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;move(Lnet/minecraft/entity/MoverType;DDD)V"))
    private void vs2port$pushAlongShip(Entity entity, MoverType type, double x, double y, double z, Operation<Void> original, @Local(ordinal = 0) AxisAlignedBB lid) {
        TileEntityShulkerBox self = (TileEntityShulkerBox) (Object) this;
        Ship ship = ShipMachines.between(self.getWorld(), self.getPos(), entity);
        if (ship == null) {
            original.call(entity, type, x, y, z);
            return;
        }
        if (!ShipMachines.box(self.getWorld(), self.getPos(), entity, entity.getEntityBoundingBox()).intersects(lid)) return;
        Vec3d way = ShipMachines.toWorld(ship, x, y, z);
        original.call(entity, type, way.x, way.y, way.z);
    }
}
