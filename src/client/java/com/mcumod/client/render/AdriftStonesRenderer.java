package com.mcumod.client.render;

import com.mcumod.phases.phase2.world.AetherLightBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** The stones that rise and sink around the light of the monolith: blocks of the world, that much higher or lower. */
public class AdriftStonesRenderer implements BlockEntityRenderer<AetherLightBlockEntity, AdriftStonesRenderer.State> {

	private record Shown(MovingBlockRenderState block, Vec3 at) {
	}

	public static class State extends BlockEntityRenderState {
		final List<Shown> stones = new ArrayList<>();
	}

	public AdriftStonesRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(AetherLightBlockEntity heart, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(heart, state, partialTick, cameraPos, crumbling);
		state.stones.clear();
		if (!(heart.getLevel() instanceof ClientLevel level)) return;
		for (AetherLightBlockEntity.Stone stone : heart.stones()) {
			BlockPos at = heart.getBlockPos().offset(stone.at());
			MovingBlockRenderState block = new MovingBlockRenderState();
			block.randomSeedPos = block.blockPos = at;
			block.blockState = stone.state();
			block.biome = level.getBiome(at);
			block.cardinalLighting = level.cardinalLighting();
			block.lightEngine = level.getLightEngine();
			state.stones.add(new Shown(block, Vec3.atLowerCornerOf(stone.at()).add(0, AetherLightBlockEntity.rise(level.getGameTime(), partialTick, stone.group()), 0)));
		}
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		for (Shown stone : state.stones) {
			pose.pushPose();
			pose.translate(stone.at.x, stone.at.y, stone.at.z);
			out.submitMovingBlock(pose, stone.block, 0);
			pose.popPose();
		}
	}

	/** They go around it, further than the piece of world it is in. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	/** As far as the spire itself is worth looking at. */
	@Override
	public int getViewDistance() {
		return 192;
	}
}
