package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.client.ShipEffects;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {

    /** The splinters of ship blocks are made where the blocks are kept. */
    @Inject(method = "addEffect", at = @At("HEAD"))
    private void vs2port$bringToShip(Particle particle, CallbackInfo ci) {
        if (particle != null) ShipEffects.bringToWorld(particle);
    }
}
