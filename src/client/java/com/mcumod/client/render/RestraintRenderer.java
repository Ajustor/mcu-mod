package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.entity.Restraint;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mojang.blaze3d.vertex.PoseStack;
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

/** The cage of Veronica and the pincers of the Mark 50: item models of their own (tools/gen_restraints.py). */
public class RestraintRenderer extends EntityRenderer<Restraint, RestraintRenderer.State> {

	private final ItemModelResolver itemModels;

	public RestraintRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float size;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Restraint it, State state, float partialTick) {
		super.extractRenderState(it, state, partialTick);
		// The cage is three blocks high; the pincers are drawn at the size of the feet they hold.
		state.size = it.size() * (it.isCage() ? 3f : 1.3f * Math.min(1f, (it.tickCount + partialTick) / 5f));
		ItemStack model = new ItemStack(Phase2Items.MARK_5_CASE);
		model.set(DataComponents.ITEM_MODEL, McuMod.id(it.isCage() ? "veronica_cage" : "nano_pincers"));
		itemModels.updateForNonLiving(state.item, model, ItemDisplayContext.NONE, it);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.size <= 0f) return;
		pose.pushPose();
		pose.translate(0f, state.size / 2f, 0f); // models are centred on their block
		pose.scale(state.size, state.size, state.size);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
