package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.fx.LineFx;
import com.mcumod.core.suit.LineParts;
import com.mcumod.core.suit.LineRig;
import com.mcumod.core.suit.LineRig.Size;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.line.ProductionLineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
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
import net.minecraft.client.model.geom.ModelPart;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** All that moves on the production line, the piece it is at and the suit on its stand: where {@link LineParts} and {@link LinePlates} say. The rest is made of blocks. */
public class ProductionLineRenderer implements BlockEntityRenderer<ProductionLineBlockEntity, ProductionLineRenderer.State> {

	private static final RenderType METAL = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
	private static final int FAR = 128;
	private static final Map<String, ExtraModelKey<BlockStateModel>> MODELS = new HashMap<>();

	/** One of each suit; new ones are made when the resources are read again. */
	private final Map<String, LinePlates> suits = new HashMap<>();
	private final Map<String, LineFinish> finishes = new HashMap<>();
	private final Map<String, List<BlockStateModelPart>> parts = new HashMap<>();

	public ProductionLineRenderer(BlockEntityRendererProvider.Context context) {
	}

	public static void register() {
		Set<String> names = new HashSet<>();
		for (float t : new float[]{0f, LineRig.DRAWN - 1f, LineRig.SHUT}) LineParts.moving(Size.PLAIN, SuitPiece.CHEST, t, (model, at) -> names.add(model));
		for (String name : names) MODELS.put(name, ExtraModelKey.create(() -> "mcu:line/" + name));
		ModelLoadingPlugin.register(plugin -> MODELS.forEach((name, key) -> plugin.addModel(key, SimpleUnbakedExtraModel.blockStateModel(McuMod.id("block/" + name)))));
		BlockEntityRendererRegistry.register(StarkBlocks.LINE_ENTITY, ProductionLineRenderer::new);
		LineFx.register();
	}

	public static class State extends BlockEntityRenderState {
		float t, yaw;
		/** The piece it is at, and the suit; null while nothing is made. */
		String making;
		SuitPiece piece = SuitPiece.BOOTS;
		/** Of each piece on the stand, the suit it belongs to; null without it. */
		final String[] stand = new String[SuitPiece.values().length];
	}

	/** From the way its rig looks to the way it does, in radians. */
	private static float yaw(ProductionLineBlockEntity line) {
		return -line.quarters() * Mth.HALF_PI;
	}

	/** Where in the world that is. */
	public static Vec3 inWorld(ProductionLineBlockEntity line, Vector3f at) {
		return line.middle().add(new Vec3(new Vector3f(at).rotateY(yaw(line))));
	}

	/** Which of the two sizes that suit is made in. */
	public static Size size(String suit) {
		return LinePlates.size(suit);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ProductionLineBlockEntity line, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(line, state, partialTick, cameraPos, crumbling);
		state.yaw = yaw(line);
		state.making = line.sequence().isRunning() ? line.suit() : null;
		int there = 0;
		for (SuitPiece piece : SuitPiece.values()) {
			state.stand[piece.ordinal()] = line.piece(piece).getItem() instanceof MarkSuitPieceItem one ? one.suit().id() : null;
			if (state.stand[piece.ordinal()] != null) there++;
		}
		// At rest, the post of its stand is as high as what it carries.
		state.piece = state.making != null ? line.sequence().piece() : SuitPiece.byOrdinal(there);
		state.t = state.making == null ? 0f : line.time(partialTick);
		if (state.making != null) finishes.computeIfAbsent(state.making, LineFinish::of);
		if (line.getLevel() != null) state.lightCoords = LightCoordsUtil.getLightCoords(line.getLevel(), line.getBlockPos().above());
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5, 0, 0.5);
		pose.mulPose(new Matrix4f().rotationY(state.yaw).translate(0f, 0f, -0.5f));
		LineParts.moving(state.making == null ? Size.PLAIN : LinePlates.size(state.making), state.piece, state.t, (model, at) -> metal(model, at, state, pose, collector));
		for (SuitPiece piece : SuitPiece.values()) {
			String suit = state.stand[piece.ordinal()];
			if (suit != null && !(state.making != null && piece == state.piece)) plates(suit).standing(piece, (one, part, at) -> painted(suit, part, at, 1f, state, pose, collector));
		}
		if (state.making != null) made(state, pose, collector);
		pose.popPose();
	}

	private LinePlates plates(String suit) {
		return suits.computeIfAbsent(suit, LinePlates::new);
	}

	private void metal(String model, Matrix4f at, State state, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		pose.mulPose(at);
		collector.submitBlockModel(pose, METAL, parts.computeIfAbsent(model, ProductionLineRenderer::parts), BlockModelRenderState.EMPTY_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	private static List<BlockStateModelPart> parts(String name) {
		List<BlockStateModelPart> parts = new ArrayList<>();
		BlockStateModel model = Minecraft.getInstance().getModelManager().getModel(MODELS.get(name));
		if (model != null) model.collectParts(RandomSource.create(0), parts);
		return parts;
	}

	/** Bare metal first, hot then cold; painted from the side of the gate that it has gone over. */
	private void made(State state, PoseStack pose, SubmitNodeCollector collector) {
		String suit = state.making;
		RenderType shell = SuitArmorRenderer.shell(suit);
		LineFinish finish = finishes.get(suit);
		if (shell == null) return;
		float edge = finish == null ? -Float.MAX_VALUE : LineRig.painted(state.t);
		int heat = finish == null ? 0 : Math.round(230 * LineRig.heat(state.t));
		plates(suit).draw(state.piece, state.t, (piece, part, at) -> {
			if (edge == -Float.MAX_VALUE) {
				painted(suit, part, at, LineRig.lamps(state.t), state, pose, collector);
				return;
			}
			if (edge < Float.MAX_VALUE) {
				cut(part, at, edge, true, shell, state.lightCoords, pose, collector);
				cut(part, at, edge, false, finish.bare(), state.lightCoords, pose, collector);
				return;
			}
			pose.pushPose();
			pose.mulPose(at);
			collector.submitModelPart(part, pose, finish.bare(), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			if (heat > 0) collector.order(1).submitModelPart(part, pose, finish.hot(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, heat << 24 | 0xFFFFFF);
			pose.popPose();
		});
	}

	private static void painted(String suit, ModelPart part, Matrix4f at, float lit, State state, PoseStack pose, SubmitNodeCollector collector) {
		RenderType shell = SuitArmorRenderer.shell(suit);
		if (shell == null) return;
		pose.pushPose();
		pose.mulPose(at);
		collector.submitModelPart(part, pose, shell, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
		if (lit > 0.01f) collector.order(1).submitModelPart(part, pose, SuitArmorRenderer.lamps(suit), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, Math.round(255 * lit) << 24 | 0xFFFFFF);
		pose.popPose();
	}

	/** What there is of it on one side of the gate, face by face. */
	private static void cut(ModelPart part, Matrix4f at, float edge, boolean beyond, RenderType type, int light, PoseStack pose, SubmitNodeCollector collector) {
		PoseStack own = new PoseStack();
		own.mulPose(at);
		// A corner, then which way its face looks.
		List<float[]> corners = new ArrayList<>();
		part.visit(own, (place, path, index, cube) -> {
			for (ModelPart.Polygon face : cube.polygons) {
				List<float[]> whole = new ArrayList<>();
				Vector3f way = place.transformNormal(face.normal(), new Vector3f());
				for (ModelPart.Vertex one : face.vertices()) {
					Vector3f to = place.pose().transformPosition(one.worldX(), one.worldY(), one.worldZ(), new Vector3f());
					whole.add(new float[]{to.x, to.y, to.z, one.u(), one.v(), way.x, way.y, way.z});
				}
				corners.addAll(LineCut.quads(LineCut.cut(whole, edge, beyond)));
			}
		});
		if (corners.isEmpty()) return;
		collector.submitCustomGeometry(pose, type, (to, out) -> corners.forEach(one -> corner(to, out, one, light)));
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer out, float[] at, int light) {
		out.addVertex(pose, at[0], at[1], at[2]).setColor(-1).setUv(at[3], at[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, at[5], at[6], at[7]);
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // it is five blocks long
	}

	@Override
	public int getViewDistance() {
		return FAR; // or a part of the machine would be missing
	}
}
