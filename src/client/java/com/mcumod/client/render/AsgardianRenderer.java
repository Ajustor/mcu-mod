package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.entity.Asgardian;
import com.mcumod.phases.phase3.entity.Phase3Entities;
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

/** The people of Asgard: human, with a cape, a long robe for the citizens, and the horned helmets of the guards and of Heimdall. */
public class AsgardianRenderer extends HumanoidMobRenderer<Asgardian, AsgardianRenderer.State, AsgardianRenderer.Model> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("asgardian"), "main");

	public static final class State extends HumanoidRenderState {
		private Asgardian.Role role = Asgardian.Role.CITIZEN;
		private int look;
	}

	public static final class Model extends HumanoidModel<State> {
		private final ModelPart cape, robe, wings, horns;

		Model(ModelPart root) {
			super(root);
			cape = body.getChild("cape");
			robe = body.getChild("robe");
			wings = head.getChild("wings");
			horns = head.getChild("horns");
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition body = mesh.getRoot().getChild("body"), head = mesh.getRoot().getChild("head");
			body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(64, 0).addBox(-5, 0, 0, 10, 20, 1), PartPose.offsetAndRotation(0, 0.2f, 2.1f, 0.08f, 0, 0));
			body.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 32).addBox(-4, 11, -2, 8, 10, 4, new CubeDeformation(0.45f)), PartPose.ZERO);
			PartDefinition wings = head.addOrReplaceChild("wings", CubeListBuilder.create(), PartPose.ZERO);
			PartDefinition horns = head.addOrReplaceChild("horns", CubeListBuilder.create(), PartPose.ZERO);
			for (int side = -1; side <= 1; side += 2) {
				String name = side < 0 ? "right" : "left";
				// Guards: short horns pointing up.
				wings.addOrReplaceChild(name, CubeListBuilder.create().texOffs(100, 0).addBox(-0.5f, -5, -0.5f, 1, 5, 2), PartPose.offsetAndRotation(side * 4.8f, -5, -1, -0.2f, 0, side * 0.35f));
				// Heimdall: great ones, that rise and bend forward.
				PartDefinition low = horns.addOrReplaceChild(name, CubeListBuilder.create().texOffs(100, 8).addBox(-1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(side * 4.6f, -5.5f, 0, 0.25f, 0, side * 0.75f));
				low.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(100, 16).addBox(-0.5f, -6, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(0, -4.6f, 0, -0.35f, 0, side * -0.85f));
			}
			return LayerDefinition.create(mesh, 128, 64);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			hat.visible = state.role != Asgardian.Role.CITIZEN && state.role != Asgardian.Role.SMITH && state.role != Asgardian.Role.EITRI;
			wings.visible = state.role == Asgardian.Role.GUARD || state.role == Asgardian.Role.SENTINEL;
			horns.visible = state.role == Asgardian.Role.HEIMDALL;
			robe.visible = state.role == Asgardian.Role.CITIZEN || state.role == Asgardian.Role.KEEPER;
			cape.visible = state.role != Asgardian.Role.SMITH && state.role != Asgardian.Role.EITRI;
			float stride = Math.min(1f, state.walkAnimationSpeed);
			cape.xRot += stride * 0.55f + Mth.sin(state.ageInTicks * 0.06f) * 0.03f;
			if (robe.visible) {
				rightLeg.xRot *= 0.45f; // small steps under the cloth
				leftLeg.xRot *= 0.45f;
			}
		}
	}

	public AsgardianRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(LAYER)), 0.5f);
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
		EntityRendererRegistry.register(Phase3Entities.ASGARDIAN, AsgardianRenderer::new);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Asgardian asgardian, State state, float partialTick) {
		super.extractRenderState(asgardian, state, partialTick);
		state.role = asgardian.role();
		state.look = asgardian.look();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		String who = (state.role == Asgardian.Role.SENTINEL ? Asgardian.Role.GUARD : state.role).getSerializedName(); // one of them
		return McuMod.id("textures/entity/asgardian/" + (state.role == Asgardian.Role.CITIZEN ? who + "_" + state.look : who) + ".png");
	}
}
