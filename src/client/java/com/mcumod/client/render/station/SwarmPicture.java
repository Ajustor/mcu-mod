package com.mcumod.client.render.station;

import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A suit that goes in parts, on one frame. Its pieces are still whole in the {@link SuitSentry}: this only shows them apart. */
public final class SwarmPicture {

	private record Part(HumanoidRenderState suit, SuitPart part, Frame frame) {
	}

	private final List<Part> parts = new ArrayList<>();

	public SwarmPicture(SuitSentry sentry, float partial, int light) {
		for (SuitPart part : sentry.parts()) {
			Frame frame = sentry.look(part, partial);
			if (frame == null) continue;
			ItemStack alone = SuitParts.take(sentry.getItemBySlot(ArmorGantryBlockEntity.slotOf(part.piece())).copy(), part);
			parts.add(new Part(StandingSuit.of(slot -> slot == ArmorGantryBlockEntity.slotOf(part.piece()) ? alone : ItemStack.EMPTY, frame.yaw(), light), part, frame));
		}
	}

	/** @param origin of that pose, in the world */
	public void submit(Vec3 origin, EntityRenderDispatcher entities, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		for (Part one : parts) {
			Vec3 at = one.frame.at().subtract(origin);
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			StandingSuit.submitPart(one.suit, one.part, one.frame, (float) SuitSentry.TALL, 1, null, entities, pose, collector, camera);
			pose.popPose();
		}
	}
}
