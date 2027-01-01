package com.mcumod.client.render.symbiote;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.symbiote.Carnage;
import com.mcumod.phases.symbiote.Strain;
import com.mcumod.phases.symbiote.SymbioteEntities;
import com.mcumod.phases.symbiote.SymbioteMass;
import com.mcumod.phases.symbiote.Tendril;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What waits in the black rock, and Carnage. */
public final class SymbioteRenderers {

	private static final ModelLayerLocation MASS = new ModelLayerLocation(McuMod.id("symbiote_mass"), "main");
	private static final Identifier BLACK = McuMod.id("textures/entity/symbiote/symbiote_mass.png"), RED = SymbioteBody.texture(Strain.CARNAGE, "");

	private SymbioteRenderers() {
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(MASS, () -> SuitModelLoader.loadMoving("symbiote_mass"));
		EntityRendererRegistry.register(SymbioteEntities.MASS, MassRenderer::new);
		EntityRendererRegistry.register(SymbioteEntities.CARNAGE, CarnageRenderer::new);
	}

	private static final class MassState extends LivingEntityRenderState {
		/** Which way somebody is who comes near, in its model; null without anybody. */
		Vector3f prey;
		/** How fast it rises or falls, 0 on the ground. */
		float leaps;
	}

	private static final class MassModel extends EntityModel<MassState> {
		private final ModelPart[] lumps = new ModelPart[6];
		final ModelPart[] roots = new ModelPart[4];

		MassModel(ModelPart root) {
			super(root);
			for (int i = 0; i < lumps.length; i++) lumps[i] = root.getChild("lump_" + i);
			for (int i = 0; i < roots.length; i++) roots[i] = root.getChild("tendril_" + i);
		}

		@Override
		public void setupAnim(MassState state) {
			super.setupAnim(state);
			float tall = 1 + 1.6f * state.leaps;
			for (int i = 0; i < lumps.length; i++) {
				float breath = Mth.sin(state.ageInTicks * 0.12f + i * 1.7f) * 0.14f;
				lumps[i].yScale = (1 + breath) * tall;
				lumps[i].xScale = lumps[i].zScale = (1 - breath * 0.6f) / Mth.sqrt(tall);
			}
		}
	}

	/** Arms of its own that feel the air around it. */
	private static final class Feelers<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
		private final Strain strain;
		private final ModelPart[] roots;
		private final float length, thick;

		Feelers(RenderLayerParent<S, M> parent, Strain strain, ModelPart[] roots, float length, float thick) {
			super(parent);
			this.strain = strain;
			this.roots = roots;
			this.length = length;
			this.thick = thick;
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
			if (state.isInvisible || state.deathTime > 0) return;
			for (int i = 0; i < roots.length; i++) {
				Tendril arm = new Tendril(); // drawn later than this, and there may be several of them
				SymbioteGestures.wave(arm, roots[i], length * (0.8f + 0.1f * i), state.ageInTicks, i, state instanceof MassState mass ? mass.prey : null);
				SymbioteGestures.tendril(pose, collector, light, strain, arm, thick);
			}
		}
	}

	private static final class MassRenderer extends MobRenderer<SymbioteMass, MassState, MassModel> {
		MassRenderer(EntityRendererProvider.Context context) {
			super(context, new MassModel(context.bakeLayer(MASS)), 0.4f);
			addLayer(new Feelers<>(this, Strain.VENOM, getModel().roots, 0.5f, 0.035f));
		}

		@Override
		public MassState createRenderState() {
			return new MassState();
		}

		@Override
		public void extractRenderState(SymbioteMass one, MassState state, float partial) {
			super.extractRenderState(one, state, partial);
			state.leaps = one.onGround() ? 0 : (float) Math.min(0.4, Math.abs(one.getDeltaMovement().y));
			Player near = one.level().getNearestPlayer(one, SymbioteMass.SEES);
			Vec3 way = near == null || near.isSpectator() ? null : near.getBoundingBox().getCenter().subtract(one.position()).normalize().yRot((state.bodyRot - 180) * Mth.DEG_TO_RAD);
			state.prey = way == null ? null : new Vector3f((float) -way.x, (float) -way.y, (float) way.z);
		}

		@Override
		public Identifier getTextureLocation(MassState state) {
			return BLACK;
		}
	}

	private static final class CarnageState extends HumanoidRenderState {
		int action;
		float time;
	}

	private static final class CarnageModel extends SymbioteBody<CarnageState> {
		final ModelPart[] backs = new ModelPart[4];

		CarnageModel(ModelPart root) {
			super(root);
			for (int i = 0; i < backs.length; i++) backs[i] = body.getChild("back_" + i);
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
			SymbioteGestures.pose(this, state);
			boolean strikes = state.action != Trooper.NONE;
			float open = state.action == Trooper.DAZED || state.action == Trooper.AWAKEN ? 1 : strikes ? 0.9f * in : 0.28f + 0.1f * shake * 20;
			float cuts = state.action == Trooper.THROW || state.action == Trooper.WIND_UP || state.action == Trooper.LUNGE ? in : 0;
			live(1, Mth.clamp(open, 0f, 1f), cuts, state.action == Trooper.LUNGE ? 1 : 0, state.ageInTicks);
		}
	}

	private static final class CarnageRenderer extends HumanoidMobRenderer<Carnage, CarnageState, CarnageModel> {
		CarnageRenderer(EntityRendererProvider.Context context) {
			super(context, new CarnageModel(context.bakeLayer(SymbioteBody.layer(Strain.CARNAGE))), 0.5f);
			addLayer(new Feelers<>(this, Strain.CARNAGE, getModel().backs, 0.95f, 0.05f));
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
			state.setData(SymbioteGestures.FRAME, SymbioteGestures.frame(one, partial));
		}

		@Override
		public Identifier getTextureLocation(CarnageState state) {
			return RED;
		}
	}
}
