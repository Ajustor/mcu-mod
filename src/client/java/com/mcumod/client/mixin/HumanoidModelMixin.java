package com.mcumod.client.mixin;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.GunHold;
import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.station.SuitPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gestures of the powers. Here rather than on the player's own model: each armour piece computes its pose again. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void mcu$gestures(HumanoidRenderState state, CallbackInfo ci) {
		if (state instanceof AvatarRenderState) GunHold.apply((HumanoidModel<?>) (Object) this, state);
		if (state instanceof AvatarRenderState avatar) BodyAnim.apply((HumanoidModel<?>) (Object) this, avatar);
		if (state instanceof AvatarRenderState) com.mcumod.client.render.symbiote.SymbioteGestures.pose((HumanoidModel<?>) (Object) this, state);
		CasePose.Frame suitcase = state.getData(McuRenderData.SUITCASE);
		if (suitcase != null && state instanceof AvatarRenderState avatar) CasePose.apply((HumanoidModel<?>) (Object) this, avatar, suitcase);
		PlatformStep.Frame platform = state.getData(McuRenderData.PLATFORM);
		if (platform != null) platform.apply((HumanoidModel<?>) (Object) this);
		if (state.getData(McuRenderData.RING) instanceof com.mcumod.client.anim.RingStep.Frame ring) ring.apply((HumanoidModel<?>) (Object) this);
		if (state.getData(McuRenderData.POD) instanceof PodPose.Frame pod) PodPose.apply((HumanoidModel<?>) (Object) this, pod);
		SuitPose held = state.getData(McuRenderData.SUIT_POSE);
		if (held != null) held.apply((HumanoidModel<?>) (Object) this);
	}
}
