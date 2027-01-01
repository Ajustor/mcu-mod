package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.crew.CrewMate;
import com.mcumod.phases.phase3.crew.Crews;
import com.mcumod.phases.phase3.knowhere.FolkLook;
import com.mcumod.phases.phase3.knowhere.FolkLook.Part;
import com.mcumod.phases.phase3.knowhere.KnowhereEntities;
import com.mcumod.phases.phase3.knowhere.KnowhereFolk;
import com.mcumod.phases.phase3.knowhere.Outlaw;
import com.mcumod.phases.story.entity.Trooper;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** The peoples of Knowhere: one body, and what each has on it. Painted by {@code tools/gen_knowhere.py}. */
public class FolkRenderer<T extends Mob> extends HumanoidMobRenderer<T, FolkRenderer.State, FolkRenderer.Model> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("knowhere_folk"), "main");

	public static final class State extends HumanoidRenderState {
		FolkLook look = FolkLook.DRIFTER_0;
		/** With the weapon up. */
		boolean aims;
	}

	public static final class Model extends HumanoidModel<State> {
		private final Map<Part, ModelPart> parts = new EnumMap<>(Part.class);

		Model(ModelPart root) {
			super(root);
			for (Part part : Part.values()) parts.put(part, (part == Part.COAT || part == Part.PACK ? body : head).getChild(part.id));
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition body = mesh.getRoot().getChild("body"), head = mesh.getRoot().getChild("head");
			Map<Part, PartDefinition> on = new EnumMap<>(Part.class);
			for (Part part : Part.values()) on.put(part, (part == Part.COAT || part == Part.PACK ? body : head).addOrReplaceChild(part.id, CubeListBuilder.create(), PartPose.ZERO));
			for (int side = -1; side <= 1; side += 2) {
				String name = side < 0 ? "right" : "left";
				PartDefinition horn = on.get(Part.HORNS).addOrReplaceChild(name, CubeListBuilder.create().texOffs(64, 0).addBox(-1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(side * 3.6f, -6.5f, -1, 0.5f, 0, side * 0.9f));
				horn.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(64, 8).addBox(-0.5f, -4.5f, -0.5f, 1, 5, 1), PartPose.offsetAndRotation(0, -4.6f, 0, -0.7f, 0, side * -0.9f));
				PartDefinition stalk = on.get(Part.ANTENNAE).addOrReplaceChild(name, CubeListBuilder.create().texOffs(72, 0).addBox(-0.5f, -6, -0.5f, 1, 6, 1), PartPose.offsetAndRotation(side * 2f, -7.6f, -2, -0.35f, 0, side * 0.3f));
				stalk.addOrReplaceChild("bulb", CubeListBuilder.create().texOffs(72, 8).addBox(-1, -2, -1, 2, 2, 2), PartPose.offset(0, -5.8f, 0));
				on.get(Part.EARS).addOrReplaceChild(name, CubeListBuilder.create().texOffs(80, 0).addBox(-0.5f, -7, -1.5f, 1, 7, 3), PartPose.offsetAndRotation(side * 4f, -4, 0.5f, -0.5f, 0, side * 0.75f));
			}
			on.get(Part.CREST).addOrReplaceChild("fin", CubeListBuilder.create().texOffs(88, 0).addBox(-0.5f, -12, -3, 1, 6, 8), PartPose.rotation(-0.15f, 0, 0));
			for (int i = 0; i < 4; i++) {
				PartDefinition root = on.get(Part.TENTACLES).addOrReplaceChild("t" + i, CubeListBuilder.create().texOffs(108, 0).addBox(-0.9f, 0, -0.9f, 2, 4, 2), PartPose.offsetAndRotation(-2.9f + i * 1.9f, -2.2f, -4.2f, -0.12f, 0, 0));
				root.addOrReplaceChild("end", CubeListBuilder.create().texOffs(116, 0).addBox(-0.5f, 0, -0.5f, 1, i % 3 == 0 ? 3 : 4, 1), PartPose.offset(0, 3.8f, 0));
			}
			on.get(Part.CAP).addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 16).addBox(-6, -9.5f, -6, 12, 3, 12), PartPose.ZERO)
					.addOrReplaceChild("top", CubeListBuilder.create().texOffs(28, 48).addBox(-4, -12, -4, 8, 3, 8), PartPose.ZERO);
			on.get(Part.SNOUT).addOrReplaceChild("nose", CubeListBuilder.create().texOffs(112, 16).addBox(-2, -3.5f, -6, 4, 3, 2), PartPose.ZERO);
			on.get(Part.GOGGLES).addOrReplaceChild("glass", CubeListBuilder.create().texOffs(64, 50).addBox(-4.5f, -5, -5, 9, 2, 1).texOffs(64, 54).addBox(-4.5f, -5, -4, 9, 1, 8, new CubeDeformation(0.05f)), PartPose.ZERO);
			on.get(Part.COAT).addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 32).addBox(-4, 11, -2, 8, 9, 4, new CubeDeformation(0.45f)), PartPose.ZERO);
			on.get(Part.PACK).addOrReplaceChild("bag", CubeListBuilder.create().texOffs(92, 32).addBox(-3, 1, 2.1f, 6, 8, 3), PartPose.ZERO);
			for (int i = 0; i < 6; i++) {
				PartDefinition leaf = on.get(Part.LEAVES).addOrReplaceChild("l" + i, CubeListBuilder.create().texOffs(100, 46).addBox(-2.5f, -6.5f, -0.5f, 5, 7, 1), PartPose.offsetAndRotation(3.2f * Mth.sin(i * Mth.TWO_PI / 6), -7.6f, 3.2f * Mth.cos(i * Mth.TWO_PI / 6), 0.75f, i * Mth.TWO_PI / 6 + Mth.PI, 0));
				leaf.addOrReplaceChild("end", CubeListBuilder.create().texOffs(100, 55).addBox(-1.5f, -4.5f, -0.5f, 3, 5, 1), PartPose.offsetAndRotation(0, -6.2f, 0, 0.7f, 0, 0));
			}
			on.get(Part.LEAVES).addOrReplaceChild("bud", CubeListBuilder.create().texOffs(114, 46).addBox(-1.5f, -11, -1.5f, 3, 3, 3), PartPose.ZERO);
			return LayerDefinition.create(mesh, 128, 64);
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			hat.visible = false;
			parts.forEach((part, model) -> model.visible = state.look.has(part));
			float sway = Mth.sin(state.ageInTicks * 0.07f);
			parts.get(Part.ANTENNAE).xRot = sway * 0.05f;
			parts.get(Part.TENTACLES).xRot = sway * 0.04f;
			if (state.look.has(Part.COAT)) {
				rightLeg.xRot *= 0.5f; // small steps under the cloth
				leftLeg.xRot *= 0.5f;
			}
			if (!state.aims) return;
			rightArm.xRot = head.xRot - Mth.HALF_PI;
			rightArm.yRot = head.yRot - 0.08f;
			rightArm.zRot = 0;
		}
	}

	private final Function<T, FolkLook> looks;
	private final java.util.function.Predicate<T> aims;

	FolkRenderer(EntityRendererProvider.Context context, Function<T, FolkLook> looks, java.util.function.Predicate<T> aims) {
		super(context, new Model(context.bakeLayer(LAYER)), 0.5f);
		this.looks = looks;
		this.aims = aims;
	}

	public static void register() {
		KnowhereFolk.gone = one -> Crews.isOut(Minecraft.getInstance().player, one);
		EntityRendererRegistry.register(KnowhereEntities.CREW, context -> new FolkRenderer<>(context, CrewMate::look, one -> one.action() != Trooper.NONE));
		ModelLayerRegistry.registerModelLayer(LAYER, Model::layer);
		EntityRendererRegistry.register(KnowhereEntities.FOLK, context -> new FolkRenderer<>(context, KnowhereFolk::look, one -> false));
		EntityRendererRegistry.register(KnowhereEntities.OUTLAW, context -> new FolkRenderer<>(context, Outlaw::look, one -> one.action() != Trooper.NONE || one.isAggressive()));
	}

	@Override
	public boolean shouldRender(T one, Frustum seen, double x, double y, double z, float partialTick) {
		return !(one instanceof KnowhereFolk folk && folk.isGone()) && super.shouldRender(one, seen, x, y, z, partialTick);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.look = looks.apply(one);
		state.aims = aims.test(one);
	}

	@Override
	protected void scale(State state, PoseStack pose) {
		pose.scale(state.look.size, state.look.size, state.look.size);
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return McuMod.id("textures/entity/knowhere/" + state.look.id + ".png");
	}
}
