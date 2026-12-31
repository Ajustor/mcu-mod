package com.mcumod.client.render.winter;

import com.mcumod.McuMod;
import com.mcumod.client.render.HulkLayer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.winter.MetalArm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** The left arm of whoever has the winter serum, over their own (tools/winter_soldier.py). Under a suit, it is not seen. */
public class MetalArmLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	private static final RenderStateDataKey<Boolean> SHOWN = RenderStateDataKey.create(() -> "mcu:winter_arm");
	private static final String ID = "winter_arm";
	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("limb_" + ID), "arm");
	private static final Identifier TEXTURE = McuMod.id("textures/entity/suit/" + ID + ".png");
	private static final RenderType METAL = RenderTypes.entityCutout(TEXTURE);

	private static MetalArmLayer latest;
	private final ModelPart arm;

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, () -> SuitModelLoader.loadLimb(ID, "arm", true));
	}

	public MetalArmLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
		super(parent);
		arm = context.bakeLayer(LAYER);
		latest = this;
	}

	private static boolean isCovered(Avatar one) {
		return one.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof MarkSuitPieceItem;
	}

	/** Said of each figure before it is drawn. */
	public static void extract(Avatar one, AvatarRenderState state, boolean seen) {
		state.setData(SHOWN, seen && MetalArm.shows(one) && !isCovered(one) && state.getDataOrDefault(McuRenderData.SYNTHETIC, 0) == 0 && HulkLayer.bulk(state) <= 0f);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible || !state.getDataOrDefault(SHOWN, false)) return;
		pose.pushPose();
		getParentModel().leftArm.translateAndRotate(pose);
		if (McuRenderData.isGhost(state)) collector.order(1).submitModelPart(arm, pose, RenderTypes.entityTranslucent(TEXTURE), light, OverlayTexture.NO_OVERLAY, null, McuRenderData.GLASS);
		else collector.submitModelPart(arm, pose, METAL, light, LivingEntityRenderer.getOverlayCoords(state, 0f), null);
		pose.popPose();
	}

	/** On one's own arm, already posed. */
	public static void renderHand(Player player, PoseStack pose, SubmitNodeCollector collector, int light, ModelPart hand, boolean right) {
		if (latest == null || right || !MetalArm.shows(player) || isCovered(player)) return;
		pose.pushPose();
		hand.translateAndRotate(pose);
		collector.submitModelPart(latest.arm, pose, METAL, light, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}
}
