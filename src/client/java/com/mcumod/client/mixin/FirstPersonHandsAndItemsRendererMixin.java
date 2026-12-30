package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodStep;
import com.mcumod.client.anim.PulledFlight;
import com.mcumod.client.render.OwnCase;
import com.mcumod.client.render.OwnPod;
import com.mcumod.client.render.OwnKick;
import com.mcumod.client.render.OwnWeaponsView;
import com.mcumod.core.suit.CaseSequence;
import com.mcumod.phases.phase1.item.ThorWeaponItem;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {

	/** The right arm is a weapon made of nanites: it is what one sees, not what is held in it. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack mcu$nanoArm(ItemStack held, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null || hand != InteractionHand.MAIN_HAND || me.getMainArm() != HumanoidArm.RIGHT) return held;
		return BodyAnim.tool(me, partial) == null ? held : ItemStack.EMPTY;
	}

	/** Nor the suitcase that has become the suit one wears. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack mcu$suitcase(ItemStack held, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand) {
		LocalPlayer me = Minecraft.getInstance().player;
		return me != null && (CaseStep.isWorn(me, held) || held.is(Phase2Items.MARK_5_CASE) && CaseStep.isStillWorn(me, partial)) ? ItemStack.EMPTY : held;
	}

	/** And what is held in an arm that fires leaves the screen to it. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float mcu$lowered(float lowered, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand, float swing, ItemStack held) {
		return OwnWeapons.lowered(lowered, hand, held, partial);
	}

	/** Mjolnir spun by its strap, at arm's length: the arm itself has to be seen, which nobody sees behind an ordinary item. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", ordinal = 1,
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void mcu$spin(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand, float swing,
			ItemStack held, float lowered, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		LocalPlayer me = Minecraft.getInstance().player;
		HammerSpinView.Frame spin = me == null ? null : HammerSpinView.frame(me, partial);
		if (spin == null || spin.arm() != hand.asArm(me.getMainArm())) return;
		HammerSpinView.turnOwn(pose, collector, light, spin, lowered, at -> renderPlayerHand(at, collector, light, spin.arm(), player));
	}

	@Shadow
	private void renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm, PlayerRenderState player) {
	}

	@Shadow
	private void renderPlayerArm(PoseStack pose, SubmitNodeCollector collector, int light, float lowered, float swing, HumanoidArm arm, PlayerRenderState player) {
	}

	/** The hammer goes first, a little ahead of the hand that holds on to it. */
	@WrapMethod(method = "submitArmWithItem")
	private void mcu$pulled(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand, float attack, ItemStack held,
			float equip, PoseStack pose, SubmitNodeCollector collector, int light, Operation<Void> original) {
		LocalPlayer me = Minecraft.getInstance().player;
		HumanoidArm arm = me == null || hand == InteractionHand.MAIN_HAND ? me == null ? HumanoidArm.RIGHT : me.getMainArm() : me.getMainArm().getOpposite();
		float pull = me == null || !ThorWeaponItem.is(held) ? 0f : HammerSpinView.pullLeft(HammerSpinView.frame(me, partial), arm, BodyAnim.pull(me, arm, partial));
		if (pull < 0.01f) {
			original.call(player, hands, partial, pitch, hand, attack, held, equip, pose, collector, light);
			return;
		}
		pose.pushPose();
		PulledFlight.ahead(pose, arm, pull);
		original.call(player, hands, partial, pitch, hand, attack, held, equip, pose, collector, light);
		pose.popPose();
	}

	/** The suitcase unfolding on oneself: both hands leave the screen for the two that hold it, and come back in their gauntlets. */
	@WrapMethod(method = "submitHandsWithItems")
	private void mcu$unfold(float partial, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, Operation<Void> original) {
		LocalPlayer me = Minecraft.getInstance().player;
		CasePose.Frame frame = me == null || player.avatarRenderState == null ? null : CaseStep.frame(me, partial);
		PodPose.Frame pod = me == null ? null : PodStep.frame(me, partial);
		float hidden = frame != null ? CaseSequence.hidden(frame.t) : pod != null ? OwnPod.hidden(pod.t()) : me == null ? 0f : PlatformStep.hidden(me, partial);
		if (hidden < 1f) {
			pose.pushPose();
			pose.translate(0f, -0.9f * hidden, 0f);
			OwnWeapons.begin(pose, partial);
			original.call(partial, pose, collector, player, hands);
			OwnWeaponsView.submit(pose, collector, player, hands, partial, (at, to, light, lowered, swing, arm, who) -> renderPlayerArm(at, to, light, lowered, swing, arm, who));
			if (player.avatarRenderState != null) OwnKick.submit(pose, collector, player.avatarRenderState.lightCoords, partial);
			pose.popPose();
		}
		if (pod != null && player.avatarRenderState != null) OwnPod.submitMask(pod, pose, collector, player.avatarRenderState.lightCoords);
		if (frame != null) OwnCase.submit(player.avatarRenderState, frame, pose, collector, player.avatarRenderState.lightCoords);
	}
}
