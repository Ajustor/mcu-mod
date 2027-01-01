package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.ToIntFunction;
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
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;

/**
 * What the stones make of Ultron in the body of Vision (tools/gen_synth.py): a setting for each, lit when it is in; shoulders with three of
 * them, a blade along each forearm with four, a frame standing behind the head with all six. Cut off from them, he keeps the armour and every light is out.
 */
public final class InfiniteBody<S extends HumanoidRenderState, M extends HumanoidModel<? super S>> extends RenderLayer<S, M> {

	private static final ModelLayerLocation GEAR = new ModelLayerLocation(McuMod.id("synthezoid"), "infinite");
	/** In what is told of him: the stones on six bits, the one in use, and whether they are out. */
	private static final int USED = 6, OUT = 1 << 9;
	private static final Identifier[] STAGES = new Identifier[4], GEMS = new Identifier[GauntletStones.STONES], TIPS = new Identifier[GauntletStones.STONES];

	static {
		for (int i = 0; i < STAGES.length; i++) STAGES[i] = McuMod.id("textures/entity/synth/infinite_gear_" + i + ".png");
		for (int i = 0; i < GEMS.length; i++) {
			GEMS[i] = McuMod.id("textures/entity/synth/infinite_gem_" + i + ".png");
			TIPS[i] = McuMod.id("textures/entity/synth/infinite_tip_" + i + ".png");
		}
	}

	private final Gear model;
	private final ToIntFunction<S> kind;

	public InfiniteBody(RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, ToIntFunction<S> kind) {
		super(parent);
		this.model = new Gear(context.bakeLayer(GEAR));
		this.kind = kind;
	}

	static void register() {
		ModelLayerRegistry.registerModelLayer(GEAR, Gear::layer);
	}

	/** Of a player: see {@link #USED}. */
	public static int of(LivingEntity one) {
		GauntletStones stones = Infinite.stones(one);
		return stones.set() | stones.selected() << USED | (Infinite.isCut(one) ? OUT : 0);
	}

	/** Of an empty body: nobody uses them. */
	static int of(int set) {
		return set | (set == 0 ? 0 : Integer.numberOfTrailingZeros(set)) << USED;
	}

	static int count(HumanoidRenderState state) {
		return Integer.bitCount(state.getDataOrDefault(McuRenderData.INFINITE, 0) & GauntletStones.ALL);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
		if (state.isInvisible || McuRenderData.isGhost(state) || kind.applyAsInt(state) != SyntheticBody.INFINITE || !state.chestEquipment.isEmpty()) return;
		int told = state.getDataOrDefault(McuRenderData.INFINITE, 0), count = count(state), used = told >> USED & 7;
		int stage = count == GauntletStones.STONES ? 3 : count >= 4 ? 2 : count == 3 ? 1 : 0;
		out.submitModel(model, state, pose, RenderTypes.entityCutout(STAGES[stage]), light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		if ((told & OUT) != 0) return;
		for (int i = 0; i < GEMS.length; i++) if ((told & 1 << i) != 0) glow(pose, out, state, GEMS[i]);
		if (stage >= 2) glow(pose, out, state, TIPS[used]);
	}

	private void glow(PoseStack pose, SubmitNodeCollector out, S state, Identifier light) {
		out.order(1).submitModel(model, state, pose, RenderTypes.eyes(light), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
	}

	private static final class Gear extends HumanoidModel<HumanoidRenderState> {
		Gear(ModelPart root) {
			super(root);
		}

		static LayerDefinition layer() {
			MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
			PartDefinition root = mesh.getRoot();
			CubeListBuilder head = CubeListBuilder.create().texOffs(7, 0).addBox(-1, -7.5f, -4.6f, 2, 2, 1)
					.texOffs(20, 44).addBox(-6, -13, 3.5f, 12, 1, 1).texOffs(48, 44).addBox(-6, -12, 3.5f, 1, 9, 1).texOffs(53, 44).addBox(5, -12, 3.5f, 1, 9, 1);
			root.addOrReplaceChild("head", head, PartPose.ZERO).addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
			// One on each shoulder, one on each forearm, one in the middle, and the Mind on the forehead.
			root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(21, 0).addBox(-1, 3, -2.6f, 2, 2, 1), PartPose.ZERO);
			root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 4).addBox(-4.3f, -3, -2.5f, 5, 3, 5).texOffs(0, 0).addBox(-3, -2.5f, -3, 2, 2, 1)
					.texOffs(28, 0).addBox(-2, 6, -2.6f, 2, 2, 1).texOffs(0, 12).addBox(-3.8f, 2, 0, 1, 8, 5).texOffs(0, 44).addBox(-3.8f, 1, 5, 1, 6, 1), PartPose.offset(-5, 2, 0));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(20, 4).addBox(-0.7f, -3, -2.5f, 5, 3, 5).texOffs(14, 0).addBox(1, -2.5f, -3, 2, 2, 1)
					.texOffs(35, 0).addBox(0, 6, -2.6f, 2, 2, 1).texOffs(14, 12).addBox(2.8f, 2, 0, 1, 8, 5).texOffs(6, 44).addBox(2.8f, 1, 5, 1, 6, 1), PartPose.offset(5, 2, 0));
			for (String leg : new String[]{"right_leg", "left_leg"}) root.addOrReplaceChild(leg, CubeListBuilder.create(), PartPose.ZERO);
			return LayerDefinition.create(mesh, 64, 64);
		}
	}
}
