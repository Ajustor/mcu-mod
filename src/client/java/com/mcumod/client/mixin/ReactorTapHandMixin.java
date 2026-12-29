package com.mcumod.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.ReactorTapView;
import com.mcumod.phases.phase3.ability.ReactorTaps;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** The main hand leaves what it holds for a moment, to tap the reactor of the chest. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ReactorTapHandMixin {

	@Shadow
	private void renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light, net.minecraft.world.entity.HumanoidArm arm, PlayerRenderState player) {
	}

	@WrapMethod(method = "submitArmWithItem")
	private void mcu$taps(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand, float attack, ItemStack held,
			float equip, PoseStack pose, SubmitNodeCollector collector, int light, Operation<Void> original) {
		LocalPlayer me = Minecraft.getInstance().player;
		float age = me == null || hand != InteractionHand.MAIN_HAND ? -1f : BodyAnim.taps(me, partial);
		if (ReactorTaps.isOver(age)) {
			original.call(player, hands, partial, pitch, hand, attack, held, equip, pose, collector, light);
			return;
		}
		float lowered = ReactorTaps.lowered(age);
		if (lowered < 1f) {
			pose.pushPose();
			pose.translate(0f, -0.9f * lowered, 0f);
			original.call(player, hands, partial, pitch, hand, attack, held, equip, pose, collector, light);
			pose.popPose();
		}
		int lit = ReactorTapView.lit(light, age);
		ReactorTapView.own(pose, collector, lit, me.getMainArm(), age, at -> renderPlayerHand(at, collector, lit, me.getMainArm(), player));
	}
}
