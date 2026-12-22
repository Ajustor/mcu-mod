package com.mcumod.client.render;

import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** The real 3D piece tumbling through the air. */
public class FlyingSuitPieceRenderer extends EntityRenderer<FlyingSuitPiece, FlyingSuitPieceRenderer.State> {

	public FlyingSuitPieceRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		ItemStack stack = ItemStack.EMPTY;
		EquipmentSlot slot = EquipmentSlot.CHEST;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FlyingSuitPiece piece, State state, float partialTick) {
		super.extractRenderState(piece, state, partialTick);
		state.stack = piece.getItem();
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
		pose.rotateDegrees(Axis.YP, state.ageInTicks * 14f);
		pose.rotateDegrees(Axis.XP, state.ageInTicks * 9f);
		pose.translate(0f, -middle, 0f);
		SuitArmorRenderer.renderEmpty(state.stack, state.slot, pose, collector, state.lightCoords);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
