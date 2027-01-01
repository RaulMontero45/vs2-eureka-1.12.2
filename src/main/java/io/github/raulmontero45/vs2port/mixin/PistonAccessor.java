package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.tileentity.TileEntityPiston;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TileEntityPiston.class)
public interface PistonAccessor {
    @Accessor("progress")
    void vs2port$setProgress(float progress);

    @Invoker("moveCollidedEntities")
    void vs2port$push(float progress);
}
