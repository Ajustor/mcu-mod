package com.mcumod.client.render.contract;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.contract.entity.Captive;
import com.mcumod.phases.side.Side;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** An agent or an officer, with the body and the clothes of the others: on the ground with their wrists tied, or on their feet. */
class CaptiveRenderer extends HumanoidMobRenderer<Captive, CaptiveRenderer.State, CaptiveRenderer.Model> {

	static final ModelLayerLocation CUFFS = new ModelLayerLocation(McuMod.id("captive"), "cuffs");
	/** Made by tools/hydra_bodies.py, and registered with the officers who are free. */
	private static final ModelLayerLocation OFFICER = new ModelLayerLocation(McuMod.id("hydra_officer"), "main");
	/** Made by tools/shield_bodies.py: without their vest, with the face they have once they are free again. */
	static final ModelLayerLocation AGENT = new ModelLayerLocation(McuMod.id("captive_agent"), "main");
	private static final Identifier ROPE = McuMod.id("textures/entity/cuffs.png");
	/** From the hips of somebody on their feet to those of somebody on the ground. */
	private static final float DOWN = 0.6f;

	static final class State extends HumanoidRenderState {
		private boolean isBound;
		private int action, face;
		private float time;
	}

	static final class Model extends HumanoidModel<State> {
		private final ModelPart[] faces;

		Model(ModelPart root) {
			super(root);
			faces = SuitModelLoader.faces(head);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			for (int i = 0; i < faces.length; i++) faces[i].visible = i == state.face;
			if (state.isBound) {
				float breath = Mth.sin(state.ageInTicks * 0.07f) * 0.02f;
				rightLeg.xRot = leftLeg.xRot = -1.45f;
				rightLeg.yRot = 0.12f;
				leftLeg.yRot = -0.12f;
				rightLeg.zRot = leftLeg.zRot = 0;
				// Wrists together, on the knees.
				rightArm.xRot = leftArm.xRot = -0.85f + breath;
				rightArm.yRot = -0.52f;
				leftArm.yRot = 0.52f;
				rightArm.zRot = leftArm.zRot = 0;
				head.xRot = 0.35f + breath;
				return;
			}
			if (state.action != Trooper.AIM) return;
			float in = Mth.clamp(state.time / 5f, 0f, 1f);
			boolean left = state.mainArm == HumanoidArm.LEFT;
			ModelPart arm = left ? leftArm : rightArm;
			arm.xRot = Mth.lerp(in, arm.xRot, -Mth.HALF_PI + head.xRot);
			arm.yRot = Mth.lerp(in, arm.yRot, head.yRot - (left ? -0.08f : 0.08f));
			arm.zRot *= 1 - in;
		}
	}

	/** Rope around both wrists, wherever they are. */
	private static final class Rope extends EntityModel<State> {
		private final ModelPart right, left;
		private final Model body;

		Rope(ModelPart root, Model body) {
			super(root);
			right = root.getChild("right");
			left = root.getChild("left");
			this.body = body;
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			body.setupAnim(state); // it may have been somebody else since
			copy(body.rightArm, right);
			copy(body.leftArm, left);
		}

		private static void copy(ModelPart from, ModelPart to) {
			to.loadPose(from.storePose());
		}
	}

	private final Identifier texture;

	CaptiveRenderer(EntityRendererProvider.Context context, Side side) {
		super(context, new Model(context.bakeLayer(side == Side.HYDRA ? OFFICER : AGENT)), 0.5f);
		String body = side == Side.HYDRA ? "hydra/hydra_officer" : "shield/captive_agent";
		texture = McuMod.id("textures/entity/" + body + ".png");
		Rope rope = new Rope(context.bakeLayer(CUFFS), getModel());
		addLayer(new RenderLayer<>(this) {
			@Override
			public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
				if (state.isBound && !state.isInvisible) renderColoredCutoutModel(rope, ROPE, pose, collector, light, state, -1, 1);
			}
		});
		if (side != Side.HYDRA) return;
		RenderType glow = RenderTypes.eyes(McuMod.id("textures/entity/" + body + "_glow.png"));
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return glow;
			}
		});
	}

	static LayerDefinition cuffs() {
		MeshDefinition mesh = new MeshDefinition();
		for (int side = -1; side <= 1; side += 2) mesh.getRoot().addOrReplaceChild(side < 0 ? "right" : "left",
				CubeListBuilder.create().addBox(side < 0 ? -3 : -1, 7.6f, -2, 4, 2, 4, new CubeDeformation(0.35f)), PartPose.offset(side * 5, 2, 0));
		return LayerDefinition.create(mesh, 16, 16);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Captive captive, State state, float partialTick) {
		super.extractRenderState(captive, state, partialTick);
		state.isBound = captive.isBound();
		state.action = captive.action();
		state.time = captive.actionTime() + partialTick;
		state.face = Trooper.face(captive.getUUID());
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		super.scale(state, pose);
		if (state.isBound) pose.translate(0f, DOWN, 0f); // upside down in here
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return texture;
	}
}
