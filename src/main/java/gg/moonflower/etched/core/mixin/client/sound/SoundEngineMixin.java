package gg.moonflower.etched.core.mixin.client.sound;

import com.llamalad7.mixinextras.sugar.Local;
import gg.moonflower.etched.api.sound.SoundStopListener;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @Inject(method = "tickInGameSound", at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 0, shift = At.Shift.AFTER))
    public void onSoundRemoved(CallbackInfo ci, @Local SoundInstance soundInstance) {
        if (soundInstance instanceof SoundStopListener listener) {
            listener.onStop();
        }
    }
}
