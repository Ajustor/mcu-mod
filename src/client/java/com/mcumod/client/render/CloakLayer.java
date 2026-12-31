package com.mcumod.client.render;

import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.rival.Trophies;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** What is worn in the hero equipment: the mask of the Guardians, out in space, and the Cloak of Levitation worn on the back, over whatever is on the chest. Not over the armour of Iron Man. */
public class CloakLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	public CloakLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		if (!state.isInvisible && Boolean.TRUE.equals(state.getData(McuRenderData.MASK))) SuitArmorRenderer.renderFace(Phase3Suits.SPACE_MASK, state, pose, collector, light);
		if (!state.isInvisible && Boolean.TRUE.equals(state.getData(McuRenderData.GLASSES))) SuitArmorRenderer.renderFace(Phase3Suits.SMART_GLASSES, state, pose, collector, light);
		if (!state.isInvisible && Boolean.TRUE.equals(state.getData(McuRenderData.HORNS))) SuitArmorRenderer.renderFace(Phase3Suits.LOKI, state, pose, collector, light);
		if (!state.isInvisible && Boolean.TRUE.equals(state.getData(McuRenderData.ANTLERS))) SuitArmorRenderer.renderFace(Phase3Suits.HELA, state, pose, collector, light);
		Integer trophy = state.getData(McuRenderData.TROPHY);
		if (!state.isInvisible && trophy != null && trophy < Trophies.ALL.size()) SuitArmorRenderer.renderFace(Trophies.ALL.get(trophy), state, pose, collector, light);
		if (state.isInvisible || !Boolean.TRUE.equals(state.getData(McuRenderData.CLOAK))) return;
		if (SuitParts.overTorso(state.chestEquipment).getItem() instanceof MarkSuitPieceItem worn && (worn.suit().isPowered() || worn.suit() == Phase2Suits.CLOAK)) return;
		SuitArmorRenderer.renderCloak(state, pose, collector, light);
	}
}
