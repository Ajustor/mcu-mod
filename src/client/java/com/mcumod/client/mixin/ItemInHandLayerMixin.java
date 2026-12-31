package com.mcumod.client.mixin;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.GunHold;
import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.client.anim.PulledFlight;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The weapons of Thor in the hand: spun by its strap, or going first in flight. And the guns that do not point along the arm. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {

	private ItemInHandLayerMixin(RenderLayerParent<S, M> parent) {
		super(parent);
	}

	/** In flight the head of a hammer is what goes first: it turns in the fist, in line with the arm it pulls. Once at the fist: that is what it turns around. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0, shift = At.Shift.AFTER))
	private void mcu$pulls(S state, ItemStackRenderState item, ItemStack held, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (!(state instanceof AvatarRenderState avatar) || !ThorWeaponItem.is(held)) return;
		float pull = HammerSpinView.pullLeft(state.getData(McuRenderData.HAMMER_SPIN), arm, BodyAnim.pullOf(avatar, arm));
		if (pull <= 0.01f) return;
		pose.translate(0f, -0.19f * pull, 0f); // turned, its handle would run along the top of the fist instead of through it
		pose.rotateDegrees(Axis.XP, -PulledFlight.TURNS * pull);
		if (!held.is(Phase1Items.MJOLNIR)) pose.translate(0f, 0.42f * pull, 0f); // that of the axe is long: it slides to its end, or it would reach the shoulder
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 0, shift = At.Shift.AFTER))
	private void mcu$points(S state, ItemStackRenderState item, ItemStack held, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (getParentModel() instanceof HumanoidModel<?> body) GunHold.turn(pose, state, body, arm, held);
	}

	/** Mjolnir spun by its strap: it turns in the hand, the arm does not. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void mcu$spin(S state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		HammerSpinView.Frame spin = state.getData(McuRenderData.HAMMER_SPIN);
		if (spin == null || spin.arm() != arm || !(getParentModel() instanceof HumanoidModel<?> body)) return;
		HammerSpinView.turn(pose, collector, light, spin, arm == HumanoidArm.RIGHT ? body.rightArm : body.leftArm);
	}
}
