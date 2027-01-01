package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.GunHold;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase2.entity.Apprentice;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.rival.RivalEntities;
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
 * HYDRA, S.H.I.E.L.D., their leaders and Loki: a body made like the suits for each (tools/hydra_bodies.py, shield_bodies.py, loki_body.py), several heads for
 * those one meets in number, and a pose for everything they are about to do.
 */
public class TrooperRenderer extends HumanoidMobRenderer<Trooper, TrooperRenderer.State, TrooperRenderer.Model> {

	/** Where the cape of Loki hangs from, below the neck and behind it: as in tools/loki_body.py. */
	private static final PartPose HANGS = PartPose.offset(0, 0.2f, 2.6f);

	private static final Identifier[] APPRENTICES = java.util.stream.IntStream.range(0, Apprentice.LOOKS).mapToObj(i -> McuMod.id("textures/entity/trooper/apprentice_" + i + ".png")).toArray(Identifier[]::new);

	/** Whose body, and in which folder its texture is: "trooper" for those who still have the body of a player, and a coat (tools/gen_hydra.py). */
	private enum Look {
		HYDRA_RIFLEMAN("hydra", false), HYDRA_HEAVY("hydra", false), HYDRA_OFFICER("hydra", true), RED_SKULL("hydra", true), STRUCKER("hydra", true), ZEMO("hydra", true),
		SHIELD_AGENT("shield", false), SHIELD_SENIOR_AGENT("shield", true), NICK_FURY("shield", true), CAPTAIN_ROGERS("shield", false), CLINT_BARTON("shield", false), BUCKY_BARNES("hydra", false), WINTER_SOLDIER("hydra", false),
		CROSSBONES("rival", false), WHIPLASH("rival", false), MORDO("rival", true), ABOMINATION("rival", false), KILLMONGER("rival", false),
		ENTHRALLED_AGENT("shield", false), CAPTIVE_AGENT("shield", false), LOKI_HIMSELF("loki", true), TONSBERG_KEEPER("trooper", true), APPRENTICE("trooper", true);

		final String id = name().toLowerCase(java.util.Locale.ROOT);
		/** A coat hinders the legs. */
		final boolean coat;
		private final String folder;

		Look(String folder, boolean coat) {
			this.folder = folder;
			this.coat = coat;
		}

		ModelLayerLocation layer() {
			return new ModelLayerLocation(McuMod.id(id), "main");
		}

		LayerDefinition body() {
			return !isSculpted() ? coated() : this == SHIELD_AGENT || this == ENTHRALLED_AGENT || this == CAPTIVE_AGENT ? SuitModelLoader.loadFaces(id) : this == RED_SKULL ? BentLegs.layer(id) : this == LOKI_HIMSELF ? SuitModelLoader.loadCaped(id, HANGS)
					: SuitModelLoader.load(id, "all");
		}

		boolean isSculpted() {
			return !folder.equals("trooper");
		}

		boolean glows() {
			return isSculpted() && this != CROSSBONES && this != MORDO && this != NICK_FURY && this != CAPTAIN_ROGERS && this != CLINT_BARTON && this != BUCKY_BARNES && this != WINTER_SOLDIER && this != LOKI_HIMSELF && this != CAPTIVE_AGENT;
		}

		/** The officers of HYDRA fire with one hand. */
		boolean aimsWithBoth() {
			return !coat || !folder.equals("hydra");
		}

		Identifier texture(String suffix) {
			return McuMod.id("textures/entity/" + folder + "/" + id + suffix + ".png");
		}
	}

	private static LayerDefinition coated() {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
		mesh.getRoot().getChild("head").addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		mesh.getRoot().getChild("body").addOrReplaceChild("coat", CubeListBuilder.create().texOffs(64, 0).addBox(-4, 0, -2, 8, 10, 4, new CubeDeformation(0.4f)), PartPose.offset(0, 11.4f, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}

	public static final class State extends HumanoidRenderState {
		private int action, face, dress;
		private float time;
	}

	public static final class Model extends HumanoidModel<State> {
		/** Of Loki alone. */
		private final ModelPart cape;
		private final Look look;
		/** Of the only one who sits. */
		private final BentLegs legs;
		/** Of those one meets in number. */
		private final ModelPart[] faces;

		Model(ModelPart root, Look look) {
			super(root);
			this.look = look;
			faces = SuitModelLoader.faces(head);
			legs = look == Look.RED_SKULL ? new BentLegs(root) : null;
			cape = look == Look.LOKI_HIMSELF ? body.getChild("cape") : null;
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			for (int i = 0; i < faces.length; i++) faces[i].visible = i == state.face;
			// Reflections do everything with the other hand.
			boolean mirrored = state.mainArm == HumanoidArm.LEFT;
			ModelPart main = mirrored ? leftArm : rightArm, other = mirrored ? rightArm : leftArm;
			float side = mirrored ? -1 : 1;
			float t = state.time, in = Mth.clamp(t / 5f, 0f, 1f), breath = Mth.sin(state.ageInTicks * 0.08f) * 0.03f;
			if (legs != null) sit(state.action == Trooper.SIT || state.action == Trooper.RISE, state, breath);
			switch (state.action) {
				case Trooper.SIT, Trooper.RISE -> { }
				case Trooper.AIM, Trooper.VOLLEY, Trooper.BEAM -> aim(main, other, side, in, look.aimsWithBoth() || state.action == Trooper.BEAM);
				case Trooper.CHARGE -> {
					float shake = Mth.sin(t * 2.2f) * 0.04f * Mth.clamp(t / 30f, 0f, 1f);
					turn(main, in, -1.05f + shake, -0.15f * side);
					turn(other, in, -1.15f + shake, 0.7f * side);
					body.xRot += 0.12f * in;
				}
				case Trooper.RADIO -> {
					turn(other, in, -2.35f, 0.75f * side);
					head.zRot = -0.18f * in * side;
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
					other.xRot = Mth.lerp(in, other.xRot, -2.9f);
					other.zRot = (-0.25f * in + breath * 3) * side;
					main.xRot = Mth.lerp(in, main.xRot, 0.3f);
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
				case Trooper.KNEEL -> {
					// On both knees, the arm of metal on the ground.
					float down = in * in * (3 - 2 * in);
					rightLeg.xRot = Mth.lerp(down, rightLeg.xRot, 1.42f);
					leftLeg.xRot = Mth.lerp(down, leftLeg.xRot, 1.3f);
					body.xRot += 0.35f * down;
					head.xRot = Mth.lerp(down, head.xRot, 0.6f + breath);
					main.xRot = Mth.lerp(down, main.xRot, -0.2f);
					other.xRot = Mth.lerp(down, other.xRot, -0.75f);
					for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
						part.y += 9.5f * down;
						part.z -= 3f * down;
					}
					rightLeg.y += 9.5f * down;
					leftLeg.y += 9.5f * down;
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
			GunHold.apply(this, state);
			float stride = Math.min(1f, state.walkAnimationSpeed);
			if (cape != null) cape.xRot = Math.max(0.05f, 0.08f + stride * 0.75f + breath - body.xRot * 0.4f); // never into his back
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
		private void aim(ModelPart main, ModelPart other, float side, float in, boolean both) {
			turn(main, in, -Mth.HALF_PI + head.xRot, head.yRot - 0.08f * side);
			main.zRot *= 1 - in;
			if (!both) return;
			turn(other, in, -Mth.HALF_PI + head.xRot + 0.08f, head.yRot + 0.6f * side);
			other.zRot *= 1 - in;
		}

		private static void turn(ModelPart arm, float in, float x, float y) {
			arm.xRot = Mth.lerp(in, arm.xRot, x);
			arm.yRot = Mth.lerp(in, arm.yRot, y);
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
	private final Identifier texture;

	private TrooperRenderer(EntityRendererProvider.Context context, Look look, float shadow) {
		super(context, new Model(context.bakeLayer(look.layer()), look), shadow);
		this.look = look;
		texture = look.texture("");
		if (!look.glows()) return;
		RenderType glow = RenderTypes.eyes(look.texture("_glow"));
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
		for (Look look : Look.values()) ModelLayerRegistry.registerModelLayer(look.layer(), look::body);
		register(StoryEntities.HYDRA_RIFLEMAN, Look.HYDRA_RIFLEMAN);
		register(StoryEntities.HYDRA_HEAVY, Look.HYDRA_HEAVY);
		register(StoryEntities.HYDRA_OFFICER, Look.HYDRA_OFFICER);
		register(StoryEntities.RED_SKULL, Look.RED_SKULL);
		register(StoryEntities.STRUCKER, Look.STRUCKER);
		register(StoryEntities.ZEMO, Look.ZEMO);
		register(StoryEntities.SHIELD_AGENT, Look.SHIELD_AGENT);
		register(StoryEntities.SHIELD_SENIOR_AGENT, Look.SHIELD_SENIOR_AGENT);
		register(StoryEntities.NICK_FURY, Look.NICK_FURY);
		register(StoryEntities.CAPTAIN_ROGERS, Look.CAPTAIN_ROGERS);
		register(StoryEntities.BARTON, Look.CLINT_BARTON);
		register(StoryEntities.BARNES, Look.BUCKY_BARNES);
		register(StoryEntities.WINTER_SOLDIER, Look.WINTER_SOLDIER);
		register(RivalEntities.CROSSBONES, Look.CROSSBONES);
		register(RivalEntities.WHIPLASH, Look.WHIPLASH);
		register(RivalEntities.MORDO, Look.MORDO);
		register(RivalEntities.ABOMINATION, Look.ABOMINATION);
		register(RivalEntities.KILLMONGER, Look.KILLMONGER);
		register(StoryEntities.ENTHRALLED_AGENT, Look.ENTHRALLED_AGENT);
		register(StoryEntities.LOKI, Look.LOKI_HIMSELF);
		register(StoryEntities.KEEPER, Look.TONSBERG_KEEPER);
		register(Phase2Entities.APPRENTICE, Look.APPRENTICE);
		register(StoryEntities.PRISONER, Look.CAPTIVE_AGENT);
		// No shadow: that is how one knows.
		EntityRendererRegistry.register(StoryEntities.LOKI_DOUBLE, context -> new TrooperRenderer(context, Look.LOKI_HIMSELF, 0f));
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
		state.dress = trooper instanceof Apprentice one ? one.look() : 0;
		state.time = trooper.actionTime() + partialTick;
		state.face = Trooper.face(trooper.getUUID());
		state.setData(McuRenderData.GUN, GunHold.of(trooper, state.time));
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return look == Look.APPRENTICE ? APPRENTICES[state.dress] : texture;
	}
}
