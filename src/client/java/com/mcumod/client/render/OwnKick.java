package com.mcumod.client.render;

import com.mcumod.client.anim.BodyAnim;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** One's own leg through one's own eyes, when it is what one strikes with: the game never draws it. */
public final class OwnKick {

	/** Where the hip is, in blocks from the eyes, once the leg is out: to the right, down, and behind. */
	private static final float RIGHT = 0.1f, DOWN = 0.32f, BEHIND = -0.08f;

	private OwnKick() {
	}

	/** @param pose that of the camera */
	public static void submit(PoseStack pose, SubmitNodeCollector collector, int light, float partial) {
		LocalPlayer me = Minecraft.getInstance().player;
		float out = me == null ? 0f : BodyAnim.kicks(me, partial);
		if (out < 0.02f) return;
		ModelPart leg = ((AvatarRenderer<?>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer((net.minecraft.world.entity.Entity) me)).getModel().rightLeg;
		leg.resetPose();
		leg.setPos(0f, 0f, 0f);
		// Up from below, to the height of whoever is struck.
		leg.xRot = -0.35f - 1.25f * out;
		leg.yRot = 0.12f;
		pose.pushPose();
		pose.scale(-1f, -1f, 1f); // models are upside down
		pose.translate(-RIGHT, DOWN + 0.5f * (1f - out), BEHIND + 0.35f * (1f - out));
		collector.submitModelPart(leg, pose, RenderTypes.entityTranslucent(me.getSkin().body().texturePath()), light, OverlayTexture.NO_OVERLAY, null);
		SuitArmorRenderer.renderLeg(me, pose, collector, light, leg);
		pose.popPose();
		leg.resetPose();
	}
}
