package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.invasion.entity.Chitauri;
import com.mcumod.phases.invasion.entity.InvasionEntities;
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

/** The foot soldiers of the Chitauri: a long skull swept back, plates over thin limbs, a spine that glows. They stand bent, and fall feet first. */
public class ChitauriRenderer extends HumanoidMobRenderer<Chitauri, ChitauriRenderer.State, ChitauriRenderer.Model> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("chitauri"), "main");

	public static final class State extends HumanoidRenderState {
		private int action;
		private float time;
	}

	public static final class Model extends HumanoidModel<State> {
		private final ModelPart jaw, skirt;

		Model(ModelPart root) {
			super(root);
			jaw = head.getChild("jaw");
			skirt = body.getChild("skirt");
			hat.visible = false;
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
			head.addOrReplaceChild("crest", CubeListBuilder.create().texOffs(64, 0).addBox(-3.5f, -2f, 0f, 7, 4, 7, new CubeDeformation(0.1f)), PartPose.offsetAndRotation(0, -6.2f, 1.6f, 0.42f, 0, 0));
			head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(92, 0).addBox(-3f, -1f, -3f, 6, 3, 3, new CubeDeformation(0.15f)), PartPose.offsetAndRotation(0, -0.6f, -2.2f, 0.12f, 0, 0));
			body.addOrReplaceChild("spine", CubeListBuilder.create().texOffs(92, 8).addBox(-2f, 0f, 0f, 4, 11, 3), PartPose.offsetAndRotation(0, 0.2f, 1.6f, 0.06f, 0, 0));
			body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 24).addBox(-4.5f, 0f, -2.5f, 9, 5, 5, new CubeDeformation(0.1f)), PartPose.offset(0, 10.4f, 0));
			for (boolean right : new boolean[]{true, false}) {
				CubeListBuilder pad = CubeListBuilder.create().texOffs(64, 12).mirror(!right).addBox(-3f, -2f, -3f, 6, 4, 6), shin = CubeListBuilder.create().texOffs(92, 24).mirror(!right).addBox(-2.5f, 5f, -2.6f, 5, 6, 5, new CubeDeformation(-0.05f));
				root.getChild(right ? "right_arm" : "left_arm").addOrReplaceChild("pad", pad, PartPose.offsetAndRotation(right ? -1.6f : 1.6f, -1.6f, 0, 0, 0, right ? -0.28f : 0.28f));
				root.getChild(right ? "right_leg" : "left_leg").addOrReplaceChild("shin", shin, PartPose.ZERO);
			}
			return LayerDefinition.create(mesh, 128, 64);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			float t = state.time, in = Mth.clamp(t / 5f, 0f, 1f), breath = Mth.sin(state.ageInTicks * 0.09f) * 0.04f;
			jaw.xRot = 0.12f + Math.max(0, breath) * 2;
			// Never quite upright.
			float bend = 0.16f, down = 0.6f;
			switch (state.action) {
				case Trooper.AIM -> {
					rightArm.xRot = Mth.lerp(in, rightArm.xRot, -Mth.HALF_PI + head.xRot);
					rightArm.yRot = Mth.lerp(in, rightArm.yRot, head.yRot - 0.08f);
					leftArm.xRot = Mth.lerp(in, leftArm.xRot, -Mth.HALF_PI + head.xRot + 0.08f);
					leftArm.yRot = Mth.lerp(in, leftArm.yRot, head.yRot + 0.6f);
					rightArm.zRot *= 1 - in;
					leftArm.zRot *= 1 - in;
				}
				case Chitauri.DIVE -> {
					// Arms up, one knee bent, the weapon held out.
					bend = -0.12f;
					rightArm.xRot = -0.5f + breath;
					rightArm.zRot = 1.15f + breath * 3;
					leftArm.xRot = -0.3f;
					leftArm.zRot = -1.5f - breath * 3;
					rightLeg.xRot = -0.75f;
					leftLeg.xRot = 0.35f;
				}
				case Chitauri.SLASH -> {
					// Drawn behind the shoulder, then all the way through.
					float draw = Mth.clamp(t / 9f, 0f, 1f), cut = Mth.clamp((t - 10f) / 3f, 0f, 1f);
					rightArm.xRot = Mth.lerp(cut, Mth.lerp(draw, rightArm.xRot, -2.5f), -0.5f);
					rightArm.yRot = Mth.lerp(cut, -0.5f * draw, 0.7f);
					rightArm.zRot = Mth.lerp(cut, 0.5f * draw, 0f);
					leftArm.xRot = Mth.lerp(cut, Mth.lerp(draw, leftArm.xRot, -1.2f), 0.4f);
					body.yRot = Mth.lerp(cut, 0.4f * draw, -0.4f);
					bend += Mth.lerp(cut, -0.1f * draw, 0.3f);
				}
				case Chitauri.CROUCH -> {
					float low = Mth.clamp(t / 9f, 0f, 1f);
					rightArm.xRot = Mth.lerp(low, rightArm.xRot, 0.9f);
					leftArm.xRot = Mth.lerp(low, leftArm.xRot, 0.5f);
					bend += 0.5f * low;
					down += 2.2f * low;
				}
				case Chitauri.LEAP -> {
					rightArm.xRot = -2.7f;
					leftArm.xRot = -2.3f;
					leftArm.yRot = 0.4f;
					rightLeg.xRot = -0.9f;
					leftLeg.xRot = 0.6f;
					bend = 0.05f;
				}
				default -> { }
			}
			body.xRot += bend;
			for (ModelPart part : new ModelPart[]{body, head, rightArm, leftArm}) {
				part.y += down;
				part.z -= bend * 10;
			}
			skirt.xRot = -bend * 0.8f + Math.min(1f, state.walkAnimationSpeed) * 0.2f;
			rightLeg.xRot -= down * 0.09f;
			leftLeg.xRot += down * 0.07f;
		}
	}

	private final Identifier texture;

	private ChitauriRenderer(EntityRendererProvider.Context context, String name) {
		super(context, new Model(context.bakeLayer(LAYER)), 0.5f);
		texture = McuMod.id("textures/entity/chitauri/" + name + ".png");
		RenderType glow = RenderTypes.eyes(McuMod.id("textures/entity/chitauri/" + name + "_glow.png"));
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return glow;
			}
		});
	}

	private static void register(EntityType<Chitauri> type, String name) {
		EntityRendererRegistry.register(type, context -> new ChitauriRenderer(context, name));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
		register(InvasionEntities.CHITAURI_SOLDIER, "chitauri_soldier");
		register(InvasionEntities.CHITAURI_LANCER, "chitauri_lancer");
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Chitauri one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return texture;
	}
}
