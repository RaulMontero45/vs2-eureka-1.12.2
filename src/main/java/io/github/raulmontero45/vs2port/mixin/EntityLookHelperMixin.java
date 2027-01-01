package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityLookHelper;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Mobs look at ship blocks where they appear. */
@Mixin(EntityLookHelper.class)
public abstract class EntityLookHelperMixin {

    @Accessor("entity") abstract EntityLiving vs2port$getEntity();

    @WrapMethod(method = "setLookPosition")
    private void vs2port$lookAtShip(double x, double y, double z, float yaw, float pitch, Operation<Void> original) {
        Vec3d at = ShipEntities.toWorld(vs2port$getEntity().world, x, y, z);
        original.call(at.x, at.y, at.z, yaw, pitch);
    }
}
