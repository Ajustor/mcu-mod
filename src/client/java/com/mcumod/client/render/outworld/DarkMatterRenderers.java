package com.mcumod.client.render.outworld;

import com.mcumod.McuMod;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.phases.phase3.svartalfheim.DarkCruiser;
import com.mcumod.phases.phase3.svartalfheim.DarkLance;
import com.mcumod.phases.phase3.svartalfheim.DarkSphere;
import com.mcumod.phases.phase3.svartalfheim.MalekithRules;
import com.mcumod.phases.phase3.svartalfheim.RedWave;
import com.mcumod.phases.phase3.svartalfheim.SvartalfEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What Malekith comes in and what he throws: the ship, the lances, the balls of dark matter. Drawn by tools/dark_matter.py. */
final class DarkMatterRenderers {

	/** How much bigger than drawn the ship is. */
	private static final float SCALE = 16;

	private DarkMatterRenderers() {
	}

	static void register() {
		for (String name : new String[]{"dark_cruiser", "dark_lance"}) ModelLayerRegistry.registerModelLayer(JointedModel.location(name), () -> JointedModel.layer(name));
		EntityRendererRegistry.register(SvartalfEntities.DARK_CRUISER, Ship::new);
		EntityRendererRegistry.register(SvartalfEntities.DARK_LANCE, Lance::new);
		EntityRendererRegistry.register(SvartalfEntities.DARK_SPHERE, Sphere::new);
		EntityRendererRegistry.register(SvartalfEntities.RED_WAVE, Wave::new);
	}

	private static Identifier picture(String name) {
		return McuMod.id("textures/entity/svartalf/" + name + ".png");
	}

	private static final class Shape extends JointedModel<EntityRenderState> {
		Shape(ModelPart root, String name) {
			super(root, name);
		}
	}

	private static ModelPart bake(EntityRendererProvider.Context context, String name, String joint) {
		return new Shape(context.bakeLayer(JointedModel.location(name)), name).joint(joint);
	}

	private static int grey(float strength) {
		int v = (int) (255 * Mth.clamp(strength, 0f, 1f));
		return 0xFF000000 | v << 16 | v << 8 | v;
	}

	/** Its picture comes, stops, lights what is under it, and goes. */
	private static final class Ship extends EntityRenderer<DarkCruiser, Ship.State> {

		static final class State extends EntityRenderState {
			private Vec3 at = Vec3.ZERO;
			private float yaw, sways, shines;
		}

		private static final RenderType HULL = RenderTypes.entityCutout(picture("dark_cruiser")), LAMPS = RenderTypes.eyes(picture("dark_cruiser_glow")), BEAM = RenderTypes.entityTranslucentEmissive(picture("beam"));
		private static final int PALE = 0xC9DCEB;
		private final ModelPart ship;

		Ship(EntityRendererProvider.Context context) {
			super(context);
			ship = bake(context, "dark_cruiser", "ship");
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(DarkCruiser one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			double now = one.level().getGameTime() + (double) partialTick;
			double[] way = one.way(now);
			float t = (float) (now % 24000);
			state.at = new Vec3(way[0], way[1] + 0.35 * Mth.sin(t * 0.05f), way[2]);
			state.yaw = (float) way[3];
			state.sways = 1.2f * Mth.sin(t * 0.037f) + (float) way[3] * 0.4f;
			state.shines = one.shines(now);
			state.lightCoords = LightCoordsUtil.pack(5, 15);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(state.at.x, state.at.y, state.at.z);
			pose.pushPose();
			// Its nose is towards the north on the drawing; it flies to the east.
			pose.rotateDegrees(Axis.YP, -90 - state.yaw);
			pose.rotateDegrees(Axis.ZP, state.sways);
			pose.scale(-SCALE, -SCALE, SCALE);
			out.submitModelPart(ship, pose, HULL, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			out.submitModelPart(ship, pose, LAMPS, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
			if (state.shines > 0.2f) {
				Vec3 top = new Vec3(0, -4, 0), foot = new Vec3(0, -MalekithRules.HOVERS * state.shines, 0);
				for (int i = 0; i < 2; i++) {
					double wide = i == 0 ? 1.7 : 1.0;
					int colour = RuneDisc.argb(PALE, state.shines * (i == 0 ? 0.13f : 0.10f));
					out.order(1 + i).submitCustomGeometry(pose, BEAM, (p, vc) -> GeometryUtil.beam(p, vc, top, foot, wide * 0.8, wide * 1.6, colour, LightCoordsUtil.FULL_BRIGHT));
				}
			}
			pose.popPose();
			super.submit(state, pose, out, camera);
		}

		/** Its picture is not where it is. */
		@Override
		protected boolean affectedByCulling(DarkCruiser one) {
			return false;
		}
	}

	/** Up at once out of a mark that opened little by little, and back. */
	private static final class Lance extends EntityRenderer<DarkLance, Lance.State> {

		static final class State extends EntityRenderState {
			private float height, sign, yaw, tilt;
		}

		private static final RenderType SPIKE = RenderTypes.entityCutout(picture("dark_lance")), GLOW = RenderTypes.eyes(picture("dark_lance_glow")), MARK = RenderTypes.eyes(picture("lance_mark"));
		/** Of the drawing, in blocks; and how big it is. */
		private static final float TALL = 2.5f, SIZE = (float) (MalekithRules.LANCE_HIGH / TALL);
		private final ModelPart spike;

		Lance(EntityRendererProvider.Context context) {
			super(context);
			spike = bake(context, "dark_lance", "lance");
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(DarkLance one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			float age = one.tickCount + partialTick;
			state.height = one.height(age);
			state.sign = age > one.comes() + MalekithRules.LANCE_LASTS ? state.height : Mth.clamp(age / one.comes(), 0f, 1f);
			state.yaw = one.getYRot();
			state.tilt = (one.getId() % 5 - 2) * 2.5f;
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			// As wide as what it strikes, from the first moment: only its light grows.
			if (state.sign > 0.02f) RuneDisc.submit(out, pose, MARK, new Vec3(0, 0.04, 0), new Vec3(0, 1, 0), MalekithRules.LANCE_WIDE * 1.12, Math.toRadians(state.yaw), grey(0.35f + 0.65f * state.sign * state.sign));
			if (state.height > 0.01f) {
				pose.pushPose();
				pose.rotateDegrees(Axis.YP, state.yaw);
				pose.rotateDegrees(Axis.XP, state.tilt);
				pose.translate(0, (state.height - 1) * MalekithRules.LANCE_HIGH, 0);
				pose.scale(-SIZE, -SIZE, SIZE);
				out.submitModelPart(spike, pose, SPIKE, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
				out.submitModelPart(spike, pose, GLOW, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
				pose.popPose();
			}
			super.submit(state, pose, out, camera);
		}

		@Override
		protected AABB getBoundingBoxForCulling(DarkLance one, float partialTick) {
			return super.getBoundingBoxForCulling(one, partialTick).inflate(1, 0, 1).expandTowards(0, MalekithRules.LANCE_HIGH, 0);
		}
	}

	/** A low wall of light that widens, as high as one has to jump, and what it leaves on the ground for a moment. */
	private static final class Wave extends EntityRenderer<RedWave, Wave.State> {

		static final class State extends EntityRenderState {
			private float far, seen;
		}

		private static final RenderType LIGHT = RenderTypes.entityTranslucentEmissive(picture("beam"));
		private static final int RED = 0xFF3347;
		private static final double TRAIL = 1.8;

		Wave(EntityRendererProvider.Context context) {
			super(context);
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(RedWave one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.far = (float) one.far(one.level().getGameTime() + (double) partialTick);
			// It dies away as it reaches its end, it is not cut off.
			state.seen = Mth.clamp((float) (MalekithRules.WAVE_FAR - state.far) / 2.5f, 0.25f, 1f);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			if (state.far > 0) {
				int full = RuneDisc.argb(RED, 0.95f * state.seen), top = RuneDisc.argb(RED, 0.25f * state.seen), low = RuneDisc.argb(RED, 0.5f * state.seen), none = RuneDisc.argb(RED, 0);
				double far = state.far, back = Math.max(0, far - TRAIL);
				out.submitCustomGeometry(pose, LIGHT, (p, vc) -> {
					band(p, vc, back, 0.05, none, far, 0.05, low);
					band(p, vc, far, 0.05, full, far - 0.1, MalekithRules.WAVE_HIGH, top);
				});
			}
			super.submit(state, pose, out, camera);
		}

		/** Between two circles around the middle, each with its colour. */
		private static void band(PoseStack.Pose pose, VertexConsumer vc, double from, double fromUp, int fromColour, double to, double toUp, int toColour) {
			int parts = 72;
			for (int i = 0; i < parts; i++) {
				double a = Math.PI * 2 * i / parts, b = Math.PI * 2 * (i + 1) / parts;
				at(pose, vc, a, from, fromUp, fromColour);
				at(pose, vc, b, from, fromUp, fromColour);
				at(pose, vc, b, to, toUp, toColour);
				at(pose, vc, a, to, toUp, toColour);
			}
		}

		private static void at(PoseStack.Pose pose, VertexConsumer vc, double angle, double far, double up, int colour) {
			vc.addVertex(pose, (float) (Math.cos(angle) * far), (float) up, (float) (Math.sin(angle) * far)).setColor(colour).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
		}

		@Override
		protected AABB getBoundingBoxForCulling(RedWave one, float partialTick) {
			return super.getBoundingBoxForCulling(one, partialTick).inflate(MalekithRules.WAVE_FAR, 0, MalekithRules.WAVE_FAR);
		}
	}

	/** Black, whatever is around, in a thin ring of light that turns; what it pulls is drawn on the ground from the first sign on. */
	private static final class Sphere extends EntityRenderer<DarkSphere, Sphere.State> {

		static final class State extends EntityRenderState {
			private float width, opened, turns;
			private boolean pulls;
		}

		private static final RenderType BALL = RenderTypes.entityTranslucentEmissive(picture("dark_ball")), SWIRL = RenderTypes.entityTranslucentEmissive(picture("dark_swirl")), MARK = RenderTypes.entityTranslucentEmissive(picture("pull_mark"));

		Sphere(EntityRendererProvider.Context context) {
			super(context);
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(DarkSphere one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.turns = one.tickCount + partialTick;
			state.width = one.width(state.turns);
			state.pulls = one.pulls();
			state.opened = one.open(state.turns);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			Vec3 to = camera.pos.subtract(state.x, state.y, state.z).normalize(), up = new Vec3(0, 1, 0);
			if (state.pulls) {
				float seen = state.opened < 0 ? 0.45f + 0.35f * Mth.sin(state.turns * 0.9f) : 0.55f * Math.min(1, state.width * 2);
				RuneDisc.submit(out, pose, MARK, new Vec3(0, -1.15, 0), up, MalekithRules.PULLS, -state.turns * 0.03, RuneDisc.argb(0xFFFFFF, seen));
				if (state.opened > 0) RuneDisc.submit(out.order(1), pose, SWIRL, new Vec3(0, -0.2, 0), up, 3.2 * state.width, -state.turns * 0.22, RuneDisc.argb(0xFFFFFF, 0.85f));
			}
			double size = (state.pulls ? 1.25 : 1.75) * state.width;
			if (size > 0.02) RuneDisc.submit(out.order(2), pose, BALL, Vec3.ZERO, to, size, state.turns * 0.08, 0xFFFFFFFF);
			super.submit(state, pose, out, camera);
		}

		@Override
		protected AABB getBoundingBoxForCulling(DarkSphere one, float partialTick) {
			return super.getBoundingBoxForCulling(one, partialTick).inflate(MalekithRules.PULLS, 1, MalekithRules.PULLS);
		}
	}
}
