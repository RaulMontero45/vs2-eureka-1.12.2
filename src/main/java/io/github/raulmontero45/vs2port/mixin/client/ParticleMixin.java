package io.github.raulmontero45.vs2port.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.ShipCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Particle.class)
public abstract class ParticleMixin {

    /** Particles land on ships instead of falling through. */
    @WrapMethod(method = "move")
    private void vs2port$stopAtShips(double x, double y, double z, Operation<Void> original) {
        World world = Minecraft.getMinecraft().world;
        Particle self = (Particle) (Object) this;
        ShipCollision.Result result = world != null && ((ParticleAccessor) this).vs2port$canCollide()
            ? ShipCollision.move(world, self.getBoundingBox(), x, y, z, 0, 0.1) : null;
        if (result == null) original.call(x, y, z);
        else original.call(result.movement.x(), result.movement.y(), result.movement.z());
    }
}
