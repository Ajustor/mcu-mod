package com.mcumod.client.render;

import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The real 3D piece tumbling through the air. */
public class FlyingSuitPieceRenderer extends EntityRenderer<FlyingSuitPiece, FlyingSuitPieceRenderer.State> {

	public FlyingSuitPieceRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		ItemStack stack = ItemStack.EMPTY;
		EquipmentSlot slot = EquipmentSlot.CHEST;
		/** 0 while it tumbles, 1 when it is lined up with the body. */
		float aligned;
		float bodyYaw;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FlyingSuitPiece piece, State state, float partialTick) {
		super.extractRenderState(piece, state, partialTick);
		state.stack = piece.getItem();
		state.aligned = 0f;
		if (piece.level().getEntity(piece.wearerId()) instanceof Player wearer) {
			float near = 1f - (float) Math.clamp((piece.distanceTo(wearer) - 1.2) / 4.5, 0, 1);
			state.aligned = near * near * (3 - 2 * near);
			state.bodyYaw = 180f - wearer.yBodyRot;
		}
		if (state.stack.getItem() instanceof MarkSuitPieceItem item) state.slot = ArmorGantryBlockEntity.slotOf(item.piece());
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		// renderEmpty places the piece where it would be worn: bring its middle back to the entity.
		float middle = switch (state.slot) {
			case HEAD -> 1.75f;
			case CHEST -> 1.15f;
			case LEGS -> 0.6f;
			default -> 0.2f;
		};
		pose.pushPose();
		pose.translate(0f, 0.25f, 0f);
		float loose = 1f - state.aligned;
		pose.rotateDegrees(Axis.YP, Mth.wrapDegrees(state.ageInTicks * 14f) * loose + state.bodyYaw * state.aligned);
		pose.rotateDegrees(Axis.XP, Mth.wrapDegrees(state.ageInTicks * 9f) * loose);
		float open = 1f + 0.35f * state.aligned; // opens to let the body in
		pose.scale(open, open, open);
		SuitPart part = SuitParts.single(state.stack);
		boolean arm = part == SuitPart.RIGHT_ARM || part == SuitPart.LEFT_ARM, glove = part == SuitPart.RIGHT_GLOVE || part == SuitPart.LEFT_GLOVE;
		if (arm) middle = 1.3f;
		if (glove) middle = 0.92f;
		float side = !arm && !glove ? 0f : part == SuitPart.RIGHT_ARM || part == SuitPart.RIGHT_GLOVE ? 0.375f : -0.375f;
		pose.translate(-side, -middle, 0f);
		SuitArmorRenderer.renderEmpty(state.stack, state.slot, pose, collector, state.lightCoords);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
