package com.mcumod.client.render.station;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.Slit;
import com.mcumod.client.render.SuitPlates;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitMotion;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** An empty suit that is no entity: drawn just as the one that stands guard, so that nothing changes when one becomes the other. */
final class StandingSuit {

	private StandingSuit() {
	}

	static HumanoidRenderState of(Function<EquipmentSlot, ItemStack> pieces, float yaw, int light) {
		HumanoidRenderState state = new HumanoidRenderState();
		state.entityType = Phase2Entities.SUIT_SENTRY;
		state.headEquipment = pieces.apply(EquipmentSlot.HEAD);
		state.chestEquipment = pieces.apply(EquipmentSlot.CHEST);
		state.legsEquipment = pieces.apply(EquipmentSlot.LEGS);
		state.feetEquipment = pieces.apply(EquipmentSlot.FEET);
		state.bodyRot = yaw;
		state.scale = state.ageScale = 1f;
		state.boundingBoxWidth = 0.7f;
		state.boundingBoxHeight = 1.95f;
		state.lightCoords = light;
		// The frame inside would be somebody without a head: only when there is nothing to see of it.
		boolean whole = !state.headEquipment.isEmpty() && !state.chestEquipment.isEmpty() && !state.legsEquipment.isEmpty() && !state.feetEquipment.isEmpty();
		state.setData(McuRenderData.HOLLOW, !whole);
		return state;
	}

	/** A part that is still on somebody, or barely off: with their limbs. @return how tall they are */
	static float on(HumanoidRenderState suit, Player body, SuitPart part, Frame frame, float partial) {
		float[] limbs = BodyAnim.standing(body, partial);
		if (part == SuitPart.HELMET) limbs[1] = 0; // it is turned like the head already
		suit.xRot = 0;
		suit.setData(McuRenderData.SUIT_POSE, new SuitPose(frame, limbs));
		return body.getBbHeight();
	}

	/** Ticks before it is where it goes that a part which nobody waits for in a station begins to shut. */
	private static final int DOCKS = 9;

	/** How the plates of something in the air are open, or null if they are not. */
	static SuitPlates plates(SuitAloft one, float partial) {
		if (one.plan().whole()) return null;
		SuitPlates plates = SuitPlates.shut(true);
		float leaving = one.leaving(partial);
		boolean moves = false;
		for (SuitPart part : one.parts()) {
			if (leaving < Float.MAX_VALUE) plates.at(part, PlateSequence.leaving(part.piece(), leaving));
			if (!(one instanceof FlyingSuitPiece piece)) {
				if (one.dock() != null && one.plan().kind() == SuitMotion.Kind.GLIDE) plates.at(part, one.going(partial) - one.plan().end() + DOCKS);
			} else if (piece.wearerId() >= 0) {
				plates.at(part, piece.since(partial));
			}
			moves |= plates.moves(part);
		}
		return moves ? plates : null;
	}

	/**
	 * One piece of a suit, or one part of it, which turns around its own middle: that is where the pose is.
	 *
	 * @param size    1, but for the Hulkbuster
	 * @param opening what it is coming through, from there, or null
	 */
	static void submitPart(HumanoidRenderState suit, SuitPart part, Frame frame, float tall, float size, FlyingSuitPiece.Opening opening, EntityRenderDispatcher entities, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Vec3 middle = part.place(Vec3.ZERO, frame.yaw(), tall, 1);
		float turn = 180 - frame.yaw();
		if (opening != null) {
			Vec3 at = opening.at(), towards = opening.towards();
			suit.setData(McuRenderData.SLIT, Slit.of(pose, (float) at.x, (float) at.y, (float) at.z, (float) towards.x, (float) towards.y, (float) towards.z));
		}
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, turn);
		pose.rotateDegrees(Axis.ZP, -frame.roll());
		pose.rotateDegrees(Axis.XP, -frame.lean());
		// Not through what has opened, nor out of what it has not come out of.
		SuitPlates plates = suit.getData(McuRenderData.PLATES);
		float thrust = opening != null ? 0f : frame.thrust() * (plates == null ? 1f : 1f - plates.widest());
		if (thrust > 0.05f) BeamRenderer.jet(pose, collector, new Vec3(0, -0.08, 0), new Vec3(0, -0.1 - 0.42 * thrust, 0.05), 0.09f * Math.min(1f, 4f * thrust));
		pose.rotateDegrees(Axis.YP, -turn);
		pose.scale(size, size, size);
		pose.translate(-middle.x, -middle.y, -middle.z);
		submit(suit, entities, pose, collector, camera);
		pose.popPose();
	}

	/** Its feet where the pose is. */
	static void submit(HumanoidRenderState suit, EntityRenderDispatcher entities, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		entities.submit(suit, camera, 0, 0, 0, pose, collector);
	}
}
