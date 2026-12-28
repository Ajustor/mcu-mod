package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase1.entity.HoldTheLine;
import com.mcumod.phases.phase2.entity.ShieldTurret;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What heroes set down for a while: they only turn, and grow when they come. */
public abstract class HeroThingsRenderer<T extends Entity> extends EntityRenderer<T, HeroThingsRenderer.State> {

	public static final class State extends EntityRenderState {
		float yaw;
	}

	protected HeroThingsRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.yaw = one.getYRot(partialTick);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, -state.yaw);
		draw(state, pose, out);
		pose.popPose();
		super.submit(state, pose, out, camera);
	}

	/** Looking towards +z. */
	protected abstract void draw(State state, PoseStack pose, SubmitNodeCollector out);

	/** The wall of light: rises from the ground, and flickers before it goes. */
	public static final class Wall extends HeroThingsRenderer<HoldTheLine> {

		private static final RenderType LIGHT = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/hold_the_line.png"));

		public Wall(EntityRendererProvider.Context context) {
			super(context);
		}

		/** Much wider than the box it is known by. */
		@Override
		protected AABB getBoundingBoxForCulling(HoldTheLine wall, float partialTick) {
			return super.getBoundingBoxForCulling(wall, partialTick).inflate(HoldTheLine.WIDTH / 2);
		}

		@Override
		protected void draw(State state, PoseStack pose, SubmitNodeCollector out) {
			float age = state.ageInTicks, left = HoldTheLine.LIFE - age, wide = (float) HoldTheLine.WIDTH / 2;
			float high = (float) HoldTheLine.HEIGHT * Mth.clamp(age / 5f, 0.05f, 1f);
			float alpha = left < 20 ? 0.45f + 0.35f * Mth.sin(age * 1.4f) : 0.85f + 0.1f * Mth.sin(age * 0.25f);
			int colour = (int) (255 * Mth.clamp(alpha, 0.1f, 1f)) << 24 | 0xFFFFFF;
			out.submitCustomGeometry(pose, LIGHT, (p, vc) -> GeometryUtil.quadXY(p, vc, -wide, high, wide, 0, 0, colour, LightCoordsUtil.FULL_BRIGHT));
		}
	}

	/** The turret: three legs, a body, a barrel. */
	public static final class Turret extends HeroThingsRenderer<ShieldTurret> {

		private static final RenderType STEEL = gun("steel"), DARK = gun("dark");
		private static final RenderType LIGHT = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/item/gun_glow.png"));

		public Turret(EntityRendererProvider.Context context) {
			super(context);
			shadowRadius = 0.35f;
		}

		private static RenderType gun(String part) {
			return RenderTypes.entityCutout(McuMod.id("textures/item/gun_" + part + ".png"));
		}

		@Override
		protected void draw(State state, PoseStack pose, SubmitNodeCollector out) {
			float size = Mth.clamp(state.ageInTicks / 8f, 0.2f, 1f);
			int light = state.lightCoords;
			pose.scale(1, size, 1);
			out.submitCustomGeometry(pose, DARK, (p, vc) -> {
				for (int leg = 0; leg < 3; leg++) {
					double angle = Math.PI * 2 * leg / 3 + Math.PI / 3;
					Vec3 foot = new Vec3(Math.sin(angle) * 0.34, 0.02, Math.cos(angle) * 0.34);
					GeometryUtil.beam(p, vc, new Vec3(0, 0.56, 0), foot, 0.035, 0.045, 0xFFFFFFFF, light);
				}
				GeometryUtil.box(p, vc, -0.05f, 0.72f, 0.2f, 0.05f, 0.82f, 0.62f, 0xFFFFFFFF, light);
				GeometryUtil.box(p, vc, -0.09f, 0.52f, -0.09f, 0.09f, 0.62f, 0.09f, 0xFFFFFFFF, light);
			});
			out.submitCustomGeometry(pose, STEEL, (p, vc) -> {
				GeometryUtil.box(p, vc, -0.17f, 0.6f, -0.24f, 0.17f, 0.9f, 0.22f, 0xFFFFFFFF, light);
				GeometryUtil.box(p, vc, -0.24f, 0.65f, -0.16f, -0.17f, 0.83f, 0.12f, 0xFFB8C0C8, light);
				GeometryUtil.box(p, vc, 0.17f, 0.65f, -0.16f, 0.24f, 0.83f, 0.12f, 0xFFB8C0C8, light);
			});
			out.submitCustomGeometry(pose, LIGHT, (p, vc) -> GeometryUtil.box(p, vc, -0.07f, 0.84f, 0.2f, 0.07f, 0.88f, 0.235f, 0xFFFF8A6A, LightCoordsUtil.FULL_BRIGHT));
		}
	}
}
