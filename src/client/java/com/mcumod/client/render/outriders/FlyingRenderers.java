package com.mcumod.client.render.outriders;

import com.mcumod.McuMod;
import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.phases.outriders.entity.ChainHammer;
import com.mcumod.phases.outriders.entity.CullObsidian;
import com.mcumod.phases.outriders.entity.NeedleShip;
import com.mcumod.phases.outriders.entity.ThrownSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** What comes down from the sky, what hangs on a chain, and what comes back to the hand. */
final class FlyingRenderers {

	private FlyingRenderers() {
	}

	private static RenderType solid(String name) {
		return RenderTypes.entityCutout(McuMod.id("textures/entity/outriders/" + name + ".png"));
	}

	private static RenderType glow(String name) {
		return RenderTypes.eyes(McuMod.id("textures/entity/outriders/" + name + "_glow.png"));
	}

	private static final class Shape extends JointedModel<EntityRenderState> {
		Shape(ModelPart root, String name) {
			super(root, name);
		}
	}

	/** A tower that falls along its own axis, a little aslant, and stands so. */
	static final class Ship extends EntityRenderer<NeedleShip, Ship.State> {

		static final class State extends EntityRenderState {
			private float yaw, above, shakes, burns;
		}

		private static final RenderType HULL = solid("needle_ship"), LIGHT = glow("needle_ship");
		private final ModelPart ship;

		Ship(EntityRendererProvider.Context context) {
			super(context);
			ship = new Shape(context.bakeLayer(JointedModel.location("needle_ship")), "needle_ship").joint("ship");
			shadowRadius = 0;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(NeedleShip one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			double now = one.level().getGameTime() + (double) partialTick, since = one.landed(now);
			state.yaw = one.getYRot();
			state.above = (float) one.above(now);
			state.shakes = since > 0 && since < 26 ? (float) (Math.sin(since * 1.7) * Math.exp(-since * 0.16) * 1.6) : 0;
			state.burns = one.isDown(now) ? 0.62f + 0.18f * Mth.sin((float) (now % 24000) * 0.08f) : 1;
			// Not the shadow of its own foot: the sky over it.
			state.lightCoords = LightCoordsUtil.pack(state.burns >= 1 ? 9 : 4, 15);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			pose.pushPose();
			pose.rotateDegrees(Axis.YP, state.yaw);
			pose.rotateDegrees(Axis.ZP, 6 + state.shakes);
			pose.translate(0, state.above - 1, 0);
			pose.scale(-NeedleShip.SCALE, -NeedleShip.SCALE, NeedleShip.SCALE);
			pose.translate(0, -1.5f, 0);
			out.submitModelPart(ship, pose, HULL, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			int v = (int) (255 * Mth.clamp(state.burns, 0f, 1f));
			out.submitModelPart(ship, pose, LIGHT, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, 0xFF000000 | v << 16 | v << 8 | v);
			pose.popPose();
			super.submit(state, pose, out, camera);
		}

		/** Its picture is not where it stands. */
		@Override
		protected boolean affectedByCulling(NeedleShip one) {
			return false;
		}
	}

	/** The head of the hammer, and as many links as there are between it and his hand. */
	static final class Hammer extends EntityRenderer<ChainHammer, Hammer.State> {

		static final class State extends EntityRenderState {
			private Vec3 chain = Vec3.ZERO;
			private float turns;
		}

		private static final RenderType IRON = solid("chain_hammer"), LIGHT = glow("chain_hammer");
		private static final float SIZE = 1.7f, LINK = 0.24f;
		private final ModelPart head, link;

		Hammer(EntityRendererProvider.Context context) {
			super(context);
			Shape shape = new Shape(context.bakeLayer(JointedModel.location("chain_hammer")), "chain_hammer");
			head = shape.joint("head");
			link = shape.joint("link");
			shadowRadius = 0.4f;
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(ChainHammer one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			CullObsidian by = one.owner();
			state.chain = by == null ? Vec3.ZERO : by.grip().subtract(by.position()).add(by.getPosition(partialTick)).subtract(one.getPosition(partialTick)).subtract(0, one.getBbHeight() / 2, 0);
			state.turns = (one.tickCount + partialTick) * 38;
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			double long_ = state.chain.length();
			pose.pushPose();
			pose.translate(0, state.boundingBoxHeight / 2, 0);
			if (long_ > 0.05) {
				Vec3 way = state.chain.scale(1 / long_);
				pose.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(way.x, way.z)));
				pose.rotateDegrees(Axis.XP, (float) -Math.toDegrees(Math.asin(way.y)));
			}
			pose.pushPose();
			pose.rotateDegrees(Axis.ZP, state.turns);
			pose.scale(SIZE, SIZE, SIZE);
			out.submitModelPart(head, pose, IRON, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
			out.submitModelPart(head, pose, LIGHT, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
			for (int i = 1; i * LINK < long_ && i < 90; i++) {
				pose.pushPose();
				// It hangs a little in the middle.
				double part = i * LINK / long_;
				pose.translate(0, -0.5 * part * (1 - part), i * LINK);
				pose.rotateDegrees(Axis.ZP, i % 2 * 90);
				pose.scale(1.7f, 1.7f, 1.7f);
				out.submitModelPart(link, pose, IRON, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
				pose.popPose();
			}
			pose.popPose();
			super.submit(state, pose, out, camera);
		}

		@Override
		protected boolean affectedByCulling(ChainHammer one) {
			return false;
		}
	}

	/** Points first on the way out, and on the way back. */
	static final class Spear extends EntityRenderer<ThrownSpear, Spear.State> {

		static final class State extends EntityRenderState {
			private final ItemStackRenderState item = new ItemStackRenderState();
			private float yaw, pitch, turns;
		}

		private final ItemModelResolver items;

		Spear(EntityRendererProvider.Context context) {
			super(context);
			items = context.getItemModelResolver();
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(ThrownSpear one, State state, float partialTick) {
			super.extractRenderState(one, state, partialTick);
			state.yaw = one.getYRot(partialTick);
			state.pitch = one.getXRot(partialTick);
			state.turns = state.ageInTicks * 24;
			items.updateForNonLiving(state.item, one.getItem(), ItemDisplayContext.NONE, one);
		}

		@Override
		public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
			pose.pushPose();
			pose.translate(0, state.boundingBoxHeight / 2, 0);
			pose.rotateDegrees(Axis.YP, state.yaw);
			pose.rotateDegrees(Axis.XP, 90 - state.pitch);
			pose.rotateDegrees(Axis.YP, state.turns);
			state.item.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
			pose.popPose();
			super.submit(state, pose, out, camera);
		}
	}
}
