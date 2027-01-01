package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.raulmontero45.vs2port.ship.ShipMachines;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.tileentity.TileEntityPiston;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.valkyrienskies.core.api.ships.Ship;

/** Pistons on ships push who stands there. */
@Mixin(TileEntityPiston.class)
public abstract class TileEntityPistonMixin {

    @WrapOperation(method = {"moveCollidedEntities", "fixEntityWithinPistonBase"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$whereOnShip(Entity entity, Operation<AxisAlignedBB> original) { return ShipMachines.box(((TileEntityPiston) (Object) this).getWorld(), ((TileEntityPiston) (Object) this).getPos(), entity, original.call(entity)); }

    @WrapOperation(method = {"moveCollidedEntities", "fixEntityWithinPistonBase"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;move(Lnet/minecraft/entity/MoverType;DDD)V"))
    private void vs2port$pushAlongShip(Entity entity, MoverType type, double x, double y, double z, Operation<Void> original) {
        Ship ship = ShipMachines.between(((TileEntityPiston) (Object) this).getWorld(), ((TileEntityPiston) (Object) this).getPos(), entity);
        Vec3d way = ship == null ? new Vec3d(x, y, z) : ShipMachines.toWorld(ship, x, y, z);
        original.call(entity, type, way.x, way.y, way.z);
    }

    @WrapOperation(method = "moveCollidedEntities", at = {
        @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionX:D", opcode = 181),
        @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionY:D", opcode = 181),
        @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionZ:D", opcode = 181)})
    private void vs2port$launchAlongShip(Entity entity, double speed, Operation<Void> original, @Local(ordinal = 0) AxisAlignedBB slime) {
        TileEntityPiston self = (TileEntityPiston) (Object) this;
        Ship ship = ShipMachines.between(self.getWorld(), self.getPos(), entity);
        if (ship == null) original.call(entity, speed);
        // On a turned ship, the game also finds some who only stand near it
        else if (ShipMachines.box(self.getWorld(), self.getPos(), entity, entity.getEntityBoundingBox()).intersects(slime.grow(0.5))) ShipMachines.launch(ship, entity, self.isExtending() ? self.getFacing() : self.getFacing().getOpposite());
    }
}
