package com.mcumod.client.render;

import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.craft.WorkshopBlock;
import com.mcumod.phases.stark.craft.WorkshopBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What a workshop is making, over its plate and between its arms. The bench itself is a model (tools/gen_jarvis_blocks.py). */
public class WorkshopRenderer implements BlockEntityRenderer<WorkshopBlockEntity, WorkshopRenderer.State> {

	/** Snapshot for one frame. */
	public static class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		boolean working;
		float time;
	}

	private static final float SIZE = 0.36f;
	private final ItemModelResolver models;

	public WorkshopRenderer(BlockEntityRendererProvider.Context context) {
		models = context.itemModelResolver();
	}

	public static void register() {
		BlockEntityRendererRegistry.register(StarkBlocks.WORKSHOP_ENTITY, WorkshopRenderer::new);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(WorkshopBlockEntity shop, State state, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(shop, state, partial, camera, crumbling);
		models.updateForTopItem(state.item, new ItemStack(shop.shown()), ItemDisplayContext.FIXED, shop.getLevel(), null, 0);
		state.working = shop.getBlockState().getValue(WorkshopBlock.WORKING);
		state.time = shop.getLevel() == null ? 0 : shop.getLevel().getGameTime() % 72000 + partial;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		if (state.item.isEmpty()) return;
		pose.pushPose();
		pose.translate(0.5f, 0.98f + (state.working ? 0.02f * Mth.sin(state.time * 0.15f) : 0), 0.5f);
		pose.rotateDegrees(Axis.YP, state.working ? state.time * 6 % 360 : 0);
		pose.scale(SIZE, SIZE, SIZE);
		state.item.submit(pose, out, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}
}
