package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Suitcase and pod, closed or open: item models of their own (tools/gen_carriers.py), at the size of the real thing. */
public class SuitCarrierRenderer extends EntityRenderer<SuitCarrier, SuitCarrierRenderer.State> {

	private final ItemModelResolver itemModels;

	public SuitCarrierRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
		float size;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitCarrier carrier, State state, float partialTick) {
		super.extractRenderState(carrier, state, partialTick);
		state.yaw = carrier.getYRot(partialTick);
		state.size = carrier.isVeronica() ? 3.4f : carrier.isPod() ? 2.4f : 0.8f;
		ItemStack model = new ItemStack(Phase2Items.MARK_5_CASE);
		model.set(DataComponents.ITEM_MODEL, McuMod.id((carrier.isVeronica() ? "mark44_pod" : carrier.isPod() ? "mark7_pod" : "mark5_case") + (carrier.isOpen() ? "_open" : "")));
		itemModels.updateForNonLiving(state.item, model, ItemDisplayContext.NONE, carrier);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0f, state.size / 2f, 0f); // models are centred on their block
		pose.rotateDegrees(Axis.YP, -state.yaw);
		pose.scale(state.size, state.size, state.size);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
