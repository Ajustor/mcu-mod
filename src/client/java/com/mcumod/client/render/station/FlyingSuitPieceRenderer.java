package com.mcumod.client.render.station;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase2.ability.Hulkbuster;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** The real 3D piece, from wherever it was to the very limb it closes on. */
public class FlyingSuitPieceRenderer extends EntityRenderer<FlyingSuitPiece, FlyingSuitPieceRenderer.State> {

	private final EntityRenderDispatcher entities;

	public FlyingSuitPieceRenderer(EntityRendererProvider.Context context) {
		super(context);
		entities = context.getEntityRenderDispatcher();
	}

	public static class State extends EntityRenderState {
		/** Null when there is nothing to see of it. */
		HumanoidRenderState suit;
		Frame frame;
		SuitPart part;
		float tall, size;
		FlyingSuitPiece.Opening opening;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(FlyingSuitPiece piece, float partialTick) {
		return super.getBoundingBoxForCulling(piece, partialTick).inflate(1.5);
	}

	@Override
	public void extractRenderState(FlyingSuitPiece piece, State state, float partialTick) {
		super.extractRenderState(piece, state, partialTick);
		state.suit = null;
		if (piece.isWorn() || piece.isStillOn() || piece.isInStation() || isInTheWay(piece, partialTick)) return;
		Frame frame = state.frame = piece.draw(partialTick);
		state.x = frame.at().x;
		state.y = frame.at().y;
		state.z = frame.at().z;
		state.part = piece.part();
		FlyingSuitPiece.Opening opening = piece.opening(partialTick);
		state.opening = opening == null ? null : new FlyingSuitPiece.Opening(opening.at().subtract(frame.at()), opening.towards());
		ItemStack stack = piece.getItem();
		state.size = Hulkbuster.size(stack, null);
		state.suit = StandingSuit.of(slot -> slot == ArmorGantryBlockEntity.slotOf(state.part.piece()) ? stack : ItemStack.EMPTY, frame.yaw(), state.lightCoords);
		// Its place on the body depends on how tall that is; a suit that stands is a little taller than whoever wears it.
		float near = piece.nearness(partialTick);
		Player target = piece.target();
		state.tall = Mth.lerp(near, (float) SuitSentry.TALL, target == null ? 1.8f : target.getBbHeight());
		if (target != null && piece.wearerId() >= 0) state.suit.setData(McuRenderData.SUIT_POSE, new SuitPose(frame, near < 0.5f ? new float[9] : BodyAnim.standing(target, partialTick)));
		if (piece.body(partialTick) != null) state.tall = StandingSuit.on(state.suit, piece.body(partialTick), state.part, frame, partialTick);
		state.suit.setData(McuRenderData.PLATES, StandingSuit.plates(piece, partialTick));
	}

	/** About to close on whoever looks through their own eyes: the arms are drawn with their hands, see {@code SuitArmorRenderer.renderHand}. */
	private static boolean isInTheWay(FlyingSuitPiece piece, float partial) {
		Minecraft minecraft = Minecraft.getInstance();
		return piece.wearerId() >= 0 && piece.target() == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson() && piece.since(partial) > -SuitArmorRenderer.REACH;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.suit == null) return;
		StandingSuit.submitPart(state.suit, state.part, state.frame, state.tall, state.size, state.opening, entities, pose, collector, camera);
		super.submit(state, pose, collector, camera);
	}
}
