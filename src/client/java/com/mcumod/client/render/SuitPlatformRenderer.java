package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.PlatformStep;
import com.mcumod.client.fx.PlatformFx;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.PlateSequence.Plate;
import com.mcumod.core.suit.PlatformParts;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.PlatformSequence.Manner;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** All that moves on the suit-up platform, and the suit it holds: where {@link PlatformParts} and {@link PlatformPlates} say. The rest is made of blocks. */
public class SuitPlatformRenderer implements BlockEntityRenderer<SuitPlatformBlockEntity, SuitPlatformRenderer.State> {

	private static final RenderType METAL = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
	private static final int FAR = 128;
	private static final Map<String, ExtraModelKey<BlockStateModel>> MODELS = new HashMap<>();

	/** One of each suit; new ones are made when the resources are read again. */
	private final Map<String, PlatformPlates> suits = new HashMap<>();
	private final Map<String, List<BlockStateModelPart>> parts = new HashMap<>();

	public SuitPlatformRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static void register() {
		Set<String> names = new HashSet<>();
		for (Manner manner : Manner.values()) PlatformParts.moving(PlatformRig.DONE, manner, (model, at) -> names.add(model));
		PlatformParts.moving(PlatformRig.Load.LEGS.there, Manner.FINE, (model, at) -> names.add(model)); // the racks are up
		for (String name : names) MODELS.put(name, ExtraModelKey.create(() -> "mcu:platform/" + name));
		ModelLoadingPlugin.register(plugin -> MODELS.forEach((name, key) -> plugin.addModel(key, SimpleUnbakedExtraModel.blockStateModel(McuMod.id("block/platform/" + name)))));
		BlockEntityRendererRegistry.register(StarkBlocks.PLATFORM_ENTITY, SuitPlatformRenderer::new);
		PlatformStep.register();
		PlatformFx.register();
	}

	public static class State extends BlockEntityRenderState {
		float t, yaw, time;
		Manner manner = Manner.FINE;
		/** Of each piece, {@link ItemStack#EMPTY} without it. */
		final ItemStack[] suit = new ItemStack[SuitPiece.values().length];
		/** It waits for somebody; and it is seen through the eyes of whoever is in it. */
		boolean awaits, ownEyes;
	}

	/** From the way its rig looks to the way it does, in radians. */
	private static float yaw(SuitPlatformBlockEntity platform) {
		return -SuitPlatformBlock.quarters(platform.facing()) * Mth.HALF_PI;
	}

	/** Where in the world that is. */
	public static Vec3 inWorld(SuitPlatformBlockEntity platform, Vector3f at) {
		return platform.middle().add(new Vec3(new Vector3f(at).rotateY(yaw(platform))));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitPlatformBlockEntity platform, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(platform, state, partialTick, cameraPos, crumbling);
		state.t = platform.sequence().beat(partialTick);
		state.manner = platform.sequence().manner();
		state.yaw = yaw(platform);
		for (SuitPiece piece : SuitPiece.values()) state.suit[piece.ordinal()] = platform.shown(piece);
		state.awaits = platform.isAwaiting();
		state.ownEyes = platform.sequence().isRunning() && platform.wearer() != null && platform.wearer() == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		if (platform.getLevel() == null) return;
		state.lightCoords = LightCoordsUtil.getLightCoords(platform.getLevel(), platform.getBlockPos().above());
		state.time = platform.getLevel().getGameTime() % 24000 + partialTick;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5, 1, 0.5);
		pose.mulPose(new Matrix4f().rotationY(state.yaw));
		PlatformParts.moving(state.t, state.manner, (model, at) -> metal(model, at, state, pose, collector));
		// Its light runs around while it waits for whoever had the suit made ready.
		if (state.awaits && PlatformRig.glow(state.t) <= 0.05f) for (int i = 0; i < 2; i++) metal("runner", new Matrix4f().rotationY(-PlatformRig.runs(state.time) + i * Mth.PI), state, pose, collector);
		for (Map.Entry<String, Set<SuitPiece>> suit : suits(state).entrySet()) {
			for (Load load : Load.values()) plates(suit.getKey(), suit.getValue(), load, state, pose, collector);
		}
		pose.popPose();
	}

	/** One may hang the boots of one suit under the legs of another. */
	private static Map<String, Set<SuitPiece>> suits(State state) {
		Map<String, Set<SuitPiece>> all = new HashMap<>();
		for (SuitPiece piece : SuitPiece.values()) {
			if (state.suit[piece.ordinal()].getItem() instanceof MarkSuitPieceItem one) all.computeIfAbsent(one.suit().id(), id -> EnumSet.noneOf(SuitPiece.class)).add(piece);
		}
		return all;
	}

	private void metal(String model, Matrix4f at, State state, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		pose.mulPose(at);
		collector.submitBlockModel(pose, METAL, parts.computeIfAbsent(model, SuitPlatformRenderer::parts), BlockModelRenderState.EMPTY_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	private static List<BlockStateModelPart> parts(String name) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		BlockStateModel model = Minecraft.getInstance().getModelManager().getModel(MODELS.get(name));
		if (model != null) model.collectParts(RandomSource.create(0), parts);
		return parts;
	}

	private void plates(String id, Set<SuitPiece> pieces, Load load, State state, PoseStack pose, SubmitNodeCollector collector) {
		RenderType shell = SuitArmorRenderer.shell(id), lamps = SuitArmorRenderer.lamps(id);
		if (shell == null) return;
		// Its lamps go out as the platform wakes up; those of whoever has it on come up by themselves.
		int lit = Math.round(255 * Mth.clamp(1f - state.t / 8f, 0f, 1f)) << 24 | 0xFFFFFF;
		suits.computeIfAbsent(id, one -> new PlatformPlates(one, SuitArmorRenderer.isCrude(one))).draw(load, state.t, pieces, state.ownEyes, (piece, lining, part, at) -> {
			pose.pushPose();
			pose.mulPose(at);
			collector.submitModelPart(part, pose, lining ? SuitArmorRenderer.LINED : shell, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			if (!lining && lit >>> 24 > 0) collector.order(1).submitModelPart(part, pose, lamps, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, lit);
			pose.popPose();
		});
		ArcReactor reactor = load == Load.TORSO && pieces.contains(SuitPiece.CHEST) ? SuitReactor.get(state.suit[SuitPiece.CHEST.ordinal()]) : null;
		if (reactor == null) return;
		pose.pushPose();
		pose.mulPose(PlatformRig.place(load, state.t).mul(PlatformPlates.standing()));
		ArcReactorLayer.onSuit(pose, collector, state.lightCoords, 0, reactor, PlatformPlates.open(load, state.t)[Plate.LEFT_DOOR.ordinal()], ArcReactorLayer.pulseColor(0f, 1f, 0f));
		pose.popPose();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // it is wider than its block
	}

	@Override
	public int getViewDistance() {
		return FAR; // or its hatches and its covers would be missing
	}
}
