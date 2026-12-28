package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PathNavigate.class)
public interface NavigatorAccessor {
    @Accessor("world")
    World vs2port$getWorld();
}
