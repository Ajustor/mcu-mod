package com.mcumod.client.render;

import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.core.progression.ArcReactor;
import com.mcumod.McuMod;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Arc reactor in the chest ({@code ArcReactorLayerRenderer} of the brief). Drawn on every player whose synced
 * {@code HeroProfile.ironMan} is true — so other players see it in multiplayer — in third person and in the
 * inventory preview.
 *
 * <ul>
 *   <li>Anchored to the body part: follows sneaking, swimming, elytra poses.</li>
 *   <li>Fullbright emissive render type: glows in the dark, unaffected by world light.</li>
 *   <li>Pushed out in front of the chestplate when one is worn (no Z-fighting with the armour layer).</li>
 *   <li>Pulse amplitude/brightness follow ARC_ENERGY; flicker when overheating.</li>
 * </ul>
 */
public class ArcReactorLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	public static final Identifier TEXTURE = McuMod.id("textures/entity/p1_arc_reactor_layer_emissive.png");
	private static final RenderType RENDER_TYPE = RenderTypes.entityTranslucentEmissive(TEXTURE);
	/** The Mark VI shows the new element's triangle. */
	private static final RenderType TRIANGLE = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/p1_arc_reactor_triangle_emissive.png"));

	private static final RenderType REFINED = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/arc_reactor_mark2_emissive.png"));
	private static final RenderType NANOTECH = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/arc_reactor_nanotech_emissive.png"));

	/** Reactor half-size in blocks (3x3 px on the 8 px wide torso). */
	private static final float HALF = 1.5f / 16f;
	/** Centre of the reactor below the neck pivot, in blocks (model space: +Y points down). */
	private static final float CENTER_Y = 3.5f / 16f;
	/** Torso front face is at z = -2 px; chestplate layer is inflated by 1 px. Small epsilon avoids Z-fighting. */
	private static final float Z_BARE = -2.05f / 16f;
	private static final float Z_ARMORED = -3.08f / 16f;
	/** The Hulkbuster wears its own, bigger one, far in front (tools/gen_suit_models.py). */
	private static final float Z_HULKBUSTER = -6.6f / 16f;

	public ArcReactorLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, AvatarRenderState state,
			float yRot, float xRot) {
		if (state.isInvisible || !Boolean.TRUE.equals(state.getData(McuRenderData.IRON_MAN))) return;

		float arc = state.getDataOrDefault(McuRenderData.ARC_RATIO, 1f);
		float heat = state.getDataOrDefault(McuRenderData.HEAT_RATIO, 0f);
		int argb = pulseColor(state.ageInTicks, arc, heat);
		SuitDefinition suit = state.chestEquipment.getItem() instanceof MarkSuitPieceItem piece ? piece.suit() : null;
		boolean huge = suit == Phase2Suits.HULKBUSTER;
		float z = huge ? Z_HULKBUSTER : state.chestEquipment.isEmpty() ? Z_BARE : Z_ARMORED;

		// The suits of Stark have a housing of their own shape; under clothes, one sees the reactor itself.
		ArcReactor reactor = ArcReactor.values()[Math.clamp(state.getDataOrDefault(McuRenderData.REACTOR, 0), 0, ArcReactor.values().length - 1)];
		if (suit != null && suit.isPowered()) reactor = suit == Phase1Suits.MARK_VI ? ArcReactor.NEW_ELEMENT : suit == Phase3Suits.MARK_50 ? ArcReactor.NANOTECH : ArcReactor.PALLADIUM;
		RenderType look = switch (reactor) {
			case PALLADIUM -> RENDER_TYPE;
			case REFINED -> REFINED;
			case NEW_ELEMENT -> TRIANGLE;
			case NANOTECH -> NANOTECH;
		};
		float half = huge ? HALF * 1.6f : switch (reactor) {
			case PALLADIUM -> HALF;
			case REFINED -> HALF * 1.2f;
			default -> HALF * 1.45f;
		};
		poseStack.pushPose();
		getParentModel().body.translateAndRotate(poseStack);
		collector.submitCustomGeometry(poseStack, look, (pose, vc) ->
				GeometryUtil.quadXY(pose, vc, -half, CENTER_Y - half, half, CENTER_Y + half, z, argb, LightCoordsUtil.FULL_BRIGHT));
		poseStack.popPose();
	}

	/**
	 * Ice-cyan core. Brightness: 35% when empty → 100% when full, with a slow breathing pulse; random-ish
	 * flicker above 80% heat.
	 */
	static int pulseColor(float ageInTicks, float arcRatio, float heatRatio) {
		float breathe = 0.85f + 0.15f * Mth.sin(ageInTicks * 0.12f);
		float level = (0.35f + 0.65f * Mth.clamp(arcRatio, 0f, 1f)) * breathe;
		if (heatRatio > 0.8f && Mth.sin(ageInTicks * 2.7f) > 0.4f) level *= 0.55f;
		int a = (int) (255 * Mth.clamp(level, 0.2f, 1f));
		return (a << 24) | 0x00BFF6FF & 0x00FFFFFF; // #BFF6FF ice cyan (docs/palette.json: iron_man.arc_core)
	}
}
