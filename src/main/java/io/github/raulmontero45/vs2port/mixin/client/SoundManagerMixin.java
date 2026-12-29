package io.github.raulmontero45.vs2port.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.client.ShipEffects;
import org.joml.Vector3d;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import paulscode.sound.SoundSystem;

/** Sounds of ship blocks come from where the ship appears, and move along with it. */
@Mixin(SoundManager.class)
public abstract class SoundManagerMixin {

    @WrapOperation(method = "playSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/audio/ISound;getXPosF()F"))
    private float vs2port$x(ISound sound, Operation<Float> original) { return vs2port$or(ShipEffects.placeOf(sound), 0, original.call(sound)); }

    @WrapOperation(method = "playSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/audio/ISound;getYPosF()F"))
    private float vs2port$y(ISound sound, Operation<Float> original) { return vs2port$or(ShipEffects.placeOf(sound), 1, original.call(sound)); }

    @WrapOperation(method = "playSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/audio/ISound;getZPosF()F"))
    private float vs2port$z(ISound sound, Operation<Float> original) { return vs2port$or(ShipEffects.placeOf(sound), 2, original.call(sound)); }

    /** The game asks this about every sound, every tick. */
    @WrapOperation(method = "updateAllSounds", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/audio/SoundManager$SoundSystemStarterThread;playing(Ljava/lang/String;)Z"))
    private boolean vs2port$follow(@Coerce SoundSystem system, String name, Operation<Boolean> original, @Local ISound sound) {
        Vec3d place = ShipEffects.placeOf(sound);
        if (place != null) system.setPosition(name, (float) place.x, (float) place.y, (float) place.z);
        Vector3d speed = ShipEffects.speedOf(sound, place);
        if (speed != null) system.setVelocity(name, (float) speed.x, (float) speed.y, (float) speed.z);
        return original.call(system, name);
    }

    @WrapOperation(method = "setListener(Lnet/minecraft/entity/Entity;F)V", remap = false, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/audio/SoundManager$SoundSystemStarterThread;setListenerPosition(FFF)V", remap = true))
    private void vs2port$listener(@Coerce SoundSystem system, float x, float y, float z, Operation<Void> original) {
        original.call(system, x, y, z);
        // Off in this game version's sound library
        system.changeDopplerFactor(VS2Config.enableDopplerEffect ? 1 : 0);
        if (!VS2Config.enableDopplerEffect) return;
        Vector3d speed = ShipEffects.speedOfListener();
        system.setListenerVelocity((float) speed.x, (float) speed.y, (float) speed.z);
    }

    @Unique
    private static float vs2port$or(Vec3d place, int axis, float own) {
        return place == null ? own : (float) (axis == 0 ? place.x : axis == 1 ? place.y : place.z);
    }
}
