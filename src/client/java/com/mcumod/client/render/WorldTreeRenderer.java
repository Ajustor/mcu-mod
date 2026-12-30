package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.block.WorldTreeBlock;
import com.mcumod.phases.phase1.block.WorldTreeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.model.loading.v1.ExtraModelKey;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.SimpleUnbakedExtraModel;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The two halves of what opens in the wall of Tønsberg, on their way into the stones beside them. Shut or gone, there is nothing to draw. */
public class WorldTreeRenderer implements BlockEntityRenderer<WorldTreeBlockEntity, WorldTreeRenderer.State> {

	private static final RenderType STONE = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
	private static final Map<String, ExtraModelKey<BlockStateModel>> MODELS = new HashMap<>();

	private final Map<String, List<BlockStateModelPart>> parts = new HashMap<>();

	public WorldTreeRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static void register() {
		for (int part : new int[] {WorldTreeBlock.LOW, WorldTreeBlock.UPPER}) for (String half : new String[] {"low", "high"}) MODELS.put(part + "_" + half, ExtraModelKey.create(() -> "mcu:world_tree/" + part + "_" + half));
		ModelLoadingPlugin.register(plugin -> MODELS.forEach((name, key) -> plugin.addModel(key, SimpleUnbakedExtraModel.blockStateModel(McuMod.id("block/world_tree_" + name)))));
		BlockEntityRendererRegistry.register(Phase1Blocks.WORLD_TREE_ENTITY, WorldTreeRenderer::new);
	}

	public static class State extends BlockEntityRenderState {
		boolean drawn;
		float out, turn;
		int part;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(WorldTreeBlockEntity half, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(half, state, partialTick, cameraPos, crumbling);
		state.out = half.out(partialTick);
		state.drawn = half.getBlockState().getValue(WorldTreeBlock.OPEN) && state.out < 1;
		state.turn = -(half.getBlockState().getValue(WorldTreeBlock.FACING).toYRot() + 180);
		state.part = half.getBlockState().getValue(WorldTreeBlock.PART);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (!state.drawn) return;
		pose.pushPose();
		pose.translate(0.5, 0.5, 0.5);
		pose.mulPose(new Matrix4f().rotationY((float) Math.toRadians(state.turn)));
		pose.translate(-0.5, -0.5, -0.5);
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			pose.translate(side * state.out / 2, 0, 0);
			collector.submitBlockModel(pose, STONE, parts.computeIfAbsent(state.part + (side < 0 ? "_low" : "_high"), WorldTreeRenderer::parts), BlockModelRenderState.EMPTY_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
			pose.popPose();
		}
		pose.popPose();
	}

	private static List<BlockStateModelPart> parts(String name) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		BlockStateModel model = Minecraft.getInstance().getModelManager().getModel(MODELS.get(name));
		if (model != null) model.collectParts(RandomSource.create(0), parts);
		return parts;
	}
}
