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
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** HYDRA, S.H.I.E.L.D. and their leaders: one body, the parts each of them wears, and a pose for everything they are about to do. */
public class TrooperRenderer extends HumanoidMobRenderer<Trooper, TrooperRenderer.State, TrooperRenderer.Model> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("trooper"), "main");

	/** What each wears besides their clothes. */
	private enum Look {
		HYDRA_RIFLEMAN(true, false, false, true, false), HYDRA_HEAVY(true, false, false, true, true), HYDRA_OFFICER(false, true, true, false, false),
		RED_SKULL(false, true, false, false, false), SHIELD_AGENT(false, false, false, false, false), NICK_FURY(false, true, false, false, false),
		ENTHRALLED_AGENT(false, false, false, false, false), LOKI(true, true, false, false, false);

		final boolean helmet, coat, cap, pack, heavy;

		Look(boolean helmet, boolean coat, boolean cap, boolean pack, boolean heavy) {
			this.helmet = helmet;
			this.coat = coat;
			this.cap = cap;
			this.pack = pack;
			this.heavy = heavy;
		}

		Identifier texture() {
			return McuMod.id("textures/entity/trooper/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
		}
	}

	public static final class State extends HumanoidRenderState {
		private int action;
		private float time;
	}

	public static final class Model extends HumanoidModel<State> {
		private final ModelPart coat, cap, pack, tanks, cape;
		private final ModelPart[] horns;
		private final ModelPart[] pads;
		private final Look look;

		Model(ModelPart root, Look look) {
			super(root);
			this.look = look;
			coat = body.getChild("coat");
			cap = head.getChild("cap");
			pack = body.getChild("pack");
			tanks = body.getChild("tanks");
			cape = body.getChild("cape");
			horns = new ModelPart[]{head.getChild("right_horn"), head.getChild("left_horn")};
			pads = new ModelPart[]{rightArm.getChild("pad"), leftArm.getChild("pad")};
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot(), body = root.getChild("body"), head = root.getChild("head");
			body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(64, 0).addBox(-4, 0, -2, 8, 10, 4, new CubeDeformation(0.4f)), PartPose.offset(0, 11.4f, 0));
			body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(64, 34).addBox(-3, 1, 2, 6, 8, 3), PartPose.ZERO);
			body.addOrReplaceChild("tanks", CubeListBuilder.create().texOffs(64, 48).addBox(-3.6f, 0, 4.6f, 2, 7, 2).texOffs(64, 48).addBox(1.6f, 0, 4.6f, 2, 7, 2), PartPose.ZERO);
			PartDefinition cap = head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(64, 16).addBox(-4.5f, -9.6f, -4.5f, 9, 3, 9, new CubeDeformation(0.1f)), PartPose.ZERO);
			cap.addOrReplaceChild("visor", CubeListBuilder.create().texOffs(64, 28).addBox(-4, 0, -3, 8, 1, 3), PartPose.offsetAndRotation(0, -7.4f, -4.2f, 0.25f, 0, 0));
			root.getChild("right_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(92, 34).addBox(-3.6f, -2.8f, -2.5f, 5, 4, 5, new CubeDeformation(0.2f)), PartPose.ZERO);
			root.getChild("left_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(92, 34).mirror().addBox(-1.4f, -2.8f, -2.5f, 5, 4, 5, new CubeDeformation(0.2f)), PartPose.ZERO);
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
			hat.visible = look.helmet;
			coat.visible = look.coat;
			cap.visible = look.cap;
			pack.visible = look.pack;
			tanks.visible = look.heavy;
			cape.visible = look == Look.LOKI;
			for (ModelPart horn : horns) horn.visible = look == Look.LOKI;
			// Reflections do everything with the other hand.
			boolean mirrored = state.mainArm == HumanoidArm.LEFT;
			ModelPart main = mirrored ? leftArm : rightArm, other = mirrored ? rightArm : leftArm;
			float side = mirrored ? -1 : 1;
			for (ModelPart pad : pads) pad.visible = look.heavy;
			float t = state.time, in = Mth.clamp(t / 5f, 0f, 1f), breath = Mth.sin(state.ageInTicks * 0.08f) * 0.03f;
			switch (state.action) {
				case Trooper.AIM, Trooper.VOLLEY, Trooper.BEAM -> aim(in, look != Look.HYDRA_OFFICER && look != Look.RED_SKULL || state.action == Trooper.BEAM);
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
			coat.xRot = stride * 0.32f + breath - body.xRot * 0.6f;
			cape.xRot = 0.08f + stride * 0.75f + breath - body.xRot * 0.4f;
			if (coat.visible) {
				rightLeg.xRot *= 0.75f;
				leftLeg.xRot *= 0.75f;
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
		super(context, new Model(context.bakeLayer(LAYER), look), shadow);
		this.look = look;
	}

	private static void register(EntityType<? extends Trooper> type, Look look) {
		EntityRendererRegistry.register(type, context -> new TrooperRenderer(context, look, look.heavy ? 0.6f : 0.5f));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
		register(StoryEntities.HYDRA_RIFLEMAN, Look.HYDRA_RIFLEMAN);
		register(StoryEntities.HYDRA_HEAVY, Look.HYDRA_HEAVY);
		register(StoryEntities.HYDRA_OFFICER, Look.HYDRA_OFFICER);
		register(StoryEntities.RED_SKULL, Look.RED_SKULL);
		register(StoryEntities.SHIELD_AGENT, Look.SHIELD_AGENT);
		register(StoryEntities.NICK_FURY, Look.NICK_FURY);
		register(StoryEntities.ENTHRALLED_AGENT, Look.ENTHRALLED_AGENT);
		register(StoryEntities.LOKI, Look.LOKI);
		// No shadow: that is how one knows.
		EntityRendererRegistry.register(StoryEntities.LOKI_DOUBLE, context -> new TrooperRenderer(context, Look.LOKI, 0f));
		// All light, no body.
		EntityRendererRegistry.register(StoryEntities.ENERGY_BOLT, NoopRenderer::new);
		EnergyBolt.trail = (bolt, from) -> {
			Vec3 to = bolt.position(), tail = to.subtract(bolt.getDeltaMovement().normalize().scale(Math.min(1.6, to.distanceTo(from) + 0.3)));
			float width = bolt.blast() > 0 ? 0.2f : 0.09f;
			BeamRenderer.add(tail, to, bolt.colour(), width, 2);
			if (bolt.blast() > 0) BeamRenderer.glow(to, bolt.colour(), 0.55f, 2);
			DynamicLights.flash(to, bolt.blast() > 0 ? 11 : 7, 2);
		};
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
