package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.entity.EnergyBolt;
import com.mcumod.phases.story.entity.RedSkull;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.entity.Trooper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * HYDRA, S.H.I.E.L.D. and their leaders: one body and the parts each of them wears, or a body made like the suits for HYDRA
 * (tools/hydra_bodies.py), and a pose for everything they are about to do.
 */
public class TrooperRenderer extends HumanoidMobRenderer<Trooper, TrooperRenderer.State, TrooperRenderer.Model> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("trooper"), "main");

	/** What each wears besides their clothes. */
	private enum Look {
		HYDRA_RIFLEMAN(false, true), HYDRA_HEAVY(false, true), HYDRA_OFFICER(true, true), RED_SKULL(true, true), STRUCKER(true, true), ZEMO(true, true),
		SHIELD_AGENT(false, false), NICK_FURY(true, false), ENTHRALLED_AGENT(false, false), LOKI(true, false);

		final String id = name().toLowerCase(java.util.Locale.ROOT);
		/** A coat hinders the legs; the sculpted ones have theirs on the legs themselves. */
		final boolean coat, sculpted;
		final ModelLayerLocation layer;

		Look(boolean coat, boolean sculpted) {
			this.coat = coat;
			this.sculpted = sculpted;
			layer = sculpted ? new ModelLayerLocation(McuMod.id(id), "main") : LAYER;
		}

		Identifier texture() {
			return McuMod.id("textures/entity/" + (sculpted ? "hydra/" : "trooper/") + id + ".png");
		}
	}

	public static final class State extends HumanoidRenderState {
		private int action;
		private float time;
	}

	public static final class Model extends HumanoidModel<State> {
		/** Null on the sculpted ones. */
		private final ModelPart coat, cape;
		private final ModelPart[] horns;
		private final Look look;
		/** Of the only one who sits. */
		private final BentLegs legs;

		Model(ModelPart root, Look look) {
			super(root);
			this.look = look;
			legs = look == Look.RED_SKULL ? new BentLegs(root) : null;
			coat = look.sculpted ? null : body.getChild("coat");
			cape = look.sculpted ? null : body.getChild("cape");
			horns = look.sculpted ? new ModelPart[0] : new ModelPart[]{head.getChild("right_horn"), head.getChild("left_horn")};
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot(), body = root.getChild("body"), head = root.getChild("head");
			body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(64, 0).addBox(-4, 0, -2, 8, 10, 4, new CubeDeformation(0.4f)), PartPose.offset(0, 11.4f, 0));
			body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 32).addBox(-5, 0, 0, 10, 18, 1), PartPose.offset(0, 0.2f, 2.6f));
			for (int side = -1; side <= 1; side += 2) {
				// Forward from the temples, then up, then back.
				PartDefinition root1 = head.addOrReplaceChild(side < 0 ? "right_horn" : "left_horn", CubeListBuilder.create().texOffs(32, 32).addBox(-1, -4, -1, 2, 4, 2),
						PartPose.offsetAndRotation(side * 2.4f, -7.2f, -4, 0.75f, 0, side * 0.12f));
				PartDefinition middle = root1.addOrReplaceChild("middle", CubeListBuilder.create().texOffs(40, 32).addBox(-1, -5, -1, 2, 5, 2, new CubeDeformation(-0.15f)),
						PartPose.offsetAndRotation(0, -3.6f, 0, -0.65f, 0, side * 0.08f));
				middle.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(48, 32).addBox(-0.5f, -5, -0.5f, 1, 5, 1), PartPose.offsetAndRotation(0, -4.6f, 0, -0.7f, 0, 0));
			}
			return LayerDefinition.create(mesh, 128, 64);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			if (!look.sculpted) {
				hat.visible = cape.visible = look == Look.LOKI;
				coat.visible = look.coat;
			}
			for (ModelPart horn : horns) horn.visible = look == Look.LOKI;
			// Reflections do everything with the other hand.
			boolean mirrored = state.mainArm == HumanoidArm.LEFT;
			ModelPart main = mirrored ? leftArm : rightArm, other = mirrored ? rightArm : leftArm;
			float side = mirrored ? -1 : 1;
			float t = state.time, in = Mth.clamp(t / 5f, 0f, 1f), breath = Mth.sin(state.ageInTicks * 0.08f) * 0.03f;
			if (legs != null) sit(state.action == Trooper.SIT || state.action == Trooper.RISE, state, breath);
			switch (state.action) {
				case Trooper.SIT, Trooper.RISE -> { }
				case Trooper.AIM, Trooper.VOLLEY, Trooper.BEAM -> aim(in, !look.sculpted || !look.coat || state.action == Trooper.BEAM);
				case Trooper.CHARGE -> {
					float shake = Mth.sin(t * 2.2f) * 0.04f * Mth.clamp(t / 30f, 0f, 1f);
					arms(in, -1.05f + shake, -0.15f, -1.15f + shake, 0.7f);
					body.xRot += 0.12f * in;
				}
				case Trooper.RADIO -> {
					leftArm.xRot = Mth.lerp(in, leftArm.xRot, -2.35f);
					leftArm.yRot = Mth.lerp(in, leftArm.yRot, 0.75f);
					head.zRot = -0.18f * in;
				}
				case Trooper.WIND_UP -> {
					float low = Mth.clamp(t / 12f, 0f, 1f);
					main.xRot = Mth.lerp(low, main.xRot, 1.1f);
					main.zRot = 0.5f * low * side;
					other.xRot = Mth.lerp(low, other.xRot, -0.9f);
					lean(0.45f * low, 1.6f * low);
				}
				case Trooper.LUNGE -> {
					main.xRot = -1.7f;
					other.xRot = 0.9f;
					lean(0.55f, 1.2f);
				}
				case Trooper.BURST -> {
					leftArm.xRot = Mth.lerp(in, leftArm.xRot, -2.9f);
					leftArm.zRot = -0.25f * in + breath * 3;
					rightArm.xRot = Mth.lerp(in, rightArm.xRot, 0.3f);
					head.xRot = Mth.lerp(in, head.xRot, 0.15f);
				}
				case Trooper.THROW -> {
					// The free hand goes back over the shoulder, and the three blades with it.
					float up = Mth.clamp(t / 10f, 0f, 1f);
					other.xRot = Mth.lerp(up, other.xRot, -2.7f);
					other.zRot = 0.35f * up * side;
					main.xRot = Mth.lerp(up, main.xRot, 0.35f);
				}
				case Trooper.SWAY -> {
					float up = Mth.clamp(t / 12f, 0f, 1f);
					main.xRot = Mth.lerp(up, main.xRot, -2.95f);
					main.zRot = Mth.sin(t * 0.9f) * 0.05f;
					other.xRot = Mth.lerp(up, other.xRot, -1.2f);
					other.yRot = 0.4f * side * up;
				}
				case Trooper.STAGGER -> {
					main.xRot = Mth.lerp(in, main.xRot, 0.2f);
					other.xRot = Mth.lerp(in, other.xRot, -2.1f);
					other.yRot = 0.7f * side * in;
					head.xRot = 0.55f * in;
					lean(0.4f * in, 1.4f * in);
				}
				case Trooper.DAZED -> {
					rightArm.xRot = leftArm.xRot = -0.5f * in;
					head.xRot = 0.75f * in;
					head.zRot = Mth.sin(t * 0.25f) * 0.12f;
					lean(0.5f * in, 1.8f * in);
				}
				case Trooper.AWAKEN, Trooper.SPLIT -> {
					float up = Mth.clamp(t / 20f, 0f, 1f);
					rightArm.xRot = leftArm.xRot = -0.35f * up;
					rightArm.zRot = 1.2f * up + breath * 4;
					leftArm.zRot = -1.2f * up - breath * 4;
					head.xRot = Mth.lerp(up, head.xRot, -0.35f);
				}
				default -> {
					if (look == Look.NICK_FURY && state.walkAnimationSpeed < 0.05f) {
						// Hands behind his back.
						rightArm.xRot = leftArm.xRot = 0.55f;
						rightArm.zRot = -0.32f;
						leftArm.zRot = 0.32f;
					}
				}
			}
			float stride = Math.min(1f, state.walkAnimationSpeed);
			if (!look.sculpted) {
				coat.xRot = stride * 0.32f + breath - body.xRot * 0.6f;
				cape.xRot = 0.08f + stride * 0.75f + breath - body.xRot * 0.4f;
			}
			if (look.coat) {
				rightLeg.xRot *= 0.75f;
				leftLeg.xRot *= 0.75f;
			}
		}

		/** On his throne, hands on his knees; then up, leaning over them. */
		private void sit(boolean sits, State state, float breath) {
			float up = state.action == Trooper.RISE ? Mth.clamp(state.time / 20f, 0f, 1f) : 0, bent = 1 - up * up * (3 - 2 * up);
			float down = legs.pose(sits, bent);
			if (!sits) return;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) part.y += down;
			// Now and then a finger's worth of impatience.
			float idle = (float) Math.pow(Math.max(0, Mth.sin(state.ageInTicks * 0.035f)), 6) * 0.1f, lean = Mth.sin(up * Mth.PI) * 0.4f;
			rightArm.xRot = (-0.66f - idle) * bent;
			leftArm.xRot = -0.62f * bent;
			rightArm.zRot = (0.16f + breath) * bent;
			leftArm.zRot = (-0.16f - breath) * bent;
			rightArm.yRot = leftArm.yRot = 0;
			head.zRot = idle * 0.6f;
			if (lean == 0) return;
			body.xRot += lean;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
				part.y += lean * 3;
				part.z -= lean * 9;
			}
		}

		/** Along the look; the other hand under the barrel of what takes two. */
		private void aim(float in, boolean both) {
			rightArm.xRot = Mth.lerp(in, rightArm.xRot, -Mth.HALF_PI + head.xRot);
			rightArm.yRot = Mth.lerp(in, rightArm.yRot, head.yRot - 0.08f);
			rightArm.zRot *= 1 - in;
			if (!both) return;
			leftArm.xRot = Mth.lerp(in, leftArm.xRot, -Mth.HALF_PI + head.xRot + 0.08f);
			leftArm.yRot = Mth.lerp(in, leftArm.yRot, head.yRot + 0.6f);
			leftArm.zRot *= 1 - in;
		}

		private void arms(float in, float right, float rightTurn, float left, float leftTurn) {
			rightArm.xRot = Mth.lerp(in, rightArm.xRot, right);
			rightArm.yRot = Mth.lerp(in, rightArm.yRot, rightTurn);
			leftArm.xRot = Mth.lerp(in, leftArm.xRot, left);
			leftArm.yRot = Mth.lerp(in, leftArm.yRot, leftTurn);
		}

		/** Forward and down, the legs staying where they are. */
		private void lean(float angle, float down) {
			body.xRot += angle;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
				part.y += down;
				part.z -= angle * 9;
			}
			rightLeg.z -= 0.5f;
			rightLeg.xRot += 0.5f * angle;
			leftLeg.xRot -= 0.9f * angle;
		}
	}

	private final Look look;

	private TrooperRenderer(EntityRendererProvider.Context context, Look look, float shadow) {
		super(context, new Model(context.bakeLayer(look.layer), look), shadow);
		this.look = look;
		if (!look.sculpted) return;
		RenderType glow = RenderTypes.eyes(McuMod.id("textures/entity/hydra/" + look.id + "_glow.png"));
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return glow;
			}
		});
	}

	private static void register(EntityType<? extends Trooper> type, Look look) {
		EntityRendererRegistry.register(type, context -> new TrooperRenderer(context, look, look == Look.HYDRA_HEAVY ? 0.6f : 0.5f));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
		for (Look look : Look.values()) if (look.sculpted) ModelLayerRegistry.registerModelLayer(look.layer, () -> look == Look.RED_SKULL ? BentLegs.layer(look.id) : SuitModelLoader.load(look.id, "all"));
		register(StoryEntities.HYDRA_RIFLEMAN, Look.HYDRA_RIFLEMAN);
		register(StoryEntities.HYDRA_HEAVY, Look.HYDRA_HEAVY);
		register(StoryEntities.HYDRA_OFFICER, Look.HYDRA_OFFICER);
		register(StoryEntities.RED_SKULL, Look.RED_SKULL);
		register(StoryEntities.STRUCKER, Look.STRUCKER);
		register(StoryEntities.ZEMO, Look.ZEMO);
		register(StoryEntities.SHIELD_AGENT, Look.SHIELD_AGENT);
		register(StoryEntities.NICK_FURY, Look.NICK_FURY);
		register(StoryEntities.ENTHRALLED_AGENT, Look.ENTHRALLED_AGENT);
		register(StoryEntities.LOKI, Look.LOKI);
		// No shadow: that is how one knows.
		EntityRendererRegistry.register(StoryEntities.LOKI_DOUBLE, context -> new TrooperRenderer(context, Look.LOKI, 0f));
		RedSkull.beam = (skull, burning) -> {
			Vec3 end = Combat.lookEnd(skull, RedSkull.REACH), from = skull.muzzle();
			if (!burning) {
				BeamRenderer.add(from, end, EnergyBolt.TESSERACT, 0.015f, 2);
				BeamRenderer.glow(from, EnergyBolt.TESSERACT, 0.2f + skull.actionTime() * 0.02f, 2);
				return;
			}
			BeamRenderer.add(from, end, EnergyBolt.TESSERACT, 0.24f, 2);
			BeamRenderer.glow(end, EnergyBolt.TESSERACT, 0.9f, 2);
			DynamicLights.flash(end, 13, 2);
		};
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Trooper trooper, State state, float partialTick) {
		super.extractRenderState(trooper, state, partialTick);
		state.action = trooper.action();
		state.time = trooper.actionTime() + partialTick;
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return look.texture();
	}
}
