package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipRayTracer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(World.class)
public abstract class WorldMixin {

    /** Wraps the whole method, because the game overwrites {@code from} on the way. */
    @WrapMethod(method = "rayTraceBlocks(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;ZZZ)Lnet/minecraft/util/math/RayTraceResult;")
    private RayTraceResult vs2port$includeShips(Vec3d from, Vec3d to, boolean liquids, boolean skipSoft, boolean returnMiss, Operation<RayTraceResult> original) {
        RayTraceResult hit = original.call(from, to, liquids, skipSoft, returnMiss);
        return ShipRayTracer.nearest((World) (Object) this, from, to, liquids, skipSoft, returnMiss, hit);
    }

    /** Before the game decides which chunk the entity is in. */
    @WrapMethod(method = "spawnEntity")
    private boolean vs2port$bringToWorld(Entity entity, Operation<Boolean> original) {
        if (entity != null) ShipEntities.bringToWorld((World) (Object) this, entity);
        return original.call(entity);
    }
}
