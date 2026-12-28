package io.github.raulmontero45.vs2port.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.client.ShipEffects;
import io.github.raulmontero45.vs2port.client.ShipRenderer;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.valkyrienskies.core.api.ships.Ship;

/** Draws the ships together with the world, so that water, glass and fog look right on both. */
@Mixin(RenderGlobal.class)
public abstract class RenderGlobalMixin {

    @Inject(method = "drawBlockDamageTexture", at = @At("RETURN"))
    private void vs2port$drawCracks(Tessellator tessellator, BufferBuilder buffer, Entity camera, float partialTicks, CallbackInfo ci) {
        ShipRenderer.INSTANCE.drawCracks(camera, partialTicks);
    }

    @WrapMethod(method = "spawnParticle0(IZZDDDDDD[I)Lnet/minecraft/client/particle/Particle;")
    private Particle vs2port$particleOnShip(int id, boolean always, boolean minimize, double x, double y, double z,
        double speedX, double speedY, double speedZ, int[] parameters, Operation<Particle> original) {
        Ship ship = Ships.owning(Minecraft.getMinecraft().world, new BlockPos(x, y, z));
        if (ship == null) return original.call(id, always, minimize, x, y, z, speedX, speedY, speedZ, parameters);
        Vec3d at = Ships.transform(Ships.shipToWorld(ship), new Vec3d(x, y, z));
        Vector3d speed = ShipEffects.usesSpeedAsColor(id) ? new Vector3d(speedX, speedY, speedZ) : ShipEntities.speedToWorld(ship, new Vec3d(x, y, z), speedX, speedY, speedZ);
        return original.call(id, always, minimize, at.x, at.y, at.z, speed.x, speed.y, speed.z, parameters);
    }

    @Inject(method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I", at = @At("RETURN"))
    private void vs2port$drawShips(BlockRenderLayer layer, double partialTicks, int pass, Entity camera, CallbackInfoReturnable<Integer> cir) {
        ShipRenderer.INSTANCE.drawLayer(layer, camera, partialTicks);
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void vs2port$drawShipTileEntities(Entity camera, ICamera culling, float partialTicks, CallbackInfo ci) {
        ShipRenderer.INSTANCE.drawTileEntities(camera, partialTicks);
    }
}
