package com.mcumod.client.render.contract;

import com.mcumod.phases.contract.entity.Crate;
import com.mcumod.phases.side.Side;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;

/** A crate on the back of a player: it goes with the body, whichever way that leans. */
class CrateLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	private final ItemModelResolver itemModels;

	CrateLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		itemModels = context.getItemModelResolver();
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getEntity(state.id) instanceof Player player)) return;
		Side side = Crate.onBack(player);
		if (side == null) return;
		ItemStackRenderState item = new ItemStackRenderState();
		itemModels.updateForNonLiving(item, ErrandView.model("contract_crate", side), ItemDisplayContext.NONE, player);
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		// The body is upside down in here, its back towards +z: the front of the crate goes there too.
		pose.translate(0f, 0.36f, 0.42f);
		pose.rotateDegrees(Axis.ZP, 180);
		pose.scale(CrateRenderer.WORN, CrateRenderer.WORN, CrateRenderer.WORN);
		item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
	}
}
