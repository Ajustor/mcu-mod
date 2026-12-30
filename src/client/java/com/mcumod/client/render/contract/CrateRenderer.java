package com.mcumod.client.render.contract;

import com.mcumod.phases.contract.entity.Crate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** The crate on the ground, or on the back of whoever leaves with it. A player who has it is drawn with it: see {@link CrateLayer}. */
class CrateRenderer extends EntityRenderer<Crate, CrateRenderer.State> {

	/** From the bottom of the model to that of its block. */
	private static final float LOW = 3.5f / 16f;
	/** Of the back it is on, from the feet. */
	private static final double HIGH = 1.13, BEHIND = 0.4;
	static final float WORN = 0.8f;

	private final ItemModelResolver itemModels;

	CrateRenderer(EntityRendererProvider.Context context) {
		super(context);
		itemModels = context.getItemModelResolver();
		shadowRadius = 0.4f;
	}

	static final class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
		boolean isWorn, isElsewhere;
		Vec3 away = Vec3.ZERO;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Crate crate, State state, float partialTick) {
		super.extractRenderState(crate, state, partialTick);
		Entity carrier = crate.carrier();
		state.isElsewhere = carrier instanceof Player;
		state.isWorn = carrier instanceof LivingEntity;
		if (state.isElsewhere) return;
		state.yaw = carrier instanceof LivingEntity one ? Mth.rotLerp(partialTick, one.yBodyRotO, one.yBodyRot) : crate.getYRot(partialTick);
		state.away = carrier == null ? Vec3.ZERO : carrier.getPosition(partialTick).subtract(crate.getPosition(partialTick));
		itemModels.updateForNonLiving(state.item, ErrandView.model("contract_crate", crate.owner()), ItemDisplayContext.NONE, crate);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.isElsewhere) return;
		pose.pushPose();
		pose.translate(state.away);
		pose.rotateDegrees(Axis.YP, -state.yaw);
		if (state.isWorn) {
			// Its face to whoever comes behind.
			pose.translate(0, HIGH, -BEHIND);
			pose.rotateDegrees(Axis.YP, 180);
			pose.scale(WORN, WORN, WORN);
		} else pose.translate(0, 0.5 - LOW, 0);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
