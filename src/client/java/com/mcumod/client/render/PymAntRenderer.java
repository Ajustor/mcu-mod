package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.entity.PymAnt;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** An ant: three parts of a body, six bent legs that step three by three, feelers that never rest. */
public class PymAntRenderer extends MobRenderer<PymAnt, LivingEntityRenderState, PymAntRenderer.Model> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/pym_ant.png");
	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("pym_ant"), "main");

	public static final class Model extends EntityModel<LivingEntityRenderState> {
		private final ModelPart head, rear;
		private final ModelPart[] legs = new ModelPart[6], feelers = new ModelPart[2];

		Model(ModelPart root) {
			super(root);
			head = root.getChild("head");
			rear = root.getChild("rear");
			for (int i = 0; i < 6; i++) legs[i] = root.getChild("leg" + i);
			for (int i = 0; i < 2; i++) feelers[i] = head.getChild("feeler" + i);
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			root.addOrReplaceChild("thorax", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f, -1.5f, -2.5f, 3, 3, 5), PartPose.offset(0, 20, 0));
			root.addOrReplaceChild("rear", CubeListBuilder.create().texOffs(0, 8).addBox(-1, -1, 0, 2, 2, 1).texOffs(16, 0).addBox(-2.5f, -2.5f, 1, 5, 4, 6), PartPose.offsetAndRotation(0, 20, 2.5f, 0.12f, 0, 0));
			PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 12).addBox(-2, -2, -4, 4, 3, 4)
					.texOffs(18, 12).addBox(-1.5f, 0, -5.2f, 1, 1, 2).texOffs(18, 12).addBox(0.5f, 0, -5.2f, 1, 1, 2), PartPose.offset(0, 19.5f, -2.5f));
			for (int i = 0; i < 2; i++) {
				head.addOrReplaceChild("feeler" + i, CubeListBuilder.create().texOffs(26, 12).addBox(-0.5f, -3, -0.5f, 1, 3, 1).texOffs(18, 16).addBox(-0.5f, -3, -3.5f, 1, 1, 3),
						PartPose.offsetAndRotation(i == 0 ? -1.2f : 1.2f, -1.8f, -3, 0.35f, 0, i == 0 ? -0.35f : 0.35f));
			}
			for (int i = 0; i < 6; i++) {
				int side = i % 2 == 0 ? -1 : 1, row = i / 2;
				PartDefinition leg = root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(0, 20).addBox(side < 0 ? -4 : 0, -0.5f, -0.5f, 4, 1, 1),
						PartPose.offsetAndRotation(side * 1.3f, 20.5f, (row - 1) * 1.7f, 0, side * (1 - row) * 0.55f, -side * 0.5f));
				leg.addOrReplaceChild("shin", CubeListBuilder.create().texOffs(12, 20).addBox(side < 0 ? -5 : 0, -0.5f, -0.5f, 5, 1, 1),
						PartPose.offsetAndRotation(side * 3.7f, 0, 0, 0, 0, side * 1.65f));
			}
			return LayerDefinition.create(mesh, 64, 32);
		}

		@Override
		public void setupAnim(LivingEntityRenderState state) {
			super.setupAnim(state); // back to the pose it was built in
			head.yRot += state.yRot * Mth.DEG_TO_RAD * 0.6f;
			head.xRot += state.xRot * Mth.DEG_TO_RAD * 0.6f;
			rear.xRot += Mth.sin(state.ageInTicks * 0.12f) * 0.04f;
			float amount = Math.min(1f, state.walkAnimationSpeed * 1.6f);
			for (int i = 0; i < 6; i++) {
				// One tripod up while the other carries.
				float phase = state.walkAnimationPos * 2.2f + ((i + i / 2) % 2 == 0 ? 0 : Mth.PI);
				int side = i % 2 == 0 ? -1 : 1;
				legs[i].yRot += Mth.cos(phase) * 0.45f * amount * side;
				legs[i].zRot -= Math.max(0, Mth.sin(phase)) * 0.4f * amount * side;
			}
			for (int i = 0; i < 2; i++) {
				feelers[i].xRot += Mth.sin(state.ageInTicks * 0.35f + i * 1.7f) * 0.18f;
				feelers[i].zRot += Mth.cos(state.ageInTicks * 0.27f + i) * 0.12f;
			}
		}
	}

	public PymAntRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(LAYER)), 0.3f);
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
	}

	@Override
	public LivingEntityRenderState createRenderState() {
		return new LivingEntityRenderState();
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}
}
