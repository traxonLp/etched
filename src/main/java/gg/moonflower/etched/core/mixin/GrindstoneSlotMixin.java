package gg.moonflower.etched.core.mixin;

import gg.moonflower.etched.core.registry.EtchedComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows album covers to be placed into the grindstone to remove their cover.
 */
@Mixin(targets = {"net.minecraft.world.inventory.GrindstoneMenu$1", "net.minecraft.world.inventory.GrindstoneMenu$2"})
public class GrindstoneSlotMixin {

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    public void mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.has(EtchedComponents.ALBUM_COVER)) {
            cir.setReturnValue(true);
        }
    }
}
