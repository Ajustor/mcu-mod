package com.mcumod.client.render;

import com.mcumod.core.progression.SyntheticBody;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.phases.phase2.synth.VisionStone;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** The stones Vision took in, set in his chest. That of the Mind is on his forehead, painted on his skin. */
public final class StonesLayer<S extends HumanoidRenderState, M extends HumanoidModel<? super S>> extends RenderLayer<S, M> {

	private static final RenderType GEM = RenderTypes.entityTranslucentEmissive(SuitLimbsLayer.texture("mark85_gem", "")), SOCKET = RenderTypes.entityCutout(SuitLimbsLayer.texture("mark85_socket", ""));
	/** Across the chest and down from the neck, in pixels, by stone: around what he wears in the middle of it. */
	private static final float[][] PLACES = {{-3.1f, 1.8f}, null, {-2.7f, 4.7f}, {0f, 6.7f}, {2.7f, 4.7f}, {3.1f, 1.8f}};
	/** How far forward the chest goes: his skin, the sculpted outfits, and these below the breast. */
	private static final float SKIN = 2f, OUTFIT = 3.3f, WAIST = 2.7f;
	private static final float HALF = 0.65f;

	public StonesLayer(RenderLayerParent<S, M> parent) {
		super(parent);
	}

	/** Those anybody may see on them, one bit each. */
	public static int seen(LivingEntity one) {
		if (SyntheticBody.of(one) != SyntheticBody.VISION || VisionStone.areHidden(one) || one instanceof Player player && Disguise.of(player) != null) return 0;
		return Infinite.stones(one).set();
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
		int stones = state.getDataOrDefault(McuRenderData.SYNTH_STONES, 0);
		if (stones == 0 || state.isInvisible || McuRenderData.isGhost(state) || !state.chestEquipment.isEmpty()) return;
		boolean outfit = OutfitBody.shows(SyntheticBody.VISION, state);
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		for (InfinityStone stone : InfinityStone.values()) {
			float[] at = PLACES[stone.ordinal()];
			if (at == null || (stones & 1 << stone.ordinal()) == 0) continue;
			float front = !outfit ? SKIN : stone == InfinityStone.POWER ? WAIST : OUTFIT;
			collector.submitCustomGeometry(pose, SOCKET, (p, vc) -> stud(p, vc, at, HALF + 0.25f, front + 0.25f, 0xFFFFFFFF, light));
			collector.order(1).submitCustomGeometry(pose, GEM, (p, vc) -> stud(p, vc, at, HALF, front + 0.6f, 0xFF000000 | stone.color, LightCoordsUtil.FULL_BRIGHT));
		}
		pose.popPose();
	}

	/** From inside the chest to that far in front of it. */
	private static void stud(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float[] at, float half, float front, int argb, int light) {
		GeometryUtil.box(pose, vc, (at[0] - half) / 16f, (at[1] - half) / 16f, -front / 16f, (at[0] + half) / 16f, (at[1] + half) / 16f, -1.5f / 16f, argb, light);
	}
}
