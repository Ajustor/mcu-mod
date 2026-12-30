package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.PodSight;
import com.mcumod.core.suit.PodLaunch;
import com.mcumod.core.suit.PodRamp;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.StarkPower;
import com.mcumod.phases.stark.SuitCharge;
import com.mcumod.phases.stark.station.PodStationBlockEntity;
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
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** What moves on the ramp of the pod, its lights, and the pod itself until it is around somebody: where {@link PodRamp} and {@link PodSight} say. The rest is made of blocks. */
public class PodStationRenderer implements BlockEntityRenderer<PodStationBlockEntity, PodStationRenderer.State> {

	private static final RenderType METAL = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
	/** As far as its pod goes before it is around somebody. */
	private static final int FAR = 160;
	private static final Map<String, ExtraModelKey<BlockStateModel>> MODELS = new HashMap<>();

	private final Map<String, List<BlockStateModelPart>> parts = new HashMap<>();

	public PodStationRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static void register() {
		for (String name : new String[]{"arm", "finger", "veins", "veins_crown", "beacon", "blast", "lamp", "lamp_low"}) MODELS.put(name, ExtraModelKey.create(() -> "mcu:podstation/" + name));
		ModelLoadingPlugin.register(plugin -> MODELS.forEach((name, key) -> plugin.addModel(key, SimpleUnbakedExtraModel.blockStateModel(McuMod.id("block/podstation/" + name)))));
		BlockEntityRendererRegistry.register(StarkBlocks.POD_STATION_ENTITY, PodStationRenderer::new);
		PodSight.register();
	}

	public static class State extends BlockEntityRenderState {
		float t, charge, push, time;
		boolean live, low;
		Vec3 middle = Vec3.ZERO;
		Matrix4f turned = new Matrix4f();
		/** Null when it is not to be seen, or is around somebody. */
		Matrix4f hull;
		int light;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PodStationBlockEntity ramp, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(ramp, state, partialTick, cameraPos, crumbling);
		PodSight sight = PodSight.of(ramp);
		state.t = sight == null ? ramp.hasPod() ? 0f : PodLaunch.LIFT : sight.clock(partialTick);
		state.push = sight == null ? -1f : sight.push(partialTick);
		state.hull = sight == null ? null : sight.hull(partialTick);
		state.live = ramp.isLive();
		// Nothing of the suit is in a pod that is on its way.
		boolean battery = !ramp.sortie().phase().isOut() && SuitCharge.isIn(ramp.chest());
		state.charge = battery ? SuitCharge.ratio(ramp.chest()) : -1f;
		state.low = battery && state.charge < StarkPower.SUIT_LOW;
		state.middle = ramp.middle().subtract(Vec3.atLowerCornerOf(ramp.getBlockPos()));
		state.turned = ramp.turned();
		if (ramp.getLevel() == null) return;
		state.time = ramp.getLevel().getGameTime() % 24000 + partialTick;
		Vector3f there = state.hull == null ? new Vector3f(0f, 1.5f, 0f) : new Matrix4f(state.turned).mul(state.hull).transformPosition(new Vector3f(0f, 8f, 0f));
		state.light = LightCoordsUtil.getLightCoords(ramp.getLevel(), BlockPos.containing(ramp.middle().add(there.x, there.y, there.z)));
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(state.middle);
		pose.mulPose(state.turned);
		PodRamp.clamps(state.t, (model, at) -> metal(model, at, state.lightCoords, pose, collector));
		PodRamp.lights(state.t, state.live, state.charge, state.low, (model, at) -> metal(model, at, LightCoordsUtil.FULL_BRIGHT, pose, collector));
		if (state.hull != null) PodLayer.draw(state.hull, state.push, state.time, pose, collector, state.light);
		pose.popPose();
	}

	private void metal(String model, Matrix4f at, int light, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		pose.mulPose(at);
		collector.submitBlockModel(pose, METAL, parts.computeIfAbsent(model, PodStationRenderer::parts), BlockModelRenderState.EMPTY_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	private static List<BlockStateModelPart> parts(String name) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		BlockStateModel model = Minecraft.getInstance().getModelManager().getModel(MODELS.get(name));
		if (model != null) model.collectParts(RandomSource.create(0), parts);
		return parts;
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // its pod flies around
	}

	@Override
	public int getViewDistance() {
		return FAR;
	}
}
