package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(WorldServer.class)
public abstract class WorldServerMixin {

    /** Not only the distance: the packet's numbers are too rough for the place where ship blocks are kept. */
    @WrapMethod(method = "spawnParticle(Lnet/minecraft/util/EnumParticleTypes;ZDDDIDDDD[I)V")
    private void vs2port$onShips(EnumParticleTypes type, boolean far, double x, double y, double z, int count,
        double spreadX, double spreadY, double spreadZ, double speed, int[] parameters, Operation<Void> original) {
        Vec3d at = ShipEntities.toWorld((World) (Object) this, x, y, z);
        original.call(type, far, at.x, at.y, at.z, count, spreadX, spreadY, spreadZ, speed, parameters);
    }
}
