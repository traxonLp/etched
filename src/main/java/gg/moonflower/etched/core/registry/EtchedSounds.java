package gg.moonflower.etched.core.registry;

import gg.moonflower.etched.core.Etched;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

public class EtchedSounds {

    public static final SoundEvent UI_ETCHER_TAKE_RESULT = registerSound("ui.etching_table.take_result");

    public static void init() {
    }

    private static SoundEvent registerSound(String id) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, Etched.etchedPath(id), SoundEvent.createVariableRangeEvent(Etched.etchedPath(id)));
    }
}
