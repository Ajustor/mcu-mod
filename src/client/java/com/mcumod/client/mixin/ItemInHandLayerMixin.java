package com.mcumod.client.mixin;

import com.mcumod.client.anim.HammerSpinView;
import com.mcumod.client.render.McuRenderData;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mjolnir spun by its strap: it turns in the hand, the arm does not. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {

	private ItemInHandLayerMixin(RenderLayerParent<S, M> parent) {
		super(parent);
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void mcu$spin(S state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		HammerSpinView.Frame spin = state.getData(McuRenderData.HAMMER_SPIN);
		if (spin == null || spin.arm() != arm || !(getParentModel() instanceof HumanoidModel<?> body)) return;
		HammerSpinView.turn(pose, collector, light, spin, arm == HumanoidArm.RIGHT ? body.rightArm : body.leftArm);
	}
}
