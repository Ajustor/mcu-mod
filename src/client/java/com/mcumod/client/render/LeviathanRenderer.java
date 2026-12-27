package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.invasion.InvasionModule;
import com.mcumod.phases.invasion.SkyHole;
import com.mcumod.phases.invasion.entity.Flight;
import com.mcumod.phases.invasion.entity.Flyer;
import com.mcumod.phases.invasion.entity.InvasionEntities;
import com.mcumod.phases.invasion.entity.Leviathan;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A Leviathan (tools/gen_invasion.py): the head, a chain of rings along the way it came, fins that row, and a tail. What is still behind the hole is not drawn. */
public class LeviathanRenderer extends EntityRenderer<Leviathan, LeviathanRenderer.State> {

	private enum Piece {
		HEAD, JAW, RING, FIN_RIGHT, FIN_LEFT, TAIL;

		final ModelLayerLocation layer = new ModelLayerLocation(McuMod.id("leviathan"), name().toLowerCase(Locale.ROOT));
	}

	private static final Identifier TEXTURE = McuMod.id("textures/entity/chitauri/leviathan.png");
	private static final RenderType BODY = RenderTypes.entityCutout(TEXTURE), GLOW = RenderTypes.eyes(McuMod.id("textures/entity/chitauri/leviathan_glow.png"));
	/** A unit of the model is a quarter of a block, four times that of the game. */
	private static final float SIZE = 4f;
	private static final int RINGS = 10;
	/** Blocks: from the tip of the nose to the neck, between two rings, and to the root of the tail. */
	private static final double NECK = 7, STEP = 3.6, TAIL = NECK + RINGS * STEP - 0.6;

	/** One piece of it, from the entity. */
	private static final class Length {
		boolean shown;
		double x, y, z;
		float yaw, pitch;
		int light;
	}

	public static final class State extends EntityRenderState {
		final Length[] lengths = new Length[RINGS + 2];
		float jaw;
		boolean hurt, dead;

		State() {
			for (int i = 0; i < lengths.length; i++) lengths[i] = new Length();
		}
	}

	private final Map<Piece, ChariotRenderer.Model<State>> models = new EnumMap<>(Piece.class);

	private LeviathanRenderer(EntityRendererProvider.Context context) {
		super(context);
		for (Piece piece : Piece.values()) models.put(piece, new ChariotRenderer.Model<>(context.bakeLayer(piece.layer)));
	}

	public static void register() {
		for (Piece piece : Piece.values()) ModelLayerRegistry.registerModelLayer(piece.layer, () -> SuitModelLoader.loadShip("leviathan", piece.layer.layer()));
		EntityRendererRegistry.register(InvasionEntities.LEVIATHAN, LeviathanRenderer::new);
		EntityRendererRegistry.register(InvasionEntities.LEVIATHAN_PART, NoopRenderer::new);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(Leviathan one, float partialTick) {
		return super.getBoundingBoxForCulling(one, partialTick).inflate(Leviathan.LENGTH);
	}

	@Override
	public void extractRenderState(Leviathan one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		SkyHole hole = one.level().getAttached(InvasionModule.SKY_HOLE);
		Vec3 origin = new Vec3(state.x, state.y, state.z);
		for (int i = 0; i < state.lengths.length; i++) {
			Length length = state.lengths[i];
			double back = i == 0 ? 0 : i <= RINGS ? NECK + (i - 0.5) * STEP : TAIL + 2;
			Vec3 at = one.body(back, partialTick), ahead = one.body(Math.max(0, back - 2), partialTick), behind = one.body(back + 2, partialTick), way = ahead.subtract(behind);
			length.shown = one.isStretched() && (hole == null || at.y < hole.plane() + 1 || !hole.spans(at));
			length.x = at.x - origin.x;
			length.y = at.y - origin.y + one.getBbHeight() / 2;
			length.z = at.z - origin.z;
			length.yaw = Flight.yaw(way);
			length.pitch = Flight.pitch(way);
			length.light = LightCoordsUtil.getLightCoords(one.level(), BlockPos.containing(at.x, at.y + 2, at.z));
		}
		float open = one.action() == Flyer.WARN ? Math.min(1f, one.actionTime() / 20f) : one.action() == Flyer.STRIKE ? 1f : 0f;
		state.jaw = 6f + 4f * Mth.sin(state.ageInTicks * 0.05f) + 30f * open;
		state.hurt = one.hurtTime > 0;
		state.dead = one.isDeadOrDying();
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		for (int i = 0; i < state.lengths.length; i++) {
			Length length = state.lengths[i];
			if (!length.shown) continue;
			// Thickest behind the head, then thinner and thinner.
			float along = i / (float) (RINGS + 1), size = SIZE * (i == 0 ? 1.18f : 1.02f - 0.62f * along * along);
			float wave = state.dead ? 0 : Mth.sin(state.ageInTicks * 0.11f - i * 0.75f);
			pose.pushPose();
			pose.translate(length.x, length.y + wave * 0.25f * along, length.z);
			pose.rotateDegrees(Axis.YP, 180f - length.yaw);
			pose.rotateDegrees(Axis.XP, -length.pitch);
			pose.rotateDegrees(Axis.ZP, wave * 4 * along);
			pose.scale(-size, -size, size);
			if (i == 0) {
				// It is drawn from its neck: the entity is the tip of its nose.
				pose.translate(0f, 0f, 22 / 16f);
				draw(Piece.HEAD, state, length.light, pose, collector);
				pose.translate(0f, 1.5f / 16f, -4 / 16f);
				pose.rotateDegrees(Axis.XP, state.jaw);
				draw(Piece.JAW, state, length.light, pose, collector);
			} else if (i <= RINGS) {
				draw(Piece.RING, state, length.light, pose, collector);
				if (i % 3 == 1) {
					float row = 14f + 20f * wave;
					for (boolean right : new boolean[]{true, false}) {
						pose.pushPose();
						pose.translate(right ? -8 / 16f : 8 / 16f, 2 / 16f, 0f);
						pose.rotateDegrees(Axis.ZP, right ? -row : row);
						draw(right ? Piece.FIN_RIGHT : Piece.FIN_LEFT, state, length.light, pose, collector);
						pose.popPose();
					}
				}
			} else {
				pose.rotateDegrees(Axis.XP, wave * 12);
				draw(Piece.TAIL, state, length.light, pose, collector);
			}
			pose.popPose();
		}
		super.submit(state, pose, collector, camera);
	}

	private void draw(Piece piece, State state, int light, PoseStack pose, SubmitNodeCollector collector) {
		collector.submitModel(models.get(piece), state, pose, BODY, light, OverlayTexture.pack(0f, state.hurt), -1, null, state.outlineColor);
		if (!state.dead) collector.submitModel(models.get(piece), state, pose, GLOW, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
	}
}
