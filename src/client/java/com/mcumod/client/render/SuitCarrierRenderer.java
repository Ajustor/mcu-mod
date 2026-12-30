package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.anim.CasePose;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.anim.CaseStep;
import com.mcumod.client.anim.PodPose;
import com.mcumod.client.anim.PodStep;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Set;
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
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The big pod, closed or open, and the suitcase: item models of their own (tools/gen_carriers.py), at the size of the real thing. The suitcase
 * and the pod of the Mark VII are drawn on their owner, see {@link CaseLayer} and {@link PodLayer}: here, only what is left there while they are
 * away, what goes on its own, and what is around oneself.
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
		/** The pod of the Mark VII, where it is on its own if it is, and one's own body in the middle of it. */
		PodPose.Frame pod;
		PodPose.Base alone, self;
		boolean isPod, isEmpty;
		Vec3 at = Vec3.ZERO;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SuitCarrier carrier, State state, float partialTick) {
		super.extractRenderState(carrier, state, partialTick);
		LocalPlayer me = Minecraft.getInstance().player;
		state.pod = null;
		state.isPod = carrier.isPod();
		if (state.isPod) {
			state.isEmpty = carrier.podWearerId() < 0;
			extractPod(carrier, state, me, partialTick);
			return;
		}
		state.worn = carrier.wearerId() >= 0;
		state.own = me != null && carrier.wearerId() == me.getId() && Minecraft.getInstance().options.getCameraType().isFirstPerson() ? CaseStep.frame(me, partialTick) : null;
		if (state.own != null) state.feet = me.getPosition(partialTick).subtract(carrier.getPosition(partialTick));
		if (state.worn) {
			state.yaw = me == null ? 0f : Mth.rotLerp(partialTick, me.yBodyRotO, me.yBodyRot);
			return;
		}
		state.yaw = carrier.getYRot(partialTick);
		state.size = carrier.isVeronica() ? 3.4f : 0.8f;
		ItemStack model = new ItemStack(Phase2Items.MARK_5_CASE);
		model.set(DataComponents.ITEM_MODEL, McuMod.id((carrier.isVeronica() ? "mark44_pod" : "mark5_case") + (carrier.isOpen() ? "_open" : "")));
		itemModels.updateForNonLiving(state.item, model, ItemDisplayContext.NONE, carrier);
	}

	private static void extractPod(SuitCarrier carrier, State state, LocalPlayer me, float partialTick) {
		state.at = carrier.getPosition(partialTick);
		state.alone = state.self = null;
		if (carrier.podWearerId() >= 0) {
			if (!(carrier.level().getEntity(carrier.podWearerId()) instanceof Player wearer) || !((state.pod = PodStep.frame(wearer, partialTick)) instanceof PodPose.Frame frame)) return;
			boolean own = wearer == me && Minecraft.getInstance().getCameraEntity() == me && Minecraft.getInstance().options.getCameraType().isFirstPerson();
			state.alone = frame.base();
			if (!own) return;
			PodPose.Base body = new PodPose.Base(me.getPosition(partialTick), Mth.rotLerp(partialTick, me.yBodyRotO, me.yBodyRot), PodPose.lean(BodyAnim.lean(me, partialTick), frame.prone()), me.getScale());
			state.self = body.behind(me.getEyePosition(partialTick));
			if (state.alone != null) state.alone = state.alone.behind(state.alone.at().add(0, me.getEyeHeight(), 0));
			return;
		}
		// Of a suit nobody is in; or it waits there, shut, for whoever called it to be back.
		state.pod = PodStep.alone(carrier, partialTick);
		if (state.pod == null) state.pod = new PodPose.Frame(PodSequence.DOORS, false, carrier.pieces(), carrier.enchanted(), Set.of(), null, 0f, 0f, null, true);
		state.alone = state.pod.base() == null ? new PodPose.Base(state.at, carrier.getYRot(partialTick), 0f, 1f) : state.pod.base();
	}

	/** What is in the world: one's own body with the pod around it, then the pod that goes on its own. */
	private static void submitPod(State state, PoseStack pose, SubmitNodeCollector collector) {
		if (state.self != null && Minecraft.getInstance().player instanceof LocalPlayer me) {
			pose.pushPose();
			at(state, state.self, pose);
			OwnPod.submit(me, state.pod, state.self, pose, collector, state.lightCoords);
			pose.popPose();
		}
		if (state.alone == null) return;
		pose.pushPose();
		at(state, state.alone, pose);
		// With somebody in it, the suit is on them.
		PodLayer.draw(state.pod, state.alone.lean(), limb -> PodPose.rest(limb, state.pod.t()), (skin, piece) -> skin == PodPlates.Skin.POD || state.isEmpty, false, pose, collector, state.lightCoords);
		pose.popPose();
	}

	private static void at(State state, PodPose.Base base, PoseStack pose) {
		pose.translate(base.at().subtract(state.at));
		pose.mulPose(base.matrix().scale(16f)); // what is drawn there is in blocks
	}

	/** It is around somebody who may be out of sight, or far above. */
	@Override
	public boolean shouldRender(SuitCarrier carrier, Frustum frustum, double x, double y, double z, float partial) {
		return carrier.isPod() || super.shouldRender(carrier, frustum, x, y, z, partial);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.pod != null) submitPod(state, pose, collector);
		if (state.isPod) return;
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
