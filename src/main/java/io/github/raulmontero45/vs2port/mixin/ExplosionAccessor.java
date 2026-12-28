package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Explosion.class)
public interface ExplosionAccessor {

    @Accessor("world") World vs2port$getWorld();
    @Accessor("size") float vs2port$getSize();
    @Accessor("x") double vs2port$getX();
    @Accessor("y") double vs2port$getY();
    @Accessor("z") double vs2port$getZ();
    @Mutable @Accessor("x") void vs2port$setX(double x);
    @Mutable @Accessor("y") void vs2port$setY(double y);
    @Mutable @Accessor("z") void vs2port$setZ(double z);
}
