package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.render.symbiote.SymbioteLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The bulk of the Hulk, over his skin (tools/gen_suit_models.py). While somebody transforms, the green first creeps over
 * their own skin, then the muscles swell out of the body; the same backwards when they calm down.
 */
public class HulkLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	/** From this much of the transformation on, the skin and the clothes are the Hulk's. */
	public static final float SKIN = 0.42f;
	private static final float SWELL = 0.3f;
	private static final Identifier TEXTURE = McuMod.id("textures/entity/suit/hulk.png");
	private static final ModelLayerLocation MUSCLES = new ModelLayerLocation(McuMod.id("hulk"), "muscles");
	private static Muscles hand;

	private final Muscles muscles;

	/** Follows the player's pose; its boxes grow from inside the limbs. */
	private static final class Muscles extends HumanoidModel<AvatarRenderState> {

		private final List<ModelPart> boxes = new ArrayList<>();

		Muscles(ModelPart root) {
			super(root);
			for (ModelPart limb : List.of(head, body, rightArm, leftArm, rightLeg, leftLeg)) {
				for (ModelPart part : limb.getAllParts()) if (part != limb && part != hat) boxes.add(part);
			}
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			float grown = Mth.clamp((bulk(state) - SWELL) / (1f - SWELL), 0f, 1f);
			float size = Mth.lerp(grown, 0.55f, 1f);
			for (ModelPart box : boxes) box.xScale = box.yScale = box.zScale = size;
		}
	}

	public HulkLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		muscles = new Muscles(context.bakeLayer(MUSCLES));
		hand = new Muscles(context.bakeLayer(MUSCLES));
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(MUSCLES, () -> SuitModelLoader.load("hulk", "chest"));
	}

	/** 0 an ordinary body, 1 the Hulk. */
	public static float bulk(AvatarRenderState state) {
		return state.getDataOrDefault(McuRenderData.BULK, 0f);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		float bulk = bulk(state);
		if (state.isInvisible || bulk <= 0f || SymbioteLayer.isWhole(state)) return;
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
		if (bulk < SKIN) {
			int alpha = (int) (230 * bulk / SKIN);
			collector.order(1).submitModel(getParentModel(), state, pose, RenderTypes.entityTranslucent(McuRenderData.HULK_SKIN), light, overlay,
					alpha << 24 | 0xFFFFFF, null, 0);
		}
		if (bulk > SWELL) collector.submitModel(muscles, state, pose, RenderTypes.entityCutout(TEXTURE), light, overlay, state.outlineColor);
	}

	/** First person: his forearm and fist around the arm already posed by the game. */
	public static void renderHand(PoseStack pose, SubmitNodeCollector collector, int light, ModelPart arm, boolean right) {
		if (hand == null) return;
		ModelPart sleeve = right ? hand.rightArm : hand.leftArm;
		sleeve.loadPose(arm.storePose());
		collector.submitModelPart(sleeve, pose, RenderTypes.entityCutout(TEXTURE), light, OverlayTexture.NO_OVERLAY, null);
	}
}
