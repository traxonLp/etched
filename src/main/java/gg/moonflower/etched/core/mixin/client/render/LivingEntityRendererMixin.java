package gg.moonflower.etched.core.mixin.client.render;

import gg.moonflower.etched.client.EtchedClientHooks;
import gg.moonflower.etched.common.item.BoomboxItem;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
    public void extractBoomboxArm(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo ci) {
        if (!(state instanceof HumanoidRenderState)) {
            return;
        }

        HumanoidArm arm = null;
        InteractionHand playingHand = BoomboxItem.getPlayingHand(entity);
        if (playingHand != null) {
            arm = playingHand == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
        }
        state.setData(EtchedClientHooks.BOOMBOX_ARM, arm);
    }
}
