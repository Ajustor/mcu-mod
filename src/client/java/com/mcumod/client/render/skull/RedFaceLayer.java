package com.mcumod.client.render.skull;

import com.mcumod.McuMod;
import com.mcumod.client.render.HulkLayer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.skull.RedFace;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/** What the flawed serum made of a face: the very head of the Red Skull, over that of the player, on whatever they wear. */
public class RedFaceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	/** Whether it shows, and is not under something that hides a face. */
	public static final RenderStateDataKey<Boolean> SHOWN = RenderStateDataKey.create(() -> "mcu:red_face");
	/** The one of his body: his head is all that is drawn of it. */
	private static final ModelLayerLocation HIS = new ModelLayerLocation(McuMod.id("red_skull"), "main");
	private static final Identifier TEXTURE = McuMod.id("textures/entity/hydra/red_skull.png");
	/** His is narrower than that of a player, which has to fit inside. */
	private static final float WIDE = 1.18f, TALL = 1.03f;

	private static final class Head extends HumanoidModel<AvatarRenderState> {

		Head(ModelPart root) {
			super(root);
			for (ModelPart other : List.of(hat, body, rightArm, leftArm, rightLeg, leftLeg)) other.visible = false;
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			head.xScale *= WIDE;
			head.yScale *= TALL;
			head.zScale *= WIDE;
		}
	}

	private final Head head;

	public RedFaceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		head = new Head(context.bakeLayer(HIS));
	}

	/**
	 * Said of each figure before it is drawn: a player, or the double of one. The second skin of the head would show around it.
	 * A costume leaves the eyes and the mouth bare; the helmet of any other suit nothing, once closed.
	 */
	public static void extract(Avatar one, AvatarRenderState state, boolean seen) {
		boolean shut = one.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem() instanceof MarkSuitPieceItem worn && !Costumes.ALL.contains(worn.suit()) && state.getDataOrDefault(McuRenderData.HELMET, 1f) >= 1f;
		boolean another = one instanceof Player player && Disguise.of(player) != null || state.getDataOrDefault(McuRenderData.SYNTHETIC, 0) != 0 || HulkLayer.bulk(state) > 0f;
		boolean shown = seen && RedFace.shows(one) && !shut && !another && !one.getAttachedOrElse(McuAttachments.MASKED, false);
		state.setData(SHOWN, shown);
		if (shown) state.showHat = false;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || !state.getDataOrDefault(SHOWN, false)) return;
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
		if (McuRenderData.isGhost(state)) collector.order(1).submitModel(head, state, pose, RenderTypes.entityTranslucent(TEXTURE), light, overlay, McuRenderData.GLASS, null, 0);
		else collector.submitModel(head, state, pose, RenderTypes.entityCutout(TEXTURE), light, overlay, state.outlineColor);
	}
}
