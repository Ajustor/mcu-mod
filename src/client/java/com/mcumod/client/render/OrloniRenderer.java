package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.render.hela.Glow;
import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.phases.phase2.entity.Orloni;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** A low body that hurries, its tail following. */
public class OrloniRenderer extends MobRenderer<Orloni, LivingEntityRenderState, OrloniRenderer.Model> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/morag/orloni.png");

	static final class Model extends JointedModel<LivingEntityRenderState> {
		private final ModelPart body = joint("body"), head = joint("head"), jaw = joint("jaw"), tail = joint("tail"), tail2 = joint("tail_2"),
				rightArm = joint("right_arm"), leftArm = joint("left_arm"), rightLeg = joint("right_leg"), leftLeg = joint("left_leg"), rightFrill = joint("right_frill"), leftFrill = joint("left_frill");

		Model(ModelPart root) {
			super(root, "orloni");
		}

		@Override
		public void setupAnim(LivingEntityRenderState state) {
			super.setupAnim(state);
			float stride = Math.min(1f, state.walkAnimationSpeed * 1.4f), step = state.walkAnimationPos * 1.3f, breath = Mth.sin(state.ageInTicks * 0.22f);
			rightArm.xRot = leftLeg.xRot = Mth.cos(step) * 0.8f * stride;
			leftArm.xRot = rightLeg.xRot = -Mth.cos(step) * 0.8f * stride;
			body.y -= Math.abs(Mth.sin(step)) * 0.6f * stride;
			body.zRot = Mth.cos(step) * 0.06f * stride;
			head.yRot = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
			// It smells the air when nothing moves.
			head.xRot = state.xRot * Mth.DEG_TO_RAD - 0.12f * (1 - stride) * Math.max(0, Mth.sin(state.ageInTicks * 0.07f));
			jaw.xRot = 0.08f + 0.05f * breath;
			tail.yRot = 0.25f * Mth.sin(state.ageInTicks * 0.12f) + 0.35f * Mth.cos(step) * stride;
			tail2.yRot = 0.3f * Mth.sin(state.ageInTicks * 0.12f - 0.9f) + 0.4f * Mth.cos(step - 0.9f) * stride;
			rightFrill.yRot = -0.15f - 0.1f * breath + 0.4f * stride;
			leftFrill.yRot = -rightFrill.yRot;
		}
	}

	private OrloniRenderer(EntityRendererProvider.Context context) {
		super(context, new Model(context.bakeLayer(JointedModel.location("orloni"))), 0.25f);
		addLayer(new Glow<>(this, "morag", "orloni", state -> state.deathTime > 0 ? 0 : 0.9f));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(JointedModel.location("orloni"), () -> JointedModel.layer("orloni"));
		EntityRenderers.register(Phase2Entities.ORLONI, OrloniRenderer::new);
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
