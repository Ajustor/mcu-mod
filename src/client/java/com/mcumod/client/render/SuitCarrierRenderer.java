package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Pods, closed or open: item models of their own (tools/gen_carriers.py), at the size of the real thing. The suitcase is drawn on its owner, see
 * {@link CaseLayer}: here, only what is left lying there while they are away, and what is at one's own feet.
 */
public class SuitCarrierRenderer extends EntityRenderer<SuitCarrier, SuitCarrierRenderer.State> {

	private final ItemModelResolver itemModels;

	public SuitCarrierRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
		float size;
		/** One's own, seen from above, and where one is from there. */
		CasePose.Frame own;
		Vec3 feet = Vec3.ZERO;
		/** On somebody, who is drawn with it. */
		boolean worn;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitCarrier carrier, State state, float partialTick) {
		super.extractRenderState(carrier, state, partialTick);
		LocalPlayer me = Minecraft.getInstance().player;
		state.worn = carrier.wearerId() >= 0;
		state.own = me != null && carrier.wearerId() == me.getId() && Minecraft.getInstance().options.getCameraType().isFirstPerson() ? CaseStep.frame(me, partialTick) : null;
		if (state.own != null) state.feet = me.getPosition(partialTick).subtract(carrier.getPosition(partialTick));
		if (state.worn) {
			state.yaw = me == null ? 0f : Mth.rotLerp(partialTick, me.yBodyRotO, me.yBodyRot);
			return;
		}
		state.yaw = carrier.getYRot(partialTick);
		state.size = carrier.isVeronica() ? 3.4f : carrier.isPod() ? 2.4f : 0.8f;
		ItemStack model = new ItemStack(Phase2Items.MARK_5_CASE);
		model.set(DataComponents.ITEM_MODEL, McuMod.id((carrier.isVeronica() ? "mark44_pod" : carrier.isPod() ? "mark7_pod" : "mark5_case") + (carrier.isOpen() ? "_open" : "")));
		itemModels.updateForNonLiving(state.item, model, ItemDisplayContext.NONE, carrier);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.worn) {
			if (state.own == null) return;
			pose.pushPose();
			pose.translate(state.feet);
			OwnCase.submitGround(state.own, state.yaw, 0.9375f, pose, collector, state.lightCoords);
			pose.popPose();
			return;
		}
		pose.pushPose();
		pose.translate(0f, state.size / 2f, 0f); // models are centred on their block
		pose.rotateDegrees(Axis.YP, -state.yaw);
		pose.scale(state.size, state.size, state.size);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
