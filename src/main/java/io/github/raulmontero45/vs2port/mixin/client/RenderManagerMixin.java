package io.github.raulmontero45.vs2port.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.client.ShipDraw;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** Riders tilt with their ship. From VS2's MixinEntityRenderDispatcher. */
@Mixin(RenderManager.class)
public abstract class RenderManagerMixin {

    @WrapMethod(method = "renderEntity")
    private void vs2port$tiltRiders(Entity entity, double x, double y, double z, float yaw, float part, boolean hideBox, Operation<Void> original) {
        if (!ShipDraw.tilt(entity, x, y, z)) {
            original.call(entity, x, y, z, yaw, part, hideBox);
            return;
        }
        try {
            original.call(entity, x, y, z, yaw, part, hideBox);
        } finally {
            ShipDraw.setTurned(null);
            GlStateManager.popMatrix();
        }
    }
}
