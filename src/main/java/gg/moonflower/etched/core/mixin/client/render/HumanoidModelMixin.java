package gg.moonflower.etched.core.mixin.client.render;

import gg.moonflower.etched.client.EtchedClientHooks;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public class HumanoidModelMixin<T extends HumanoidRenderState> {

    @Final
    @Shadow
    public ModelPart leftArm;

    @Final
    @Shadow
    public ModelPart rightArm;

    @Inject(method = "poseRightArm", at = @At("HEAD"), cancellable = true)
    public void poseRightArm(T state, CallbackInfo ci) {
        if (state.getData(EtchedClientHooks.BOOMBOX_ARM) == HumanoidArm.RIGHT) {
            this.rightArm.xRot = (float) Math.PI;
            this.rightArm.yRot = 0.0F;
            this.rightArm.zRot = -0.610865F;
            ci.cancel();
        }
    }

    @Inject(method = "poseLeftArm", at = @At("HEAD"), cancellable = true)
    public void poseLeftArm(T state, CallbackInfo ci) {
        if (state.getData(EtchedClientHooks.BOOMBOX_ARM) == HumanoidArm.LEFT) {
            this.leftArm.xRot = (float) Math.PI;
            this.leftArm.yRot = 0.0F;
            this.leftArm.zRot = 0.610865F;
            ci.cancel();
        }
    }

    @Inject(method = "setupAttackAnimation", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/HumanoidModel;getArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/client/model/geom/ModelPart;"), cancellable = true)
    public void setupAttackAnimation(T state, CallbackInfo ci) {
        if (state.getData(EtchedClientHooks.BOOMBOX_ARM) == state.attackArm) {
            ci.cancel();
        }
    }
}
