package com.mcumod.client.mixin;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.PulledFlight;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In flight the head of a hammer is what goes first: it turns in the fist, in line with the arm it pulls. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {

	/** Once at the fist: that is what it turns around. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0, shift = At.Shift.AFTER))
	private void mcu$pulls(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack held, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (!(state instanceof AvatarRenderState avatar) || !ThorWeaponItem.is(held)) return;
		float pull = BodyAnim.pullOf(avatar, arm);
		if (pull <= 0.01f) return;
		pose.translate(0f, -0.19f * pull, 0f); // turned, its handle would run along the top of the fist instead of through it
		pose.rotateDegrees(Axis.XP, -PulledFlight.TURNS * pull);
		if (!held.is(Phase1Items.MJOLNIR)) pose.translate(0f, 0.42f * pull, 0f); // that of the axe is long: it slides to its end, or it would reach the shoulder
	}
}
