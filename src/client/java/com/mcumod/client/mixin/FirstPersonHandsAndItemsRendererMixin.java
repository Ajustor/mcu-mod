package com.mcumod.client.mixin;

import com.mcumod.client.anim.BodyAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {

	/** The right arm is a weapon made of nanites: it is what one sees, not what is held in it. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack mcu$nanoArm(ItemStack held, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, float partial, float pitch, InteractionHand hand) {
		LocalPlayer me = Minecraft.getInstance().player;
		if (me == null || hand != InteractionHand.MAIN_HAND || me.getMainArm() != HumanoidArm.RIGHT) return held;
		return BodyAnim.tool(me, partial) == null ? held : ItemStack.EMPTY;
	}
}
