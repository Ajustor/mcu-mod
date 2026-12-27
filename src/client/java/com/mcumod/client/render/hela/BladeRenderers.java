package com.mcumod.client.render.hela;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.hela.entity.FlyingBlade;
import com.mcumod.phases.hela.entity.HelaBlade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Blades: those that leave the ground, with the crack that announces them, and those that fly. */
final class BladeRenderers {

	private static final RenderType BLADES = RenderTypes.entityCutout(McuMod.id("textures/entity/hela/hela_blades.png")), BLADES_GLOW = RenderTypes.eyes(McuMod.id("textures/entity/hela/hela_blades_glow.png")),
			ARROW = RenderTypes.entityCutout(McuMod.id("textures/entity/hela/dead_archer.png")), ARROW_GLOW = RenderTypes.eyes(McuMod.id("textures/entity/hela/dead_archer_glow.png")),
			CRACK = RenderTypes.eyes(McuMod.id("textures/entity/hela/crack.png"));

	private BladeRenderers() {
	}

	private static final class Shape extends JointedModel<EntityRenderState> {
		Shape(ModelPart root, String name) {
			super(root, name);
		}
	}

	private static void part(ModelPart part, PoseStack pose, SubmitNodeCollector out, RenderType solid, RenderType glow, int light) {
		out.submitModelPart(part, pose, solid, light, OverlayTexture.NO_OVERLAY, null);
		out.submitModelPart(part, pose, glow, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
	}

	static final class Ground extends EntityRenderer<HelaBlade, Ground.State> {

		static final class State extends EntityRenderState {
			private float height, sign, size, yaw, tilt;
		}

		private final ModelPart blades;

		Ground(EntityRendererProvider.Context context) {
			super(context);
			blades = new Shape(context.bakeLayer(JointedModel.location("hela_blades")), "hela_blades").joint("ground");
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(HelaBlade one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			float age = one.tickCount + partialTick;
			state.height = one.height(age);
			state.sign = Mth.clamp(age / one.comes(), 0f, 1f);
			state.size = one.size();
			state.yaw = one.getYRot() + (one.getId() % 5 - 2) * 9;
			state.tilt = (one.getId() % 7 - 3) * 2.2f;
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			// The crack opens little by little, and closes behind them.
			float open = state.height > 0 ? 0.75f * state.height : state.sign * state.sign;
			if (open > 0.02f) RuneDisc.submit(out, pose, CRACK, new Vec3(0, 0.03, 0), new Vec3(0, 1, 0), state.size * (0.45 + 0.8 * open), Math.toRadians(state.yaw), RuneDisc.argb(shade(0.35f + 0.65f * open), 1));
			if (state.height > 0.01f) {
				pose.pushPose();
				pose.rotateDegrees(Axis.YP, state.yaw);
				pose.rotateDegrees(Axis.XP, state.tilt);
				float size = state.size * 0.92f;
				pose.translate(0f, (state.height - 1) * 2.4f * size, 0f);
				pose.scale(-size, -size, size);
				pose.translate(0f, -1.501f, 0f);
				part(blades, pose, out, BLADES, BLADES_GLOW, state.lightCoords);
				pose.popPose();
			}
			super.submit(state, pose, out, camera);
		}

		private static int shade(float strength) {
			int v = (int) (255 * Mth.clamp(strength, 0f, 1f));
			return v << 16 | v << 8 | v;
		}
	}

	/** Point first, whatever way it goes. */
	static final class Flying extends EntityRenderer<FlyingBlade, Flying.State> {

		static final class State extends EntityRenderState {
			private float yaw, pitch;
		}

		private final ModelPart part;
		private final boolean arrow;

		Flying(EntityRendererProvider.Context context, boolean arrow) {
			super(context);
			this.arrow = arrow;
			String name = arrow ? "dead_archer" : "hela_blades";
			part = new Shape(context.bakeLayer(JointedModel.location(name)), name).joint(arrow ? "arrow" : "thrown");
			// Taken out of the hand that held it.
			part.setPos(0, 0, 0);
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(FlyingBlade one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			Vec3 way = one.getDeltaMovement();
			if (way.lengthSqr() < 1.0e-6) return;
			state.yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
			state.pitch = (float) Math.toDegrees(Math.atan2(-way.y, way.horizontalDistance()));
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0f, 0.17f, 0f);
			pose.rotateDegrees(Axis.YP, 180f - state.yaw);
			pose.rotateDegrees(Axis.XP, -state.pitch);
			if (arrow) pose.rotateDegrees(Axis.XP, 90f); // it lies along the arm in its own model
			else pose.rotateDegrees(Axis.ZP, state.ageInTicks * 31);
			pose.scale(-1f, -1f, 1f);
			part(part, pose, out, arrow ? ARROW : BLADES, arrow ? ARROW_GLOW : BLADES_GLOW, LightCoordsUtil.FULL_BRIGHT);
			pose.popPose();
			super.submit(state, pose, out, camera);
		}
	}
}
