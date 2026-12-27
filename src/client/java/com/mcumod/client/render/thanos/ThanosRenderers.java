package com.mcumod.client.render.thanos;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.hela.Glow;
import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.client.render.hela.WalkingModel;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.thanos.ThanosItems;
import com.mcumod.phases.thanos.entity.FallingMoon;
import com.mcumod.phases.thanos.entity.HurledBlade;
import com.mcumod.phases.thanos.entity.Thanos;
import com.mcumod.phases.thanos.entity.ThrownBlade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Thanos and his doubles, his blade in the air, the pieces of the moon. */
final class ThanosRenderers {

	/** Of his drawing: two blocks and two thirds from the ground to the top of his head. */
	static final float SIZE = 1.3f;

	private ThanosRenderers() {
	}

	private static Identifier picture(String name) {
		return McuMod.id("textures/entity/thanos/" + name + ".png");
	}

	/** Him, or what the Soul Stone makes of him. */
	static final class Body<T extends Trooper> extends MobRenderer<T, WalkingModel.State, ThanosModel> {
		private static final Identifier SKIN = picture("thanos");
		private static final RenderType SOUL = RenderTypes.entityTranslucent(SKIN), HOLE = RenderTypes.entityTranslucentEmissive(picture("space_hole"));
		private final boolean soul;

		Body(EntityRendererProvider.Context context, boolean soul) {
			super(context, new ThanosModel(context.bakeLayer(JointedModel.location("thanos"))), soul ? 0 : 0.8f);
			this.soul = soul;
			addLayer(new Glow<>(this, "thanos", "thanos", state -> state.deathTime > 0 ? 0 : soul ? 0.35f : 0.8f + 0.2f * Mth.sin(state.ageInTicks * 0.15f)));
		}

		@Override
		public WalkingModel.State createRenderState() {
			return new ThanosModel.Look();
		}

		@Override
		public void extractRenderState(T one, WalkingModel.State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			WalkingModel.read(one, state, partialTick);
			ThanosModel.Look look = (ThanosModel.Look) state;
			look.soul = soul;
			if (one instanceof Thanos he) {
				look.phase = he.phase();
				look.armed = he.isArmed();
			}
		}

		@Override
		protected void scale(WalkingModel.State state, PoseStack pose) {
			pose.scale(SIZE, SIZE, SIZE);
		}

		@Override
		public void submit(WalkingModel.State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			if (state.action == Thanos.ARRIVE && state.time < 52) hole(state, pose, out);
			// He is not there before the hole is wide enough.
			if (state.action != Thanos.ARRIVE || state.time > 12) super.submit(state, pose, out, camera);
		}

		@Override
		protected float getShadowRadius(WalkingModel.State state) {
			return state.action == Thanos.ARRIVE && state.time <= 12 ? 0 : super.getShadowRadius(state);
		}

		/** Behind him, wide open, then gone. */
		private static void hole(WalkingModel.State state, PoseStack pose, SubmitNodeCollector out) {
			float t = state.time, open = JointedModel.ease(t, 0, 12) * (1 - JointedModel.ease(t, 38, 52));
			if (open < 0.01f) return;
			Vec3 back = Vec3.directionFromRotation(0, state.bodyRot), at = back.scale(-0.9).add(0, 1.75, 0);
			for (int i = 0; i < 3; i++) {
				RuneDisc.submit(out.order(1 + i), pose, HOLE, at.add(back.scale(0.05 * i)), back, open * (2.5 - 0.45 * i), t * (0.05 + 0.035 * i), RuneDisc.argb(0xFFFFFF, open * (0.95f - 0.15f * i)));
			}
		}

		@Override
		protected RenderType getRenderType(WalkingModel.State state, boolean visible, boolean ghost, boolean outlined) {
			return soul && visible ? SOUL : super.getRenderType(state, visible, ghost, outlined);
		}

		@Override
		protected int getModelTint(WalkingModel.State state) {
			return soul ? (int) (120 + 30 * Mth.sin(state.ageInTicks * 0.4f)) << 24 | 0xFFAE52 : super.getModelTint(state);
		}

		@Override
		protected AABB getBoundingBoxForCulling(T one, float partialTick) {
			return super.getBoundingBoxForCulling(one, partialTick).inflate(2, 1, 2);
		}

		@Override
		public Identifier getTextureLocation(WalkingModel.State state) {
			return SKIN;
		}
	}

	/** Flat, and turning faster than one can follow: his, or that of whoever took it from him. */
	static final class Blade<T extends Entity> extends EntityRenderer<T, Blade.State> {

		static final class State extends EntityRenderState {
			private final ItemStackRenderState item = new ItemStackRenderState();
			private float turns, slant;
		}

		private final ItemModelResolver items;
		private final float size;

		Blade(EntityRendererProvider.Context context, float size) {
			super(context);
			items = context.getItemModelResolver();
			this.size = size;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(T one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.turns = state.ageInTicks * 46;
			state.slant = one.getYRot(partialTick);
			items.updateForNonLiving(state.item, one instanceof ThrownBlade thrown ? thrown.getItem() : new ItemStack(ThanosItems.BLADE), ItemDisplayContext.NONE, one);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0, state.boundingBoxHeight / 2, 0);
			pose.rotateDegrees(Axis.YP, state.slant);
			pose.rotateDegrees(Axis.ZP, 14);
			pose.rotateDegrees(Axis.YP, state.turns);
			pose.rotateDegrees(Axis.ZP, 90);
			pose.scale(size, size, size);
			state.item.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			pose.popPose();
			super.submit(state, pose, out, camera);
		}
	}

	static final class Moon extends EntityRenderer<FallingMoon, Moon.State> {

		static final class State extends EntityRenderState {
			private float size, yaw, tumbles;
		}

		private static final class Shape extends JointedModel<EntityRenderState> {
			Shape(ModelPart root) {
				super(root, "falling_moon");
			}
		}

		private static final RenderType ROCK = RenderTypes.entityCutout(picture("falling_moon"));
		private final ModelPart moon;

		Moon(EntityRendererProvider.Context context) {
			super(context);
			moon = new Shape(context.bakeLayer(JointedModel.location("falling_moon"))).joint("moon");
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(FallingMoon one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.size = one.size();
			state.yaw = one.getYRot();
			state.tumbles = state.ageInTicks * 5;
			state.lightCoords = LightCoordsUtil.pack(6, 15);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0, 1.2 * state.size, 0);
			pose.rotateDegrees(Axis.YP, state.yaw);
			pose.rotateDegrees(Axis.XP, state.tumbles);
			float size = 1.9f * state.size;
			pose.scale(-size, -size, size);
			out.submitModelPart(moon, pose, ROCK, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
			super.submit(state, pose, out, camera);
		}

		@Override
		protected boolean affectedByCulling(FallingMoon one) {
			return false;
		}
	}
}
