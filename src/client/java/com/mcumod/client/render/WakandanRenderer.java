package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.wakanda.entity.Wakandan;
import com.mcumod.phases.wakanda.entity.WakandaEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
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
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;

/** The people of Wakanda: one body, what each of them wears, a spear held upright until it is needed. */
public class WakandanRenderer extends HumanoidMobRenderer<Wakandan, WakandanRenderer.State, WakandanRenderer.Model> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("wakandan"), "main");

	private enum Look {
		TCHALLA(true, false, false, false, 1), SHURI(false, false, false, true, 0.94f), MBAKU(true, true, true, false, 1.13f),
		SPEAR_GUARD(true, false, true, false, 1), SHIELD_GUARD(true, true, true, false, 1.03f), CITIZEN(true, false, false, false, 0.98f);

		final boolean skirt, cape, pads, bun;
		final float size;

		Look(boolean skirt, boolean cape, boolean pads, boolean bun, float size) {
			this.skirt = skirt;
			this.cape = cape;
			this.pads = pads;
			this.bun = bun;
			this.size = size;
		}

		boolean guard() {
			return this == SPEAR_GUARD || this == SHIELD_GUARD;
		}
	}

	public static final class State extends HumanoidRenderState {
		private int action, look;
		private float time;
		private boolean armed;
	}

	public static final class Model extends HumanoidModel<State> {
		private final ModelPart skirt, cape, bun, spear;
		private final ModelPart[] pads;
		private final Look look;

		Model(ModelPart root, Look look) {
			super(root);
			this.look = look;
			skirt = body.getChild("skirt");
			cape = body.getChild("cape");
			bun = head.getChild("bun");
			spear = root.getChild("spear");
			pads = new ModelPart[]{rightArm.getChild("pad"), leftArm.getChild("pad")};
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot(), body = root.getChild("body"), head = root.getChild("head");
			body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 0).addBox(-4, 0, -2, 8, 10, 4, new CubeDeformation(0.4f)), PartPose.offset(0, 11.4f, 0));
			body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(64, 16).addBox(-4.5f, -0.6f, -2.5f, 9, 2, 5, new CubeDeformation(-0.05f)), PartPose.ZERO);
			body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(0, 32).addBox(-5, 0, 0, 10, 18, 1), PartPose.offset(0, 0.2f, 2.6f));
			PartDefinition bun = head.addOrReplaceChild("bun", CubeListBuilder.create().texOffs(24, 32).addBox(-2, -4, -2, 4, 4, 4), PartPose.offsetAndRotation(0, -7.6f, 1.6f, -0.25f, 0, 0));
			bun.addOrReplaceChild("other", CubeListBuilder.create().texOffs(24, 32).addBox(-2, -4, -2, 4, 4, 4, new CubeDeformation(-0.6f)), PartPose.offsetAndRotation(0, -0.6f, 3, -1.1f, 0, 0));
			root.getChild("right_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(92, 34).addBox(-3.6f, -2.8f, -2.5f, 5, 4, 5, new CubeDeformation(0.2f)), PartPose.ZERO);
			root.getChild("left_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(92, 34).mirror().addBox(-1.4f, -2.8f, -2.5f, 5, 4, 5, new CubeDeformation(0.2f)), PartPose.ZERO);
			PartDefinition spear = root.addOrReplaceChild("spear", CubeListBuilder.create().texOffs(120, 0).addBox(-0.5f, -34, -0.5f, 1, 34, 1), PartPose.offset(-7.4f, 24, -5.4f));
			spear.addOrReplaceChild("blade", CubeListBuilder.create().texOffs(112, 0).addBox(-0.5f, -40, -1.5f, 1, 6, 3).texOffs(112, 0).addBox(-0.5f, -43, -0.5f, 1, 3, 1), PartPose.ZERO);
			return LayerDefinition.create(mesh, 128, 64);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			hat.visible = false;
			skirt.visible = look.skirt;
			// Unfolded in front of them, it is not on their back.
			cape.visible = look.cape && !state.armed;
			bun.visible = look.bun;
			for (ModelPart pad : pads) pad.visible = look.pads;
			spear.visible = look.guard() && state.action == Trooper.NONE && !state.armed;
			float t = state.time, in = Mth.clamp(t / 5f, 0f, 1f), breath = Mth.sin(state.ageInTicks * 0.08f) * 0.03f;
			switch (state.action) {
				case Trooper.AIM -> {
					// Level with the hip, the other hand further up the shaft.
					rightArm.xRot = Mth.lerp(in, rightArm.xRot, 0.35f + head.xRot);
					rightArm.yRot = Mth.lerp(in, rightArm.yRot, head.yRot);
					rightArm.zRot = 0.1f;
					leftArm.xRot = Mth.lerp(in, leftArm.xRot, -0.95f + head.xRot);
					leftArm.yRot = Mth.lerp(in, leftArm.yRot, 0.75f + head.yRot);
				}
				case Trooper.WIND_UP -> {
					float low = Mth.clamp(t / 10f, 0f, 1f);
					rightArm.xRot = Mth.lerp(low, rightArm.xRot, look.guard() ? 1.05f : -2.7f);
					rightArm.zRot = look.guard() ? 0.2f : 0.35f * low;
					leftArm.xRot = Mth.lerp(low, leftArm.xRot, look.guard() ? -0.6f : -1.1f);
					lean(0.25f * low, 0.8f * low);
				}
				case Trooper.CHARGE -> {
					float low = Mth.clamp(t / 10f, 0f, 1f);
					rightArm.xRot = Mth.lerp(low, rightArm.xRot, 0.9f);
					leftArm.xRot = Mth.lerp(low, leftArm.xRot, 0.5f);
					lean(0.6f * low, 2.2f * low);
				}
				case Trooper.LUNGE -> {
					rightArm.xRot = -2.2f;
					leftArm.xRot = -1.7f;
					lean(0.5f, 1f);
				}
				case Wakandan.SIT -> {
					rightLeg.xRot = leftLeg.xRot = -1.45f;
					rightLeg.yRot = 0.16f;
					leftLeg.yRot = -0.16f;
					rightArm.xRot = leftArm.xRot = -0.75f + breath;
					rightArm.zRot = 0.18f;
					leftArm.zRot = -0.18f;
				}
				default -> {
					if (spear.visible) {
						rightArm.xRot = -0.72f + breath;
						rightArm.yRot = -0.1f;
						rightArm.zRot = 0.22f;
					} else if (look == Look.SHIELD_GUARD && state.armed) {
						leftArm.xRot = -1.2f;
						leftArm.yRot = 0.35f;
					} else if (look == Look.MBAKU && state.walkAnimationSpeed < 0.05f) {
						// Arms crossed.
						rightArm.xRot = leftArm.xRot = -0.85f;
						rightArm.yRot = -0.65f;
						leftArm.yRot = 0.65f;
					}
				}
			}
			float stride = Math.min(1f, state.walkAnimationSpeed);
			skirt.xRot = state.action == Wakandan.SIT ? -1.3f : stride * 0.28f + breath - body.xRot * 0.6f;
			cape.xRot = 0.08f + stride * 0.7f + breath - body.xRot * 0.4f;
			if (skirt.visible && state.action != Wakandan.SIT) {
				rightLeg.xRot *= 0.75f;
				leftLeg.xRot *= 0.75f;
			}
		}

		/** Forward and down, the legs staying where they are. */
		private void lean(float angle, float down) {
			body.xRot += angle;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
				part.y += down;
				part.z -= angle * 9;
			}
			rightLeg.xRot += 0.5f * angle;
			leftLeg.xRot -= 0.9f * angle;
		}
	}

	private final Look look;

	private WakandanRenderer(EntityRendererProvider.Context context, Look look) {
		super(context, new Model(context.bakeLayer(LAYER), look), 0.5f);
		this.look = look;
	}

	private static void register(EntityType<Wakandan> type, Look look) {
		EntityRendererRegistry.register(type, context -> new WakandanRenderer(context, look));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
		register(WakandaEntities.TCHALLA, Look.TCHALLA);
		register(WakandaEntities.SHURI, Look.SHURI);
		register(WakandaEntities.MBAKU, Look.MBAKU);
		register(WakandaEntities.SPEAR_GUARD, Look.SPEAR_GUARD);
		register(WakandaEntities.SHIELD_GUARD, Look.SHIELD_GUARD);
		register(WakandaEntities.CITIZEN, Look.CITIZEN);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Wakandan one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
		state.look = one.look();
		state.armed = one.isAggressive() || com.mcumod.core.energy.EnergyShields.up(one);
		// The one they hold upright is a part of the model.
		if (look.guard() && state.action == Trooper.NONE && !state.armed) {
			state.rightHandItemState.clear();
			state.leftHandItemState.clear();
		}
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		pose.scale(look.size * 0.9375f, look.size * 0.9375f, look.size * 0.9375f);
	}

	/** The king's post is in front of the throne: he sits back in it. */
	@Override
	public Vec3 getRenderOffset(State state) {
		if (state.action != Wakandan.SIT) return super.getRenderOffset(state);
		double yaw = Math.toRadians(state.bodyRot);
		return new Vec3(Math.sin(yaw) * 0.8, -0.18, -Math.cos(yaw) * 0.8);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		String name = look.name().toLowerCase(Locale.ROOT);
		return McuMod.id("textures/entity/wakandan/" + (look == Look.CITIZEN ? name + "_" + state.look : name) + ".png");
	}
}
