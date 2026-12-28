package io.github.raulmontero45.vs2port.mixin.client;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccessor {
    @Accessor("posX") double vs2port$getX();
    @Accessor("posY") double vs2port$getY();
    @Accessor("posZ") double vs2port$getZ();
    @Accessor("prevPosX") void vs2port$setPrevX(double x);
    @Accessor("prevPosY") void vs2port$setPrevY(double y);
    @Accessor("prevPosZ") void vs2port$setPrevZ(double z);
    @Accessor("motionX") double vs2port$getMotionX();
    @Accessor("motionY") double vs2port$getMotionY();
    @Accessor("motionZ") double vs2port$getMotionZ();
    @Accessor("motionX") void vs2port$setMotionX(double x);
    @Accessor("motionY") void vs2port$setMotionY(double y);
    @Accessor("motionZ") void vs2port$setMotionZ(double z);
    @Accessor("canCollide") boolean vs2port$canCollide();
}
