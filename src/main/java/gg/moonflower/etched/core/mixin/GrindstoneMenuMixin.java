package gg.moonflower.etched.core.mixin;

import gg.moonflower.etched.core.EtchedEvents;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GrindstoneMenu.class)
public class GrindstoneMenuMixin {

    @Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
    public void computeResult(ItemStack input, ItemStack additional, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = EtchedEvents.getGrindstoneResult(input, additional);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
