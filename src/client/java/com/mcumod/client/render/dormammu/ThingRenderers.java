package com.mcumod.client.render.dormammu;

import com.mcumod.McuMod;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.dormammu.entity.BladeRow;
import com.mcumod.phases.dormammu.entity.DarkAnchor;
import com.mcumod.phases.dormammu.entity.DarkRift;
import com.mcumod.phases.dormammu.entity.Footing;
import com.mcumod.phases.dormammu.entity.KaeciliusRules;
import com.mcumod.phases.dormammu.entity.SpaceShard;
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
import net.minecraft.world.phys.Vec3;

/** The things without a body: rifts, anchors, splinters and the rows of blades. */
final class ThingRenderers {

	private static final RenderType STONE = RenderTypes.entityCutout(McuMod.id("textures/block/dark_stone.png")), CRUST = RenderTypes.entityCutout(McuMod.id("textures/block/dark_crust.png"));

	private ThingRenderers() {
	}

	static final class Rift extends EntityRenderer<DarkRift, Rift.State> {
		static final class State extends EntityRenderState {
			float yaw, open;
			int colour;
			private float closes = -1;
		}

		Rift(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(DarkRift one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.yaw = one.getYRot();
			state.colour = one.kind().colour;
			if (!one.isClosing()) state.closes = -1;
			else if (state.closes < 0) state.closes = state.ageInTicks;
			state.open = Mth.clamp(state.ageInTicks / DarkRift.OPENS, 0f, 1f) * (state.closes < 0 ? 1 : Mth.clamp(1 - (state.ageInTicks - state.closes) / DarkRift.OPENS, 0f, 1f));
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			Paint.rift(out, pose, Vec3.ZERO, state.yaw, state.open, state.ageInTicks, state.colour);
			super.submit(state, pose, out, camera);
		}
	}

	static final class Anchor extends EntityRenderer<DarkAnchor, Anchor.State> {
		static final class State extends EntityRenderState {
			float yaw, left, shake;
			boolean guarded;
		}

		Anchor(EntityRendererProvider.Context context) {
			super(context);
			shadowRadius = 0.7f;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(DarkAnchor one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.yaw = one.getYRot();
			state.left = one.left();
			state.guarded = one.isGuarded();
			state.shake = Mth.clamp(1 - (one.sinceStruck() + partialTick) / 8f, 0f, 1f);
		}

		/** A splinter driven in aslant, smaller ones around it, and a ring that is shut while somebody guards it. */
		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			float rise = Mth.clamp(state.ageInTicks / 10f, 0f, 1f), t = state.ageInTicks;
			pose.pushPose();
			pose.translate(0f, -2.4f * (1 - rise), 0f);
			pose.rotateDegrees(Axis.YP, state.yaw);
			pose.rotateDegrees(Axis.ZP, 7 + state.shake * 5 * Mth.sin(t * 2.4f));
			int light = state.lightCoords;
			out.submitCustomGeometry(pose, STONE, (p, vc) -> {
				GeometryUtil.beam(p, vc, new Vec3(0, -0.2, 0), new Vec3(0, 1.1, 0), 0.42, 0.34, -1, light);
				GeometryUtil.beam(p, vc, new Vec3(0, 1.7, 0), new Vec3(0, 2.7, 0), 0.25, 0.03, -1, light);
				for (int i = 0; i < 5; i++) {
					double a = i * Math.PI * 2 / 5 + 0.4, far = 0.55 + 0.12 * (i % 2);
					GeometryUtil.beam(p, vc, new Vec3(Math.cos(a) * far * 0.7, -0.2, Math.sin(a) * far * 0.7), new Vec3(Math.cos(a) * far * 1.6, 0.6 + 0.25 * (i % 3), Math.sin(a) * far * 1.6), 0.16, 0.02, -1, light);
				}
			});
			// It wears thin where it is struck.
			double waist = 0.14 + 0.18 * state.left;
			out.submitCustomGeometry(pose, CRUST, (p, vc) -> GeometryUtil.beam(p, vc, new Vec3(0, 1.1, 0), new Vec3(0, 1.7, 0), waist, waist * 0.85, -1, LightCoordsUtil.FULL_BRIGHT));
			pose.popPose();
			int colour = state.guarded ? Paint.RED : Paint.GREEN;
			RuneDisc.submit(out, pose, state.guarded ? Paint.DIAL : Paint.KNOT, new Vec3(0, 0.06, 0), new Vec3(0, 1, 0), 1.5 * rise, t * (state.guarded ? 0.01 : 0.03), RuneDisc.argb(colour, 0.8f));
			if (state.guarded) RuneDisc.submit(out, pose, Paint.DIAL, new Vec3(0, 1.4, 0), new Vec3(0, 1, 0), 0.95, -t * 0.03, RuneDisc.argb(colour, 0.55f));
			super.submit(state, pose, out, camera);
		}
	}

	static final class Shard extends EntityRenderer<SpaceShard, Shard.State> {
		static final class State extends EntityRenderState {
			Vec3 way = Vec3.ZERO;
		}

		Shard(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(SpaceShard one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.way = one.getDeltaMovement().lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : one.getDeltaMovement().normalize();
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			Vec3 middle = new Vec3(0, 0.15, 0);
			out.submitCustomGeometry(pose, CRUST, (p, vc) -> {
				GeometryUtil.beam(p, vc, middle, middle.add(state.way.scale(0.55)), 0.09, 0.01, -1, LightCoordsUtil.FULL_BRIGHT);
				GeometryUtil.beam(p, vc, middle, middle.subtract(state.way.scale(0.3)), 0.09, 0.02, -1, LightCoordsUtil.FULL_BRIGHT);
			});
			super.submit(state, pose, out, camera);
		}
	}

	static final class Blades extends EntityRenderer<BladeRow, Blades.State> {
		static final class State extends EntityRenderState {
			Vec3 way = Vec3.ZERO;
			float since, sign;
			final double[] ground = new double[KaeciliusRules.BLADES];
		}

		Blades(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(BladeRow one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.way = one.way();
			state.sign = one.sign();
			state.since = state.ageInTicks - one.sign();
			for (int i = 0; i < state.ground.length; i++) {
				Vec3 at = one.position().add(state.way.scale(KaeciliusRules.bladeAway(i)));
				state.ground[i] = Footing.at(one.level(), at.x, one.getY(), at.z) - one.getY();
			}
		}

		@Override
		protected boolean affectedByCulling(BladeRow one) {
			return false; // far longer than its box
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			float drawn = Mth.clamp(state.ageInTicks / 10f, 0f, 1f), ripe = Mth.clamp(state.ageInTicks / state.sign, 0f, 1f), gone = Mth.clamp(1 - state.since / 14f, 0f, 1f);
			int crack = RuneDisc.argb(Paint.mix(Paint.AMBER, Paint.RED, ripe), (0.45f + 0.5f * ripe) * gone);
			for (int i = 0; i < state.ground.length; i++) {
				if (Double.isNaN(state.ground[i]) || i > drawn * state.ground.length) continue;
				Vec3 at = state.way.scale(KaeciliusRules.bladeAway(i)).add(0, state.ground[i], 0);
				if (gone > 0) RuneDisc.submit(out, pose, Paint.MARK, at.add(0, 0.04, 0), new Vec3(0, 1, 0), 0.72, i, crack);
				float up = KaeciliusRules.out(i, state.since);
				if (up <= 0) continue;
				double high = KaeciliusRules.BLADE_HIGH * up, lean = i % 2 == 0 ? 0.25 : -0.25;
				Vec3 aside = new Vec3(-state.way.z, 0, state.way.x), tip = at.add(aside.scale(lean)).add(0, high, 0);
				out.submitCustomGeometry(pose, CRUST, (p, vc) -> GeometryUtil.beam(p, vc, at.add(0, -0.2, 0), tip, 0.26, 0.02, 0xFFE8F4F8, LightCoordsUtil.FULL_BRIGHT));
			}
			super.submit(state, pose, out, camera);
		}
	}
}
