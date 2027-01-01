package com.mcumod.client.render.symbiote;

import com.mcumod.McuMod;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.symbiote.Carnage;
import com.mcumod.phases.symbiote.SymbioteEntities;
import com.mcumod.phases.symbiote.SymbioteMass;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** What waits in the black rock, and Carnage. */
public final class SymbioteRenderers {

	private static final ModelLayerLocation MASS = new ModelLayerLocation(McuMod.id("symbiote_mass"), "main"), CARNAGE = new ModelLayerLocation(McuMod.id("carnage"), "main");
	private static final Identifier BLACK = McuMod.id("textures/entity/symbiote/venom.png"), RED = McuMod.id("textures/entity/symbiote/carnage.png");

	private SymbioteRenderers() {
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(MASS, SymbioteRenderers::drops);
		ModelLayerRegistry.registerModelLayer(CARNAGE, () -> LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.2f), false), 64, 64));
		EntityRendererRegistry.register(SymbioteEntities.MASS, MassRenderer::new);
		EntityRendererRegistry.register(SymbioteEntities.CARNAGE, CarnageRenderer::new);
	}

	/** Lumps of it, cut out of its skin. */
	private static LayerDefinition drops() {
		MeshDefinition mesh = new MeshDefinition();
		float[][] lumps = {{0, 0, 9, 4, 9}, {2.5f, 1.5f, 5, 4, 5}, {-4, 1, 5, 3, 5}, {4, 2, 4, 2, 4}, {-1, -4, 6, 3, 4}};
		for (int i = 0; i < lumps.length; i++) {
			float[] l = lumps[i];
			mesh.getRoot().addOrReplaceChild("lump" + i, CubeListBuilder.create().texOffs(16, 16).addBox(-l[2] / 2, -l[3], -l[4] / 2, l[2], l[3], l[4]), PartPose.offset(l[0], 24 - (i == 1 ? 2.5f : 0), l[1]));
		}
		return LayerDefinition.create(mesh, 64, 64);
	}

	private static final class MassModel extends EntityModel<LivingEntityRenderState> {
		private final ModelPart[] lumps = new ModelPart[5];

		MassModel(ModelPart root) {
			super(root);
			for (int i = 0; i < lumps.length; i++) lumps[i] = root.getChild("lump" + i);
		}

		@Override
		public void setupAnim(LivingEntityRenderState state) {
			super.setupAnim(state);
			for (int i = 0; i < lumps.length; i++) {
				float breath = Mth.sin(state.ageInTicks * 0.12f + i * 1.7f) * 0.14f;
				lumps[i].yScale = 1 + breath;
				lumps[i].xScale = lumps[i].zScale = 1 - breath * 0.6f;
			}
		}
	}

	private static final class MassRenderer extends MobRenderer<SymbioteMass, LivingEntityRenderState, MassModel> {
		MassRenderer(EntityRendererProvider.Context context) {
			super(context, new MassModel(context.bakeLayer(MASS)), 0.4f);
		}

		@Override
		public LivingEntityRenderState createRenderState() {
			return new LivingEntityRenderState();
		}

		@Override
		public Identifier getTextureLocation(LivingEntityRenderState state) {
			return BLACK;
		}
	}

	private static final class CarnageState extends HumanoidRenderState {
		int action;
		float time;
	}

	private static final class CarnageModel extends HumanoidModel<CarnageState> {
		CarnageModel(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(CarnageState state) {
			super.setupAnim(state);
			float in = Mth.clamp(state.time / 8f, 0f, 1f), shake = Mth.sin(state.ageInTicks * 0.9f) * 0.05f;
			// Bent forward, the arms away from him, never quite still.
			body.xRot += 0.22f;
			rightArm.zRot += 0.3f + shake;
			leftArm.zRot -= 0.3f + shake;
			for (ModelPart part : new ModelPart[]{head, rightArm, leftArm}) part.z -= 1.5f;
			for (ModelPart part : new ModelPart[]{body, rightLeg, leftLeg}) part.z += part == body ? -1.5f : 1f;
			switch (state.action) {
				case Trooper.THROW, Trooper.WIND_UP -> rightArm.xRot = Mth.lerp(in, rightArm.xRot, -2.6f);
				case Trooper.VOLLEY -> leftArm.xRot = Mth.lerp(in, leftArm.xRot, -Mth.HALF_PI + head.xRot);
				case Trooper.LUNGE -> rightArm.xRot = leftArm.xRot = -1.6f;
				case Trooper.BURST, Trooper.AWAKEN -> {
					rightArm.zRot = 1.5f * in + shake * 3;
					leftArm.zRot = -1.5f * in - shake * 3;
					head.xRot = -0.4f * in;
				}
				case Trooper.DAZED -> {
					rightArm.xRot = leftArm.xRot = -2.5f * in; // hands on his ears
					rightArm.zRot = -0.3f * in;
					leftArm.zRot = 0.3f * in;
					head.xRot = 0.6f * in;
				}
				default -> { }
			}
		}
	}

	private static final class CarnageRenderer extends HumanoidMobRenderer<Carnage, CarnageState, CarnageModel> {
		CarnageRenderer(EntityRendererProvider.Context context) {
			super(context, new CarnageModel(context.bakeLayer(CARNAGE)), 0.5f);
		}

		@Override
		public CarnageState createRenderState() {
			return new CarnageState();
		}

		@Override
		public void extractRenderState(Carnage one, CarnageState state, float partial) {
			super.extractRenderState(one, state, partial);
			state.action = one.action();
			state.time = one.actionTime() + partial;
		}

		@Override
		public Identifier getTextureLocation(CarnageState state) {
			return RED;
		}
	}
}
