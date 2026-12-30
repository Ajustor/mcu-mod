package com.mcumod.client.render;

import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Shows that there is still armour in a gantry: it stands on the block. */
public class ArmorGantryRenderer implements BlockEntityRenderer<ArmorGantryBlockEntity, ArmorGantryRenderState> {

	public ArmorGantryRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public ArmorGantryRenderState createRenderState() {
		return new ArmorGantryRenderState();
	}

	@Override
	public void extractRenderState(ArmorGantryBlockEntity be, ArmorGantryRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
		for (SuitPiece piece : SuitPiece.values()) state.rack[piece.ordinal()] = be.rackPiece(piece);
	}

	@Override
	public void submit(ArmorGantryRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5, 1, 0.5);
		for (SuitPiece piece : SuitPiece.values()) {
			if (!state.rack[piece.ordinal()].isEmpty()) SuitArmorRenderer.renderEmpty(state.rack[piece.ordinal()], ArmorGantryBlockEntity.slotOf(piece), pose, collector, state.lightCoords);
		}
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // what stands there is taller than the block
	}
}
