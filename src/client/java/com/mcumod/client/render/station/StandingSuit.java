package com.mcumod.client.render.station;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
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

	/** One piece of a suit, or one part of it, which turns around its own middle: that is where the pose is. */
	static void submitPart(HumanoidRenderState suit, SuitPart part, Frame frame, float tall, float grown, float open, EntityRenderDispatcher entities, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Vec3 middle = part.place(Vec3.ZERO, frame.yaw(), tall, 1);
		float turn = 180 - frame.yaw();
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, turn);
		pose.rotateDegrees(Axis.ZP, -frame.roll());
		pose.rotateDegrees(Axis.XP, -frame.lean());
		if (frame.thrust() > 0.05f) BeamRenderer.jet(pose, collector, new Vec3(0, -0.08, 0), new Vec3(0, -0.1 - 0.42 * frame.thrust(), 0.05), 0.09f * grown);
		pose.rotateDegrees(Axis.YP, -turn);
		pose.scale(grown, grown, grown);
		pose.translate(-middle.x, -middle.y, -middle.z);
		if (open > 0) { // as wide as it will be on the body when it begins to close there: see SuitArmorRenderer
			float around = 0.9375f * (part.piece() == SuitPiece.HELMET ? 1.75f : part.piece() == SuitPiece.CHEST ? 1.15f : part.piece() == SuitPiece.LEGS ? 0.6f : 0.15f), wide = 1 + 0.55f * open;
			pose.translate(0f, around, 0f);
			pose.scale(wide, wide, wide);
			pose.translate(0f, -around, 0f);
		}
		submit(suit, entities, pose, collector, camera);
		pose.popPose();
	}

	/** Its feet where the pose is. */
	static void submit(HumanoidRenderState suit, EntityRenderDispatcher entities, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		entities.submit(suit, camera, 0, 0, 0, pose, collector);
	}
}
